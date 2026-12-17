// This suite writes fictional queues on a separate synthetic day in a disposable suite.
import assert from 'node:assert/strict';
import {randomUUID} from 'node:crypto';
import {connect,rulesHash} from './local.mjs';
import {execute} from './authority/commands.mjs';
import {doc,onSnapshot} from 'firebase/firestore';

if(process.env.QUEUENOVA_DISPOSABLE!=='yes'||process.env.FIRESTORE_EMULATOR_HOST!=='127.0.0.1:8085'||
    process.env.FIREBASE_AUTH_EMULATOR_HOST!=='127.0.0.1:9299')throw Error('Use scripts/Atelier.ps1 Security');
const env=await connect();
const viewers=['c1','s1','admina'].map(uid=>env.authenticatedContext(uid,{
  email:uid+'@example.test',email_verified:true}).firestore());

async function synchronize(ref,mutate){
  const releases=[];
  const streams=viewers.map(db=>{
    let ready,observed;
    const initial=new Promise(resolve=>{ready=resolve;});
    const changed=new Promise(resolve=>{observed=resolve;});
    const states=[];
    releases.push(onSnapshot(doc(db,'tokens',ref),{includeMetadataChanges:true},snap=>{
      if(snap.metadata.fromCache||snap.metadata.hasPendingWrites)return;
      const {revision,status}=snap.data();
      if(states.at(-1)!==revision)states.push(revision);
      if(revision===2&&status==='CALLED')ready();
      if(revision===3&&status==='NO_SHOW')observed();
    },e=>{ready();observed();states.push(e.code);}));
    return {initial,changed,states};
  });
  let timer;
  try{
    const timeout=new Promise((_,reject)=>{timer=setTimeout(()=>reject(Error('Listener timeout')),15000);});
    await Promise.race([Promise.all(streams.map(x=>x.initial)),timeout]);
    await mutate();
    await Promise.race([Promise.all(streams.map(x=>x.changed)),timeout]);
    streams.forEach(x=>assert.deepEqual(x.states,[2,3]));
    console.log('Live revisions 2 -> 3 confirmed by customer, assigned staff and center admin.');
  }finally{clearTimeout(timer);releases.forEach(stop=>stop());}
}

try {
  await env.withSecurityRulesDisabled(async ctx=>{
    const db=ctx.firestore();
    const read=async path=>(await db.doc(path).get()).data();
    assert.equal((await read('fixtureRuns/phase1')).rulesHash,rulesHash());
    let now=Date.parse('2031-01-08T01:00:00+05:00');
    const op=(uid,action,data={},requestId=randomUUID())=>execute(db,uid,{
      action,requestId,org:'A',sid:'wash',...data},()=>now);
    const queue=await op('admina','open');
    const join=(key=randomUUID())=>op('c1','join',{queue,vehicle:'vehicle-c1'},key);
    const first=await join();
    await op('s1','call',{queue,record:first,bay:'b1',revision:1});
    await synchronize(first,()=>op('s1','noShowToken',{queue,record:first,revision:2}));
    let calls=0,visits=0;
    for(let i=0;i<20;i++){
      const slot=await op('s1','publish',{bay:'b1',start:now+600000});
      const nonce=randomUUID();
      const [record,replay]=await Promise.all([join(nonce),join(nonce)]);
      assert.equal(record,replay);
      assert.equal((await read('queues/'+queue)).waitingCount,1);
      const actions=[()=>op('s1','call',{queue,record,bay:'b1',revision:1}),
        ()=>op('c2','book',{slot,vehicle:'vehicle-c2',offerRevision:1})];
      if(i%2)actions.reverse();
      const results=await Promise.allSettled(actions.map(run=>run()));
      if(i%2)results.reverse();
      const [call,booking]=results;
      const conflicts=results.filter(x=>x.status==='rejected');
      assert.equal(conflicts.length,1);
      assert.ok(['OCCUPIED','OVERLAP'].includes(conflicts[0].reason.message));
      const bay=await read('counters/b1'),offer=await read('availability/'+slot);
      if(call.status==='fulfilled'){
        calls++;
        assert.equal(bay.occupancy.recordId,record);
        assert.equal(offer.status,'AVAILABLE');
        await op('s1','noShowToken',{queue,record,revision:2});
      } else {
        visits++;
        assert.equal(bay.occupancy,null);
        assert.equal(offer.status,'RESERVED');
        await op('c2','cancelVisit',{record:booking.value,revision:1});
        await op('c1','cancelToken',{queue,record,revision:1});
      }
      assert.equal((await read('queues/'+queue)).waitingCount,0);
      assert.equal((await read('queues/'+queue)).activeBayCount,0);
      assert.equal((await read('counters/b1')).occupancy,null);
      now+=3600000;
    }
    console.log('20 duplicate pairs and 20 call/booking races passed. Call wins',calls,'booking wins',visits);
  });
}finally{await env.cleanup();}
