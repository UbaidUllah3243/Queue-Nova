import { serverTimestamp } from 'firebase/firestore';
import { digest } from '../local.mjs';
import {allow,valid,id,requireThat,text,plate,category,time,ms,day,tomorrow,effective,snapshot} from './store.mjs';

export function version(r,a) {
  requireThat(r.schemaVersion===2&&Number.isSafeInteger(a.revision)&&a.revision===r.revision,'STALE');
}
async function service(u,org,sid) {
  const s=await u.read('services/'+id(sid));
  allow(s.organizationId===org&&s.serviceId===sid);
  return s;
}
async function counter(u,org,sid,bid) {
  const b=await u.read('counters/'+id(bid));
  allow(b.counterId===bid&&b.organizationId===org&&b.serviceId===sid&&b.counterType==='SERVICE_BAY');
  return b;
}
async function availableStaff(u,b) {
  if(!b.assignedStaffId)return; // Unassigned bays require an administrator.
  const uid=id(b.assignedStaffId);
  const m=await u.read('organizations/'+b.organizationId+'/memberships/'+uid);
  const user=await u.read('users/'+uid);
  requireThat(m.userId===uid&&m.organizationId===b.organizationId&&m.isActive&&m.role==='STAFF'&&
    m.assignedServiceIds.includes(b.serviceId)&&user.uid===uid&&user.role==='STAFF'&&
    user.accountStatus==='ACTIVE','DEPENDENCY');
}
async function vehicle(u,vid,s,b=null) {
  const v=await u.read('vehicles/'+id(vid));
  allow(v.userId===u.uid&&v.vehicleId===vid);
  requireThat(v.isActive&&s.supportedVehicleTypes.includes(v.vehicleType)&&
    (!b||b.supportedVehicleTypes.includes(v.vehicleType)),'INCOMPATIBLE');
  return {vehicleId:vid,vehicleType:v.vehicleType,vehicleLabel:v.manufacturer+' '+v.model+' • '+v.registrationNumber};
}
const claimPath=(r)=>'activeClaims/'+digest(JSON.stringify([r.organizationId,r.serviceId,r.userId]));
const lockPath=(r)=>'queues/'+r.queueId+'/active_tokens/'+r.userId;

async function saveQueue(u,q,waiting) {
  u.put('queueOrder/'+q.queueId,{waiting});
  q.waitingCount=waiting.length;
  u.put('queues/'+q.queueId,q);
  const {queueId,organizationId,serviceId,serviceDate,status,lastIssuedNumber,waitingCount,completedCount,activeBayCount,currentServingNumber,expiryBoundary}=q;
  await u.read("queueSummaries/"+queueId,false);
  u.put('queueSummaries/'+queueId,{queueId,organizationId,serviceId,serviceDate,status,
    lastIssuedNumber,waitingCount,completedCount,activeBayCount,currentServingNumber,expiryBoundary});
}
export async function queue(u,a,newId) {
  const {org,sid,action}=a;
  const role=await u.actor(org,sid);
  const s=await service(u,org,sid);
  const today=day(u.now),daily=org+'~'+sid+'~'+today;
  const qid=action==='open'?daily:id(a.queue);
  const q=await u.read('queues/'+qid,false);
  if(action==='open') {
    allow(role!=='CUSTOMER');
    requireThat(s.isActive&&s.supportsWalkIns&&!q);
    await saveQueue(u,{queueId:qid,organizationId:org,serviceId:sid,serviceDate:today,status:'OPEN',
      lastIssuedNumber:0,completedCount:0,activeBayCount:0,currentServingNumber:0,
      openedAt:serverTimestamp(),closedAt:null,expiryBoundary:time(tomorrow(u.now))},[]);
    return qid;
  }
  requireThat(q&&q.schemaVersion===2&&q.serviceId===sid&&q.organizationId===org&&q.queueId===qid);
  const {waiting}=await u.read('queueOrder/'+qid);
  const current=q.status==='OPEN'&&qid===daily&&s.isActive;
  if(action==='queueState') {
    allow(role!=='CUSTOMER');
    version(q,a);
    requireThat((current&&a.next==='PAUSED')||(q.status==='PAUSED'&&a.next==='OPEN'&&qid===daily&&s.isActive)
      ||(a.next==='CLOSED'&&q.status!=='CLOSED'&&!waiting.length&&!q.activeBayCount));
    q.status=a.next;
    if(a.next==='CLOSED')q.closedAt=serverTimestamp();
    await saveQueue(u,q,waiting);
    return qid;
  }
  if(action==='join'||action==='guest') {
    const guest=action==='guest';
    allow(guest?role!=='CUSTOMER':role==='CUSTOMER');
    requireThat(current&&s.supportsWalkIns&&q.lastIssuedNumber<s.maximumDailyTokens);
    const v=guest?{vehicleId:null,vehicleType:category(a.type),vehicleLabel:category(a.type)+' • '+plate(a.plate)}:
      await vehicle(u,a.vehicle,s);
    requireThat(s.supportedVehicleTypes.includes(v.vehicleType));
    const n=++q.lastIssuedNumber;
    const r={tokenId:newId,queueId:qid,userId:guest?null:u.uid,...v,organizationId:org,serviceId:sid,
      source:guest?'WALK_IN':'ONLINE',status:'WAITING',sequenceNumber:n,tokenNumber:'Q-'+String(n).padStart(3,'0'),
      counterId:null,assignedStaffId:null,arrivedAt:null,issueDay:today,expiryBoundary:q.expiryBoundary,
      credentialVersion:0,policyVersion:1,snapshot:snapshot(s)};
    if(!guest) {
      const claim=await u.read(claimPath(r),false);
      if(claim) {
        const old=await u.read('tokens/'+claim.tokenId);
        requireThat(effective(old,u.now)==='EXPIRED','DUPLICATE');
        await transitionToken(u,old,{action:'expire',revision:old.revision},true);
      }
      const lock={tokenId:newId,vehicleId:v.vehicleId,userId:u.uid};
      u.put(claimPath(r),lock);
      u.put(lockPath(r),lock);
    }
    waiting.push(newId);
    await saveQueue(u,q,waiting);
    await u.link(r,'token:'+newId,true);
    u.event(r,'ISSUED');
    return newId;
  }
  throw Error('unknown queue operation');
}
export async function transitionToken(u,old,a,internal=false) {
  const {organizationId:org,serviceId:sid,queueId,tokenId}=old;
  const q=await u.read('queues/'+queueId);
  requireThat(q.queueId===queueId&&q.serviceId===sid&&q.organizationId===org&&q.status!=='CLOSED');
  const {waiting}=await u.read('queueOrder/'+queueId);
  const action=a.action,r={...old};
  const bayId=action==='call'?a.bay:r.counterId;
  const b=bayId?await counter(u,org,sid,bayId):null;
  const role=await u.actor(org,sid,b);
  if(role==='CUSTOMER')allow((action==='cancelToken'||internal)&&r.userId===u.uid);
  if(action==='expire'&&!internal)allow(role==='ADMIN');
  if(action==='cancelToken'&&role==='STAFF')allow(waiting[0]===tokenId);
  version(old,a);
  const state=effective(old,u.now);
  if(action==='call'){
    requireThat(state==='WAITING'&&q.status==='OPEN'&&waiting[0]===tokenId&&b&&
      b.supportedVehicleTypes.includes(r.vehicleType));
    await availableStaff(u,b);
    await u.hold(b,r,'TOKEN','take');
    waiting.shift();
    q.activeBayCount++;
    Object.assign(r,{status:'CALLED',calledAt:serverTimestamp(),counterId:b.counterId,assignedStaffId:b.assignedStaffId});
    await u.link(r,'token:'+tokenId,true);
  } else if(action==='arriveToken') {
    requireThat(state==='CALLED'&&!r.arrivedAt&&b?.occupancy?.recordId===tokenId&&b.occupancy.kind==='TOKEN');
    Object.assign(r,{arrivedAt:serverTimestamp(),arrivedBy:u.uid,credentialVersion:r.credentialVersion+1});
  } else if(action==='start') {
    requireThat(state==='CALLED'&&r.arrivedAt&&b);
    await u.hold(b,r,'TOKEN','continue');
    r.status='SERVING';
    r.serviceStartedAt=serverTimestamp();
    q.currentServingNumber=Math.max(q.currentServingNumber,r.sequenceNumber);
  } else {
    if(action==='finishToken') {
      requireThat(state==='SERVING'&&r.arrivedAt&&r.serviceStartedAt&&b);
      r.status='COMPLETED';r.completedAt=serverTimestamp();
      r.serviceNotes=text(a.notes??'',0,1000);q.completedCount++;
      const serviceDate=day(u.now),path='serviceDays/'+org+'~'+sid+'~'+serviceDate;
      const totals=await u.read(path,false);
      u.put(path,{organizationId:org,serviceId:sid,serviceDate,finished:(totals?.finished??0)+1});
    } else if(action==='cancelToken') {
      requireThat(state==='WAITING');r.status='CANCELLED';r.cancelledAt=serverTimestamp();
    } else if(action==='noShowToken') {
      requireThat(state==='CALLED'&&!r.arrivedAt&&b);r.status='NO_SHOW';r.noShowAt=serverTimestamp();
    } else {
      requireThat(action==='expire'&&state==='EXPIRED');r.status='EXPIRED';r.expiredAt=serverTimestamp();
    }
    if(b) {
      await u.hold(b,r,'TOKEN','release');
      requireThat(q.activeBayCount>0);q.activeBayCount--;
    } else {
      requireThat(waiting.includes(tokenId));waiting.splice(waiting.indexOf(tokenId),1);
    }
    if(r.userId) {
      for(const path of [claimPath(r),lockPath(r)]) {
        requireThat((await u.read(path)).tokenId===tokenId);
        u.writes.set(path,null);
      }
    }
    r.credentialVersion++;
    await u.link(r,'token:'+tokenId,false);
  }
  await saveQueue(u,q,waiting);
  u.event(r,action==='arriveToken'?'ARRIVAL_VERIFIED':r.status,old);
  return tokenId;
}

export async function publish(u,a) {
  const b=await counter(u,a.org,a.sid,a.bay);
  allow((await u.actor(a.org,a.sid,b))!=='CUSTOMER');
  const s=await service(u,a.org,a.sid);
  await availableStaff(u,b);
  const start=a.start,end=start+s.estimatedDurationMinutes*60000;
  valid(Number.isSafeInteger(start)&&start>u.now&&start<=u.now+90*86400000);
  requireThat(s.isActive&&s.supportsAppointments&&b.isActive);
  const slotId=id(b.counterId+'~'+start);
  const prior=await u.read('availability/'+slotId,false);
  requireThat(!prior||prior.status==='RETIRED');
  await u.intervals('bay',a.bay,start,end,null,'check');
  await u.intervals('offer',a.bay,start,end,slotId,'insert');
  await u.offer(a.sid,slotId,end,true);
  u.put('availability/'+slotId,{slotId,organizationId:a.org,serviceId:a.sid,counterId:a.bay,
    startTime:time(start),endTime:time(end),status:'AVAILABLE',offerRevision:s.revision});
  return slotId;
}
export async function visit(u,a,newId) {
  const old=a.action==='book'?null:await u.read('visits/'+id(a.record));
  const org=old?.organizationId??id(a.org),sid=old?.serviceId??id(a.sid);
  if(old)allow((!a.org||a.org===org)&&(!a.sid||a.sid===sid)&&old.appointmentId===a.record);
  const b=old?await counter(u,org,sid,old.counterId):null;
  const role=await u.actor(org,sid,b);
  const customer=['book','reschedule','cancelVisit'].includes(a.action);
  allow(customer?role==='CUSTOMER'&&(!old||old.userId===u.uid):role!=='CUSTOMER');
  if(old)version(old,a);
  const ref=old?.appointmentId??newId;
  if(old){
    const state=effective(old,u.now);
    requireThat(b.assignedStaffId===old.assignedStaffId,"STALE");
    const prev=await u.read('availability/'+old.slotId);
    requireThat(prev.status==='RESERVED'&&prev.counterId===old.counterId&&prev.slotId===old.slotId&&
      prev.organizationId===org&&prev.serviceId===sid&&ms(prev.startTime)===ms(old.startTime)&&
      ms(prev.endTime)===ms(old.endTime));
    const r={...old,credentialVersion:old.credentialVersion+1};
    if(a.action==='checkIn') {
      requireThat(state==='CONFIRMED'&&u.now>=ms(old.startTime)-1800000&&b.supportedVehicleTypes.includes(old.vehicleType));
      await u.hold(b,old,'VISIT','take');
      Object.assign(r,{status:'CHECKED_IN',checkedInAt:serverTimestamp(),checkedInBy:u.uid});
      u.event(r,r.status,old);
      return ref;
    }
    if(customer) {
      requireThat(state==='CONFIRMED'&&ms(old.startTime)>u.now);
      r.status='CANCELLED';r.cancelledAt=serverTimestamp();
    } else if(a.action==='finishVisit'){
      requireThat(state==='CHECKED_IN');
      await u.hold(b,old,'VISIT','release');
      r.status='COMPLETED';r.completedAt=serverTimestamp();
    } else {
      requireThat(a.action==='missVisit'&&state==='OVERDUE'&&ms(old.endTime)<=u.now);
      r.status='NO_SHOW';r.missedAt=serverTimestamp();
    }
    await u.reserve(old,'remove');
    if(!customer) {
      await u.offer(sid,old.slotId,ms(old.endTime),false);
      await u.intervals('offer',old.counterId,ms(old.startTime),ms(old.endTime),old.slotId,'remove');
    }
    await u.link(old,'visit:'+ref,false);
    u.put('availability/'+old.slotId,{...prev,status:customer?'AVAILABLE':'RETIRED'});
    if(a.action!=='reschedule'){u.event(r,r.status,old);return ref;}
    requireThat(old.slotId!==a.slot);
  }
  const slot=await u.read('availability/'+id(a.slot));
  const start=ms(slot.startTime),end=ms(slot.endTime);
  requireThat(slot.slotId===a.slot&&Number.isSafeInteger(a.offerRevision)&&slot.revision===a.offerRevision,'STALE');
  requireThat(slot.organizationId===org&&slot.serviceId===sid&&slot.status==='AVAILABLE'&&start>u.now);
  const bay=await counter(u,org,sid,slot.counterId),s=await service(u,org,sid);
  requireThat(bay.isActive&&s.isActive&&s.supportsAppointments&&slot.offerRevision===s.revision&&
    end-start===s.estimatedDurationMinutes*60000,'STALE');
  await availableStaff(u,bay);
  const v=await vehicle(u,a.vehicle,s,bay);
  const r={organizationId:org,serviceId:sid,counterId:bay.counterId,assignedStaffId:bay.assignedStaffId,
    userId:u.uid,...v,slotId:slot.slotId,appointmentId:ref,startTime:slot.startTime,endTime:slot.endTime,
    status:'CONFIRMED',confirmedAt:serverTimestamp(),notes:text(a.notes??'',0,500),snapshot:snapshot(s),
    credentialVersion:(old?.credentialVersion??0)+1,policyVersion:1};
  await u.reserve(r,'insert');
  await u.link(r,'visit:'+ref,true);
  u.put('availability/'+slot.slotId,{...slot,status:'RESERVED'});
  u.event(r,old?'RESCHEDULED':'CONFIRMED',old);
  return ref;
}
