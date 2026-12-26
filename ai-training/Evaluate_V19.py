"""V19 verification: reports frozen classifier, routing tradeoff and scripted tests."""
import argparse,json,hashlib
from pathlib import Path
import numpy as np,pandas as pd
from Nova_AI_V14_Human_Training import load_baseline,save
from Nova_AI_V16_Dialogue import evaluate
from Nova_AI_V18_Dialogue import Dialogue as V18
from Nova_AI_V19_Dialogue import Dialogue as V19,POLICY
from Evaluate_V18 import check,routing

def run(root,out):
    root,out=Path(root),Path(out);out.mkdir(parents=True,exist_ok=False)
    labels=np.array(json.loads((root/'models/labels.json').read_text()));base=json.loads((root/'v16_evaluation/policy.json').read_text());p=load_baseline(root,labels)
    models={'v18':V18(p,labels,base),'v19':V19(p,labels,POLICY)}
    report={'provenance':'V19 fixed weights. Policy chosen after inspecting historical errors (development data), not blind validation. New scenarios developer-authored before execution; no independent human evidence. No transactions or TFLite export.', 'model_sha256':hashlib.sha256((root/'models/linear_model.npz').read_bytes()).hexdigest(),'policy':{'v18':base,'v19':POLICY},'classifier':{},'routing':{},'dialogue':{}}
    for name,path in [('calibration',root/'dataset/calibration.csv'),('human_calibration',root/'dataset/human_cal.csv'),('historical',root/'dataset/independent_test.csv'),('human_reserved',root/'dataset/human_test.csv'),('v17',root/'V17_Standalone.csv')]:
        f=pd.read_csv(path,keep_default_na=False);prob=p(f.text);report['classifier'][name]={};report['routing'][name]={}
        for v,pol in [('v18',base),('v19',POLICY)]:
            st,dec=evaluate(prob,f.intent.to_numpy(),labels,pol);report['classifier'][name][v]=st;dec.insert(0,'text',f.text);dec.to_csv(out/f'{name}_{v}_classifier.csv',index=False)
            st,df=routing(models[v],f);report['routing'][name][v]=st;df.to_csv(out/f'{name}_{v}_routes.csv',index=False)
    prior=json.loads((root/'v16_evaluation/conversation/v16_state_tests.json').read_text());prior=[{'name':s['name'],'turns':[{'text':t['text'],'modes':[t['expected_mode']],'intents':[t['expected_intent']] if t['expected_intent'] else []} for t in s['trace']]} for s in prior]
    for name,sc in [('v17',json.loads((root/'V17_Conversations.json').read_text())),('v16_state',prior),('additional',json.loads((root/'V18_Regression_Cases.json').read_text())),('new_v19',json.loads((root/'V19_New_Cases.json').read_text()))]:
        report['dialogue'][name]={}
        for v,d in models.items():
            st,trace=check(d,sc);report['dialogue'][name][v]=st;save(out/f'{name}_{v}_dialogue.json',trace)
    save(out/'report.json',report);print(json.dumps(report,indent=2))
if __name__=='__main__':
    a=argparse.ArgumentParser();a.add_argument('--source',default=str(Path(__file__).resolve().parent));a.add_argument('--out',required=True);x=a.parse_args();run(x.source,x.out)
