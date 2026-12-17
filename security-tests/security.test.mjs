import assert from 'node:assert/strict';
import {assertFails,assertSucceeds} from '@firebase/rules-unit-testing';
import {doc,collection,getDocFromServer,getDocsFromServer,setDoc,updateDoc,deleteDoc,query,where,
  orderBy,limit,serverTimestamp,writeBatch,startAfter,setLogLevel} from 'firebase/firestore';
import {connect,rulesHash} from './local.mjs';
setLogLevel('error');
if(process.env.QUEUENOVA_DISPOSABLE!=='yes'||process.env.FIRESTORE_EMULATOR_HOST!=='127.0.0.1:8085'||
    process.env.FIREBASE_AUTH_EMULATOR_HOST!=='127.0.0.1:9299')throw Error('Use scripts/Atelier.ps1 Security on a fresh suite');
const env=await connect();
const user=(uid,verified=true)=>env.authenticatedContext(uid,{email:uid+'@example.test',email_verified:verified}).firestore();
const c=user('c1'),other=user('c2'),admin=user('admina'),s=user('s1'),outsider=user('adminb');
let total=0;
async function test(ok,promise,title){
  const value=await (ok?assertSucceeds:assertFails)(promise);
  console.log('PASS',++total,ok?'allow':'deny',title);
  return value;
}
const read=(ok,db,path)=>test(ok,getDocFromServer(doc(db,path)),path);
const list=(ok,db,path,filters=[],n=50,...more)=>test(ok,getDocsFromServer(query(collection(db,path),
  ...filters.map(([k,v])=>where(k,'==',v)),...more,...(n?[limit(n)]:[]))),path+' query');
const mine=[['userId','c1']],org=[['organizationId','A']],scope=[...org,['serviceId','wash']],
  assigned=[...scope,['assignedStaffId','s1']];
try{
  let reservation;
  await env.withSecurityRulesDisabled(async ctx=>{
    const db=ctx.firestore(),marker=(await db.doc('fixtureRuns/phase1').get()).data();
    assert.equal(marker.rulesHash,rulesHash());
    reservation=marker.reservation;
    const batch=db.batch();
    for(let i=0;i<63;i++)batch.set(db.doc('notifications/page'+i),{
      userId:'c2',notificationId:'page'+i,createdAt:new Date(1700000000000+i),isRead:false});
    await batch.commit();
  });
  for(const db of [env.unauthenticatedContext().firestore(),user('c1',false),user('blocked'),other,admin,s])
    await read(false,db,'vehicles/vehicle-c1');
  await read(true,c,'vehicles/vehicle-c1');
  await read(false,other,'users/c1');
  await read(false,user('c1',false),'users/c1');
  await read(true,c,'users/c1');
  const fresh=user('fresh'),profile={uid:'fresh',fullName:'Local Test',phoneNumber:'',role:'CUSTOMER',
    profileImageUrl:'',email:'fresh@example.test',accountStatus:'ACTIVE',createdAt:serverTimestamp(),updatedAt:serverTimestamp()};
  for(const spoof of [{role:'ADMIN'},{uid:'admina'},{extra:true},{email:'other@example.test'},{fullName:'X'}])
    await test(false,setDoc(doc(fresh,'users/fresh'),{...profile,...spoof}),'forged signup');
  await test(true,setDoc(doc(fresh,'users/fresh'),profile),'signup');
  await test(true,updateDoc(doc(fresh,'users/fresh'),{fullName:'New Name',updatedAt:serverTimestamp()}),'profile');
  for(const bad of [{role:'STAFF'},{accountStatus:'ACTIVE',role:'ADMIN'},{revision:9},{organizationId:'A'}])
    await test(false,updateDoc(doc(c,'users/c1'),{...bad,updatedAt:serverTimestamp()}),'self promotion');
  await test(false,deleteDoc(doc(c,'users/c1')),'delete profile');
  await read(true,s,'organizations/A/memberships/s1');
  await read(false,s,'organizations/A/memberships/s2');
  await list(true,admin,'organizations/A/memberships');
  await list(false,outsider,'organizations/A/memberships');
  await list(true,c,'organizations',[['industry','AUTOMOTIVE'],['isActive',true]]);
  await list(true,c,'services',[...org,['isActive',true]]);
  await list(false,c,'services',org);
  await list(true,admin,'services',org);
  await list(true,c,'vehicles',mine);
  await list(false,c,'vehicles',mine,51);
  await list(false,c,'vehicles',mine,0);
  await list(false,c,'vehicles');
  await read(true,s,'counters/b1');
  for(const id of ['b2','b3','foreign'])await read(false,s,'counters/'+id);
  await read(false,outsider,'counters/b1');
  await list(true,s,'counters',assigned);
  await list(false,s,'counters',scope);
  await list(true,admin,'counters',org);
  await list(true,c,'availability',[...scope,['status','AVAILABLE']],50,orderBy('startTime'));
  await list(false,c,'availability',scope);
  await read(false,c,'visits/'+reservation);
  await read(true,other,'visits/'+reservation);
  await read(false,admin,'visits/'+reservation);
  await read(true,outsider,'visits/'+reservation);
  for(const path of ['tokens','visits']){
    await read(true,c,path+'/past');
    await read(false,other,path+'/past');
    await list(true,c,path,mine);
    await list(true,s,path,assigned);
    await list(false,s,path,scope);
    await list(true,admin,path,org);
    await list(false,outsider,path,org);
  }
  await list(true,s,'serviceDays',scope);
  await list(false,c,'serviceDays',scope);
  await list(false,outsider,'serviceDays',scope);
  await list(true,s,'dispatch',scope);
  await list(false,c,'dispatch',scope);
  await list(true,c,'queueSummaries',scope);
  await list(false,c,'queues',scope);
  await list(true,s,'queues',scope);
  await list(true,admin,'audit_logs',org);
  await list(false,s,'audit_logs',org);
  await list(true,c,'service_records',mine);
  await list(false,s,'service_records',scope);
  await list(true,s,'service_records',[...scope,['staffId','s1']]);
  await list(true,c,'notifications',mine);
  await read(false,other,'notifications/history');
  const note=doc(c,'notifications/history');
  await test(true,updateDoc(note,{isRead:true}),'acknowledge own notification');
  for(const bad of [{isRead:false},{title:'Fake'},{recordId:'other'}])
    await test(false,updateDoc(note,bad),'forge notification');
  const page=(...cursor)=>list(true,other,'notifications',[['userId','c2']],50,orderBy('createdAt','desc'),...cursor);
  const a=await page(),b=await page(startAfter(a.docs.at(-1)));
  assert.equal(a.size,50);
  assert.equal(new Set([...a.docs,...b.docs].map(d=>d.id)).size,64);
  console.log('PASS',++total,'two-page server cursor, 64 distinct records');
  for(const name of ['outbox','operations','credentials','allocationDays','queueOrder','resourceGuards',
      'activeClaims','scheduled_visits','appointments','appointment_slots','fixtureRuns']){
    await read(false,admin,name+'/private');
    await test(false,setDoc(doc(admin,name+'/private'),{isActive:true}),'privileged '+name);
  }
  for(const [db,path] of [[admin,'organizations/A'],[admin,'organizations/A/memberships/s1'],[s,'counters/b1'],
      [admin,'services/wash'],[c,'vehicles/vehicle-c1'],[s,'tokens/past'],[admin,'visits/past'],
      [admin,'availability/fake'],[c,'tokens/new'],[admin,'audit_logs/new'],[admin,'notifications/new'],
      [s,'queues/new'],[s,'dispatch/new'],[admin,'queueSummaries/new'],[admin,'service_records/new']])
    await test(false,setDoc(doc(db,path),{status:'COMPLETED',role:'ADMIN'}),'bypass '+path);
  const batch=writeBatch(admin);
  batch.update(doc(admin,'counters/b1'),{currentTokenId:'past'});
  batch.update(doc(admin,'tokens/past'),{status:'SERVING'});
  await test(false,batch.commit(),'forged linked batch');
  assert.equal((await read(true,c,'tokens/past')).data().status,'COMPLETED');
  console.log('Rules checks passed:',total);
}finally{await env.cleanup();}
