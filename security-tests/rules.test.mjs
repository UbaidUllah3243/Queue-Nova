// Development-only tests. Never connect to a real Firebase project.
import { readFileSync } from 'node:fs';
import { initializeTestEnvironment, assertSucceeds, assertFails } from '@firebase/rules-unit-testing';
import { doc, collection, getDoc, getDocFromServer, getDocs, setDoc, updateDoc, deleteDoc,
  query, where, orderBy, limit, serverTimestamp, Timestamp, runTransaction, writeBatch } from 'firebase/firestore';

const projectId = 'demo-queuenova';
if (process.env.FIRESTORE_EMULATOR_HOST !== '127.0.0.1:8085') {
  throw new Error('Run with the supplied local emulator command; refusing non-local tests.');
}
const env = await initializeTestEnvironment({ projectId, firestore: {
  host: '127.0.0.1', port: 8085,
  rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8')
}});
const stamp = Timestamp.fromMillis(1700000000000);
const profile = (uid, role='CUSTOMER', accountStatus='ACTIVE') => ({
  uid, fullName: 'Fictional Test User', email: `${uid}@example.test`, phoneNumber: '',
  role, accountStatus, profileImageUrl: '', createdAt: stamp, updatedAt: stamp
});
const newProfile = (uid, role='CUSTOMER') => ({...profile(uid, role),
  createdAt: serverTimestamp(), updatedAt: serverTimestamp()});
const vehicle = (id, uid) => ({ vehicleId: id, userId: uid, manufacturer: 'Test Make', model: 'Test Model',
  manufacturingYear: 2020, registrationNumber: 'TEST-123', vehicleType: 'CAR', fuelType: 'PETROL',
  color: 'Blue', isActive: true, createdAt: stamp, updatedAt: stamp });
const newVehicle = (id, uid) => ({...vehicle(id, uid), createdAt: serverTimestamp(), updatedAt: serverTimestamp()});
const membership = (uid, role, isActive=true) => ({userId:uid, organizationId:'orgA', role, isActive, assignedServiceIds:['serviceA'], createdAt:stamp});
const token = (id, uid, org='orgA', service='serviceA') => ({tokenId:id,userId:uid,organizationId:org,serviceId:service,queueId:'queueA',sequenceNumber:1,status:'WAITING',createdAt:stamp});
const op = (db, path) => getDoc(doc(db,path));
const put = (db,path,data) => setDoc(doc(db,path),data);
const edit = (db,path,data) => updateDoc(doc(db,path),data);
const list = (db,path,...clauses) => getDocs(query(collection(db,path),...clauses));
const client = uid => env.authenticatedContext(uid,{email:`${uid}@example.test`,email_verified:true}).firestore();
let passed=0, failed=0;
async function check(name, allowed, action) {
  try {
    await (allowed ? assertSucceeds(action()) : assertFails(action()));
    passed++; console.log(`PASS [${allowed?'ALLOW':'DENY'}] ${name}`);
  } catch(e) {
    failed++; console.error(`FAIL [${allowed?'ALLOW':'DENY'}] ${name}: ${e.code || ''} ${e.message}`);
  }
}
try {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async context => {
    const db=context.firestore();
    const records={
      'users/alice':profile('alice'), 'users/bob':profile('bob'),
      'users/staff':profile('staff','STAFF'), 'users/admin':profile('admin','ADMIN'),
      'users/inactiveStaff':profile('inactiveStaff','STAFF'), 'users/suspended':profile('suspended','CUSTOMER','SUSPENDED'),
      'organizations/orgA':{organizationId:'orgA',name:'Test Garage A',industry:'AUTOMOTIVE',isActive:true},
      'organizations/orgB':{organizationId:'orgB',name:'Test Garage B',industry:'AUTOMOTIVE',isActive:true},
      'organizations/closed':{organizationId:'closed',name:'Closed Garage',industry:'AUTOMOTIVE',isActive:false},
      'organizations/orgA/memberships/staff':membership('staff','STAFF'),
      'organizations/orgA/memberships/admin':membership('admin','ADMIN'),
      'organizations/orgA/memberships/inactiveStaff':membership('inactiveStaff','STAFF',false),
      'services/serviceA':{serviceId:'serviceA',organizationId:'orgA',isActive:true,name:'Test Oil Change'},
      'services/serviceAssign':{serviceId:'serviceAssign',organizationId:'orgA',isActive:true,name:'Additional service'},
      'services/serviceForeign':{serviceId:'serviceForeign',organizationId:'orgB',isActive:true,name:'Foreign service'},
      'services/serviceClosed':{serviceId:'serviceClosed',organizationId:'orgA',isActive:false,name:'Closed Service'},
      'vehicles/carA':vehicle('carA','alice'), 'vehicles/carB':vehicle('carB','bob'),
      'vehicles/carSuspended':vehicle('carSuspended','suspended'),
      'queues/queueA':{queueId:'queueA',organizationId:'orgA',serviceId:'serviceA',serviceDate:'2026-12-12',status:'OPEN'},
      'queues/queueA/active_tokens/alice':{userId:'alice',tokenId:'tokenA',vehicleId:'carA',createdAt:stamp},
      'tokens/tokenA':token('tokenA','alice'), 'tokens/tokenB':token('tokenB','bob'),
      'tokens/tokenOtherOrg':token('tokenOtherOrg','bob','orgB','serviceB'),
      'tokens/tokenOtherService':token('tokenOtherService','bob','orgA','serviceX'),
      'appointments/bookingA':{appointmentId:'bookingA',userId:'alice',organizationId:'orgA',serviceId:'serviceA',status:'CONFIRMED',createdAt:stamp},
      'appointments/bookingB':{appointmentId:'bookingB',userId:'bob',organizationId:'orgA',serviceId:'serviceA',status:'CONFIRMED',createdAt:stamp},
      'appointment_slots/free':{organizationId:'orgA',serviceId:'serviceA',status:'AVAILABLE',startTime:stamp},
      'appointment_slots/reserved':{organizationId:'orgA',serviceId:'serviceA',status:'RESERVED',startTime:stamp},
      'counters/bayA':{organizationId:'orgA',serviceId:'serviceA',assignedStaffId:'staff',currentTokenId:'tokenA'},
      'service_records/recordA':{userId:'alice',organizationId:'orgA',serviceId:'serviceA'},
      'feedback/feedbackA':{userId:'alice',organizationId:'orgA',serviceId:'serviceA',rating:5},
      'notifications/noticeA':{userId:'alice',title:'Test notification',isRead:false},
      'notifications/noticeB':{userId:'bob',title:'Test notification',isRead:false},
      'audit_logs/logA':{organizationId:'orgA',action:'TEST',createdAt:stamp},
      'audit_logs/logB':{organizationId:'orgB',action:'TEST'},
      'unknown/test':{value:'test'}
    };
    for(const [path,data] of Object.entries(records)) await put(db,path,data);
  });
  const guest=env.unauthenticatedContext().firestore();
  const a=client('alice'), b=client('bob'), s=client('staff'), admin=client('admin'),
    inactive=client('inactiveStaff'), suspended=client('suspended'), newcomer=client('newcomer'), attacker=client('attacker');
  await check('Guest cannot read existing profile',false,()=>op(guest,'users/alice'));
  await check('Guest cannot read vehicle',false,()=>op(guest,'vehicles/carA'));
  await check('Guest cannot read token',false,()=>op(guest,'tokens/tokenA'));
  await check('Guest cannot read appointment',false,()=>op(guest,'appointments/bookingA'));
  await check('Guest cannot read catalog',false,()=>op(guest,'organizations/orgA'));
  await check('Unknown collection denied even to admin',false,()=>op(admin,'unknown/test'));
  await check('Customer reads own profile',true,()=>op(a,'users/alice'));
  await check('Customer cannot read foreign profile',false,()=>op(a,'users/bob'));
  await check('New user reads missing own profile',true,()=>op(newcomer,'users/newcomer'));
  await check('New user initializes own CUSTOMER profile transaction',true,()=>runTransaction(newcomer,async tx=>{
    const ref=doc(newcomer,'users/newcomer'); const old=await tx.get(ref);
    if(old.exists()) throw new Error('Fixture unexpectedly exists'); tx.set(ref,newProfile('newcomer'));
  }));
  await check('Cannot self-register ADMIN',false,()=>put(attacker,'users/attacker',newProfile('attacker','ADMIN')));
  await check('Cannot create profile with forged email',false,()=>put(attacker,'users/attacker',{...newProfile('attacker'),email:'other@example.test'}));
  await check('Can edit own profile name',true,()=>edit(a,'users/alice',{fullName:'Updated Test Name',updatedAt:serverTimestamp()}));
  await check('Cannot self-promote profile',false,()=>edit(a,'users/alice',{role:'ADMIN',updatedAt:serverTimestamp()}));
  await check('Cannot alter account status',false,()=>edit(a,'users/alice',{accountStatus:'SUSPENDED',updatedAt:serverTimestamp()}));
  await check('Suspended account reads own profile',true,()=>op(suspended,'users/suspended'));
  await check('Suspended account cannot edit profile',false,()=>edit(suspended,'users/suspended',{fullName:'Denied Update',updatedAt:serverTimestamp()}));
  await check('Active automotive organization query',true,()=>list(a,'organizations',where('isActive','==',true),where('industry','==','AUTOMOTIVE'),limit(50)));
  await check('Unfiltered organization query denied',false,()=>list(a,'organizations',limit(50)));
  await check('Inactive organization denied to customer',false,()=>op(a,'organizations/closed'));
  await check('Active services query',true,()=>list(a,'services',where('organizationId','==','orgA'),where('isActive','==',true),limit(50)));
  await check('Admin organization services query',true,()=>list(admin,'services',where('organizationId','==','orgA'),limit(50)));
  await check('Customer reads own vehicle',true,()=>op(a,'vehicles/carA'));
  await check('Customer cannot read foreign vehicle',false,()=>op(a,'vehicles/carB'));
  await check('Customer vehicle list scoped by owner',true,()=>list(a,'vehicles',where('userId','==','alice'),limit(50)));
  await check('Customer vehicle list without owner denied',false,()=>list(a,'vehicles',limit(50)));
  await check('Customer vehicle list without limit denied',false,()=>list(a,'vehicles',where('userId','==','alice')));
  await check('Customer vehicle list with excessive limit denied',false,()=>list(a,'vehicles',where('userId','==','alice'),limit(51)));
  await check('Suspended owner cannot read own vehicle',false,()=>op(suspended,'vehicles/carSuspended'));
  await check('Vehicle create transaction',true,()=>runTransaction(a,async tx=>{
    const ref=doc(a,'vehicles/carNew'); const old=await tx.get(ref);
    if(old.exists()) throw new Error('Fixture unexpectedly exists'); tx.set(ref,newVehicle('carNew','alice'));
  }));
  await check('Cannot create vehicle for another UID',false,()=>put(a,'vehicles/carForged',newVehicle('carForged','bob')));
  await check('Cannot create invalid vehicle year',false,()=>put(a,'vehicles/carInvalid',{...newVehicle('carInvalid','alice'),manufacturingYear:1800}));
  await check('Can update own vehicle color',true,()=>edit(a,'vehicles/carA',{color:'Red',updatedAt:serverTimestamp()}));
  await check('Cannot transfer vehicle ownership',false,()=>edit(a,'vehicles/carA',{userId:'bob',updatedAt:serverTimestamp()}));
  await check('Cannot archive vehicle without server timestamp',false,()=>edit(a,'vehicles/carA',{isActive:false}));
  await check('Cannot delete vehicle',false,()=>deleteDoc(doc(a,'vehicles/carA')));
  await check('Owner token history query',true,()=>list(a,'tokens',where('userId','==','alice'),orderBy('createdAt','desc'),limit(50)));
  await check('Customer cannot read foreign token',false,()=>op(a,'tokens/tokenB'));
  await check('Unfiltered token query denied',false,()=>list(a,'tokens',limit(50)));
  await check('Staff reads assigned service token',true,()=>op(s,'tokens/tokenA'));
  await check('Staff queue query scoped to assigned service',true,()=>list(s,'tokens',where('organizationId','==','orgA'),where('serviceId','==','serviceA'),where('queueId','==','queueA'),orderBy('sequenceNumber'),limit(50)));
  await check('Staff cannot read unassigned service token',false,()=>op(s,'tokens/tokenOtherService'));
  await check('Staff cannot read other organization token',false,()=>op(s,'tokens/tokenOtherOrg'));
  await check('Inactive membership cannot read token',false,()=>op(inactive,'tokens/tokenA'));
  await check('Admin reads own organization token',true,()=>op(admin,'tokens/tokenOtherService'));
  await check('Admin cannot read other organization token',false,()=>op(admin,'tokens/tokenOtherOrg'));
  await check('Staff reads own membership',true,()=>op(s,'organizations/orgA/memberships/staff'));
  await check('Customer cannot read staff membership',false,()=>op(a,'organizations/orgA/memberships/staff'));
  await check('Admin reads staff membership in own organization',true,()=>op(admin,'organizations/orgA/memberships/staff'));
  await check('Customer cannot grant own membership',false,()=>put(a,'organizations/orgA/memberships/alice',membership('alice','ADMIN')));
  await check('Customer reads queue summary',true,()=>op(a,'queues/queueA'));
  await check('Owner reads active token lock',true,()=>op(a,'queues/queueA/active_tokens/alice'));
  await check('Foreign active token lock denied',false,()=>op(b,'queues/queueA/active_tokens/alice'));
  await check('Customer reads own appointment',true,()=>op(a,'appointments/bookingA'));
  await check('Customer cannot read foreign appointment',false,()=>op(a,'appointments/bookingB'));
  await check('Customer reads available slot',true,()=>op(a,'appointment_slots/free'));
  await check('Customer cannot read reserved slot',false,()=>op(a,'appointment_slots/reserved'));
  await check('Customer available-slot repository query',true,()=>list(a,'appointment_slots',where('organizationId','==','orgA'),where('serviceId','==','serviceA'),where('status','==','AVAILABLE'),where('startTime','>=',stamp),orderBy('startTime'),limit(50)));
  await check('Customer cannot read private bay document',false,()=>op(a,'counters/bayA'));
  await check('Staff reads assigned bay',true,()=>op(s,'counters/bayA'));
  await check('Owner reads service record',true,()=>op(a,'service_records/recordA'));
  await check('Foreign service record denied',false,()=>op(b,'service_records/recordA'));
  await check('Owner reads feedback',true,()=>op(a,'feedback/feedbackA'));
  await check('Owner reads notification',true,()=>op(a,'notifications/noticeA'));
  await check('Owner marks notification read',true,()=>edit(a,'notifications/noticeA',{isRead:true}));
  await check('Cannot edit notification title',false,()=>edit(a,'notifications/noticeA',{title:'Tampered'}));
  await check('Cannot mark foreign notification read',false,()=>edit(a,'notifications/noticeB',{isRead:true}));
  await check('Cannot create arbitrary notification',false,()=>put(a,'notifications/forged',{userId:'alice',title:'Fake',isRead:false}));
  await check('Admin reads own organization audit log',true,()=>op(admin,'audit_logs/logA'));
  await check('Admin cannot read other organization audit log',false,()=>op(admin,'audit_logs/logB'));
  await check('Staff cannot read admin audit log',false,()=>op(s,'audit_logs/logA'));
  await check('Queue update still locked',false,()=>edit(admin,'queues/queueA',{status:'CLOSED'}));
  await check('Standalone token issuance denied',false,()=>put(a,'tokens/newToken',token('newToken','alice')));
  await check('Appointment creation still locked',false,()=>put(a,'appointments/newBooking',{userId:'alice',organizationId:'orgA',serviceId:'serviceA'}));
  await check('Slot reservation still locked',false,()=>edit(a,'appointment_slots/free',{status:'RESERVED'}));
  await check('Service record creation still locked',false,()=>put(s,'service_records/forged',{userId:'alice',organizationId:'orgA',serviceId:'serviceA'}));
  await check('Membership provisioning still locked for app admins',false,()=>put(admin,'organizations/orgA/memberships/bob',membership('bob','STAFF')));
  const unverified = uid => env.authenticatedContext(uid,{email:`${uid}@example.test`,email_verified:false}).firestore();
  await check('Unverified account cannot read own profile',false,()=>op(unverified('alice'),'users/alice'));
  await check('Unverified account cannot create profile',false,()=>put(unverified('unverifiedNew'),'users/unverifiedNew',newProfile('unverifiedNew')));
  await check('Unverified existing customer cannot read vehicle',false,()=>op(unverified('alice'),'vehicles/carA'));
  await check('Unverified customer cannot edit profile',false,()=>edit(unverified('alice'),'users/alice',{fullName:'Denied Edit',updatedAt:serverTimestamp()}));
  await check('Unverified staff cannot access assigned token',false,()=>op(unverified('staff'),'tokens/tokenA'));
  await check('Unverified admin cannot access audit log',false,()=>op(unverified('admin'),'audit_logs/logA'));
  // Admin workspace query regression cases.
  await check('Admin lists own organization memberships',true,()=>list(admin,'organizations/orgA/memberships',limit(50)));
  await check('Admin cannot list other organization memberships',false,()=>list(admin,'organizations/orgB/memberships',limit(50)));
  await check('Staff cannot list organization memberships',false,()=>list(s,'organizations/orgA/memberships',limit(50)));
  await check('Customer cannot list organization memberships',false,()=>list(a,'organizations/orgA/memberships',limit(50)));
  await check('Unverified admin cannot list memberships',false,()=>list(unverified('admin'),'organizations/orgA/memberships',limit(50)));
  await check('Admin membership list requires limit',false,()=>list(admin,'organizations/orgA/memberships'));
  await check('Admin membership list rejects excessive limit',false,()=>list(admin,'organizations/orgA/memberships',limit(51)));
  await check('Admin daily queues query',true,()=>list(admin,'queues',where('organizationId','==','orgA'),where('serviceDate','==','2026-12-12'),limit(50)));
  await check('Admin organization appointments query',true,()=>list(admin,'appointments',where('organizationId','==','orgA'),limit(50)));
  await check('Admin organization bays query',true,()=>list(admin,'counters',where('organizationId','==','orgA'),limit(50)));
  await check('Admin organization feedback query',true,()=>list(admin,'feedback',where('organizationId','==','orgA'),limit(50)));
  await check('Admin organization service history query',true,()=>list(admin,'service_records',where('organizationId','==','orgA'),limit(50)));
  await check('Admin organization audit query',true,()=>list(admin,'audit_logs',where('organizationId','==','orgA'),orderBy('createdAt','desc'),limit(50)));
  await check('Admin cannot list foreign appointments',false,()=>list(admin,'appointments',where('organizationId','==','orgB'),limit(50)));
  await check('Staff cannot list organization-wide bays',false,()=>list(s,'counters',where('organizationId','==','orgA'),limit(50)));
  await check('Admin cannot change existing membership role',false,()=>edit(admin,'organizations/orgA/memberships/staff',{role:'ADMIN'}));
  const staffMembership='organizations/orgA/memberships/staff';
  await check('Staff cannot self assign',false,()=>edit(s,staffMembership,{assignedServiceIds:['serviceA','serviceAssign']}));
  await check('Customer cannot assign staff service',false,()=>edit(a,staffMembership,{assignedServiceIds:['serviceA','serviceAssign']}));
  await check('Admin cannot assign missing service',false,()=>edit(admin,staffMembership,{assignedServiceIds:['serviceA','missing']}));
  await check('Admin cannot assign foreign service',false,()=>edit(admin,staffMembership,{assignedServiceIds:['serviceA','serviceForeign']}));
  await check('Admin cannot assign inactive service',false,()=>edit(admin,staffMembership,{assignedServiceIds:['serviceA','serviceClosed']}));
  await check('Admin cannot assign duplicate service',false,()=>edit(admin,staffMembership,{assignedServiceIds:['serviceA','serviceA']}));
  await check('Admin cannot modify inactive staff',false,()=>edit(admin,'organizations/orgA/memberships/inactiveStaff',{assignedServiceIds:['serviceA','serviceAssign']}));
  await check('Admin cannot change role while assigning',false,()=>edit(admin,staffMembership,{role:'ADMIN',assignedServiceIds:['serviceA','serviceAssign']}));
  await check('Admin assigns active same-org service',true,()=>edit(admin,staffMembership,{assignedServiceIds:['serviceA','serviceAssign']}));
  await check('Staff sees assigned service permissions',true,()=>op(s,staffMembership));
  await check('Admin can revoke added service only',true,()=>edit(admin,staffMembership,{assignedServiceIds:['serviceA']}));
  // Catalog management regression: only verified active matching admins can write.
  const freshService=(id,org='orgA')=>({serviceId:id,organizationId:org,name:'Test Brake Service',description:'Fictional service',category:'Maintenance',currencyCode:'PKR',estimatedDurationMinutes:45,priceMinorUnits:250000,maximumDailyTokens:20,supportedVehicleTypes:['CAR','SUV'],supportsAppointments:true,supportsWalkIns:true,isActive:true,createdAt:serverTimestamp(),updatedAt:serverTimestamp()});
  const details={name:'Test Service Center',description:'Fictional center',address:'Test Road',contactNumber:'+92 300 1234567'};
  await check('Admin edits own organization public details',true,()=>edit(admin,'organizations/orgA',details));
  await check('Admin cannot edit foreign organization',false,()=>edit(admin,'organizations/orgB',details));
  await check('Staff cannot edit organization details',false,()=>edit(s,'organizations/orgA',details));
  await check('Admin cannot change organization industry',false,()=>edit(admin,'organizations/orgA',{industry:'HEALTHCARE'}));
  await check('Admin cannot change organization active status',false,()=>edit(admin,'organizations/orgA',{isActive:false}));
  await check('Admin creates service in own organization transaction',true,()=>runTransaction(admin,async tx=>{await tx.get(doc(admin,'organizations/orgA'));tx.set(doc(admin,'services/catalogNew'),freshService('catalogNew'));}));
  await check('Customer cannot create service',false,()=>put(a,'services/catalogCustomer',freshService('catalogCustomer')));
  await check('Staff cannot create service',false,()=>put(s,'services/catalogStaff',freshService('catalogStaff')));
  await check('Unverified admin cannot create service',false,()=>put(unverified('admin'),'services/catalogUnverified',freshService('catalogUnverified')));
  await check('Admin cannot create service in other organization',false,()=>put(admin,'services/catalogForeign',freshService('catalogForeign','orgB')));
  await check('Mismatched service ID denied',false,()=>put(admin,'services/catalogMismatch',freshService('wrongId')));
  await check('Negative price denied',false,()=>put(admin,'services/catalogNegative',{...freshService('catalogNegative'),priceMinorUnits:-1}));
  await check('Fractional minor-unit price denied',false,()=>put(admin,'services/catalogFraction',{...freshService('catalogFraction'),priceMinorUnits:1.5}));
  await check('Invalid duration denied',false,()=>put(admin,'services/catalogDuration',{...freshService('catalogDuration'),estimatedDurationMinutes:0}));
  await check('Invalid vehicle type denied',false,()=>put(admin,'services/catalogType',{...freshService('catalogType'),supportedVehicleTypes:['PLANE']}));
  await check('Duplicate vehicle types denied',false,()=>put(admin,'services/catalogDuplicate',{...freshService('catalogDuplicate'),supportedVehicleTypes:['CAR','CAR']}));
  await check('Active service needs a booking method',false,()=>put(admin,'services/catalogMethod',{...freshService('catalogMethod'),supportsAppointments:false,supportsWalkIns:false}));
  await check('Unexpected private field denied',false,()=>put(admin,'services/catalogExtra',{...freshService('catalogExtra'),privateNotes:'not permitted'}));
  await check('Admin updates own service price',true,()=>edit(admin,'services/catalogNew',{priceMinorUnits:300000,updatedAt:serverTimestamp()}));
  await check('Staff cannot update service price',false,()=>edit(s,'services/catalogNew',{priceMinorUnits:100,updatedAt:serverTimestamp()}));
  await check('Organization reassignment denied',false,()=>edit(admin,'services/catalogNew',{organizationId:'orgB',updatedAt:serverTimestamp()}));
  await check('Changing creation timestamp denied',false,()=>edit(admin,'services/catalogNew',{createdAt:stamp,updatedAt:serverTimestamp()}));
  await check('Admin retires service',true,()=>edit(admin,'services/catalogNew',{isActive:false,updatedAt:serverTimestamp()}));
  await check('Customer cannot read retired service',false,()=>op(a,'services/catalogNew'));
  await check('Admin can read retired service',true,()=>op(admin,'services/catalogNew'));
  await check('Admin reactivates service',true,()=>edit(admin,'services/catalogNew',{isActive:true,updatedAt:serverTimestamp()}));
  await check('Customer reads reactivated service',true,()=>op(a,'services/catalogNew'));
  await check('Hard deletion remains denied',false,()=>deleteDoc(doc(admin,'services/catalogNew')));
  // Garage lifecycle checks: archive never cancels existing bookings.
  await check('Customer creates lifecycle test vehicle',true,()=>put(a,'vehicles/garageTest',newVehicle('garageTest','alice')));
  await check('Owner edits vehicle registration',true,()=>edit(a,'vehicles/garageTest',{registrationNumber:'NEW-123',updatedAt:serverTimestamp()}));
  await check('Invalid registration denied',false,()=>edit(a,'vehicles/garageTest',{registrationNumber:'@@@',updatedAt:serverTimestamp()}));
  await check('Owner active vehicle query',true,()=>list(a,'vehicles',where('userId','==','alice'),where('isActive','==',true),limit(50)));
  await check('Foreign owner cannot archive vehicle',false,()=>edit(b,'vehicles/garageTest',{isActive:false,updatedAt:serverTimestamp()}));
  await check('Staff cannot archive customer vehicle',false,()=>edit(s,'vehicles/garageTest',{isActive:false,updatedAt:serverTimestamp()}));
  await check('Admin cannot archive customer vehicle',false,()=>edit(admin,'vehicles/garageTest',{isActive:false,updatedAt:serverTimestamp()}));
  await check('Unverified owner cannot archive vehicle',false,()=>edit(unverified('alice'),'vehicles/garageTest',{isActive:false,updatedAt:serverTimestamp()}));
  await check('Suspended owner cannot archive vehicle',false,()=>edit(suspended,'vehicles/carSuspended',{isActive:false,updatedAt:serverTimestamp()}));
  await check('Archive cannot include unrelated edits',false,()=>edit(a,'vehicles/garageTest',{isActive:false,color:'Red',updatedAt:serverTimestamp()}));
  await check('Archive cannot forge owner',false,()=>edit(a,'vehicles/garageTest',{isActive:false,userId:'bob',updatedAt:serverTimestamp()}));
  await check('Owner archives vehicle transaction',true,()=>runTransaction(a,async tx=>{const ref=doc(a,'vehicles/garageTest');await tx.get(ref);tx.update(ref,{isActive:false,updatedAt:serverTimestamp()});}));
  await check('Archived record remains readable by owner',true,()=>op(a,'vehicles/garageTest'));
  await check('Archived vehicle cannot be edited',false,()=>edit(a,'vehicles/garageTest',{color:'Red',updatedAt:serverTimestamp()}));
  await check('Archived record cannot be hard deleted',false,()=>deleteDoc(doc(a,'vehicles/garageTest')));
  await check('Foreign owner cannot reactivate vehicle',false,()=>edit(b,'vehicles/garageTest',{isActive:true,updatedAt:serverTimestamp()}));
  await check('Owner reactivates vehicle',true,()=>edit(a,'vehicles/garageTest',{isActive:true,updatedAt:serverTimestamp()}));
  await check('Reactivated vehicle can be edited',true,()=>edit(a,'vehicles/garageTest',{color:'Red',updatedAt:serverTimestamp()}));
  // Package 7A: trusted fixtures simulate queues opened by staff in the next package.
  const qDay=new Intl.DateTimeFormat('en-CA',{timeZone:'Asia/Karachi',year:'numeric',month:'2-digit',day:'2-digit'}).format(new Date());
  const qNow=Timestamp.now();
  const queueFixture=(id,status='OPEN',openedAt=qNow)=>({queueId:id,organizationId:'orgA',serviceId:'serviceQueue',serviceDate:qDay,status,lastIssuedNumber:0,currentServingNumber:0,waitingCount:0,completedCount:0,averageWaitMinutes:0,openedAt,closedAt:null,updatedAt:qNow});
  await env.withSecurityRulesDisabled(async ctx=>{
    const db=ctx.firestore();
    await put(db,'services/serviceQueue',{serviceId:'serviceQueue',organizationId:'orgA',isActive:true,supportsWalkIns:true,maximumDailyTokens:2,supportedVehicleTypes:['CAR'],estimatedDurationMinutes:30});
    await put(db,'vehicles/carQueueA',vehicle('carQueueA','alice'));
    await put(db,'vehicles/carQueueB',vehicle('carQueueB','bob'));
    await put(db,'vehicles/carQueueArchived',{...vehicle('carQueueArchived','alice'),isActive:false});
    await put(db,'vehicles/carQueueWrong',{...vehicle('carQueueWrong','alice'),vehicleType:'MOTORCYCLE'});
    await put(db,'queues/qaOpen',queueFixture('qaOpen'));
    await put(db,'queues/qaPaused',queueFixture('qaPaused','PAUSED'));
    await put(db,'queues/qaOld',queueFixture('qaOld','OPEN',Timestamp.fromMillis(Date.now()-86400000)));
    await put(db,'queues/qaRace',queueFixture('qaRace'));
  });
  const tid=n=>String(n).padStart(20,'0');
  const online=(id,uid,q,vid,n)=>({tokenId:id,tokenNumber:'Q-'+n,userId:uid,vehicleId:vid,vehicleLabel:'Test Make Test Model • TEST-123',organizationId:'orgA',serviceId:'serviceQueue',queueId:q,counterId:null,appointmentId:null,source:'ONLINE',status:'WAITING',sequenceNumber:n,createdAt:serverTimestamp(),calledAt:null,serviceStartedAt:null,completedAt:null,cancelledAt:null});
  async function atomicIssue(db,uid,q,vid,id,overrides={},mode='all',retryOnContention=false){
    const qref=doc(db,'queues',q), lref=doc(db,'queues',q,'active_tokens',uid), tref=doc(db,'tokens',id);
    for(let attempt=1;attempt<=3;attempt++){
      let observed=null;
      try {
        return await runTransaction(db,async tx=>{
          observed=null;
          const old=(await tx.get(qref)).data();const n=old.lastIssuedNumber+1;
          observed={issued:old.lastIssuedNumber,waiting:old.waitingCount};
          if(mode!=='noQueue')tx.update(qref,{lastIssuedNumber:n,waitingCount:old.waitingCount+1,mutationTokenId:id,updatedAt:serverTimestamp()});
          if(mode!=='noToken')tx.set(tref,{...online(id,uid,q,vid,n),...overrides});
          if(mode!=='noLock')tx.set(lref,{userId:uid,tokenId:id,vehicleId:vid,createdAt:serverTimestamp()});
        });
      } catch(error) {
        if(!retryOnContention||attempt===3||error.code!=='permission-denied'||!observed)throw error;
        const current=(await getDocFromServer(qref)).data();
        if(!current||!Number.isSafeInteger(current.lastIssuedNumber)||!Number.isSafeInteger(current.waitingCount)||current.lastIssuedNumber<observed.issued||current.waitingCount<0||(current.lastIssuedNumber===observed.issued&&current.waitingCount===observed.waiting))throw error;
        console.log('Queue contention confirmed; retrying complete atomic issuance.');
      }
    }
  }
  async function atomicCancel(db,uid,q,id,mode='all'){
    const qref=doc(db,'queues',q),lref=doc(db,'queues',q,'active_tokens',uid),tref=doc(db,'tokens',id);
    const old=(await getDoc(qref)).data();const batch=writeBatch(db);
    if(mode!=='noQueue')batch.update(qref,{waitingCount:old.waitingCount-1,mutationTokenId:id,updatedAt:serverTimestamp()});
    if(mode!=='noToken')batch.update(tref,{status:'CANCELLED',cancelledAt:serverTimestamp()});
    if(mode!=='noLock')batch.delete(lref);return batch.commit();
  }
  await check('Online token alone denied',false,()=>put(a,'tokens/'+tid(1),online(tid(1),'alice','qaOpen','carQueueA',1)));
  await check('Online issuance without lock denied',false,()=>atomicIssue(a,'alice','qaOpen','carQueueA',tid(2),{},'noLock'));
  await check('Online issuance without token denied',false,()=>atomicIssue(a,'alice','qaOpen','carQueueA',tid(3),{},'noToken'));
  await check('Online issuance without queue update denied',false,()=>atomicIssue(a,'alice','qaOpen','carQueueA',tid(4),{},'noQueue'));
  await check('Foreign vehicle cannot join',false,()=>atomicIssue(a,'alice','qaOpen','carQueueB',tid(5)));
  await check('Archived vehicle cannot join',false,()=>atomicIssue(a,'alice','qaOpen','carQueueArchived',tid(6)));
  await check('Incompatible vehicle cannot join',false,()=>atomicIssue(a,'alice','qaOpen','carQueueWrong',tid(7)));
  await check('Paused queue cannot accept token',false,()=>atomicIssue(a,'alice','qaPaused','carQueueA',tid(8)));
  await check('Previous-day queue cannot accept token',false,()=>atomicIssue(a,'alice','qaOld','carQueueA',tid(9)));
  await check('Forged token display number denied',false,()=>atomicIssue(a,'alice','qaOpen','carQueueA',tid(10),{tokenNumber:'Q-999'}));
  await check('Forged vehicle label denied',false,()=>atomicIssue(a,'alice','qaOpen','carQueueA',tid(11),{vehicleLabel:'Fake'}));
  await check('Forged token service denied',false,()=>atomicIssue(a,'alice','qaOpen','carQueueA',tid(12),{serviceId:'serviceA'}));
  await check('Extra token private field denied',false,()=>atomicIssue(a,'alice','qaOpen','carQueueA',tid(13),{secret:'bad'}));
  await check('Valid atomic online issuance',true,()=>atomicIssue(a,'alice','qaOpen','carQueueA',tid(14)));
  await check('Duplicate active token denied',false,()=>atomicIssue(a,'alice','qaOpen','carQueueA',tid(15)));
  await check('Second customer joins same queue',true,()=>atomicIssue(b,'bob','qaOpen','carQueueB',tid(16)));
  await check('Cancellation without lock deletion denied',false,()=>atomicCancel(a,'alice','qaOpen',tid(14),'noLock'));
  await check('Cancellation without token transition denied',false,()=>atomicCancel(a,'alice','qaOpen',tid(14),'noToken'));
  await check('Cancellation without queue update denied',false,()=>atomicCancel(a,'alice','qaOpen',tid(14),'noQueue'));
  await check('Foreign token cannot be cancelled',false,()=>atomicCancel(a,'alice','qaOpen',tid(16)));
  await check('Owner cancels waiting token atomically',true,()=>atomicCancel(a,'alice','qaOpen',tid(14)));
  await check('Cancelled token cannot decrement queue again',false,()=>atomicCancel(a,'alice','qaOpen',tid(14)));
  await check('Daily capacity counts cancelled issues',false,()=>atomicIssue(a,'alice','qaOpen','carQueueA',tid(17)));
  await check('Customer cannot change queue status',false,()=>edit(a,'queues/qaOpen',{status:'CLOSED'}));
  await check('Customer cannot advance serving counter',false,()=>edit(a,'queues/qaOpen',{currentServingNumber:2}));
  await check('Customer cannot start service',false,()=>edit(b,'tokens/'+tid(16),{status:'SERVING'}));
  await check('Concurrent customers receive separate sequences',true,async()=>{
    const results=await Promise.allSettled([atomicIssue(a,'alice','qaRace','carQueueA',tid(18),{},'all',true),atomicIssue(b,'bob','qaRace','carQueueB',tid(19),{},'all',true)]);
    for(const result of results)if(result.status==='rejected')throw result.reason;
    const x=(await op(a,'tokens/'+tid(18))).data(),y=(await op(b,'tokens/'+tid(19))).data(),q=(await op(a,'queues/qaRace')).data();
    const la=(await op(a,'queues/qaRace/active_tokens/alice')).data(),lb=(await op(b,'queues/qaRace/active_tokens/bob')).data();
    if(!x||!y||!la||!lb||x.userId!=='alice'||y.userId!=='bob'||la.tokenId!==tid(18)||lb.tokenId!==tid(19)||[x.sequenceNumber,y.sequenceNumber].sort((m,n)=>m-n).join(',')!=='1,2'||q.lastIssuedNumber!==2||q.waitingCount!==2)throw new Error('Counter or lock invariant failed');
  });
  // Package 7B: staff queue operations (isolated from 7A fixtures).
  const daily='orgA~serviceQueue~'+qDay;
  await env.withSecurityRulesDisabled(async ctx=>{
    const db=ctx.firestore();
    await edit(db,'organizations/orgA/memberships/staff',{assignedServiceIds:['serviceA','serviceQueue']});
    await edit(db,'services/serviceQueue',{name:'Test queue service',maximumDailyTokens:10});
    await put(db,'services/serviceOther',{serviceId:'serviceOther',organizationId:'orgB',isActive:true,supportsWalkIns:true,name:'Other service'});
  });
  const dailyDoc=(id=daily,org='orgA',sid='serviceQueue',day=qDay)=>({...queueFixture(id),organizationId:org,serviceId:sid,serviceDate:day,processingTokenId:null,openedAt:serverTimestamp(),updatedAt:serverTimestamp()});
  await check('Customer cannot open queue',false,()=>put(a,'queues/'+daily,dailyDoc()));
  await check('Inactive staff cannot open queue',false,()=>put(inactive,'queues/'+daily,dailyDoc()));
  await check('Unverified staff cannot open queue',false,()=>put(unverified('staff'),'queues/'+daily,dailyDoc()));
  await check('Wrong deterministic queue ID denied',false,()=>put(admin,'queues/forgedDaily',dailyDoc('forgedDaily')));
  await check('Wrong service date denied',false,()=>put(admin,'queues/orgA~serviceQueue~2020-01-01',dailyDoc('orgA~serviceQueue~2020-01-01','orgA','serviceQueue','2020-01-01')));
  await check('Cross organization opening denied',false,()=>put(admin,'queues/orgB~serviceOther~'+qDay,dailyDoc('orgB~serviceOther~'+qDay,'orgB','serviceOther')));
  await check('Initial queue counts cannot be forged',false,()=>put(admin,'queues/'+daily,{...dailyDoc(),waitingCount:10}));
  await check('Assigned staff opens daily queue',true,()=>put(s,'queues/'+daily,dailyDoc()));
  await check('Existing queue cannot be reset',false,()=>put(admin,'queues/'+daily,dailyDoc()));
  await check('Admin pauses queue',true,()=>edit(admin,'queues/'+daily,{status:'PAUSED',updatedAt:serverTimestamp(),closedAt:null}));
  await check('Paused daily queue denies join',false,()=>atomicIssue(a,'alice',daily,'carQueueA',tid(31)));
  await check('Assigned staff resumes queue',true,()=>edit(s,'queues/'+daily,{status:'OPEN',updatedAt:serverTimestamp(),closedAt:null}));
  await check('Alice joins new daily queue',true,()=>atomicIssue(a,'alice',daily,'carQueueA',tid(32)));
  await check('Bob joins new daily queue',true,()=>atomicIssue(b,'bob',daily,'carQueueB',tid(33)));
  await check('Nonempty queue cannot close',false,()=>edit(admin,'queues/'+daily,{status:'CLOSED',closedAt:serverTimestamp(),updatedAt:serverTimestamp()}));
  async function staffMove(db,id,state,mode='all',recordOverride={}){
    const qr=doc(db,'queues',daily),tr=doc(db,'tokens',id);
    const q=(await getDoc(qr)).data(),t=(await getDoc(tr)).data();
    const batch=writeBatch(db),now=serverTimestamp();
    const qn={processingTokenId:q.processingTokenId??null,waitingCount:q.waitingCount,completedCount:q.completedCount,currentServingNumber:q.currentServingNumber,mutationTokenId:id,updatedAt:now};
    let field;
    if(state==='CALLED'){qn.processingTokenId=id;qn.waitingCount--;field='calledAt';}
    else if(state==='SERVING'){qn.currentServingNumber=t.sequenceNumber;field='serviceStartedAt';}
    else if(state==='COMPLETED'){qn.completedCount++;qn.processingTokenId=null;field='completedAt';}
    else if(state==='NO_SHOW'){qn.processingTokenId=null;field='cancelledAt';}
    else {qn.waitingCount--;field='cancelledAt';}
    if(mode!=='noQueue')batch.update(qr,qn);
    if(mode!=='noToken')batch.update(tr,{status:state,[field]:now});
    if(['COMPLETED','NO_SHOW','CANCELLED'].includes(state)&&mode!=='noLock')batch.delete(doc(db,'queues',daily,'active_tokens',t.userId));
    if(state==='COMPLETED'&&mode!=='noRecord')batch.set(doc(db,'service_records',id),{recordId:id,userId:t.userId,vehicleId:t.vehicleId,organizationId:t.organizationId,serviceId:t.serviceId,tokenId:id,appointmentId:null,staffId:db===admin?'admin':'staff',counterId:null,serviceName:'Test queue service',serviceNotes:'Test completion',odometerKm:null,startedAt:t.serviceStartedAt,completedAt:now,createdAt:now,...recordOverride});
    return batch.commit();
  }
  await check('Standalone call denied',false,()=>staffMove(s,tid(32),'CALLED','noQueue'));
  await check('Queue processing update without token denied',false,()=>staffMove(s,tid(32),'CALLED','noToken'));
  await check('Customer cannot call own token',false,()=>staffMove(a,tid(32),'CALLED'));
  await check('Cannot skip called state',false,()=>staffMove(s,tid(32),'SERVING'));
  await check('Concurrent calls acquire only one lane',true,async()=>{
    const results=await Promise.allSettled([staffMove(s,tid(32),'CALLED'),staffMove(admin,tid(33),'CALLED')]);
    if(results.filter(x=>x.status==='fulfilled').length!==1)throw new Error('Expected exactly one call');
    const q=(await op(admin,'queues/'+daily)).data();if(q.waitingCount!==1||!q.processingTokenId)throw new Error('Lane invariant failed');
  });
  const calledId=(await op(admin,'queues/'+daily)).data().processingTokenId;
  const waitingId=calledId===tid(32)?tid(33):tid(32);
  await check('Second call while lane busy denied',false,()=>staffMove(s,waitingId,'CALLED'));
  await check('Called customer cannot cancel as waiting',false,()=>atomicCancel(calledId===tid(32)?a:b,calledId===tid(32)?'alice':'bob',daily,calledId));
  await check('Cannot complete before serving',false,()=>staffMove(s,calledId,'COMPLETED'));
  await check('Assigned staff starts service',true,()=>staffMove(s,calledId,'SERVING'));
  await check('Serving token cannot be marked no-show',false,()=>staffMove(s,calledId,'NO_SHOW'));
  await check('Completion without record denied',false,()=>staffMove(s,calledId,'COMPLETED','noRecord'));
  await check('Completion without lock deletion denied',false,()=>staffMove(s,calledId,'COMPLETED','noLock'));
  await check('Forged history owner denied',false,()=>staffMove(s,calledId,'COMPLETED','all',{userId:'forged'}));
  await check('Negative odometer denied',false,()=>staffMove(s,calledId,'COMPLETED','all',{odometerKm:-1}));
  await check('Valid completion creates service history',true,()=>staffMove(s,calledId,'COMPLETED','all',{odometerKm:85000}));
  await check('Completed record is customer readable',true,()=>op(calledId===tid(32)?a:b,'service_records/'+calledId));
  const completedOwner=calledId===tid(32)?'alice':'bob', completedDb=calledId===tid(32)?a:b, otherDb=calledId===tid(32)?b:a;
  const review={feedbackId:calledId,referenceId:calledId,userId:completedOwner,organizationId:'orgA',serviceId:'serviceQueue',rating:5,comment:'Good service',createdAt:serverTimestamp()};
  await check('Feedback cross-owner denied',false,()=>put(otherDb,'feedback/'+calledId,review));
  await check('Feedback invalid rating denied',false,()=>put(completedDb,'feedback/'+calledId,{...review,rating:6}));
  await check('Feedback valid owner may review completed record',true,()=>put(completedDb,'feedback/'+calledId,review));
  await check('Feedback duplicate overwrite denied',false,()=>put(completedDb,'feedback/'+calledId,review));
  await check('Completed record cannot be edited',false,()=>edit(admin,'service_records/'+calledId,{serviceNotes:'Tampered'}));
  await check('Repeated completion denied',false,()=>staffMove(s,calledId,'COMPLETED'));
  await check('Next waiting token can be called',true,()=>staffMove(admin,waitingId,'CALLED'));
  await check('Called token no-show releases lane',true,()=>staffMove(admin,waitingId,'NO_SHOW'));
  await check('No-show lock released and can rejoin',true,()=>atomicIssue(waitingId===tid(32)?a:b,waitingId===tid(32)?'alice':'bob',daily,waitingId===tid(32)?'carQueueA':'carQueueB',tid(34)));
  await check('Staff cancels waiting token',true,()=>staffMove(s,tid(34),'CANCELLED'));
  await check('Empty queue closes',true,()=>edit(admin,'queues/'+daily,{status:'CLOSED',closedAt:serverTimestamp(),updatedAt:serverTimestamp()}));
  await check('Closed queue cannot reopen',false,()=>edit(admin,'queues/'+daily,{status:'OPEN',closedAt:null,updatedAt:serverTimestamp()}));
  await check('Closed queue cannot accept online token',false,()=>atomicIssue(a,'alice',daily,'carQueueA',tid(35)));
  // Canonical scheduled visit tests. Fresh synthetic bay and service; no production writes.
  const h=3600000, recoveryNow=Math.floor(Date.now()/h)*h, futureHour=recoveryNow+3*h;
  const visitId=n=>'bayRecovery~'+n;
  const visitPath=n=>'scheduled_visits/'+visitId(n);
  const slot=n=>({slotId:visitId(n),appointmentId:null,userId:null,vehicleId:null,vehicleLabel:null,organizationId:'orgA',serviceId:'serviceA',counterId:'bayRecovery',status:'AVAILABLE',notes:'',startTime:Timestamp.fromMillis(n),endTime:Timestamp.fromMillis(n+h),createdAt:serverTimestamp(),updatedAt:serverTimestamp()});
  const booking=(n,u='alice',v='carA')=>({status:'CONFIRMED',appointmentId:visitId(n),userId:u,vehicleId:v,vehicleLabel:'Test Make Test Model • TEST-123',notes:'',updatedAt:serverTimestamp()});
  const release={status:'AVAILABLE',appointmentId:null,userId:null,vehicleId:null,vehicleLabel:null,notes:'',updatedAt:serverTimestamp()};
  await env.withSecurityRulesDisabled(async context=>{
    const db=context.firestore();
    await edit(db,'services/serviceA',{supportsAppointments:true,estimatedDurationMinutes:30,supportedVehicleTypes:['CAR']});
    await put(db,'counters/bayRecovery',{counterId:'bayRecovery',organizationId:'orgA',serviceId:'serviceA',isActive:true,supportedVehicleTypes:['CAR']});
    const past=futureHour-5*h;
    const nowStart=recoveryNow;
    await put(db,visitPath(past),{...slot(past),...booking(past),createdAt:stamp,updatedAt:stamp});
    await put(db,visitPath(nowStart),{...slot(nowStart),...booking(nowStart),createdAt:stamp,updatedAt:stamp});
  });
  await check('Recovery admin publishes slot',true,()=>put(admin,visitPath(futureHour),slot(futureHour)));
  await check('Recovery staff cannot publish',false,()=>put(s,visitPath(futureHour+h),slot(futureHour+h)));
  await check('Recovery customer cannot publish',false,()=>put(a,visitPath(futureHour+h),slot(futureHour+h)));
  await check('Recovery rejects nonhour slot',false,()=>put(admin,visitPath(futureHour+1000),slot(futureHour+1000)));
  await check('Recovery rejects private data on available slot',false,()=>put(admin,visitPath(futureHour+h),{...slot(futureHour+h),notes:'private'}));
  await check('Recovery duplicate slot cannot overwrite',false,()=>put(admin,visitPath(futureHour),slot(futureHour)));
  await check('Recovery guest cannot read slot',false,()=>op(guest,visitPath(futureHour)));
  await check('Recovery customer lists available slots',true,()=>list(a,'scheduled_visits',where('status','==','AVAILABLE'),limit(50)));
  await check('Recovery customer cannot list unfiltered',false,()=>list(a,'scheduled_visits',limit(50)));
  await check('Recovery foreign vehicle rejected',false,()=>edit(a,visitPath(futureHour),booking(futureHour,'alice','carB')));
  await check('Recovery forged identity rejected',false,()=>edit(a,visitPath(futureHour),booking(futureHour,'bob','carB')));
  await check('Recovery forged label rejected',false,()=>edit(a,visitPath(futureHour),{...booking(futureHour),vehicleLabel:'fake'}));
  await check('Recovery valid booking',true,()=>edit(a,visitPath(futureHour),booking(futureHour)));
  await check('Recovery foreign visit private',false,()=>op(b,visitPath(futureHour)));
  await check('Recovery owner reads booking',true,()=>op(a,visitPath(futureHour)));
  await check('Recovery assigned staff reads booking',true,()=>op(s,visitPath(futureHour)));
  await check('Recovery double booking denied',false,()=>edit(b,visitPath(futureHour),booking(futureHour,'bob','carB')));
  await check('Recovery foreign cancel denied',false,()=>edit(b,visitPath(futureHour),release));
  await check('Recovery cancellation must scrub notes',false,()=>edit(a,visitPath(futureHour),{...release,notes:'private'}));
  await check('Recovery early check-in denied',false,()=>edit(s,visitPath(futureHour),{status:'CHECKED_IN',updatedAt:serverTimestamp()}));
  await check('Recovery admin cannot block booked slot',false,()=>edit(admin,visitPath(futureHour),{status:'BLOCKED',updatedAt:serverTimestamp()}));
  await check('Recovery second slot publication',true,()=>put(admin,visitPath(futureHour+h),slot(futureHour+h)));
  await check('Recovery atomic reschedule',true,()=>{const batch=writeBatch(a);batch.update(doc(a,visitPath(futureHour)),release);batch.update(doc(a,visitPath(futureHour+h)),booking(futureHour+h));return batch.commit();});
  await check('Recovery released slot contains no private fields',true,async()=>{const d=(await op(b,visitPath(futureHour))).data();if(d.userId!==null||d.vehicleLabel!==null||d.vehicleId!==null||d.notes!=='')throw Error('Private data retained');});
  await check('Recovery owner cancellation',true,()=>edit(a,visitPath(futureHour+h),release));
  await check('Recovery block available slot',true,()=>edit(admin,visitPath(futureHour),{status:'BLOCKED',updatedAt:serverTimestamp()}));
  await check('Recovery blocked slot cannot book',false,()=>edit(a,visitPath(futureHour),booking(futureHour)));
  await check('Recovery admin reopens slot',true,()=>edit(admin,visitPath(futureHour),{status:'AVAILABLE',updatedAt:serverTimestamp()}));
  await check('Recovery customer cannot check in',false,()=>edit(a,visitPath(recoveryNow),{status:'CHECKED_IN',updatedAt:serverTimestamp()}));
  await check('Recovery assigned staff check-in',true,()=>edit(s,visitPath(recoveryNow),{status:'CHECKED_IN',updatedAt:serverTimestamp()}));
  await check('Recovery duplicate check-in denied',false,()=>edit(s,visitPath(recoveryNow),{status:'CHECKED_IN',updatedAt:serverTimestamp()}));
  await check('Recovery owner history query',true,()=>list(a,'scheduled_visits',where('userId','==','alice'),orderBy('startTime','desc'),limit(50)));
  await check('Recovery staff appointment query',true,()=>list(s,'scheduled_visits',where('organizationId','==','orgA'),where('serviceId','==','serviceA'),where('status','in',['CONFIRMED','CHECKED_IN','COMPLETED','NO_SHOW']),orderBy('startTime','desc'),limit(50)));
  await check('Recovery admin appointment query',true,()=>list(admin,'scheduled_visits',where('organizationId','==','orgA'),where('status','in',['CONFIRMED','CHECKED_IN','COMPLETED','NO_SHOW']),limit(50)));
  await check('Recovery inactive staff denied',false,()=>op(inactive,visitPath(recoveryNow)));
  await check('Recovery competing customers cannot both book',true,async()=>{const results=await Promise.allSettled([edit(a,visitPath(futureHour),booking(futureHour)),edit(b,visitPath(futureHour),booking(futureHour,'bob','carB'))]);if(results.filter(x=>x.status==='fulfilled').length!==1)throw Error('Expected one booking');});
  await check('Recovery failed reschedule retains original booking',true,async()=>{const r=(await op(admin,visitPath(futureHour))).data();const db=r.userId==='alice'?a:b;const batch=writeBatch(db);batch.update(doc(db,visitPath(futureHour)),release);batch.update(doc(db,visitPath(futureHour+h)),{...booking(futureHour+h,r.userId,r.vehicleId),vehicleLabel:'forged'});await assertFails(batch.commit());const after=(await op(db,visitPath(futureHour))).data();if(after.userId!==r.userId||after.status!=='CONFIRMED')throw Error('Original booking lost');});
  // Use a long-lived synthetic fixture for completion; check-in window tested independently.
  await env.withSecurityRulesDisabled(async context=>{const db=context.firestore();const n=futureHour-10*h;await put(db,visitPath(n),{...slot(n),...booking(n),status:'CHECKED_IN',createdAt:stamp,updatedAt:stamp});});
  const completeVisitId=visitId(futureHour-10*h),completeVisitPath='scheduled_visits/'+completeVisitId;
  await check('Recovery completion without service record denied',false,()=>edit(s,completeVisitPath,{status:'COMPLETED',updatedAt:serverTimestamp()}));
  await check('Recovery staff completes checked-in visit',true,async()=>{
    const visit=(await op(s,completeVisitPath)).data(),service=(await op(s,'services/serviceA')).data(),batch=writeBatch(s),now=serverTimestamp();
    batch.update(doc(s,completeVisitPath),{status:'COMPLETED',updatedAt:now});
    batch.set(doc(s,'service_records',completeVisitId),{recordId:completeVisitId,userId:visit.userId,vehicleId:visit.vehicleId,organizationId:visit.organizationId,serviceId:visit.serviceId,tokenId:null,appointmentId:completeVisitId,staffId:'staff',counterId:visit.counterId,serviceName:service.name,serviceNotes:'',odometerKm:null,startedAt:visit.updatedAt,completedAt:now,createdAt:now});
    await batch.commit();
  });
  await check('Appointment owner can read service history',true,()=>op(a,'service_records/'+completeVisitId));
  await check('Recovery completed record cannot be reopened',false,()=>edit(s,visitPath(futureHour-10*h),{status:'CHECKED_IN',updatedAt:serverTimestamp()}));
  await check('Recovery no-show after end',true,()=>edit(s,visitPath(futureHour-5*h),{status:'NO_SHOW',updatedAt:serverTimestamp()}));
  // Phase 9: walk-in registration and processing, no fabricated customer/vehicle profile.
  const guestQ='orgA~serviceGuest~'+qDay;
  await env.withSecurityRulesDisabled(async ctx=>{
    const db=ctx.firestore();
    await put(db,'services/serviceGuest',{serviceId:'serviceGuest',organizationId:'orgA',isActive:true,supportsWalkIns:true,maximumDailyTokens:3,supportedVehicleTypes:['CAR'],name:'Guest service'});
    await edit(db,'organizations/orgA/memberships/staff',{assignedServiceIds:['serviceA','serviceQueue','serviceVisit','serviceGuest','serviceOnlyVisit']});
    await put(db,'services/serviceOnlyVisit',{serviceId:'serviceOnlyVisit',organizationId:'orgA',isActive:true,supportsWalkIns:false,supportsAppointments:true,maximumDailyTokens:3,supportedVehicleTypes:['CAR']});
    await put(db,'queues/orgA~serviceOnlyVisit~'+qDay,{...queueFixture('orgA~serviceOnlyVisit~'+qDay),serviceId:'serviceOnlyVisit',processingTokenId:null});
    await put(db,'queues/'+guestQ,{...queueFixture(guestQ),serviceId:'serviceGuest',processingTokenId:null});
  });
  async function walkIn(db,id,override={},mode='all',qid=guestQ){
    const qr=doc(db,'queues',qid),q=(await getDoc(qr)).data(),n=q.lastIssuedNumber+1,now=serverTimestamp(),batch=writeBatch(db);
    if(mode!=='noQueue')batch.update(qr,{lastIssuedNumber:n,waitingCount:q.waitingCount+1,mutationTokenId:id,updatedAt:now});
    if(mode!=='noToken')batch.set(doc(db,'tokens',id),{tokenId:id,tokenNumber:'Q-'+n,userId:null,vehicleId:null,vehicleLabel:'CAR • TEST-123',organizationId:q.organizationId,serviceId:q.serviceId,queueId:qid,counterId:null,appointmentId:null,source:'WALK_IN',status:'WAITING',sequenceNumber:n,createdAt:now,calledAt:null,serviceStartedAt:null,completedAt:null,cancelledAt:null,...override});
    if(mode==='fakeLock')batch.set(doc(db,'queues',qid,'active_tokens','alice'),{userId:'alice',tokenId:id,vehicleId:'carA',createdAt:now});
    return batch.commit();
  }
  await check('9 customer cannot issue guest token',false,()=>walkIn(a,tid(101)));
  await check('9 inactive staff cannot issue guest token',false,()=>walkIn(inactive,tid(101)));
  await check('9 unverified staff cannot issue guest token',false,()=>walkIn(unverified('staff'),tid(101)));
  await check('9 guest token without queue update denied',false,()=>walkIn(s,tid(101),{},'noQueue'));
  await check('9 guest queue update without token denied',false,()=>walkIn(s,tid(101),{},'noToken'));
  await check('9 guest cannot claim registered owner',false,()=>walkIn(s,tid(101),{userId:'alice'}));
  await check('9 guest cannot claim registered vehicle',false,()=>walkIn(s,tid(101),{vehicleId:'carA'}));
  await check('9 unsupported vehicle denied',false,()=>walkIn(s,tid(101),{vehicleLabel:'SUV • TEST-123'}));
  await check('9 malformed guest registration denied',false,()=>walkIn(s,tid(101),{vehicleLabel:'CAR • ---'}));
  await check('9 guest forged token number denied',false,()=>walkIn(s,tid(101),{tokenNumber:'Q-999'}));
  await check('9 guest forged customer lock denied',false,()=>walkIn(s,tid(101),{},'fakeLock'));
  await check('9 appointment-only queue denies walk-in',false,()=>walkIn(s,tid(101),{},'all','orgA~serviceOnlyVisit~'+qDay));
  await check('9 wrong service denied',false,()=>walkIn(s,tid(101),{serviceId:'serviceA'}));
  await check('9 guest cannot add private fields',false,()=>walkIn(s,tid(101),{notes:'private'}));
  await check('9 assigned staff issues guest token',true,()=>walkIn(s,tid(101)));
  await check('9 customer cannot resolve guest QR reference',false,()=>op(a,'tokens/'+tid(101)));
  await check('9 unauthenticated scanner cannot resolve guest QR reference',false,()=>op(guest,'tokens/'+tid(101)));
  await check('9 assigned staff resolves guest QR reference',true,()=>op(s,'tokens/'+tid(101)));
  await check('9 admin issues second guest token',true,()=>walkIn(admin,tid(102)));
  async function moveGuest(db,id,state,mode='all'){
    const qr=doc(db,'queues',guestQ),tr=doc(db,'tokens',id),q=(await getDoc(qr)).data(),t=(await getDoc(tr)).data(),batch=writeBatch(db),now=serverTimestamp();
    const qn={processingTokenId:q.processingTokenId??null,waitingCount:q.waitingCount,completedCount:q.completedCount,currentServingNumber:q.currentServingNumber,mutationTokenId:id,updatedAt:now};let field;
    if(state==='CALLED'){qn.processingTokenId=id;qn.waitingCount--;field='calledAt';}
    else if(state==='SERVING'){qn.currentServingNumber=t.sequenceNumber;field='serviceStartedAt';}
    else if(state==='COMPLETED'){qn.completedCount++;qn.processingTokenId=null;field='completedAt';}
    else if(state==='NO_SHOW'){qn.processingTokenId=null;field='cancelledAt';}
    else{qn.waitingCount--;field='cancelledAt';}
    batch.update(qr,qn);batch.update(tr,{status:state,[field]:now});
    if(state==='COMPLETED'&&mode!=='noRecord')batch.set(doc(db,'service_records',id),{recordId:id,userId:mode==='fakeRecord'?'alice':null,vehicleId:mode==='fakeRecord'?'carA':null,organizationId:'orgA',serviceId:'serviceGuest',tokenId:id,appointmentId:null,staffId:'staff',counterId:null,serviceName:'Guest service',serviceNotes:'',odometerKm:null,startedAt:t.serviceStartedAt,completedAt:now,createdAt:now});
    return batch.commit();
  }
  await check('9 guest skip call denied',false,()=>moveGuest(s,tid(101),'SERVING'));
  await check('9 staff calls guest',true,()=>moveGuest(s,tid(101),'CALLED'));
  await check('9 second guest cannot acquire occupied lane',false,()=>moveGuest(s,tid(102),'CALLED'));
  await check('9 staff starts guest service',true,()=>moveGuest(s,tid(101),'SERVING'));
  await check('9 guest cannot forge registered service history',false,()=>moveGuest(s,tid(101),'COMPLETED','fakeRecord'));
  await check('9 guest completion without history denied',false,()=>moveGuest(s,tid(101),'COMPLETED','noRecord'));
  await check('9 guest completes with anonymous operational history',true,()=>moveGuest(s,tid(101),'COMPLETED'));
  await check('9 staff cancels waiting guest',true,()=>moveGuest(s,tid(102),'CANCELLED'));
  await check('9 staff issues third guest',true,()=>walkIn(s,tid(103)));
  await check('9 guest daily capacity enforced even after completion',false,()=>walkIn(s,tid(104)));
  await check('9 third guest called',true,()=>moveGuest(s,tid(103),'CALLED'));
  await check('9 third guest marked no-show',true,()=>moveGuest(s,tid(103),'NO_SHOW'));
  await check('9 queue counters correct after guest lifecycle',true,async()=>{const q=(await op(s,'queues/'+guestQ)).data();if(q.lastIssuedNumber!==3||q.waitingCount!==0||q.completedCount!==1||q.processingTokenId!==null)throw new Error('Guest queue counts inconsistent');});
  const mixedQ='orgA~serviceGuest~mixed';
  await env.withSecurityRulesDisabled(async ctx=>{await put(ctx.firestore(),'queues/'+mixedQ,{...queueFixture(mixedQ),serviceId:'serviceGuest',processingTokenId:null});});
  await check('9 mixed queue customer issues online token',true,()=>atomicIssue(a,'alice',mixedQ,'carA',tid(105),{serviceId:'serviceGuest'}));
  await check('9 mixed queue staff issues guest token',true,()=>walkIn(s,tid(106),{},'all',mixedQ));
  await check('9 mixed sequence and registered lock remain correct',true,async()=>{const q=(await op(s,'queues/'+mixedQ)).data();const registered=(await op(a,'tokens/'+tid(105))).data();const visitor=(await op(s,'tokens/'+tid(106))).data();const lock=(await op(a,'queues/'+mixedQ+'/active_tokens/alice')).data();if(q.lastIssuedNumber!==2||q.waitingCount!==2||registered.sequenceNumber!==1||visitor.sequenceNumber!==2||lock.tokenId!==tid(105))throw Error('Mixed queue linkage incorrect');});
  // Phase 10A bay catalog tests. No new queue transitions in this increment.
  const bayId=tid(201), bayPath='counters/'+bayId;
  const bayData=(over={})=>({counterId:bayId,organizationId:'orgA',serviceId:'serviceGuest',counterName:'Bay 1',counterType:'SERVICE_BAY',assignedStaffId:'staff',currentTokenId:null,status:'AVAILABLE',supportedVehicleTypes:['CAR'],isActive:true,updatedAt:serverTimestamp(),...over});
  await check('10A customer cannot create bay',false,()=>put(a,bayPath,bayData()));
  await check('10A staff cannot create bay',false,()=>put(s,bayPath,bayData()));
  await check('10A unverified admin cannot create bay',false,()=>put(unverified('admin'),bayPath,bayData()));
  await check('10A wrong organization denied',false,()=>put(admin,bayPath,bayData({organizationId:'orgB'})));
  await check('10A unsupported vehicle types denied',false,()=>put(admin,bayPath,bayData({supportedVehicleTypes:['SUV']})));
  await check('10A inactive staff assignment denied',false,()=>put(admin,bayPath,bayData({assignedStaffId:'inactiveStaff'})));
  await check('10A customer assignment denied',false,()=>put(admin,bayPath,bayData({assignedStaffId:'alice'})));
  await check('10A forged current token denied',false,()=>put(admin,bayPath,bayData({currentTokenId:'tokenA'})));
  await check('10A wrong status denied',false,()=>put(admin,bayPath,bayData({status:'BUSY'})));
  await check('10A arbitrary field denied',false,()=>put(admin,bayPath,bayData({secret:'x'})));
  await check('10A valid admin creation',true,()=>put(admin,bayPath,bayData()));
  await check('10A assigned staff can read bay',true,()=>op(s,bayPath));
  await check('10A customer cannot read bay',false,()=>op(a,bayPath));
  await check('10A staff cannot rename bay',false,()=>edit(s,bayPath,{counterName:'Other',updatedAt:serverTimestamp()}));
  await check('10A cannot change service',false,()=>edit(admin,bayPath,{serviceId:'serviceA',updatedAt:serverTimestamp()}));
  await check('10A cannot move organization',false,()=>edit(admin,bayPath,{organizationId:'orgB',updatedAt:serverTimestamp()}));
  await check('10A cannot forge active token',false,()=>edit(admin,bayPath,{currentTokenId:'tokenA',updatedAt:serverTimestamp()}));
  await check('10A admin renames bay',true,()=>edit(admin,bayPath,{counterName:'Inspection Bay',updatedAt:serverTimestamp()}));
  await check('10A admin clears assignment',true,()=>edit(admin,bayPath,{assignedStaffId:null,updatedAt:serverTimestamp()}));
  await check('10A admin restores assignment',true,()=>edit(admin,bayPath,{assignedStaffId:'staff',updatedAt:serverTimestamp()}));
  await check('10A admin deactivates idle bay',true,()=>edit(admin,bayPath,{isActive:false,status:'INACTIVE',updatedAt:serverTimestamp()}));
  await env.withSecurityRulesDisabled(async ctx=>{await edit(ctx.firestore(),'services/serviceGuest',{supportedVehicleTypes:['CAR','SUV']});});
  await check('10A stale bay compatibility rejects reactivation',false,()=>edit(admin,bayPath,{isActive:true,status:'AVAILABLE',updatedAt:serverTimestamp()}));
  await check('10A forged reactivation types denied',false,()=>edit(admin,bayPath,{isActive:true,status:'AVAILABLE',supportedVehicleTypes:['SUV'],updatedAt:serverTimestamp()}));
  await check('10A admin reactivates idle bay with synchronized compatibility',true,()=>edit(admin,bayPath,{isActive:true,status:'AVAILABLE',supportedVehicleTypes:['CAR','SUV'],updatedAt:serverTimestamp()}));
  await check('10A active bay cannot arbitrarily change compatibility',false,()=>edit(admin,bayPath,{supportedVehicleTypes:['SUV'],updatedAt:serverTimestamp()}));
  await env.withSecurityRulesDisabled(async ctx=>{await edit(ctx.firestore(),'services/serviceGuest',{supportedVehicleTypes:['CAR']});});
  await check('10A hard delete denied',false,()=>deleteDoc(doc(admin,bayPath)));
  await env.withSecurityRulesDisabled(async ctx=>{await edit(ctx.firestore(),bayPath,{currentTokenId:'tokenA',status:'BUSY'});});
  await check('10A busy bay cannot be deactivated',false,()=>edit(admin,bayPath,{isActive:false,status:'INACTIVE',updatedAt:serverTimestamp()}));
  await check('10A busy bay cannot be reassigned',false,()=>edit(admin,bayPath,{assignedStaffId:null,updatedAt:serverTimestamp()}));
  const scheduledBay=tid(202), scheduledBayPath='counters/'+scheduledBay;
  const slotForBay=n=>({...slot(n),slotId:scheduledBay+'~'+n,counterId:scheduledBay});
  const bookForBay=n=>({...booking(n),appointmentId:scheduledBay+'~'+n});
  const at1=futureHour+12*h, at2=at1+h;
  const pathForBay=n=>'scheduled_visits/'+scheduledBay+'~'+n;
  await check('10A creates appointment bay',true,()=>put(admin,scheduledBayPath,bayData({counterId:scheduledBay,serviceId:'serviceA'})));
  await check('10A publishes appointment in new bay',true,()=>put(admin,pathForBay(at1),slotForBay(at1)));
  await check('10A publishes second appointment slot',true,()=>put(admin,pathForBay(at2),slotForBay(at2)));
  await check('10A books visit before deactivation',true,()=>edit(a,pathForBay(at1),bookForBay(at1)));
  await check('10A deactivates bay with confirmed visit',true,()=>edit(admin,scheduledBayPath,{isActive:false,status:'INACTIVE',updatedAt:serverTimestamp()}));
  await check('10A inactive bay rejects new booking',false,()=>edit(b,pathForBay(at2),{...bookForBay(at2),userId:'bob',vehicleId:'carB'}));
  await check('10A existing confirmed visit remains readable',true,async()=>{const d=(await op(a,pathForBay(at1))).data();if(d.status!=='CONFIRMED'||d.userId!=='alice')throw Error('Existing booking changed');});
  await check('10A owner can still cancel confirmed visit',true,()=>edit(a,pathForBay(at1),release));
  await check('10A inactive bay rejects slot publication',false,()=>put(admin,pathForBay(at2+h),slotForBay(at2+h)));
  await check('10A reactivation restores booking eligibility',true,async()=>{await edit(admin,scheduledBayPath,{isActive:true,status:'AVAILABLE',updatedAt:serverTimestamp()});await edit(a,pathForBay(at2),bookForBay(at2));});
  // Parallel reservations on distinct bays; retain the 320 baseline cases.
  const bayOne=tid(210),bayTwo=tid(211);
  await check('Parallel admin creates bay one',true,()=>put(admin,'counters/'+bayOne,bayData({counterId:bayOne})));
  await check('Parallel admin creates bay two',true,()=>put(admin,'counters/'+bayTwo,bayData({counterId:bayTwo,counterName:'Bay 2'})));
  async function bayMove(db,id,state,bid,mode='all'){
    const qr=doc(db,'queues',mixedQ),tr=doc(db,'tokens',id),br=doc(db,'counters',bid),q=(await getDoc(qr)).data(),t=(await getDoc(tr)).data(),batch=writeBatch(db),now=serverTimestamp();
    const qn={processingTokenId:null,activeBayCount:q.activeBayCount??0,waitingCount:q.waitingCount,completedCount:q.completedCount,currentServingNumber:q.currentServingNumber,mutationTokenId:id,updatedAt:now};let field;
    if(state==='CALLED'){qn.activeBayCount++;qn.waitingCount--;field='calledAt';}
    else if(state==='SERVING'){qn.currentServingNumber=Math.max(q.currentServingNumber,t.sequenceNumber);field='serviceStartedAt';}
    else if(state==='COMPLETED'){qn.completedCount++;qn.activeBayCount--;field='completedAt';}
    else if(state==='NO_SHOW'){qn.activeBayCount--;field='cancelledAt';}
    if(mode==='badCount')qn.activeBayCount+=2;
    if(mode!=='noQueue')batch.update(qr,qn);
    if(mode!=='noToken')batch.update(tr,{status:state,[field]:now,...(state==='CALLED'?{counterId:bid}:{})});
    if(mode!=='noBay'&&state==='CALLED')batch.update(br,{status:'BUSY',currentTokenId:id,updatedAt:now});
    if(mode!=='noBay'&&['COMPLETED','NO_SHOW'].includes(state))batch.update(br,{status:'AVAILABLE',currentTokenId:null,updatedAt:now});
    if(t.source==='ONLINE'&&['COMPLETED','NO_SHOW'].includes(state)&&mode!=='noLock')batch.delete(doc(db,'queues',mixedQ,'active_tokens',t.userId));
    if(state==='COMPLETED'&&mode!=='noRecord')batch.set(doc(db,'service_records',id),{recordId:id,userId:t.userId,vehicleId:t.vehicleId,organizationId:t.organizationId,serviceId:t.serviceId,tokenId:id,appointmentId:null,staffId:db===admin?'admin':'staff',counterId:bid,serviceName:'Guest service',serviceNotes:'Parallel completion',odometerKm:null,startedAt:t.serviceStartedAt,completedAt:now,createdAt:now});
    return batch.commit();
  }
  await check('Parallel cross service bay denied',false,()=>bayMove(s,tid(105),'CALLED',scheduledBay));
  await env.withSecurityRulesDisabled(async ctx=>{await edit(ctx.firestore(),'counters/'+bayOne,{assignedStaffId:'anotherStaff'});});
  await check('Parallel other staff assignment denied',false,()=>bayMove(s,tid(105),'CALLED',bayOne));
  await env.withSecurityRulesDisabled(async ctx=>{await edit(ctx.firestore(),'counters/'+bayOne,{assignedStaffId:'staff',supportedVehicleTypes:['SUV']});});
  await check('Parallel incompatible bay denied',false,()=>bayMove(s,tid(105),'CALLED',bayOne));
  await env.withSecurityRulesDisabled(async ctx=>{await edit(ctx.firestore(),'counters/'+bayOne,{supportedVehicleTypes:['CAR'],isActive:false,status:'INACTIVE'});});
  await check('Parallel inactive bay denied',false,()=>bayMove(s,tid(105),'CALLED',bayOne));
  await env.withSecurityRulesDisabled(async ctx=>{await edit(ctx.firestore(),'counters/'+bayOne,{isActive:true,status:'AVAILABLE'});});
  await check('Parallel standalone occupancy denied',false,()=>edit(s,'counters/'+bayOne,{status:'BUSY',currentTokenId:tid(105),updatedAt:serverTimestamp()}));
  await check('Parallel call without bay write denied',false,()=>bayMove(s,tid(105),'CALLED',bayOne,'noBay'));
  await check('Parallel call without queue denied',false,()=>bayMove(s,tid(105),'CALLED',bayOne,'noQueue'));
  await check('Parallel call without token denied',false,()=>bayMove(s,tid(105),'CALLED',bayOne,'noToken'));
  await check('Parallel forged count denied',false,()=>bayMove(s,tid(105),'CALLED',bayOne,'badCount'));
  await check('Parallel registered token acquires first bay',true,()=>bayMove(s,tid(105),'CALLED',bayOne));
  await check('Parallel occupied bay rejects second token',false,()=>bayMove(s,tid(106),'CALLED',bayOne));
  await check('Parallel guest acquires second bay',true,()=>bayMove(s,tid(106),'CALLED',bayTwo));
  await check('Parallel two occupied bays recorded',true,async()=>{const q=(await op(s,'queues/'+mixedQ)).data();if(q.activeBayCount!==2||q.waitingCount!==0)throw Error('Parallel count mismatch');});
  await check('Parallel busy queue cannot close',false,()=>edit(s,'queues/'+mixedQ,{status:'CLOSED',closedAt:serverTimestamp(),updatedAt:serverTimestamp()}));
  await check('Parallel start guest',true,()=>bayMove(s,tid(106),'SERVING',bayTwo));
  await check('Parallel start registered',true,()=>bayMove(s,tid(105),'SERVING',bayOne));
  await check('Parallel start order does not regress last started',true,async()=>{const q=(await op(s,'queues/'+mixedQ)).data();if(q.currentServingNumber!==2)throw Error('Last started regressed');});
  await check('Parallel both tokens actually serving',true,async()=>{const first=(await op(s,'tokens/'+tid(105))).data();const second=(await op(s,'tokens/'+tid(106))).data();if(first.status!=='SERVING'||second.status!=='SERVING'||!first.serviceStartedAt||!second.serviceStartedAt)throw Error('Both starts must commit');});
  await check('Parallel mixed status and sequence mutation denied',false,()=>edit(s,'queues/'+mixedQ,{status:'PAUSED',lastIssuedNumber:99,updatedAt:serverTimestamp()}));
  await check('Parallel customer forged active bay count denied',false,()=>edit(a,'queues/'+mixedQ,{activeBayCount:0,updatedAt:serverTimestamp()}));
  await check('Parallel completion without record denied',false,()=>bayMove(s,tid(105),'COMPLETED',bayOne,'noRecord'));
  await check('Parallel completion without bay release denied',false,()=>bayMove(s,tid(105),'COMPLETED',bayOne,'noBay'));
  await check('Parallel completion without lock release denied',false,()=>bayMove(s,tid(105),'COMPLETED',bayOne,'noLock'));
  await check('Parallel registered completion releases first bay',true,()=>bayMove(s,tid(105),'COMPLETED',bayOne));
  await check('Parallel guest still owns second bay',true,async()=>{const q=(await op(s,'queues/'+mixedQ)).data();const b=(await op(s,'counters/'+bayTwo)).data();if(q.activeBayCount!==1||b.currentTokenId!==tid(106))throw Error('Other reservation changed');});
  await check('Parallel guest completion releases second bay',true,()=>bayMove(s,tid(106),'COMPLETED',bayTwo));
  await check('Parallel issue third guest after two completions',true,()=>walkIn(s,tid(107),{},'all',mixedQ));
  await check('Parallel call third guest into freed bay',true,()=>bayMove(s,tid(107),'CALLED',bayOne));
  await check('Parallel no-show releases bay',true,()=>bayMove(s,tid(107),'NO_SHOW',bayOne));
  await check('Parallel all bays available and counts consistent',true,async()=>{const q=(await op(s,'queues/'+mixedQ)).data();const one=(await op(s,'counters/'+bayOne)).data();const two=(await op(s,'counters/'+bayTwo)).data();if(q.activeBayCount!==0||q.waitingCount!==0||q.completedCount!==2||one.status!=='AVAILABLE'||two.status!=='AVAILABLE')throw Error('Release/count mismatch');});
  await check('Parallel queue closed after both completions',true,()=>edit(s,'queues/'+mixedQ,{status:'CLOSED',closedAt:serverTimestamp(),updatedAt:serverTimestamp()}));
  console.log(`\nRules test summary: ${passed} passed, ${failed} failed, ${passed+failed} total.`);
  if(failed) process.exitCode=1;
} finally {
  await env.cleanup();
}
