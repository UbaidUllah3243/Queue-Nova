import {readFileSync,readdirSync} from 'node:fs';
import assert from 'node:assert/strict';
const read=path=>readFileSync(new URL('../'+path,import.meta.url),'utf8');
const config=JSON.parse(read('firebase.test.json'));
const rules=read(config.firestore.rules);
let count=0;
function check(ok,title){assert.ok(ok,title);console.log('PASS',++count,title);}
check(config.firestore.rules==='firestore.rules'&&config.firestore.indexes==='firestore.indexes.json','v2 rules and index paths');
check(Object.entries(config.emulators).every(([,v])=>typeof v!=='object'||v.host==='127.0.0.1'),'loopback bindings');
check(config.emulators.auth.port===9299&&config.emulators.firestore.port===8085,'fixed ports');
check(!/allow [^;]*: if true/.test(rules)&&rules.includes('allow read, write: if false;'),'deny by default');
check((rules.match(/allow (create|update|delete|write):/g)||[]).length===3,'only profile and notification client mutations');
const dir='app/src/main/java/com/ubaid/queuepilot/';
const files=readdirSync(new URL('../'+dir,import.meta.url),{recursive:true}).filter(x=>x.endsWith('.java'));
const code=files.map(p=>[p,read(dir+p.replaceAll('\\','/'))]);
check(code.every(([p,t])=>!t.includes('scheduled_visits')&&!t.includes('resolvePass(')),'retired mutable slots and lookup');
check(code.every(([p,t])=>!t.includes('runTransaction(')||/(User|Notification)Repository.java$/.test(p)),'no client operational transactions');
check(code.every(([p,t])=>!t.includes('useEmulator(')&&!t.includes('127.0.0.1:8189')),'no shared endpoint');
check(read('app/src/release/java/com/ubaid/queuepilot/firebase/CommandEndpoint.java').includes('return null'),'no release command fallback');
check(read('app/src/debug/AndroidManifest.xml').includes('tools:node="remove"')&&
    read('app/src/debug/demo-services.json').includes('"demo-queuenova"'),'explicit demo initialization');
check(read('app/build.gradle').includes("applicationIdSuffix '.local'")&&
    read('app/build.gradle').includes("googleServicesJsonFiles.set([file('src/debug/demo-services.json')])"),'debug isolation');
check(JSON.parse(read(config.firestore.indexes)).indexes.some(x=>x.collectionGroup==='visits'&&
  x.fields.some(f=>f.fieldPath==='assignedStaffId')),'assignment index present');
console.log('Static checks passed:',count);
