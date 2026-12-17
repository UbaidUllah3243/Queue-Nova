import {allow,valid,requireThat,id,category,plate,text,ms} from './store.mjs';
import {version} from './workflows.mjs';

function checkEdit(old,a) {
  if(!old) {requireThat(!a.updated&&!a.revision,'STALE');return;}
  if(a.updated)requireThat(ms(old.updatedAt)===a.updated,'STALE');
  else version(old,a);
}
function flag(x) {valid(typeof x==='boolean');return x;}
function number(x,min,max) {valid(Number.isSafeInteger(x)&&min<=x&&x<=max);return x;}

export async function configuration(u,a,newId) {
  const action=a.action;
  if(action==='vehicle'||action==='archive') {
    allow(await u.actor()==='CUSTOMER');
    const key=id(a.record),path='vehicles/'+key,old=await u.read(path,false);
    allow(!old||old.userId===u.uid);
    checkEdit(old,a);
    if(action==='archive') {
      requireThat(old&&old.isActive!==a.active);
      await u.idle('vehicle',key);
      u.put(path,{...old,isActive:flag(a.active)});
    } else {
      requireThat(!old||old.isActive);
      const type=category(a.type);
      if(old&&type!==old.vehicleType)await u.idle('vehicle',key);
      valid(['PETROL','DIESEL','HYBRID','ELECTRIC','CNG','OTHER'].includes(a.fuel));
      u.put(path,{...old,vehicleId:key,userId:u.uid,manufacturer:text(a.make,1,80),model:text(a.model,1,80),
        vehicleType:type,registrationNumber:plate(a.plate),normalizedRegistration:plate(a.plate),
        fuelType:a.fuel,color:text(a.color??'',0,50),isActive:true,
        manufacturingYear:number(a.year,1900,new Date(u.now).getUTCFullYear()+1)});
    }
    return key;
  }
  const org=id(a.org);
  allow(await u.actor(org)==='ADMIN');
  let path,key=a.record?id(a.record):newId;
  if(action==='center')key=org;
  switch(action) {
    case 'center': {
      path='organizations/'+org;
      const old=await u.read(path);
      checkEdit(old,a);
      const contact=text(a.contact,0,32);
      valid(!contact||/^[+]?[0-9][0-9 -]{5,29}[0-9]$/.test(contact));
      u.put(path,{...old,name:text(a.name,2,100),address:text(a.address,2,300),contactNumber:contact,
        description:text(a.description,0,1000)});
      break;
    }
    case 'service': {
      path='services/'+key;
      const old=await u.read(path,false);
      allow(!a.record||old?.organizationId===org);
      checkEdit(old,a);
      if(old){await u.idle('service',key);await u.retireOffers(key);}
      valid(Array.isArray(a.types)&&a.types.length>0&&a.types.length<=6);
      const types=a.types.map(category);
      valid(new Set(types).size===types.length&&(!a.active||a.walk||a.book));
      u.put(path,{...old,organizationId:org,serviceId:key,name:text(a.name,2,100),category:text(a.category,2,80),
        description:text(a.description,0,1000),priceMinorUnits:number(a.price,0,100000000),currencyCode:'PKR',
        estimatedDurationMinutes:number(a.duration,5,480),maximumDailyTokens:number(a.capacity,1,1000),
        supportedVehicleTypes:types,supportsWalkIns:flag(a.walk),supportsAppointments:flag(a.book),isActive:flag(a.active)});
      break;
    }
    case 'bay': {
      path='counters/'+key;
      const old=await u.read(path,false),s=await u.read('services/'+id(a.sid));
      allow(s.organizationId===org&&(!a.record||(old?.organizationId===org&&old.serviceId===a.sid)));
      checkEdit(old,a);
      requireThat(!old?.occupancy&&!old?.currentTokenId&&(!a.active||s.isActive));
      await u.idle('bay',key);
      if(old&&!a.active)await u.retireOffers(a.sid,key);
      if(a.staff) {
        const member=await u.read('organizations/'+org+'/memberships/'+id(a.staff));
        const user=await u.read('users/'+a.staff);
        allow(member.isActive&&member.role==='STAFF'&&member.assignedServiceIds.includes(a.sid)&&
          user.role==='STAFF'&&user.accountStatus==='ACTIVE');
      }
      u.put(path,{...old,organizationId:org,counterId:key,serviceId:a.sid,counterType:'SERVICE_BAY',
        counterName:text(a.name,1,80),assignedStaffId:a.staff||null,isActive:flag(a.active),currentTokenId:null,
        occupancy:null,status:a.active?'AVAILABLE':'INACTIVE',supportedVehicleTypes:s.supportedVehicleTypes});
      break;
    }
    case 'membership': {
      // Global account status/privilege changes require a different authority.
      path='organizations/'+org+'/memberships/'+id(a.record);
      const old=await u.read(path,false);
      const profile=await u.read('users/'+a.record,false);
      allow(profile?.uid===a.record&&profile.role==='STAFF'&&a.record!==u.uid);
      if(a.active)allow(profile.accountStatus==='ACTIVE');
      if(old) {
        allow(old.userId===a.record&&old.organizationId===org&&old.role==='STAFF');
        version(old,a);
      } else requireThat(a.revision===0,'STALE');
      await u.idle('staff',a.record);
      valid(Array.isArray(a.services)&&a.services.length<=50&&new Set(a.services).size===a.services.length);
      for(const sid of a.services) {
        const service=await u.read('services/'+id(sid));
        allow(service.organizationId===org&&service.serviceId===sid);
        requireThat(service.isActive||old?.assignedServiceIds?.includes(sid),'INACTIVE');
      }
      u.put(path,{...old,userId:a.record,organizationId:org,role:'STAFF',
        isActive:flag(a.active),assignedServiceIds:a.services});
      break;
    }
    case 'repair': {
      path='counters/'+id(a.record);
      const bay=await u.read(path);
      allow(bay.organizationId===org);
      version(bay,a);
      requireThat(bay.currentTokenId&&!bay.occupancy&&bay.status==='BUSY');
      await u.idle('bay',a.record);
      requireThat(!await u.read('tokens/'+id(bay.currentTokenId),false));
      text(a.reason,4,240);
      u.put(path,{...bay,currentTokenId:null,status:'AVAILABLE'});
      break;
    }
    case 'block': {
      path='availability/'+id(a.record);
      const slot=await u.read(path);
      allow(slot.organizationId===org&&(!a.sid||a.sid===slot.serviceId));
      version(slot,a);
      requireThat(ms(slot.startTime)>u.now&&slot.status===(flag(a.block)?'AVAILABLE':'BLOCKED'));
      u.put(path,{...slot,status:a.block?'BLOCKED':'AVAILABLE'});
      break;
    }
    default:valid(false);
  }
  u.put('audit_logs/'+u.key,{logId:u.key,organizationId:org,performedBy:u.uid,action,
    entityType:action,entityId:key,reason:action==='repair'?a.reason:''});
  return key;
}
