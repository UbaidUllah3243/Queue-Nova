import { randomBytes } from 'node:crypto';
import { digest } from '../local.mjs';
import { Unit,allow,valid,id,requireThat,ms,time,effective } from './store.mjs';
import { queue,transitionToken,publish,visit } from './workflows.mjs';
import { configuration } from './configuration.mjs';

// Reject unrecognized input at the same boundary as authorization, before hashing.
const fields={
  position:'record',pass:'kind record',inspect:'kind code queue',redeem:'kind code queue record revision',
  open:'',join:'queue vehicle',guest:'queue type plate',queueState:'queue next revision',
  publish:'bay start',book:'slot vehicle notes offerRevision',
  reschedule:'slot vehicle notes record revision offerRevision',
  vehicle:'record type make model plate fuel color year updated revision',
  archive:'record updated revision active',center:'name description address contact revision',
  service:'record updated revision name description category price duration capacity types book walk active',
  bay:'record updated revision name staff active',membership:'record revision services active',
  repair:'record revision reason',block:'record revision block'
};
for(const key of ['cancelVisit','finishVisit','missVisit'])fields[key]='record revision';
for(const key of ['call','start','finishToken','cancelToken','noShowToken','expire'])
  fields[key]='queue record revision bay notes';

async function credential(u,a,secret) {
  const issue=a.action==='pass';
  valid(['T','A'].includes(a.kind));
  if(!issue)valid(typeof a.code==='string'&&/^[a-f0-9]{48}$/.test(a.code));
  const path='credentials/'+digest(issue?secret:a.code);
  const proof=issue?null:await u.read(path);
  const key=issue?id(a.record):proof.recordId;
  const recordPath=(a.kind==='T'?'tokens/':'visits/')+key;
  const r=await u.read(recordPath);
  const b=r.counterId?await u.read('counters/'+r.counterId):null;
  const role=await u.actor(r.organizationId,r.serviceId,b);
  const state=effective(r,u.now);
  requireThat(r.schemaVersion===2&&['WAITING','CALLED','CONFIRMED'].includes(state)&&!r.arrivedAt,'INACTIVE');
  if(issue) {
    allow(role==='CUSTOMER'?r.userId===u.uid:r.source==='WALK_IN'&&(role==='ADMIN'||!!b));
    const v=r.credentialVersion+1;
    u.put(recordPath,{...r,credentialVersion:v});
    u.put(path,{kind:a.kind,recordId:key,version:v,organizationId:r.organizationId,serviceId:r.serviceId,
      expiresAt:time(u.now+10*60000),usedAt:null,revokedAt:null});
    return secret;
  }
  allow(role!=='CUSTOMER'&&a.org===r.organizationId&&(!a.sid||a.sid===r.serviceId)&&
    (!a.queue||a.queue===r.queueId)&&proof.kind===a.kind&&proof.organizationId===a.org&&proof.serviceId===r.serviceId);
  requireThat(!proof.usedAt&&!proof.revokedAt&&ms(proof.expiresAt)>u.now&&proof.version===r.credentialVersion,'INACTIVE');
  requireThat(a.kind==='T'?state==='CALLED':state==='CONFIRMED'&&u.now>=ms(r.startTime)-1800000,'NOT_ELIGIBLE');
  if(a.action==='inspect')return key;
  requireThat(a.action==='redeem'&&key===a.record&&a.revision===r.revision,'STALE');
  u.put(path,{...proof,usedAt:time(u.now)});
  return a.kind==='T'?transitionToken(u,r,{action:'arriveToken',revision:r.revision}):visit(u,{...a,action:'checkIn'});
}

// The clock is injected by host-side tests only. No caller-provided time or actor is trusted.
export async function execute(db,uid,a,clock=Date.now) {
  valid(a&&typeof a.action==='string'&&typeof a.requestId==='string'&&/^[a-zA-Z0-9_-]{12,100}$/.test(a.requestId));
  valid(Object.hasOwn(fields,a.action));
  const accepted=new Set(['action','requestId','org','sid',...fields[a.action].split(' ').filter(Boolean)]);
  valid(Object.keys(a).every(field=>accepted.has(field)));
  if(a.org!=null)id(a.org);
  if(a.sid!=null)id(a.sid);
  const key=digest(JSON.stringify([id(uid),a.requestId]));
  const hash=digest(JSON.stringify(a,Object.keys(a).sort()));
  const newId=db.collection('operations').doc().id;
  const secret=randomBytes(24).toString('hex');
  return db.runTransaction(async tx=>{
    const u=new Unit(db,tx,uid,key,clock());
    const role=await u.actor();
    if(role==='STAFF'&&['open','guest','queueState','cancelToken'].includes(a.action)) {
      await u.actor(id(a.org),id(a.sid));
      // Discovery alone grants nothing. Re-read the selected assignment in the transaction.
      const candidates=await db.collection('counters').where('assignedStaffId','==',uid)
        .where('serviceId','==',a.sid).where('organizationId','==',a.org).where('isActive','==',true)
        .where('counterType','==','SERVICE_BAY').limit(1).get({source:'server'});
      allow(!candidates.empty);
      const assigned=await u.read('counters/'+candidates.docs[0].id);
      allow(assigned.isActive&&assigned.serviceId===a.sid&&assigned.organizationId===a.org&&
        assigned.counterType==='SERVICE_BAY'&&assigned.assignedStaffId===uid);
    }
    // A rank is a live read. Never persist or replay a previous position.
    if(a.action==='position') {
      allow(role==='CUSTOMER');
      const token=await u.read('tokens/'+id(a.record),false);
      allow(token?.userId===uid&&token.tokenId===a.record);
      await u.actor(token.organizationId,token.serviceId);
      const q=await u.read('queues/'+id(token.queueId));
      const order=await u.read('queueOrder/'+token.queueId);
      requireThat(q.queueId===token.queueId&&q.serviceId===token.serviceId&&
        q.organizationId===token.organizationId&&ms(q.expiryBoundary)===ms(token.expiryBoundary)&&
        effective(token,u.now)==='WAITING'&&Array.isArray(order.waiting)&&
        q.waitingCount===order.waiting.length&&new Set(order.waiting).size===q.waitingCount);
      const ahead=order.waiting.indexOf(token.tokenId);
      requireThat(ahead>=0);
      return String(ahead);
    }
    const receipt='operations/'+key;
    const old=await u.read(receipt,false);
    if(old) {
      requireThat(old.hash===hash&&old.uid===uid,'DUPLICATE');
      if(old.org)await u.actor(old.org,old.sid);
      requireThat(a.action!=='pass','INACTIVE');
      return old.result;
    }
    let result;
    switch(a.action) {
      case 'pass':case 'inspect':case 'redeem':
        result=await credential(u,a,secret);
        if(a.action==='inspect')return result;
        break;
      case 'open':case 'join':case 'guest':case 'queueState':
        result=await queue(u,a,newId);break;
      case 'call':case 'start':case 'finishToken':case 'cancelToken':case 'noShowToken':case 'expire':{
        const token=await u.read('tokens/'+id(a.record));
        allow(a.org===token.organizationId&&a.sid===token.serviceId&&a.queue===token.queueId);
        result=await transitionToken(u,token,a);break;
      }
      case 'publish':result=await publish(u,a);break;
      case 'book':case 'reschedule':case 'cancelVisit':case 'finishVisit':case 'missVisit':
        result=await visit(u,a,newId);break;
      default:result=await configuration(u,a,newId);
    }
    const affected=u.writes.get('tokens/'+result)??u.writes.get('visits/'+result);
    const org=affected?.organizationId??a.org??null,sid=affected?.serviceId??a.sid??null;
    u.put(receipt,{uid,hash,action:a.action,org,sid,
      result:a.action==='pass'?null:result});
    // Only the dispatch head is visible before assignment. Never copy owner or plate.
    for(const [path,value] of u.writes) {
      if(!value||!(path.startsWith('queueOrder/')||(path.startsWith('tokens/')&&
          path.split('/').length===2&&value.status==='WAITING')))continue;
      const qid=value.queueId??path.split('/')[1];
      const order=await u.read('queueOrder/'+qid);
      const head=order.waiting[0];
      if(!head){u.writes.set('dispatch/'+qid,null);continue;}
      const r=await u.read('tokens/'+head);
      const {organizationId,serviceId,queueId,tokenId,sequenceNumber,tokenNumber,status,vehicleType,
        revision,expiryBoundary,createdAt}=r;
      u.writes.set('dispatch/'+qid,{schemaVersion:2,organizationId,serviceId,queueId,tokenId,sequenceNumber,
        tokenNumber,status,vehicleLabel:vehicleType,vehicleType,revision,expiryBoundary,createdAt});
    }
    u.flush();
    return result;
  });
}
