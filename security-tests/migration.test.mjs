// Offline rehearsal only. No Firebase imports, credentials or write target.
import {createHash} from 'node:crypto';
import assert from 'node:assert/strict';
const hash=value=>createHash('sha256').update(JSON.stringify(value)).digest('hex');
const pathId=x=>typeof x==='string'&&/^[a-zA-Z0-9_-]+$/.test(x);
const frozen={organizationId:'A',serviceId:'wash',counterId:'b1',startTime:1800000000000,
  endTime:1800003600000,slotId:'b1~1800000000000'};
const accepted={...frozen,userId:'c1',vehicleId:'v1',notes:'preserve',vehicleLabel:'Test',
  status:'COMPLETED',confirmedAt:1799900000000,completedAt:1800003600000};
const input=[frozen,accepted,{...accepted,status:'CANCELLED',confirmedAt:1799800000000},
  {...frozen,status:'AVAILABLE'},{...accepted,status:'CONFIRMED',confirmedAt:1799700000000},
  {...accepted,userId:null,confirmedAt:1799600000000},{...frozen,status:'BLOCKED',counterId:'b2',slotId:'b2~1800000000000'}];
function plan(row) {
  const {organizationId,serviceId,counterId,startTime,endTime,slotId,status}=row;
  const scope={organizationId,serviceId,counterId,startTime,endTime,slotId};
  if(![organizationId,serviceId,counterId].every(pathId)||slotId!==counterId+'~'+startTime||
     !Number.isSafeInteger(startTime)||endTime-startTime!==3600000)return {exception:'invalid interval or scope'};
  if(['AVAILABLE','BLOCKED'].includes(status)&&!row.userId&&!row.vehicleId)
    return {path:'availability/'+slotId,data:{...scope,schemaVersion:2,revision:1,status:'RETIRED',legacyStatus:status}};
  if(!pathId(row.userId)||!pathId(row.vehicleId)||!Number.isSafeInteger(row.confirmedAt))
    return {exception:'missing generation or owner'};
  if(!['COMPLETED','NO_SHOW','CANCELLED'].includes(status))return {exception:'requires live guard reconciliation'};
  const appointmentId='legacy_'+hash(['scheduled_visits/'+slotId,row.confirmedAt]);
  return {path:'visits/'+appointmentId,data:{...row,appointmentId,schemaVersion:2,revision:1,credentialVersion:0,
    snapshot:{durationMinutes:(endTime-startTime)/60000,priceMinorUnits:null,provenance:'LEGACY_INTERVAL_ONLY'}}};
}
const ledger=new Map(),draft=new Map(),before=hash(input);
function dryRun(rows) {
  let writes=0;
  for(const row of rows){
    const source=hash(row);
    if(ledger.has(source))continue;
    let entry=plan(row);
    if(entry.path&&draft.has(entry.path))entry={exception:'duplicate target'};
    if(entry.path){draft.set(entry.path,entry.data);writes++;}
    ledger.set(source,entry.exception??entry.path);
  }
  return writes;
}
assert.equal(dryRun(input),4);
assert.equal(ledger.size,input.length);
const backup=JSON.stringify([...draft]);
assert.equal(dryRun(input),0);
assert.equal(hash(input),before);
assert.equal(JSON.stringify([...draft]),backup);
assert.equal(new Map(JSON.parse(backup)).size,4);
assert.equal([...draft.values()].filter(v=>v.appointmentId).length,2);
assert.ok([...draft.values()].every(v=>!v.appointmentId||v.snapshot.durationMinutes===60));
assert.ok([...draft.values()].every(v=>!v.slotId||v.appointmentId||!v.userId));
assert.equal(dryRun([{...accepted,notes:'conflicting copy'}]),0);
assert.equal([...ledger.values()].at(-1),'duplicate target');
console.log('Synthetic dry run: 7 sources, 4 drafts, 3 exceptions, replay 0, restored 4, collision quarantined.');
console.log('Source SHA256',before,'ledger SHA256',hash([...ledger]));
