// Explicitly local-only command reference. The Auth emulator accepts unsigned tokens.
// Never deploy this transport or put its privileged context in a client.
import { createServer } from 'node:http';
import { connect, auth, projectId, rulesHash } from './local.mjs';
import { execute } from './authority/commands.mjs';
import { Rejection,allow,requireThat } from './authority/store.mjs';

async function identify(header) {
  try {
    const token=header.match(/^Bearer (\S+)$/)[1];
    const claims=JSON.parse(Buffer.from(token.split('.')[1],'base64url'));
    allow(claims.aud===projectId&&claims.iss==='https://securetoken.google.com/'+projectId&&
      claims.email_verified===true&&claims.exp*1000>Date.now());
    const account=(await auth('lookup',{idToken:token})).users[0];
    allow(!account.disabled&&account.localId===claims.sub&&account.emailVerified&&account.email===claims.email);
    return account.localId;
  } catch {throw new Rejection('NOT_AUTHENTICATED');}
}
const env=await connect(),hash=rulesHash();
await env.withSecurityRulesDisabled(async ctx=>{
  const db=ctx.firestore();
  const marker=await db.doc('fixtureRuns/phase1').get();
  if(marker.data()?.rulesHash!==hash)throw Error('Run on a fresh, seeded demo suite with current rules.');
  const server=createServer(async(req,res)=>{
    const reply=(status,body)=>{
      res.writeHead(status,{'Content-Type':'application/json','Cache-Control':'no-store'});
      res.end(JSON.stringify(body));
    };
    if(req.method!=='POST'||req.url!=='/command'||req.headers.origin)return reply(404,{});
    try {
      requireThat(hash===rulesHash(),'PRECONDITION_FAILED');
      const uid=await identify(req.headers.authorization);
      let data='';
      req.setEncoding('utf8');
      for await(const chunk of req){data+=chunk;requireThat(data.length<24000,'INVALID_INPUT');}
      const result=await execute(db,uid,JSON.parse(data));
      reply(200,{result});
    } catch(e) {
      if(!(e instanceof Rejection))console.error('Command error:',e.code??e.name);
      reply(e instanceof Rejection?409:503,{error:e instanceof Rejection?e.message:'NETWORK'});
    }
  });
  server.listen(8189,'127.0.0.1',()=>console.log('Local command authority ready on 8189'));
  await new Promise(resolve=>{
    for(const sig of ['SIGINT','SIGTERM'])process.once(sig,()=>server.close(resolve));
  });
});
await env.cleanup();
