// Optional AVD regression. Run after Install with no other instrumentation active.
// Only newly generated fictional records are written, never an existing operator.
import assert from 'node:assert/strict';
import { execFile } from 'node:child_process';
import { promisify } from 'node:util';
import { randomBytes } from 'node:crypto';
import { doc, writeBatch } from 'firebase/firestore';
import { connect, auth } from './local.mjs';

const adb = (...args) => promisify(execFile)('adb', ['-s', 'emulator-5554', ...args], {timeout: 120000})
  .then(result => result.stdout.trim());
const shell = (...args) => adb('shell', ...args);
assert.equal(await shell('getprop', 'ro.product.model'), 'sdk_gphone16k_x86_64');
assert.equal(await shell('getprop', 'sys.boot_completed'), '1');
const env = await connect();
const uid = 'hold' + randomBytes(8).toString('hex');
const pickerVisible = async () => /mCurrentFocus=.*\.documentsui\//.test(await shell('dumpsys','window'));
let created = false;
const change = active => env.withSecurityRulesDisabled(async context => {
  const db = context.firestore();
  const data = writeBatch(db);
  const center = 'organizations/' + uid;
  data.set(doc(db, 'users/' + uid), {uid, role:'ADMIN', fullName:'Temporary operator',
    email:uid+'@example.test', phoneNumber:'', profileImageUrl:'', accountStatus:active?'ACTIVE':'SUSPENDED'});
  data.set(doc(db, center), {organizationId:uid, industry:'AUTOMOTIVE', category:'Service',
    name:'Temporary center', address:'Demo', description:'Isolated test', logoUrl:'',
    contactNumber:'', timeZone:'Asia/Karachi', isActive:active});
  data.set(doc(db, center+'/memberships/'+uid), {userId:uid, organizationId:uid,
    role:'ADMIN', isActive:active, assignedServiceIds:[]});
  await data.commit();
});
try {
  const account = await auth('signUp', {localId:uid, email:uid+'@example.test',
    password:'Local-only-42!', emailVerified:true}, true);
  assert.equal(account.localId, uid);
  await change(true);
  created = true;
  let finished = false;
  assert.equal(await pickerVisible(), false, 'Close any existing picker first');
  const test = shell('am','instrument','-w','-e','evidence','yes','-e','revokedAdmin',uid,
    '-e','class','com.ubaid.queuepilot.WorkspaceTest#administrator',
    'com.ubaid.queuepilot.local.test/androidx.test.runner.AndroidJUnitRunner')
    .finally(() => { finished = true; });
  for (let i = 0; i < 90 && !finished; i++) {
    await new Promise(resolve => setTimeout(resolve, 500));
    if (!await pickerVisible() || finished) continue;
    await change(false);
    created = false;
    console.log('Temporary account suspended while picker active');
    await new Promise(resolve => setTimeout(resolve, 1700));
    assert.ok(!finished && await pickerVisible(), 'Picker closed before cancellation');
    await shell('input','keyevent','KEYCODE_BACK');
    break;
  }
  const result = await test;
  console.log(result.split('\n').filter(line => /Error in|AssertionError|WorkspaceTest.java|OK \(|Time:|Tests run/.test(line)).join('\n'));
  assert.equal(created, false, 'Picker never opened');
  assert.ok(/OK \(1 test\)/.test(result), 'Review Android assertion above');
} finally {
  try { if (created) await change(false); } finally { await env.cleanup(); }
}
