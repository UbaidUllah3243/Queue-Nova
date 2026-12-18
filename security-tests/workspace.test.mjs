// Integration check for the running demo. Add a unique test center and retire only that
// center at the end. Never replace a fixture, deploy rules, reset data or log tokens.
import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import { Timestamp, doc, getDocFromServer, getDocsFromServer, query, where,
  limit, collection, startAfter, onSnapshot, writeBatch, updateDoc } from 'firebase/firestore';
import { connect, login, rulesHash } from './local.mjs';

// Optional paced run lets one Android customer observe the same unmodified commits.
const pace = async () => {
  if (process.argv.includes('--observe-device')) await new Promise(resolve => setTimeout(resolve, 6500));
};
const env = await connect();
const org = 'test-' + randomUUID();
const root = 'organizations/' + org;
const client = uid => env.authenticatedContext(uid, {
  email_verified: true, email: uid + '@example.test'
}).firestore();
const read = (db, path) => getDocFromServer(doc(db, path)).then(row => row.data());
const scoped = (db, path) => query(collection(db, path), where('organizationId', '==', org), limit(50));
const denied = operation => assert.rejects(operation, error => error.code === 'permission-denied');
const command = async (user, action, fields, requestId = randomUUID()) => {
  const result = await fetch('http://127.0.0.1:8189/command', {
    method: 'POST', redirect: 'error', signal: AbortSignal.timeout(15000),
    headers: {Authorization: 'Bearer ' + user.idToken, 'Content-Type': 'application/json'},
    body: JSON.stringify({action, requestId, org, ...fields})
  });
  const body = await result.json();
  if (!result.ok) throw new Error(body.error);
  return body.result;
};

// All roles use the same local command transport. Only the observer reads use
// rules-test contexts. Pause before advancing so each revision is observable.
async function visitJourney(operator, admin, staff, sid, bay) {
  const driver = await login('c2'), agent = await login('s1'), owner = client('c2');
  const offer = start => command(agent, 'publish', {sid, bay, start});
  const when = Date.now() + 12 * 60000;
  const slot = await offer(when);
  const next = await offer(when + 3600000);
  const booking = {sid, slot, vehicle: 'vehicle-c2', offerRevision: 1};
  const first = await command(driver, 'book', booking);
  const watch = (db, record) => {
    const observed = new Map();
    const stop = onSnapshot(doc(db, 'visits/' + record), snap => {
      if (!snap.metadata.fromCache && !snap.metadata.hasPendingWrites && snap.exists()) {
        const row = snap.data();
        observed.set(row.revision, [row.status, row.slotId]);
      }
    });
    return {observed, stop};
  };
  async function follow(record, run) {
    const listeners = [owner, staff, admin].map(db => watch(db, record));
    try {
      await run(async (revision, expected, target = slot) => {
        for (let i = 0; i < 150 && !listeners.every(x => x.observed.has(revision)); i++)
          await new Promise(resolve => setTimeout(resolve, 100));
        for (const listener of listeners)
          assert.deepEqual(listener.observed.get(revision), [expected, target]);
      });
    } finally { listeners.forEach(x => x.stop()); }
  }
  await follow(first, async observe => {
    await observe(1, 'CONFIRMED');
    const change = {...booking, revision: 1, record: first, slot: next};
    assert.equal(await command(driver, 'reschedule', change), first);
    await observe(2, 'CONFIRMED', next);
    await assert.rejects(command(driver, 'cancelVisit', {sid, record: first, revision: 1}), /STALE/);
    await command(driver, 'cancelVisit', {sid, record: first, revision: 2});
    await observe(3, 'CANCELLED', next);
  });
  const record = await command(driver, 'book', {...booking, offerRevision: 3});
  await follow(record, async observe => {
    await observe(1, 'CONFIRMED');
    const code = await command(driver, 'pass', {sid, record, kind: 'A'});
    await observe(2, 'CONFIRMED');
    await command(agent, 'redeem', {sid, record, code, kind: 'A', revision: 2});
    await observe(3, 'CHECKED_IN');
    assert.ok((await read(admin, 'counters/' + bay)).occupancy);
    const receipt = randomUUID();
    for (let i = 0; i < 2; i++)
      assert.equal(await command(agent, 'finishVisit', {sid, record, revision: 3}, receipt), record);
    await observe(4, 'COMPLETED');
  });
  assert.equal((await read(admin, 'counters/' + bay)).occupancy, null);
  assert.equal((await getDocsFromServer(scoped(admin, 'service_records'))).size, 2);
  const events = await getDocsFromServer(query(collection(owner, 'notifications'),
    where('userId', '==', 'c2'), where('organizationId', '==', org), limit(50)));
  const types = new Set();
  for (const event of events.docs) {
    const n = event.data();
    assert.equal(n.eventId, event.id);
    assert.equal(n.recordId, n.referenceId);
    assert.equal(n.userId, 'c2');
    const item = await read(owner, (n.recordType === 'VISIT' ? 'visits/' : 'tokens/') + n.referenceId);
    assert.equal(item.organizationId, org);
    assert.equal(item.userId, 'c2');
    types.add(n.type);
  }
  for (const type of ['CONFIRMED','RESCHEDULED','CANCELLED','CHECKED_IN','COMPLETED'])
    assert.ok(types.has(type), type);
  console.log('PASS three visit listeners, move, stale rejection, cancel, rebook, check-in, release, replay and',
    events.size, 'verified event links');
}

async function queueJourney(operator, admin, staff, sid, bay) {
  const driver = await login('c2'), agent = await login('s1');
  const queue = await command(operator, 'open', {sid});
  const scope = {queue, sid};
  const guest = n => command(operator, 'guest', {...scope, type: 'CAR', plate: 'QA-' + n});
  const cancel = record => command(operator, 'cancelToken', {...scope, record, revision: 1});
  const call = record => command(agent, 'call', {...scope, record, revision: 1, bay});
  const first = await guest(11), second = await guest(12), third = await guest(13);
  const record = await command(driver, 'join', {...scope, vehicle: 'vehicle-c2'});
  const fifth = await guest(15);
  const rank = () => command(driver, 'position', {record});
  assert.equal(await rank(), '3');
  await pace();
  await assert.rejects(guest(16), /CONFLICT/);
  await cancel(second);
  await cancel(fifth);
  assert.equal(await rank(), '2');
  await pace();
  await call(first);
  assert.equal(await rank(), '1');
  await pace();
  await command(agent, 'noShowToken', {...scope, record: first, revision: 2});
  await cancel(third);
  assert.equal(await rank(), '0');
  await pace();
  await call(record);
  await assert.rejects(rank(), /CONFLICT/);
  console.log('PASS ranks 3, 2, 1, 0, capacity, cancellation gaps, no-show and head transfer');

  const seen = [client('c2'), staff, admin].map(db => {
    const revisions = new Map();
    const stop = onSnapshot(doc(db, 'tokens/' + record), {includeMetadataChanges: true}, snap => {
      if (!snap.metadata.isFromCache && !snap.metadata.hasPendingWrites) {
        const token = snap.data();
        revisions.set(token.revision, token.arrivedAt && token.status === 'CALLED' ? 'ARRIVED' : token.status);
      }
    });
    return {stop, revisions};
  });
  const observe = async (revision, expected) => {
    for (let i = 0; i < 150 && !seen.every(x => x.revisions.has(revision)); i++)
      await new Promise(resolve => setTimeout(resolve, 100));
    for (const listener of seen) assert.equal(listener.revisions.get(revision), expected);
  };
  try {
    await observe(2, 'CALLED');
    await pace();
    const code = await command(driver, 'pass', {record, kind: 'T'});
    await observe(3, 'CALLED');
    await command(agent, 'redeem', {...scope, record, code, kind: 'T', revision: 3});
    await observe(4, 'ARRIVED');
    await pace();
    await command(agent, 'start', {...scope, record, revision: 4});
    await observe(5, 'SERVING');
    await pace();
    const receipt = randomUUID();
    const finish = () => command(agent, 'finishToken', {...scope, record, revision: 5}, receipt);
    assert.equal(await finish(), record);
    assert.equal(await finish(), record);
    await observe(6, 'COMPLETED');
    await pace();
  } finally {
    for (const listener of seen) listener.stop();
  }
  const q = await read(admin, 'queues/' + queue);
  assert.deepEqual([q.lastIssuedNumber, q.completedCount, q.waitingCount, q.activeBayCount], [5,1,0,0]);
  const rows = await getDocsFromServer(scoped(admin, 'tokens'));
  assert.deepEqual(rows.docs.map(row => row.data().status).sort(),
    ['CANCELLED','CANCELLED','CANCELLED','COMPLETED','NO_SHOW']);
  assert.equal((await getDocsFromServer(scoped(admin, 'service_records'))).size, 1);
  assert.equal((await read(admin, 'counters/' + bay)).occupancy, null);
  await command(operator, 'queueState', {...scope, revision: q.revision, next: 'CLOSED'});
  console.log('PASS three independent listeners at revisions 2 through 6, five-token ledger and completion replay');
}

try {
  const admin = client('admina'), staff = client('s1'), customer = client('c1');
  const operator = await login('admina');
  assert.equal(operator.localId, 'admina');
  await env.withSecurityRulesDisabled(async bootstrap => {
    const db = bootstrap.firestore();
    assert.equal((await read(db, 'fixtureRuns/phase1')).rulesHash, rulesHash());
    assert.equal(await read(db, root), undefined);
    const batch = writeBatch(db);
    const at = Timestamp.now();
    const put = (path, fields) => batch.set(doc(db, path),
      {schemaVersion: 2, revision: 1, createdAt: at, updatedAt: at, ...fields});
    put(root, {organizationId: org, industry: 'AUTOMOTIVE', timeZone: 'Asia/Karachi',
      name: 'Test center', address: 'Test road', isActive: true});
    put(root + '/policies/current', {timeZone: 'Asia/Karachi', earlyMinutes: 30, lateMinutes: 15, policyVersion: 1});
    put(root + '/memberships/admina', {organizationId: org, userId: 'admina', role: 'ADMIN', isActive: true});
    for (let i = 0; i < 53; i++) {
      const feedbackId = org + '-' + i;
      put('feedback/' + feedbackId, {organizationId: org, feedbackId, userId: 'c2', rating: 4, comment: 'Fixture'});
    }
    for (let i = 0; i < 107; i++) {
      const serviceId = org + '-' + i;
      put('services/' + serviceId, {organizationId: org, serviceId, name: 'Test catalog ' + i,
        isActive: i !== 106, supportedVehicleTypes: ['CAR'], priceMinorUnits: i * 100, currency: 'PKR',
        supportsAppointments: false, supportsWalkIns: false, estimatedDurationMinutes: 30});
    }
    await batch.commit();
    try {
      const catalog = query(scoped(customer, 'services'), where('isActive', '==', true));
      const page = await getDocsFromServer(catalog);
      const cursor = page.docs.at(-1);
      await updateDoc(doc(db, 'services/' + cursor.id), {isActive: false});
      const middle = await getDocsFromServer(query(catalog, startAfter(cursor)));
      const end = await getDocsFromServer(query(catalog, startAfter(middle.docs.at(-1))));
      assert.deepEqual([page.size, middle.size, end.size], [50, 50, 6]);
      const ids = new Set([...page.docs, ...middle.docs, ...end.docs].map(row => row.id));
      assert.equal(ids.size, 106);
      assert.ok(!ids.has(org + '-106'));
      await denied(read(customer, 'services/' + cursor.id));
      console.log('PASS 106 active catalog IDs across three pages with retired cursor and inactive exclusion');
      const center = {name: 'Updated test center', address: 'Service road', contact: '', description: '', revision: 1};
      await command(operator, 'center', center);
      assert.equal((await read(customer, root)).name, center.name);
      await assert.rejects(command(operator, 'center', center), /STALE/);
      const service = {name: 'Inspection', category: 'Care', description: '', price: 80000, duration: 30,
        capacity: 5, types: ['CAR'], walk: false, book: true, active: true};
      const key = randomUUID();
      const sid = await command(operator, 'service', service, key);
      assert.equal(await command(operator, 'service', service, key), sid);
      const change = {...service, record: sid, price: 90000, book: false, walk: true, revision: 1};
      await command(operator, 'service', change);
      const updated = await read(customer, 'services/' + sid);
      assert.equal(updated.priceMinorUnits, 90000);
      assert.equal(updated.supportsAppointments, false);
      assert.equal(updated.supportsWalkIns, true);
      await assert.rejects(command(operator, 'service', change), /STALE/);
      console.log('PASS center and service readback, flags, stale revisions and replay');

      await command(operator, 'membership', {record: 's1', revision: 0, active: true, services: [sid]});
      const bay = {name: 'Inspection lane', sid, staff: 's1', active: true};
      const record = await command(operator, 'bay', bay);
      assert.equal((await read(staff, 'counters/' + record)).assignedStaffId, 's1');
      await denied(read(customer, 'counters/' + record));
      await queueJourney(operator, admin, staff, sid, record);
      await command(operator, 'service', {...change, revision: 2, book: true});
      await visitJourney(operator, admin, staff, sid, record);
      const bayRevision = (await read(admin, 'counters/' + record)).revision;
      await command(operator, 'bay', {...bay, record, revision: bayRevision, active: false});
      assert.equal((await read(admin, 'counters/' + record)).status, 'INACTIVE');
      await command(operator, 'membership', {record: 's1', revision: 1, active: false, services: []});
      await denied(read(staff, 'counters/' + record));
      await command(operator, 'service', {...change, revision: 3, active: false});
      await denied(read(customer, 'services/' + sid));
      assert.equal((await read(admin, 'services/' + sid)).isActive, false);
      console.log('PASS linked staff, scoped bay edits, suspension and service retirement');

      const first = await getDocsFromServer(scoped(admin, 'feedback'));
      const second = await getDocsFromServer(query(scoped(admin, 'feedback'), startAfter(first.docs.at(-1))));
      assert.equal(first.size, 50);
      assert.equal(second.size, 3);
      assert.equal(new Set([...first.docs, ...second.docs].map(row => row.id)).size, 53);
      await denied(getDocsFromServer(scoped(staff, 'feedback')));
      await denied(getDocsFromServer(scoped(client('adminb'), 'feedback')));
      const audit = await getDocsFromServer(scoped(admin, 'audit_logs'));
      assert.equal(audit.size, 9);
      await denied(getDocsFromServer(scoped(staff, 'audit_logs')));
      console.log('PASS 53 distinct reviews, nine audited changes, foreign and Staff denials');
    } finally {
      await updateDoc(doc(db, root), {isActive: false, updatedAt: Timestamp.now()});
    }
    await denied(getDocsFromServer(scoped(admin, 'audit_logs')));
    console.log('PASS revoked export authorization query');
  });
} finally { await env.cleanup(); }
