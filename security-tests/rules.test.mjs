// Development-only tests. Never connect to a real Firebase project.
import { readFileSync } from 'node:fs';
import { initializeTestEnvironment, assertSucceeds, assertFails } from '@firebase/rules-unit-testing';
import { doc, collection, getDoc, getDocs, setDoc, updateDoc, deleteDoc,
  query, where, orderBy, limit, serverTimestamp, Timestamp, runTransaction } from 'firebase/firestore';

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
  await check('Token issuance still locked',false,()=>put(a,'tokens/newToken',token('newToken','alice')));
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
  console.log(`\nRules test summary: ${passed} passed, ${failed} failed, ${passed+failed} total.`);
  if(failed) process.exitCode=1;
} finally {
  await env.cleanup();
}
