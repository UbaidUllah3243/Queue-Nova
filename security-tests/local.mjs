// Loopback-only test support. Never load cloud credentials or accept a host override.
import { initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { getDocFromServer, doc } from 'firebase/firestore';
import { readFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
export const projectId = 'demo-queuenova';
export const authHost = 'http://127.0.0.1:9299';
export const digest = x => createHash('sha256').update(x).digest('hex');
export const rulesHash = () => digest(readFileSync(new URL('../firestore.rules',import.meta.url)));
export async function connect() {
  for (const [key,value] of Object.entries({GCLOUD_PROJECT:projectId,GOOGLE_CLOUD_PROJECT:projectId,
      FIREBASE_AUTH_EMULATOR_HOST:'127.0.0.1:9299',FIRESTORE_EMULATOR_HOST:'127.0.0.1:8085'})) {
    if (process.env[key] && process.env[key] !== value) throw Error('Unsafe '+key);
  }
  const hub = await fetch('http://127.0.0.1:4405/emulators',{redirect:'error'}).then(r=>r.json());
  if (hub.auth?.port !== 9299 || hub.firestore?.port !== 8085) throw Error('Wrong emulator ports');
  const env = await initializeTestEnvironment({projectId,firestore:{host:'127.0.0.1',port:8085}});
  try {
    await getDocFromServer(doc(env.unauthenticatedContext().firestore(),'users','private-probe'));
    throw Error('Refusing permissive emulator');
  } catch (e) { if (e.code !== 'permission-denied') throw e; }
  return env;
}
export async function auth(method, data, seed=false) {
  const res = await fetch(authHost+'/identitytoolkit.googleapis.com/v1/accounts:'+method+'?key=demo-queuenova',{
    method:'POST',redirect:'error',signal:AbortSignal.timeout(5000),
    headers:{'Content-Type':'application/json',...(seed?{Authorization:'Bearer owner'}:{})},body:JSON.stringify(data)});
  const body = await res.json();
  if (!res.ok) throw Error(body.error?.message?.split(' ')[0] || 'Auth emulator rejected request');
  return body;
}
export const login = id => auth('signInWithPassword',{email:id+'@example.test',password:'Local-only-42!',returnSecureToken:true});
