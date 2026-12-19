// Optional AVD workload after Install. Only a new synthetic center is populated.
// Retire its rows even after assertion failures. Keep the interactive fixture intact.
import assert from 'node:assert/strict';
import { execFile } from 'node:child_process';
import { promisify } from 'node:util';
import { randomBytes } from 'node:crypto';
import { doc, writeBatch } from 'firebase/firestore';
import { connect, auth } from './local.mjs';

const shell = (...args) => promisify(execFile)('adb', ['-s', 'emulator-5554', 'shell', ...args],
  {timeout: 240000}).then(result => result.stdout.trim());
assert.equal(await shell('getprop', 'ro.product.model'), 'sdk_gphone16k_x86_64');
assert.equal(await shell('getprop', 'sys.boot_completed'), '1');
const scanner = process.argv.includes('--scanner');
const capturing = async () => /mCurrentFocus=.*com\.ubaid\.queuepilot\.local\/.*CaptureActivity/.test(
  await shell('dumpsys','window'));
const env = await connect();
const uid = '0load'+randomBytes(8).toString('hex');
const service = n => uid + '_' + String(n).padStart(3, '0');
const fixture = isActive => env.withSecurityRulesDisabled(async context => {
  const db = context.firestore(), batch = writeBatch(db);
  const put = (path, row) => batch.set(doc(db, path), row);
  const org = {organizationId:uid, isActive};
  put('organizations/'+uid, {...org, industry:'AUTOMOTIVE', category:'Service', name:uid,
    address:'Fictional center', description:'Paging test', timeZone:'Asia/Karachi'});
  put('users/'+uid, {uid, role:'STAFF', fullName:'Catalog tester', email:uid+'@example.test',
    phoneNumber:'', profileImageUrl:'', accountStatus:isActive?'ACTIVE':'SUSPENDED'});
  put('organizations/'+uid+'/memberships/'+uid, {...org, userId:uid, role:'STAFF',
    assignedServiceIds:[service(0),service(1)]});
  for (let i = 0; i < (scanner ? 3 : 252); i++) {
    put('services/'+service(i), {...org, serviceId:service(i), name:'Detail '+String(i).padStart(3,'0'),
      category:'Detail', description:'Synthetic workload', supportedVehicleTypes:['CAR'],
      estimatedDurationMinutes:45, maximumDailyTokens:100, priceMinorUnits:150000,
      currencyCode:'PKR', supportsAppointments:true, supportsWalkIns:true, isActive:isActive && i < 251});
  }
  ['First assigned bay','Second assigned bay','Unassigned service bay'].forEach((counterName,i) => {
    const counterId = uid+'bay'+i;
    put('counters/'+counterId, {...org, serviceId:service(i), counterId, counterName,
      assignedStaffId:i < 2 ? uid:null, counterType:'SERVICE_BAY', supportedVehicleTypes:['CAR'],
      currentTokenId:null, occupancy:null, status:'AVAILABLE'});
  });
  await batch.commit();
});
try {
  const account = await auth('signUp', {localId:uid, email:uid+'@example.test',
    password:'Local-only-42!', emailVerified:true}, true);
  assert.equal(account.localId, uid);
  await fixture(true);
  try {
    const test='com.ubaid.queuepilot.WorkspaceTest#';
    const methods = scanner ? test+'staff' : test+'customer,'+test+'staff';
    let finished = false;
    const run = shell('am','instrument','-w','-e','evidence','yes','-e','frames','yes',
      '-e','catalogCenter',uid,'-e','suspendScan',scanner?'yes':'no','-e','class',methods,
      'com.ubaid.queuepilot.local.test/androidx.test.runner.AndroidJUnitRunner')
      .finally(() => { finished = true; });
    if (scanner) {
      for (let i = 0; i < 90 && !finished; i++) {
        await new Promise(resolve => setTimeout(resolve, 500));
        if (!await capturing() || finished) continue;
        await fixture(false);
        console.log('Temporary Staff scope revoked while scanner active');
        if (!finished && await capturing()) await shell('input','keyevent','KEYCODE_BACK');
        break;
      }
    }
    const result = await run;
    console.log(result.split('\n').filter(line => /Error in|AssertionError|Exception|WorkspaceTest.java|OK \(|Time:|Tests run/.test(line)).join('\n'));
    assert.ok(result.includes(scanner ? 'OK (1 test)' : 'OK (2 tests)'), 'Review Android cases above');
  } finally {
    await fixture(false);
    console.log('Temporary services, account and center retired');
  }
} finally { await env.cleanup(); }
