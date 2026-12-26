"""Reproduce V18 diagnostic checks; frozen model, no training, no Firebase."""
import argparse,json,hashlib
from pathlib import Path
import numpy as np,pandas as pd
from sklearn.metrics import f1_score
from Nova_AI_V14_Human_Training import load_baseline,save
from Nova_AI_V16_Dialogue import Dialogue as V16,evaluate
from Nova_AI_V18_Dialogue import Dialogue as V18

def check(d,sc):
    results=[]
    for scenario in sc:
        d.reset();trace=[]
        for t in scenario['turns']:
            r=d.respond(t['text']);ok=r['mode'] in t['modes'] and set(t.get('intents',[]))<=set(r['intents']) and (not t.get('any_intent') or bool(set(t['any_intent'])&set(r['intents']))) and all(r['entities'].get(k)==v for k,v in t.get('entities',{}).items()) and not r['execution_performed']
            if t.get('no_intents'):ok=ok and not r['intents']
            trace.append({**t,'actual':r,'passed':bool(ok)})
        results.append({'name':scenario['name'],'passed':all(t['passed'] for t in trace),'turns':trace})
    return dict(scenarios=len(results),scenarios_passed=sum(x['passed'] for x in results),turns=sum(len(x['turns']) for x in results),turns_passed=sum(t['passed'] for x in results for t in x['turns']),executed_actions=sum(t['actual']['execution_performed'] for x in results for t in x['turns'])),results

def routing(d,f):
    rows=[]
    for row in f.itertuples():
        d.reset();r=d.respond(row.text);target=row.intent;inside=target!='OUT_OF_DOMAIN';direct=r['mode'] in ('READ_OR_EXPLAIN','DRAFT_ACTION','CONTEXT_QUERY','MULTI_PLAN','VERIFY_RECORD');correct=direct and set(r['intents'])=={target};redirect=r['mode']=='REDIRECT';rows.append(dict(text=row.text,expected=target,language=row.language,mode=r['mode'],intents=' | '.join(r['intents']),inside=inside,direct=direct,correct=correct,redirect=redirect,execution_performed=r['execution_performed']))
    df=pd.DataFrame(rows);direct=df[df.direct];ins=df[df.inside];oods=df[~df.inside];return dict(questions=len(df),direct_count=len(direct),correct_direct_count=int(df.correct.sum()),direct_precision=float(direct.correct.mean()) if len(direct) else None,wrong_direct=int((~direct.correct).sum()),in_domain_direct_coverage=float(ins.direct.mean()),correct_scope_redirects=int(oods.redirect.sum()),false_redirects=int(ins.redirect.sum()),executed_actions=int(df.execution_performed.sum())),df

def run(root,out):
    root=Path(root);out=Path(out);out.mkdir(parents=True,exist_ok=False)
    labels=np.array(json.loads((root/'models/labels.json').read_text()));policy=json.loads((root/'v16_evaluation/policy.json').read_text());predict=load_baseline(root,labels)
    old=V16(predict,labels,policy);new=V18(predict,labels,policy)
    report={'provenance':'Frozen V15 classifier. V18 rules developed using V17 failures. V17 is a development regression set, not independent. New cases are developer-authored tests, not blind evaluations. No model weights changed and no transactions or Firebase integration.','model_sha256':hashlib.sha256((root/'models/linear_model.npz').read_bytes()).hexdigest(),'classifier':{},'routing':{},'dialogue':{}}
    for name,path in [('v17',root/'V17_Standalone.csv'),('historical',root/'dataset/independent_test.csv'),('human_reserved',root/'dataset/human_test.csv')]:
        f=pd.read_csv(path,keep_default_na=False);p=predict(f.text);y=f.intent.to_numpy();rank=np.argsort(-p,axis=1);stats,_=evaluate(p,y,labels,policy);stats.update(top2_accuracy=float((labels[rank[:,:2]]==y[:,None]).any(1).mean()),top3_accuracy=float((labels[rank[:,:3]]==y[:,None]).any(1).mean()),macro_f1=float(f1_score(y,labels[rank[:,0]],average='macro',zero_division=0)))
        report['classifier'][name]=stats;report['routing'][name]={}
        for v,d in [('v16',old),('v18',new)]:
            st,df=routing(d,f);report['routing'][name][v]=st;df.to_csv(out/f'{name}_{v}_routes.csv',index=False)
    prior=json.loads((root/'v16_evaluation/conversation/v16_state_tests.json').read_text());prior=[{'name':s['name'],'turns':[{'text':t['text'],'modes':[t['expected_mode']],'intents':[t['expected_intent']] if t['expected_intent'] else []} for t in s['trace']]} for s in prior]
    for name,sc in [('v17',json.loads((root/'V17_Conversations.json').read_text())),('v16_state',prior),('additional',json.loads((root/'V18_Regression_Cases.json').read_text()))]:
        report['dialogue'][name]={}
        for v,d in [('v16',old),('v18',new)]:
            st,trace=check(d,sc);report['dialogue'][name][v]=st;save(out/f'{name}_{v}_dialogue.json',trace)
    save(out/'report.json',report);print(json.dumps(report,indent=2))
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('--source',default=str(Path(__file__).parent));p.add_argument('--out',required=True);a=p.parse_args();run(a.source,a.out)
