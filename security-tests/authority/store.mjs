import { Timestamp, serverTimestamp } from 'firebase/firestore';
import { digest } from '../local.mjs';

export class Rejection extends Error {}
export function requireThat(ok,code='CONFLICT') { if (!ok) throw new Rejection(code); }
export const allow = ok => requireThat(ok,'PERMISSION_DENIED');
export const valid = ok => requireThat(ok,'INVALID_INPUT');
export const id = x => {
  valid(typeof x==='string' && /^[a-zA-Z0-9][a-zA-Z0-9_~.-]{0,200}$/.test(x));
  return x;
};
export function text(x,min,max) {
  valid(typeof x==='string' && x.trim().length>=min && x.trim().length<=max);
  return x.trim();
}
export const category = x => {
  const v=text(x,1,24).toUpperCase();
  valid(['CAR','SUV','VAN','MOTORCYCLE','PICKUP','OTHER'].includes(v));
  return v;
};
export const plate = x => {
  const v=text(x,2,20).toUpperCase();
  valid(/^[A-Z0-9 -]+$/.test(v)&&/[A-Z0-9]/.test(v));
  return v;
};
export const time = x => Timestamp.fromMillis(x);
export const ms = x => x?.toMillis?.() ?? 0;
export const day = instant => new Date(instant+18000000).toISOString().slice(0,10);
export const tomorrow = instant => Date.parse(day(instant)+'T00:00:00+05:00')+86400000;
export const overlap = (a,b,c,d)=>a<d && c<b;
export const snapshot = s => ({name:s.name,durationMinutes:s.estimatedDurationMinutes,
  priceMinorUnits:s.priceMinorUnits,currencyCode:s.currencyCode,category:s.category,serviceRevision:s.revision});
export function effective(r,now) {
  if (r.status==='WAITING'||(r.status==='CALLED'&&!r.arrivedAt))
    return !ms(r.expiryBoundary)||now>=ms(r.expiryBoundary)?'EXPIRED':r.status;
  if (r.status==='CONFIRMED' && now>ms(r.startTime)+900000) return 'OVERDUE';
  return r.status;
}

// Writes are staged until all reads have been made. Every contended resource
// including an empty day is a deterministic transaction read, not a query.
export class Unit {
  constructor(db,tx,uid,key,now) {
    Object.assign(this,{db,tx,uid,key,now});
    this.before=new Map();
    this.writes=new Map();
  }
  async read(path,required=true) {
    if(!this.before.has(path)) {
      const snap=await this.tx.get(this.db.doc(path));
      this.before.set(path,snap.exists?snap.data():null);
    }
    const value=this.writes.has(path)?this.writes.get(path):this.before.get(path);
    if(required)requireThat(value,'NOT_FOUND');
    return value;
  }
  put(path,value) {
    const old=this.before.get(path);
    this.writes.set(path,{...value,schemaVersion:2,revision:(old?.revision??0)+1,
      createdAt:old?.createdAt??serverTimestamp(),updatedAt:serverTimestamp()});
  }
  flush() {
    for (const [p,v] of this.writes) {
      if(v===null)this.tx.delete(this.db.doc(p));
      else this.tx.set(this.db.doc(p),v);
    }
  }
  async actor(org,service,bay=null) {
    const u=await this.read('users/'+id(this.uid));
    allow(u.uid===this.uid&&u.accountStatus==='ACTIVE');
    if (!org) return u.role;
    const center=await this.read('organizations/'+id(org));
    allow(center.organizationId===org&&center.isActive&&center.industry==='AUTOMOTIVE');
    // The local pilot intentionally rejects unsupported policies.
    const p=await this.read('organizations/'+org+'/policies/current');
    requireThat(center.timeZone==='Asia/Karachi'&&p.timeZone===center.timeZone&&p.policyVersion===1&&
      p.earlyMinutes===30&&p.lateMinutes===15,'PRECONDITION_FAILED');
    if(u.role==='CUSTOMER') return u.role;
    const m=await this.read('organizations/'+org+'/memberships/'+this.uid,false);
    allow(m?.isActive&&m.userId===this.uid&&m.organizationId===org&&m.role===u.role);
    if(u.role==='ADMIN')return u.role;
    allow(u.role==='STAFF'&&service&&m.assignedServiceIds.includes(service));
    if(bay)allow(bay.assignedStaffId===this.uid);
    return u.role;
  }
  async guard(kind,resource) {
    const path='resourceGuards/'+digest(JSON.stringify([kind,id(resource)]));
    const v=await this.read(path,false)??{kind,resource,links:[],holder:null};
    requireThat(v.kind===kind&&v.resource===resource);
    return [path,v];
  }
  async link(record,ref,add) {
    for(const [kind,key] of [['vehicle',record.vehicleId],['service',record.serviceId],
        ['bay',record.counterId],['user',record.userId],['staff',record.assignedStaffId]]) {
      if(!key)continue;
      const [path,v]=await this.guard(kind,key);
      const links=v.links.filter(x=>x!==ref);
      if(add)links.push(ref);
      this.put(path,{...v,links});
    }
  }
  async idle(kind,key) {
    const [,v]=await this.guard(kind,key);
    requireThat(!v.holder&&!v.links.length,'DEPENDENCY');
  }
  async offer(sid,slotId,end,add) {
    const [path,g]=await this.guard('inventory',sid);
    const slots=(g.slots??[]).filter(x=>x.end>this.now&&x.slotId!==slotId);
    if(add)slots.push({slotId,end});
    requireThat(slots.length<=100,'CAPACITY');
    this.put(path,{...g,slots});
  }
  async retireOffers(sid,bay=null) {
    const [path,g]=await this.guard('inventory',sid);
    const slots=[];
    for(const row of g.slots??[]) {
      if(row.end<=this.now)continue;
      const slot=await this.read('availability/'+row.slotId);
      if(bay&&bay!==slot.counterId){slots.push(row);continue;}
      requireThat(slot.serviceId===sid&&['AVAILABLE','BLOCKED'].includes(slot.status),'DEPENDENCY');
      await this.intervals('offer',slot.counterId,ms(slot.startTime),ms(slot.endTime),row.slotId,'remove');
      this.put('availability/'+row.slotId,{...slot,status:'RETIRED'});
    }
    this.put(path,{...g,slots});
  }
  async intervals(kind,key,start,end,ref,action) {
    valid(Number.isSafeInteger(start)&&Number.isSafeInteger(end)&&start<end&&end-start<=86400000);
    for(let d=Math.floor(start/86400000);d<=Math.floor((end-1)/86400000);d++) {
      const path='allocationDays/'+digest(JSON.stringify([kind,key,d]));
      const ledger=await this.read(path,false)??{kind,key,day:d,intervals:[]};
      requireThat(ledger.kind===kind&&ledger.key===key&&ledger.day===d,'STALE');
      if(action==='remove')requireThat(ledger.intervals.some(x=>x.ref===ref&&x.start===start&&x.end===end),'STALE');
      const rows=ledger.intervals.filter(x=>x.ref!==ref);
      if(action!=='remove')requireThat(!rows.some(x=>overlap(start,end,x.start,x.end)),'OVERLAP');
      if(action==='insert')rows.push({ref,start,end});
      if(action!=='check')this.put(path,{...ledger,intervals:rows});
    }
  }
  async reserve(r,action) {
    for(const [kind,key] of [['bay',r.counterId],['vehicle',r.vehicleId]]) {
      const [,g]=await this.guard(kind,key);
      if(action==='insert'&&g.holder)
        requireThat(g.holder.kind==='TOKEN'&&ms(r.startTime)>=Math.max(g.holder.until,this.now+g.holder.duration),'OCCUPIED');
      await this.intervals(kind,key,ms(r.startTime),ms(r.endTime),r.appointmentId,action);
    }
  }
  async hold(bay,r,kind,action) {
    const ref=kind==='TOKEN'?r.tokenId:r.appointmentId;
    const duration=r.snapshot.durationMinutes*60000;
    const take=action==='take',release=action==='release';
    if(take)requireThat(bay.isActive&&bay.status==='AVAILABLE'&&!bay.occupancy&&!bay.currentTokenId,'OCCUPIED');
    else requireThat(bay.occupancy?.kind===kind&&bay.occupancy.recordId===ref&&
        (kind!=='TOKEN'||bay.currentTokenId===ref),'STALE');
    for(const [type,key] of [['bay',bay.counterId],['vehicle',r.vehicleId]]) {
      if(!key)continue;
      const [path,g]=await this.guard(type,key);
      if(take)requireThat(!g.holder,'OCCUPIED');
      else requireThat(g.holder?.kind===kind&&g.holder.ref===ref,'STALE');
      if(take&&kind==='VISIT')await this.intervals(type,key,Math.min(this.now,ms(r.startTime)),
        Math.max(ms(r.endTime),this.now+duration),ref,'check');
      if(!release&&kind==='TOKEN')await this.intervals(type,key,this.now,this.now+duration,null,'check');
      this.put(path,{...g,holder:release?null:{kind,ref,duration,until:this.now+duration}});
    }
    const occupancy=release?null:{kind,recordId:ref,since:bay.occupancy?.since??time(this.now),
      expectedEnd:time(this.now+duration)};
    this.put('counters/'+bay.counterId,{...bay,occupancy,status:release?'AVAILABLE':'BUSY',
      currentTokenId:!release&&kind==='TOKEN'?ref:null});
  }
  event(r,action,previous=null) {
    const kind=r.tokenId?'TOKEN':'VISIT',recordId=r.tokenId??r.appointmentId;
    const path=(r.tokenId?'tokens/':'visits/')+recordId;
    const event={action,recordId,recordType:kind,organizationId:r.organizationId,serviceId:r.serviceId,
      actorId:this.uid,occurredAt:serverTimestamp(),from:previous?.status??null,to:r.status,
      previousSlot:previous?.slotId??null,previousSnapshot:previous?.snapshot??null,
      slotId:r.slotId??null,snapshot:r.snapshot,recordRevision:(previous?.revision??0)+1};
    this.put(path,r);
    this.put(path+'/events/'+this.key,event);
    this.put('outbox/'+this.key,{...event,userId:r.userId});
    if(r.userId)this.put('notifications/'+this.key,{userId:r.userId,notificationId:this.key,
      title:r.snapshot.name,message:action.replaceAll('_',' '),type:action,referenceId:recordId,recordId,
      recordType:kind,eventId:this.key,organizationId:r.organizationId,isRead:false});
    if(r.status==='COMPLETED'&&r.userId)this.put('service_records/'+kind+'_'+recordId,{
      recordId:kind+'_'+recordId,userId:r.userId,vehicleId:r.vehicleId,serviceId:r.serviceId,
      organizationId:r.organizationId,counterId:r.counterId,staffId:this.uid,tokenId:r.tokenId??null,
      appointmentId:r.appointmentId??null,serviceName:r.snapshot.name,snapshot:r.snapshot,
      serviceNotes:r.serviceNotes??'',startedAt:r.serviceStartedAt??null,checkedInAt:r.checkedInAt??null,
      completedAt:serverTimestamp()});
  }
}
