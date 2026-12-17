// Non-mutating preflight for an already seeded development session.
import {connect,login,rulesHash} from './local.mjs';
import {assertFails,assertSucceeds} from '@firebase/rules-unit-testing';
import {doc,getDocFromServer} from 'firebase/firestore';
import assert from 'node:assert/strict';
const env=await connect();
try {
  await env.withSecurityRulesDisabled(async ctx=>{
    const marker=await ctx.firestore().doc('fixtureRuns/phase1').get();
    assert.equal(marker.data()?.rulesHash,rulesHash(),'Use a fresh seeded suite with matching rules.');
  });
  const session=await login('c1');
  assert.equal(session.localId,'c1');
  const db=env.authenticatedContext('c1',{email_verified:true,email:'c1@example.test'}).firestore();
  const own=await assertSucceeds(getDocFromServer(doc(db,'vehicles/vehicle-c1')));
  assert.equal(own.data()?.userId,'c1');
  await assertFails(getDocFromServer(doc(db,'vehicles/vehicle-c2')));
  await assertFails(getDocFromServer(doc(db,'operations/private')));
  const denied=await fetch('http://127.0.0.1:8189/command',{method:'POST',body:'{}',redirect:'error',
    signal:AbortSignal.timeout(5000)});
  assert.equal(denied.status,409);
  assert.equal((await denied.json()).error,'NOT_AUTHENTICATED');
  console.log('Ready: seeded demo, owner read, private denials, unauthenticated command rejected.');
}finally{await env.cleanup();}
