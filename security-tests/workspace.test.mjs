// Integration check for the running demo. Add a unique test center and retire only that
// center at the end. Never replace a fixture, deploy rules, reset data or log tokens.
import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import { Timestamp, doc, getDocFromServer, getDocsFromServer, query, where,
  limit, collection, startAfter, writeBatch, updateDoc } from 'firebase/firestore';
import { connect, login, rulesHash } from './local.mjs';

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
    await batch.commit();
    try {
      const center = {name: 'Updated test center', address: 'Service road', contact: '', description: '', revision: 1};
      await command(operator, 'center', center);
      assert.equal((await read(customer, root)).name, center.name);
      await assert.rejects(command(operator, 'center', center), /STALE/);
      const service = {name: 'Inspection', category: 'Care', description: '', price: 80000, duration: 30,
        capacity: 10, types: ['CAR'], walk: true, book: false, active: true};
      const key = randomUUID();
      const sid = await command(operator, 'service', service, key);
      assert.equal(await command(operator, 'service', service, key), sid);
      const change = {...service, record: sid, price: 90000, book: true, walk: false, revision: 1};
      await command(operator, 'service', change);
      const updated = await read(customer, 'services/' + sid);
      assert.equal(updated.priceMinorUnits, 90000);
      assert.equal(updated.supportsAppointments, true);
      assert.equal(updated.supportsWalkIns, false);
      await assert.rejects(command(operator, 'service', change), /STALE/);
      console.log('PASS center and service readback, flags, stale revisions and replay');

      await command(operator, 'membership', {record: 's1', revision: 0, active: true, services: [sid]});
      const bay = {name: 'Inspection lane', sid, staff: 's1', active: true};
      const record = await command(operator, 'bay', bay);
      assert.equal((await read(staff, 'counters/' + record)).assignedStaffId, 's1');
      await denied(read(customer, 'counters/' + record));
      await command(operator, 'bay', {...bay, record, revision: 1, active: false});
      assert.equal((await read(admin, 'counters/' + record)).status, 'INACTIVE');
      await command(operator, 'membership', {record: 's1', revision: 1, active: false, services: []});
      await denied(read(staff, 'counters/' + record));
      await command(operator, 'service', {...change, revision: 2, active: false});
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
      assert.equal(audit.size, 8);
      await denied(getDocsFromServer(scoped(staff, 'audit_logs')));
      console.log('PASS 53 distinct reviews, eight audited changes, foreign and Staff denials');
    } finally {
      await updateDoc(doc(db, root), {isActive: false, updatedAt: Timestamp.now()});
    }
    await denied(getDocsFromServer(scoped(admin, 'audit_logs')));
    console.log('PASS revoked export authorization query');
  });
} finally { await env.cleanup(); }
