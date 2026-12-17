import { execute } from './authority/commands.mjs';
import { connect, auth, login, rulesHash } from './local.mjs';
import { doc, getDoc, writeBatch, Timestamp } from 'firebase/firestore';
const env = await connect();
try {
  const roles={c1:'CUSTOMER',c2:'CUSTOMER',s1:'STAFF',s2:'STAFF',admina:'ADMIN',adminb:'ADMIN',blocked:'CUSTOMER'};
  for (const id of Object.keys(roles)) {
    try {
      await auth('signUp',{localId:id,email:id+'@example.test',password:'Local-only-42!',emailVerified:true},true);
    } catch(e) { if (!['EMAIL_EXISTS','DUPLICATE_LOCAL_ID'].includes(e.message)) throw e; }
    const result = await login(id);
    if (result.localId!==id || !JSON.parse(Buffer.from(result.idToken.split('.')[1],'base64url')).email_verified)
      throw Error('Demo identity mismatch for '+id);
  }
  await env.withSecurityRulesDisabled(async ctx=>{
    const db=ctx.firestore(), batch=writeBatch(db);
    const now=Timestamp.now(), start=Math.ceil((now.toMillis()+7200000)/3600000)*3600000;
    const init={schemaVersion:2,revision:1,createdAt:now,updatedAt:now};
    const put=(path,data)=>batch.set(doc(db,path),{...init,...data});
    const marker=doc(db,'fixtureRuns','phase1');
    if ((await getDoc(marker)).exists()) {
      console.log('Already initialized. Existing activity preserved.'); return;
    }
    if ((await getDoc(doc(db,'organizations','A'))).exists()) throw Error('Unexpected data. Use a fresh suite.');
    for (const [id,role] of Object.entries(roles)) {
      put('users/'+id,{uid:id,role,fullName:'Demo '+id,email:id+'@example.test',phoneNumber:'',
        profileImageUrl:'',accountStatus:id==='blocked'?'SUSPENDED':'ACTIVE'});
      if(role==='CUSTOMER')continue;
      const org=id==='adminb'?'B':'A';
      put('organizations/'+org+'/memberships/'+id,{userId:id,organizationId:org,role,isActive:true,
        assignedServiceIds:role==='STAFF'?['wash']:[]});
    }
    for (const org of ['A','B']) {
      put('organizations/'+org,{organizationId:org,industry:'AUTOMOTIVE',category:'Service',name:'Demo Center '+org,
        address:'Demo Street',description:'Fictional test data',logoUrl:'',contactNumber:'',timeZone:'Asia/Karachi',isActive:true});
      put('organizations/'+org+'/policies/current',{timeZone:'Asia/Karachi',earlyMinutes:30,lateMinutes:15,policyVersion:1});
    }
    for (const [serviceId,org] of [['wash','A'],['other','B']])
      put('services/'+serviceId,{serviceId,organizationId:org,name:'Wash '+org,category:'Wash',description:'Demo service',
        supportedVehicleTypes:['CAR','SUV'],estimatedDurationMinutes:45,maximumDailyTokens:100,priceMinorUnits:150000,
        currencyCode:'PKR',supportsAppointments:true,supportsWalkIns:true,isActive:true});
    for (const [id,staff] of [['b1','s1'],['b2','s2'],['b3',null],['orphan',null],['foreign',null]]) {
      const foreign=id==='foreign',stale=id==='orphan';
      put('counters/'+id,{organizationId:foreign?'B':'A',serviceId:foreign?'other':'wash',counterId:id,
        assignedStaffId:staff,counterName:'Bay '+id,counterType:'SERVICE_BAY',supportedVehicleTypes:['CAR','SUV'],
        isActive:true,currentTokenId:stale?'missing':null,occupancy:null,status:stale?'BUSY':'AVAILABLE'});
    }
    for (const uid of ['c1','c2']) {
      const id='vehicle-'+uid;
      put('vehicles/'+id,{vehicleId:id,userId:uid,manufacturer:'Demo',model:'Test',vehicleType:'CAR',fuelType:'PETROL',
        manufacturingYear:2020,registrationNumber:'TEST-'+uid.toUpperCase(),color:'Silver',isActive:true});
    }
    const scope={organizationId:'A',serviceId:'wash',counterId:'b1'};
    const owner={userId:'c1',vehicleId:'vehicle-c1',vehicleLabel:'Demo Test'};
    const past=Timestamp.fromMillis(start-259200000);
    put('tokens/past',{...scope,...owner,tokenId:'past',tokenNumber:'Q-001',sequenceNumber:1,source:'ONLINE',queueId:'historical',
      status:'COMPLETED',createdAt:past,completedAt:past});
    put('visits/past',{...scope,...owner,appointmentId:'past',slotId:'former',status:'CANCELLED',
      startTime:past,endTime:Timestamp.fromMillis(past.toMillis()+2700000),cancelledAt:past});
    put('notifications/history',{userId:'c1',notificationId:'history',title:'Demo history',message:'Service completed',
      type:'COMPLETED',referenceId:'past',recordId:'past',recordType:'TOKEN',organizationId:'A',isRead:false});
    await batch.commit();
    await execute(db,'s1',{requestId:'demo-offer-first',action:'publish',org:'A',sid:'wash',bay:'b1',start});
    const slot=await execute(db,'adminb',{requestId:'demo-offer-second',action:'publish',org:'B',sid:'other',
      bay:'foreign',start:start+86400000});
    const reservation=await execute(db,'c2',{requestId:'demo-booking-second',action:'book',org:'B',sid:'other',
      vehicle:'vehicle-c2',slot,offerRevision:1,notes:'Demo reservation'});
    await db.doc('fixtureRuns/phase1').set({...init,reservation,rulesHash:rulesHash()});
    console.log('Seeded demo-queuenova, 7 verified fictional accounts. Rules SHA256 '+rulesHash());
  });
} finally {await env.cleanup();}
