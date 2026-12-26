"""V16: frozen V15 classifier + calibrated abstention + session-local dialogue.
No pretrained weights, network calls, actual transactions or TFLite export.
"""
import argparse, json, re, shutil
from pathlib import Path
import numpy as np
import pandas as pd
from Nova_AI_V14_Human_Training import load_baseline, norm, plan, WRITES, FILES, save, conversation_tests

BASE={'threshold':.4,'margin':0.,'ood_threshold':0.,'ood_margin':0.}

def evaluate(p,y,labels,policy):
    r=np.argsort(-p,axis=1);pred=labels[r[:,0]];conf=p[np.arange(len(p)),r[:,0]];margin=conf-p[np.arange(len(p)),r[:,1]]
    redirect=(pred=='OUT_OF_DOMAIN')&(conf>=policy['ood_threshold'])&(margin>=policy['ood_margin'])
    accepted=(pred!='OUT_OF_DOMAIN')&(conf>=policy['threshold'])&(margin>=policy['margin'])
    correct=pred==y;inside=y!='OUT_OF_DOMAIN';clarify=~(redirect|accepted)
    options=[[str(labels[j]) for j in row if labels[j]!='OUT_OF_DOMAIN'][:3] for row in r]
    recoverable=np.array([v in c for v,c in zip(y,options)])
    def avg(x):return float(np.mean(x)) if len(x) else None
    report=dict(questions=len(y),raw_accuracy=avg(correct),accepted_count=int(accepted.sum()),accepted_accuracy=avg(correct[accepted]),wrong_direct_answers=int((accepted&~correct).sum()),in_domain_coverage=avg(accepted[inside]),clarification_count=int(clarify.sum()),false_redirects=int((redirect&inside).sum()),ood_direct_answer_rejection=avg(~accepted[~inside]),ood_redirect_recall=avg(redirect[~inside]),guided_success_upper_bound=avg(((accepted&correct)|(clarify&recoverable))[inside]))
    return report, pd.DataFrame(dict(expected=y,predicted=pred,confidence=conf,margin=margin,decision=np.where(accepted,'ACCEPT',np.where(redirect,'REDIRECT','CLARIFY')),correct=correct,options=[' | '.join(x) for x in options]))

def select(cal,p_h,y_h,p_c,y_c,labels):
    # Calibration sets only. Prefer zero wrong human direct answers, at least 95%
    # old-calibration precision, zero OOD direct answers, then maximum human coverage.
    feasible=[];audit=[]
    for t in [.35,.4,.45,.5,.55,.6]:
        for m in [0.,.05,.1,.15,.2,.25,.3]:
            policy=dict(threshold=t,margin=m,ood_threshold=.4,ood_margin=.15)
            h,_=evaluate(p_h,y_h,labels,policy);c,_=evaluate(p_c,y_c,labels,policy)
            ok=(h['wrong_direct_answers']==0 and h['accepted_count']>=5 and (c['accepted_accuracy'] or 0)>=.95 and h['ood_direct_answer_rejection']==1 and c['ood_direct_answer_rejection']==1)
            audit.append(dict(**policy,human=h,old=c,eligible=bool(ok)))
            if ok:feasible.append(((h['accepted_count'],c['accepted_count'],-m,-t),policy))
    if not feasible:raise RuntimeError('No policy met calibration constraints; review before deployment.')
    return max(feasible,key=lambda x:x[0])[1],audit

class Dialogue:
    """One authenticated session only. Caller must reset on logout/account switch.
    No persistent user data, no Firebase access. Confirmation never executes a write.
    """
    def __init__(self,predict,labels,policy):self.predict=predict;self.labels=labels;self.policy=policy;self.reset()
    def reset(self):self.context={};self.options=[];self.draft=None
    def respond(self,text):
        s=norm(text)
        def result(mode,intents=(),message='',entities=None):
            return dict(mode=mode,intents=list(intents),message=message,entities=entities or {},execution_performed=False,confirmation_required=bool(set(intents)&WRITES))
        if s in ('start over','reset conversation','clear chat','new conversation'):
            self.reset();return result('RESET',message='Conversation context cleared.')
        if s in ('no','nahi','never mind','cancel request','cancel draft','nah') and (self.draft or self.options):
            self.draft=None;self.options=[];return result('DISCARD',message='Pending request discarded. No changes made.')
        if s in ('yes','confirm','haan','han','proceed','ok','okay'):
            if self.draft:
                d=self.draft;self.draft=None
                return result('REVIEW_REQUIRED',d['intents'],'Review the verified record and required details in the app before submitting. Nothing has been changed.',d['entities'])
            return result('CLARIFY',message='What would you like to confirm? No action is pending.')
        # Accept explicit numbered option or exact human-readable label only.
        if self.options:
            opts=self.options;choice=None
            match=re.fullmatch(r'(?:option )?([1-3])',s)
            if match and int(match[1])<=len(opts):choice=opts[int(match[1])-1]
            elif s in [norm(x.replace('_',' ')) for x in opts]:choice=next(x for x in opts if norm(x.replace('_',' '))==s)
            if choice:
                self.options=[];self.context['last_intent']=choice
                if choice in WRITES:
                    self.draft={'intents':[choice],'entities':{}};return result('DRAFT_ACTION',[choice],'Select the relevant record and review required details before confirmation.')
                return result('READ_OR_EXPLAIN',[choice],'Use the selected feature or retrieve authorized information in the app.')
        # A new substantive utterance supersedes an outstanding choice/draft.
        self.options=[];self.draft=None
        # Keep legacy known multi-intent/entity/context rules; intercept classifier fallback.
        r=plan(text,self.context,None,self.labels,self.policy['threshold']);mode=r['mode'];intents=r['intents'];entities=r['entities']
        if r['note']=='No classifier provided.':
            p=self.predict([text]);_,dec=evaluate(p,np.array(['OUT_OF_DOMAIN']),self.labels,self.policy);d=dec.iloc[0]
            if d.decision=='ACCEPT':intents=[d.predicted];mode='DRAFT_ACTION' if d.predicted in WRITES else 'READ_OR_EXPLAIN'
            elif d.decision=='REDIRECT':mode='REDIRECT';intents=['OUT_OF_DOMAIN']
            else:mode='CLARIFY';intents=d.options.split(' | ')
        if mode=='CLARIFY':
            self.options=[x for x in intents if x in self.labels and x!='OUT_OF_DOMAIN'][:3]
            return result(mode,self.options,'Which request do you mean?' if self.options else 'Please explain what you need.',entities)
        self.context=r['state']
        if len(intents)==1 and mode in ('READ_OR_EXPLAIN','DRAFT_ACTION','CONTEXT_QUERY'):self.context['last_intent']=intents[0]
        if mode in ('DRAFT_ACTION','MULTI_PLAN') and set(intents)&WRITES:self.draft={'intents':intents,'entities':entities}
        messages={'REDIRECT':'I can help with QueueNova service centers, queues, vehicles and appointments.','DRAFT_ACTION':'Request prepared. Select the record and verify details before confirmation.','MULTI_PLAN':'We can handle each request separately. Any changes need review.','READ_OR_EXPLAIN':'Open the relevant feature or retrieve authorized information.','EXPLAIN_PREVIOUS':'I can explain the previous feature without repeating any action.','CONTEXT_QUERY':'Use the earlier request context for an authorized lookup.','RECALL_REQUEST':'This is the value you previously requested, not a verified saved record.','VERIFY_RECORD':'Check the actual authorized record in the app.'}
        return result(mode,intents,messages.get(mode,r['note']),entities)

def run(source,out):
    source,out=Path(source),Path(out);out.mkdir(parents=True,exist_ok=True)
    labels=np.array(json.loads((source/'models/labels.json').read_text()));predict=load_baseline(source,labels)
    tests={n:pd.read_csv(source/'dataset'/f,keep_default_na=False) for n,f in FILES.items()};tests.update(human_calibration=pd.read_csv(source/'dataset/human_cal.csv',keep_default_na=False),human_reserved=pd.read_csv(source/'dataset/human_test.csv',keep_default_na=False));corpus=pd.read_csv(source/'dataset/queuenova_intents.csv',keep_default_na=False);tests['validation']=corpus[corpus.split=='validation'].reset_index(drop=True)
    probs={n:predict(f.text) for n,f in tests.items()};h,c=tests['human_calibration'],tests['calibration'];policy,audit=select(c,probs['human_calibration'],h.intent.to_numpy(),probs['calibration'],c.intent.to_numpy(),labels)
    save(out/'policy.json',policy);save(out/'calibration_search.json',audit);reports={}
    for n,f in tests.items():
        y=f.intent.to_numpy();base,_=evaluate(probs[n],y,labels,BASE);new,dec=evaluate(probs[n],y,labels,policy);reports[n]={'v15':base,'v16_policy':new};dec.insert(0,'text',f.text.to_numpy());dec.to_csv(out/f'{n}_decisions.csv',index=False)
    save(out/'comparison.json',reports)
    # Original fixture suite unchanged; tests the inherited planner, not V16 wrapper.
    (out/'conversation').mkdir(exist_ok=True);conversation_tests(out,pd.read_csv(source/'dataset/human_all_100.csv',keep_default_na=False),predict,labels,.4)
    # New scripted multi-turn state/confirmation tests. Authored by developer, not blind.
    d=Dialogue(predict,labels,policy);results=[]
    def check(name,steps):
        d.reset();trace=[]
        for text,mode,intent in steps:
            r=d.respond(text);ok=r['mode']==mode and (intent is None or intent in r['intents']) and not r['execution_performed'];trace.append(dict(text=text,expected_mode=mode,expected_intent=intent,actual=r,passed=bool(ok)))
        results.append(dict(name=name,passed=all(x['passed'] for x in trace),trace=trace))
    check('No confirmation without draft',[('yes','CLARIFY',None)])
    check('Ambiguous service, explicit option, confirm review',[('car wash','CLARIFY','BOOK_APPOINTMENT'),('option 3','DRAFT_ACTION','BOOK_APPOINTMENT'),('confirm','REVIEW_REQUIRED','BOOK_APPOINTMENT'),('confirm','CLARIFY',None)])
    check('Draft discarded',[('car wash','CLARIFY',None),('book appointment','DRAFT_ACTION','BOOK_APPOINTMENT'),('no','DISCARD',None),('yes','CLARIFY',None)])
    check('Reset clears choices',[('car wash','CLARIFY',None),('start over','RESET',None),('yes','CLARIFY',None)])
    check('Read choice has no draft',[('car wash','CLARIFY',None),('option 1','READ_OR_EXPLAIN','SERVICE_LIST'),('confirm','CLARIFY',None)])
    check('Context explanation',[('car wash','CLARIFY',None),('option 1','READ_OR_EXPLAIN','SERVICE_LIST'),('explain in detail','EXPLAIN_PREVIOUS','SERVICE_LIST')])
    check('Multi-intent read',[('address de do aur contact info bhi','MULTI_PLAN','CENTER_CONTACT'),('yes','CLARIFY',None)])
    check('Multi-intent draft never executed',[('book appointment at 4 pm','MULTI_PLAN','BOOK_APPOINTMENT'),('yes','REVIEW_REQUIRED','BOOK_APPOINTMENT')])
    check('Clarification cancel',[('car wash','CLARIFY',None),('cancel request','DISCARD',None),('confirm','CLARIFY',None)])
    check('Account switch resets draft',[('car wash','CLARIFY',None),('option 3','DRAFT_ACTION','BOOK_APPOINTMENT'),('clear chat','RESET',None),('yes','CLARIFY',None)])
    save(out/'conversation/v16_state_tests.json',results);summary=dict(scenarios=len(results),passed=sum(x['passed'] for x in results),turns=sum(len(x['trace']) for x in results),turns_passed=sum(sum(t['passed'] for t in x['trace']) for x in results),note='Scripted state tests only, not end-to-end response accuracy.');save(out/'conversation/v16_state_summary.json',summary)
    print(json.dumps({'policy':policy,'historical':reports['independent'],'human_reserved':reports['human_reserved'],'state':summary},indent=2));assert summary['passed']==summary['scenarios']

if __name__=='__main__':
    parser=argparse.ArgumentParser();parser.add_argument('--source',default=str(Path(__file__).parent));parser.add_argument('--out',default=str(Path(__file__).parent/'v16_evaluation'));args=parser.parse_args();run(args.source,args.out)
