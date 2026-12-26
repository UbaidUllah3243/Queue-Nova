"""Nova AI V14: user-authored data, grouped split, frozen V12 comparison.
Offline classifier experiment and rule-based conversation planning prototype.
No Firebase writes, pretrained weights, network APIs, or TFLite export.
"""
HUMAN = 'kitna time reh gya meri turn main|WAITING_TIME|mixed|wait_eta|train\nis the oil changing service availabe|SERVICE_LIST|english|oil_offer|test\ndo you have services for modification|SERVICE_LIST|english|mod_offer|train\nwhat are opening and closing times|OPENING_HOURS|english|hours|cal\ntyres change karwanay|SERVICE_LIST|mixed|tyre_offer|train\nradiater kharab ha theak ho sakta idr|SERVICE_COMPATIBILITY|roman_urdu|repair_possible|train\ni need to wash my car|SERVICE_LIST|english|wash_offer|test\ncan you paint the car|SERVICE_LIST|english|paint_offer|cal\nwindshield is broken can you help|SERVICE_COMPATIBILITY|english|glass_possible|test\nneed help changing my tyres|SERVICE_LIST|english|tyre_offer|train\nwhat is my token status|TOKEN_STATUS|english|token_state|test\nkitna tokn numbr ha mera|TOKEN_STATUS|mixed|token_number|train\nservices prices kya han|SERVICE_PRICE|mixed|price_general|train\nhow much time to repair the bumber and silencer|SERVICE_DURATION|english|repair_duration|cal\ncan you tell me about weather|OUT_OF_DOMAIN|english|weather|test\nwill it rain today|OUT_OF_DOMAIN|english|weather|test\nwho is the president of pakistan|OUT_OF_DOMAIN|english|politics|train\nwho is best footballer|OUT_OF_DOMAIN|english|sports|cal\ncancel my appointment|CANCEL_APPOINTMENT|english|cancel_visit|train\noil change kay liyay appointment book karo|BOOK_APPOINTMENT|mixed|book_visit|train\ncar wash prices|SERVICE_PRICE|english|wash_price|test\nnew car leni ha|OUT_OF_DOMAIN|mixed|buy_car|train\nhave i booked an appointment|APPOINTMENT_STATUS|english|visit_state|test\nhad i recently canceled any appointment|APPOINTMENT_HISTORY|english|visit_history|cal\nshow my repair reecords|SERVICE_HISTORY|english|repair_history|train\nremove my appointment|CANCEL_APPOINTMENT|english|cancel_visit|train\nwhat is my position in waiting|QUEUE_POSITION|english|queue_rank|train\ntoken cancel karo|CANCEL_TOKEN|mixed|cancel_token|test\naddress de do aur contact info bhi|CENTER_ADDRESS+CENTER_CONTACT|mixed|combined_contact|scenario\ncustomer support info|SUPPORT|english|support_info|train\nwhat is your customer support policy|SUPPORT|english|support_info|train\nwhat is complain processs|SUPPORT|english|complaint_process|test\nservices are too slow|SUPPORT|english|dissatisfaction|cal\nhaving issues registering and booking|SUPPORT|english|technical_issue|train\nstaff is not qualified enough|SUPPORT|english|dissatisfaction|cal\nhow to use qr to reegister|QR_PASS|english|qr_help|train\nreschedule my current appointment|RESCHEDULE_APPOINTMENT|english|reschedule|test\nhow to register a new vehicle|REGISTER_VEHICLE|english|vehicle_add|train\nremove my vehicle from rgistrartion|REMOVE_VEHICLE|english|vehicle_remove|train\nhow much time till my work is finished|SERVICE_STATUS|english|current_repair|test\ntrack my repair progress|SERVICE_STATUS|english|current_repair|test\nwhat are available slots|SLOT_AVAILABILITY|english|free_slot|train\nwhat is my assigned counter|BAY_ASSIGNMENT|english|assigned_bay|cal\ncant find my assigned counter|BAY_ASSIGNMENT|english|assigned_bay|cal\ntrack my notifications and remeinders|NOTIFICATIONS|english|notification_read|train\nwhat are walk in srvices|WALK_IN|english|walkin|train\nwhat is my profile info|ACCOUNT_PROFILE|english|account|test\npassword bhol gya|PASSWORD_RESET|mixed|password|train\npassword recover karna ha|PASSWORD_RESET|mixed|password|train\nrecovery ka procedure kya ha|PASSWORD_RESET|mixed|password|train\ndatail main batao|CONTEXT|roman_urdu|explain_followup|scenario\ncan you give me info about cars|OUT_OF_DOMAIN|english|car_advice|test\nespecially sports cars|CONTEXT|english|car_followup|scenario\nwhich vehicle is better one which use dieseelm or ptrol|OUT_OF_DOMAIN|english|car_advice|test\nhi how are you|GREETING|english|greeting|train\ngreat job|THANKS|english|thanks|cal\nthanks for help|THANKS|english|thanks|cal\nsee you later|GOODBYE|english|goodbye|test\nhey|GREETING|english|greeting|train\nbye|GOODBYE|english|goodbye|test\nhow to join a queue|JOIN_QUEUE|english|join|train\ndidnt understand|CONTEXT|english|explain_followup|scenario\nmeri token history batao|TOKEN_HISTORY|mixed|token_history|train\nrecent 5 to 10 tokens|TOKEN_HISTORY|english|token_history|train\nshow my registered vehicle|VIEW_VEHICLES|english|vehicle_view|test\nkitni cars register han|VIEW_VEHICLES|mixed|vehicle_view|test\nunregister my vehicle|REMOVE_VEHICLE|english|vehicle_remove|train\nwhich service bays are available|BAY_AVAILABILITY|english|free_bay|cal\nhow to access|CONTEXT|english|access_followup|scenario\ngive me reminders for token|REMINDER_SETTINGS|english|reminder_change|train\nchange reminders to hourly|REMINDER_SETTINGS|english|reminder_change|train\noil change ka center konsa ha|CENTER_LIST|mixed|center_search|train\ncar wash|AMBIGUOUS|english|wash_offer|scenario\ncar repair|AMBIGUOUS|english|repair_fragment|scenario\nbroken mirrors|AMBIGUOUS|english|glass_possible|scenario\nwhat is nova ai capable of|HELP|english|help|train\ncan you make appointments|BOOK_APPOINTMENT|english|book_capability|cal\ncan you cancel token|CANCEL_TOKEN|english|cancel_capability|test\ncan you help m file a complain|SUPPORT|english|complaint_process|test\nbook appointments of car repair check availabl services by 4 in evening|BOOK_APPOINTMENT+SLOT_AVAILABILITY|english|combined_booking|scenario\nwhich appointments close by 6 pm or opn at 2am|AMBIGUOUS|english|hours_slots|scenario\ni wasnt able to rach on time|AMBIGUOUS|english|missed_visit|scenario\nmy token has experid how to renew|TOKEN_STATUS+JOIN_QUEUE|english|expired_token|scenario\nvehicle wash and repair ka address kya ha|CENTER_ADDRESS|mixed|center_address|train\nnotifications ko band kar do|REMINDER_SETTINGS|mixed|reminder_change|train\nis my vehicle compbatable for this work|SERVICE_COMPATIBILITY|english|vehicle_fit|cal\nmy car is damaged|AMBIGUOUS|english|repair_fragment|scenario\nyou should book appointment|BOOK_APPOINTMENT|english|book_visit|train\nwhat is my token no|TOKEN_STATUS|english|token_number|train\nhow lonmg i have to wait|WAITING_TIME|english|wait_eta|train\nmeri vehicl rgistration date kya ha|VIEW_VEHICLES|mixed|vehicle_date|cal\ndate change karni ha|CONTEXT|roman_urdu|date_edit|scenario\nvehicle color black kar do|EDIT_VEHICLE|mixed|vehicle_edit|train\nmodel 2021 karo|CONTEXT|mixed|vehicle_edit_followup|scenario\nmaine konsa color rakkhnay ka bola tha|CONTEXT|mixed|color_recall|scenario\nvehicle registration update ho gai ha ya ni|CONTEXT|mixed|vehicle_verify|scenario\nbook appointment for vehicl modification analyze token and tell me my turn|BOOK_APPOINTMENT+TOKEN_STATUS|english|combined_token_booking|scenario\nwhen is my turn|AMBIGUOUS|english|turn_ambiguous|scenario\nhow many before me|QUEUE_POSITION|english|queue_rank|train\nhow much time|CONTEXT|english|time_followup|scenario\n'
import argparse, json, re, unicodedata, shutil, warnings
from pathlib import Path
import numpy as np
import pandas as pd
from scipy.sparse import hstack
from scipy.special import softmax
from sklearn.feature_extraction.text import CountVectorizer, TfidfTransformer
from sklearn.linear_model import LogisticRegression
from sklearn.model_selection import StratifiedGroupKFold
from sklearn.metrics import accuracy_score, f1_score, classification_report
from sklearn.exceptions import ConvergenceWarning
from threadpoolctl import threadpool_limits

def tokenize(t):
    return [w[:48] for w in re.findall(r'[a-z0-9]+', unicodedata.normalize('NFKC',str(t)).lower())[:32]]
def norm(t): return ' '.join(tokenize(t))
def word_features(t):
    w=tokenize(t); return ['w:'+s for s in w]+['b:'+a+' '+b for a,b in zip(w,w[1:])]
def char_features(t):
    result=[]
    for w in tokenize(t):
        w='^'+w+'$'
        for n in range(2,6): result.extend('c:'+w[i:i+n] for i in range(len(w)-n+1))
    return result

def save(path,obj): Path(path).write_text(json.dumps(obj,indent=2,ensure_ascii=False),encoding='utf-8')
def feature_fit(frame):
    wv=CountVectorizer(analyzer=word_features,binary=True,max_features=12000)
    cv=CountVectorizer(analyzer=char_features,binary=True,max_features=24000)
    wt=TfidfTransformer(norm='l2');ct=TfidfTransformer(norm='l2')
    w=wt.fit_transform(wv.fit_transform(frame.text));c=ct.fit_transform(cv.fit_transform(frame.text))
    return (wv,cv,wt,ct),hstack([w,c],format='csr')
def vectorize(feat,texts):
    wv,cv,wt,ct=feat
    return hstack([wt.transform(wv.transform(texts)),ct.transform(cv.transform(texts))],format='csr')


FILES={'calibration':'calibration.csv','independent':'independent_test.csv','student':'student_test.csv','fresh':'fresh_test.csv','v7_synthetic':'v7_synthetic_test.csv','v11_synthetic':'v11_synthetic_test.csv'}
WRITES={'JOIN_QUEUE','CANCEL_TOKEN','BOOK_APPOINTMENT','RESCHEDULE_APPOINTMENT','CANCEL_APPOINTMENT','REGISTER_VEHICLE','EDIT_VEHICLE','REMOVE_VEHICLE','REMINDER_SETTINGS','PASSWORD_RESET'}

def human_rows():
    rows=[]
    for i,line in enumerate(HUMAN.strip().splitlines(),1):
        text,label,lang,group,split=line.split('|')
        rows.append(dict(id=i,text=text,intent=label,language=lang,group=group,split=split,provenance='Human-authored by project user; provisional labels reviewed by assistant'))
    df=pd.DataFrame(rows)
    assert len(df)==100 and df.text.nunique()==100
    assert df[df.split!='scenario'].groupby('group').split.nunique().max()==1
    return df

def prepare(root,out):
    old=pd.read_csv(root/'dataset/queuenova_intents.csv',keep_default_na=False)
    train=old[old.split=='train'].copy(); val=old[old.split=='validation'].copy()
    labels=np.array(sorted(train.intent.unique())); assert len(labels)==40
    tests={n:pd.read_csv(root/'dataset'/f,keep_default_na=False) for n,f in FILES.items()}
    old_train=set(train.text.map(norm)); old_eval=set(val.text.map(norm))|set().union(*(set(f.text.map(norm)) for f in tests.values()))
    assert not old_train&old_eval, 'Existing corpus exact overlap; investigate before training'
    df=human_rows(); stand=df[df.split!='scenario']; assert set(stand.intent)<=set(labels)
    # Keep original strings even when unusable for a clean incremental experiment.
    seen=set(); reasons=[]
    for row in df.itertuples():
        key=norm(row.text)
        reason=''
        if row.split!='scenario':
            if key in old_train: reason='exact overlap with prior training'
            elif key in old_eval: reason='exact overlap with prior evaluation'
            elif key in seen: reason='exact overlap within new standalone examples'
            seen.add(key)
        reasons.append(reason)
    df['exclusion_reason']=reasons
    retained=df[(df.split!='scenario')&(df.exclusion_reason=='')].copy()
    splits={s:retained[retained.split==s].reset_index(drop=True) for s in ['train','cal','test']}
    for s in splits: assert len(splits[s])>0, f'No retained {s} examples'
    new=splits['train'].copy(); new['family']='V14-human:'+new.group; new['split']='train'
    new=new[train.columns]
    combined=pd.concat([train,new],ignore_index=True)
    direct=combined[~combined.provenance.isin(['AI-assisted conversational variation','AI-assisted synthetic typo variation'])].copy().reset_index(drop=True)
    assert set(direct.family)==set(combined.family)
    assert not set(combined.text.map(norm))&(old_eval|set(splits['cal'].text.map(norm))|set(splits['test'].text.map(norm)))
    for d in ['dataset','evaluation','models','conversation']: (out/d).mkdir(parents=True)
    df.to_csv(out/'dataset/human_all_100.csv',index=False)
    df[df.exclusion_reason!=''].to_csv(out/'evaluation/human_exact_exclusions.csv',index=False)
    for s,f in splits.items(): f.to_csv(out/f'dataset/human_{s}.csv',index=False)
    df[df.split=='scenario'].to_csv(out/'dataset/human_conversation_scenarios.csv',index=False)
    pd.concat([combined,val],ignore_index=True).to_csv(out/'dataset/queuenova_intents.csv',index=False)
    for n,f in FILES.items(): shutil.copy2(root/'dataset'/f,out/'dataset'/f)
    shutil.copy2(Path(__file__),out/'train_v14.py')
    # Near overlap review only; test set was already discussed, not a blind test.
    from sklearn.feature_extraction.text import TfidfVectorizer
    from sklearn.neighbors import NearestNeighbors
    audit=TfidfVectorizer(analyzer='char',ngram_range=(3,4),dtype=np.float32)
    mat=audit.fit_transform(combined.text.map(norm));nn=NearestNeighbors(n_neighbors=1,metric='cosine',algorithm='brute').fit(mat)
    flags=[]
    for s in ['cal','test']:
        frame=splits[s];dist,idx=nn.kneighbors(audit.transform(frame.text.map(norm)))
        for i,(d,j) in enumerate(zip(dist[:,0],idx[:,0])):
            if 1-d>=.85: flags.append(dict(split=s,id=int(frame.iloc[i].id),text=frame.iloc[i].text,nearest_train_text=combined.iloc[j].text,similarity=float(1-d)))
    pd.DataFrame(flags,columns=['split','id','text','nearest_train_text','similarity']).to_csv(out/'evaluation/human_near_duplicate_review.csv',index=False)
    summary=dict(human_total=len(df),planned=df.split.value_counts().to_dict(),retained={s:len(f) for s,f in splits.items()},excluded_exact=int((df.exclusion_reason!='').sum()),near_duplicate_flags=len(flags),training_rows=len(combined),direct_training_rows=len(direct),families=int(direct.family.nunique()),human_training_rows=len(new),intent_count=len(labels),notes=['Exact original text preserved; labels and grouped allocation assigned by assistant before this run.','Related standalone examples kept in same group; scenario fixtures are separate design tests, not independent holdout.','Human questions have already been discussed; reserved single-intent test is diagnostic, not blind.','Prior corpus remains AI-assisted. No claim of semantic independence.'])
    save(out/'dataset_summary.json',summary);print('DATASET',json.dumps(summary,indent=2),flush=True)
    return direct,val,tests,labels,splits,df

def human_mask(frame): return frame.provenance.str.startswith('Human-authored').to_numpy()

def train_model14(x,frame,feat,config,labels):
    name,ww,C,boost=config
    nw=len(feat[0].vocabulary_);nc=len(feat[1].vocabulary_)
    scale=np.r_[np.full(nw,ww),np.ones(nc)]
    z=x.multiply(scale).tocsr();y=frame.intent.to_numpy()
    sw=1/frame.family.map(frame.family.value_counts()).to_numpy(float)
    sw/=pd.Series(sw).groupby(pd.Series(y)).transform('sum').to_numpy()
    sw[human_mask(frame)]*=boost;sw/=sw.mean()
    m=LogisticRegression(C=C,max_iter=600,random_state=2026,solver='lbfgs')
    with threadpool_limits(limits=2),warnings.catch_warnings(record=True) as caught:
        warnings.simplefilter('always',ConvergenceWarning);m.fit(z,y,sample_weight=sw)
    assert np.array_equal(m.classes_,labels)
    if any(issubclass(w.category,ConvergenceWarning) for w in caught): print('Convergence warning:',name,flush=True)
    return (m.coef_*scale[None,:]).astype(np.float32),m.intercept_.astype(np.float32)

def load_baseline(root,labels):
    from sklearn.preprocessing import normalize
    saved=np.load(root/'models/linear_model.npz',allow_pickle=False)
    meta=json.loads((root/'models/metadata.json').read_text());assert np.array_equal(saved['labels'].astype(str),labels)
    wv=CountVectorizer(analyzer=word_features,binary=True,vocabulary=json.loads((root/'models/word_vocabulary.json').read_text()))
    cv=CountVectorizer(analyzer=char_features,binary=True,vocabulary=json.loads((root/'models/char_vocabulary.json').read_text()))
    def predict(texts):
        w=normalize(wv.transform(texts).multiply(saved['word_idf']).tocsr())*meta['word_weight'];c=normalize(cv.transform(texts).multiply(saved['char_idf']).tocsr())*meta['char_weight']
        return softmax(hstack([w,c],format='csr')@saved['weights'].T+saved['bias'],axis=1)
    return predict

def stats(p,y,labels,t):
    rank=np.argsort(-p,axis=1);pred=labels[rank[:,0]];conf=p.max(1);inside=y!='OUT_OF_DOMAIN';redirect=pred=='OUT_OF_DOMAIN';answer=(~redirect)&(conf>=t);correct=pred==y
    choices=[[labels[j] for j in r if labels[j]!='OUT_OF_DOMAIN'][:3] for r in rank]
    recoverable=np.array([e in a for e,a in zip(y,choices)])
    guided=(answer&correct)|(~answer&~redirect&recoverable)
    def mean(a):return float(a.mean()) if len(a) else None
    return dict(questions=len(y),raw_accuracy=mean(correct),macro_f1=float(f1_score(y,pred,labels=sorted(set(y)),average='macro',zero_division=0)),top2_accuracy=mean((labels[rank[:,:2]]==y[:,None]).any(1)),top3_accuracy=mean((labels[rank[:,:3]]==y[:,None]).any(1)),threshold=float(t),accepted_count=int(answer.sum()),accepted_accuracy=mean(correct[answer]),in_domain_coverage=mean(answer[inside]),wrong_direct_answers=int((answer&~correct).sum()),ood_direct_answer_rejection=mean(~answer[~inside]),potential_guided_success_upper_bound=mean(guided[inside])),pred,conf,choices,answer

def fit(root,out,direct,val,tests,labels,splits):
    configs=[('V14-unweighted-human',.85,10.,1.),('V14-human-x3',.85,10.,3.),('V14-human-x6-char-heavy',.5,10.,6.)]
    y=direct.intent.to_numpy();groups=direct.family.to_numpy();hm=human_mask(direct)
    predictions={c[0]:np.empty(len(direct),dtype=object) for c in configs}
    for k,(tr,va) in enumerate(StratifiedGroupKFold(n_splits=3,shuffle=True,random_state=2026).split(direct.text,y,groups),1):
        assert not set(groups[tr])&set(groups[va]);assert set(y[tr])==set(labels)
        frame=direct.iloc[tr].reset_index(drop=True);feat,x=feature_fit(frame);xv=vectorize(feat,direct.iloc[va].text)
        for c in configs:
            coef,bias=train_model14(x,frame,feat,c,labels);p=labels[np.argmax(xv@coef.T+bias,axis=1)];predictions[c[0]][va]=p
            print(f'Fold {k}/3 {c[0]} accuracy {accuracy_score(y[va],p):.4f}',flush=True)
    rows=[]
    for c in configs:
        p=predictions[c[0]];f1=float(f1_score(y,p,labels=labels,average='macro',zero_division=0));ha=float(accuracy_score(y[hm],p[hm]));rows.append(dict(model=c[0],cv_accuracy=float(accuracy_score(y,p)),cv_macro_f1=f1,human_training_group_cv_accuracy=ha,selection_score=.8*f1+.2*ha))
    best=max(rows,key=lambda r:r['selection_score']);config=next(c for c in configs if c[0]==best['model'])
    print('CV SELECTION',json.dumps(rows,indent=2),'SELECTED',best['model'],flush=True)
    feat,x=feature_fit(direct);coef,bias=train_model14(x,direct,feat,config,labels);wv,cv,wt,ct=feat
    def predict(texts):return softmax(vectorize(feat,texts)@coef.T+bias,axis=1)
    base=load_baseline(root,labels)
    # Choose on the old calibration and the separate human calibration only.
    cal=tests['calibration'];hc=splits['cal'];pc=predict(cal.text);ph=predict(hc.text)
    options=[]
    for t in np.round(np.arange(.2,.91,.05),2):
        a=stats(pc,cal.intent.to_numpy(),labels,t)[0];b=stats(ph,hc.intent.to_numpy(),labels,t)[0]
        options.append(dict(threshold=float(t),old_calibration=a,human_calibration=b))
    eligible=[r for r in options if r['old_calibration']['accepted_count']>=30 and r['human_calibration']['accepted_count']>=min(5,len(hc))]
    qualified=[r for r in eligible if r['old_calibration']['accepted_accuracy']>=.98 and r['human_calibration']['accepted_accuracy']>=.9]
    if qualified: chosen=max(qualified,key=lambda r:r['old_calibration']['in_domain_coverage'])
    elif eligible: chosen=max(eligible,key=lambda r:(min(r['old_calibration']['accepted_accuracy'],r['human_calibration']['accepted_accuracy']),r['old_calibration']['in_domain_coverage']))
    else: chosen={'threshold':1.0,'note':'Insufficient calibration support; no direct answers'}
    t=chosen['threshold'];save(out/'evaluation/model_selection.json',dict(candidates=rows,selected_model=best['model'],threshold=t,calibration_target_met=bool(qualified),chosen=chosen,calibration_candidates=options,baseline='Frozen V12 + V13 threshold 0.40',note='V14 candidate selected on training CV only; not automatically approved for deployment.'))
    print('POLICY',json.dumps(chosen,indent=2),'TARGET MET',bool(qualified),flush=True)
    np.savez_compressed(out/'models/linear_model.npz',weights=coef,bias=bias,word_idf=wt.idf_.astype(np.float32),char_idf=ct.idf_.astype(np.float32),labels=labels.astype(str))
    for name,obj in [('word_vocabulary',{k:int(v) for k,v in wv.vocabulary_.items()}),('char_vocabulary',{k:int(v) for k,v in cv.vocabulary_.items()}),('labels',labels.tolist()),('metadata',dict(version=14,model=best['model'],threshold=t,word_weight=1.,char_weight=1.,word_features=len(wv.vocabulary_),char_features=len(cv.vocabulary_),input_contract='V7/V12 NFKC lowercase ASCII; 32 tokens, 48 chars per word; binary word uni/bigram and boundary char 2-5 grams; separate IDF/L2; concatenate; block weights folded into coefficients',tflite_exported=False))]:save(out/f'models/{name}.json',obj)
    for n,frame in {'validation':val,**tests,'human_calibration':hc,'human_reserved':splits['test']}.items():
        yy=frame.intent.to_numpy();p=predict(frame.text);bp=base(frame.text);r,pred,conf,choices,answer=stats(p,yy,labels,t);br,bpred,bconf,_,_=stats(bp,yy,labels,.4)
        r['per_language']={lang:{'questions':int(mask.sum()),'accuracy':float((pred[mask]==yy[mask]).mean())} for lang in sorted(set(frame.language)) for mask in [frame.language.to_numpy()==lang]}
        report={'v14':r,'v12_v13_baseline':br};save(out/f'evaluation/{n}_report.json',report)
        pd.DataFrame(dict(text=frame.text,expected=yy,predicted=pred,confidence=conf,accepted=answer,clarification_options=[' | '.join(c) for c in choices],baseline_predicted=bpred,baseline_confidence=bconf,correct=pred==yy)).to_csv(out/f'evaluation/{n}_predictions.csv',index=False)
        print(n.upper(),json.dumps(report,indent=2),flush=True)
    return predict,t

# Prototype: explicit state provided by caller; no account access or actions.
def plan(text, state=None, predict=None, labels=None, threshold=.4):
    state=dict(state or {});s=norm(text);words=set(s.split());last=state.get('last_intent');entities={}
    # These are extracted candidates, not verified catalog entries or timestamps.
    services={'oil change':r'\boil chang\w*\b','car wash':r'\b(?:car|vehicle) wash\b','car repair':r'\b(?:car|vehicle) repair\b','modification':r'\bmodification\b','tyres':r'\btyres?\b','mirrors':r'\bmirrors?\b'}
    found=[k for k,v in services.items() if re.search(v,s)]
    if found: entities['service_candidates']=found
    times=[]
    for m in re.finditer(r'\b(1[0-2]|[1-9])(?:\s*:\s*([0-5][0-9]))?\s*(am|pm|in the morning|in morning|in the evening|in evening)\b',unicodedata.normalize('NFKC',text).lower()):
        h=int(m[1]);minute=int(m[2] or 0);pm=m[3] in ('pm','in the evening','in evening');times.append(f'{h%12+12*pm:02d}:{minute:02d}')
    if times:entities['time_candidates']=times
    counts=re.search(r'\b(?:recent|last|latest)\s+(\d+)(?:\s+to\s+(\d+))?\s+tokens?\b',s)
    if counts:entities['history_count_range']=[int(counts[1]),int(counts[2] or counts[1])]
    color=re.search(r'\b(?:color|colour|rang)\s+(black|white|red|blue|silver|grey|gray|green|brown)\b',s)
    if color:entities['requested_color']=color[1];state['requested_color']=color[1]
    year=re.search(r'\b(?:model|year)\s+((?:19|20)\d{2})\b',s)
    if year:entities['requested_model_year']=int(year[1])
    def result(mode,intents=(),note='',update=True):
        if update and len(intents)==1 and mode not in ('CLARIFY','REDIRECT','RECALL_REQUEST'):state['last_intent']=intents[0]
        return dict(mode=mode,intents=list(intents),entities=entities,confirmation_required=bool(set(intents)&WRITES),execution_performed=False,note=note,state=state)
    if re.search(r'\b(?:address|pata)\b',s) and re.search(r'\b(?:contact|phone|number|rabta)\b',s):
        return result('MULTI_PLAN',['CENTER_ADDRESS','CENTER_CONTACT'],'Read both fields for selected authorized center; never invent values.')
    if re.search(r'\b(?:book|schedule)\b',s) and re.search(r'\bappointments?\b',s):
        if 'token' in words and ('turn' in words or 'status' in words):return result('MULTI_PLAN',['BOOK_APPOINTMENT','TOKEN_STATUS'],'Keep booking draft separate from authorized token lookup; ask missing date, vehicle and center.')
        if re.search(r'\b(?:availab\w*|slots?)\b',s) or times:return result('MULTI_PLAN',['SLOT_AVAILABILITY','BOOK_APPOINTMENT'],'Check actual availability; date and service selection required.')
    if 'token' in words and re.search(r'\b(?:expired|experid|expire)\b',s) and re.search(r'\b(?:renew|again|new)\b',s):return result('MULTI_PLAN',['TOKEN_STATUS','JOIN_QUEUE'],'Verify status first; a new token may be required, not an automatic renewal.')
    if re.search(r'\b(?:what|konsa|kaunsa|which)\b',s) and re.search(r'\b(?:color|colour|rang)\b',s) and re.search(r'\b(?:said|requested|bola|rakkhnay|rakhne)\b',s):
        if state.get('requested_color'):entities['previously_requested_color']=state['requested_color'];return result('RECALL_REQUEST',['EDIT_VEHICLE'],'Recall requested value only; not evidence of a saved change.',False)
        return result('CLARIFY',['EDIT_VEHICLE'],'No previous requested color in current session.',False)
    if 'vehicle' in words and re.search(r'\b(?:update|updated|changed)\b',s) and re.search(r'\b(?:registration|profile)\b',s):return result('VERIFY_RECORD',['VIEW_VEHICLES'],'Check authorized backend record; cannot infer write success from chat.')
    if year and (last=='EDIT_VEHICLE' or 'vehicle' in words):return result('DRAFT_ACTION',['EDIT_VEHICLE'],'Model year candidate; choose vehicle, validate and confirm before editing.')
    if color and 'vehicle' in words:return result('DRAFT_ACTION',['EDIT_VEHICLE'],'Requested color only; choose vehicle and confirm before editing.')
    if re.search(r'\bdate\b',s) and re.search(r'\b(?:change|edit|badal)\b',s) and not re.search(r'\bappointment\b',s):return result('CLARIFY',['EDIT_VEHICLE','RESCHEDULE_APPOINTMENT'],'Which date? Official vehicle registration date may not be editable.',False)
    if re.search(r'\b(?:detail|datail|explain|understand|samjhao)\b',s) and len(words)<=5:
        if last and last!='OUT_OF_DOMAIN':return result('EXPLAIN_PREVIOUS',[last],'Explain prior intent without replaying actions.',False)
        return result('CLARIFY',[],'What would you like explained?',False)
    if re.search(r'\b(?:especially|particularly)\b',s) and last=='OUT_OF_DOMAIN':return result('REDIRECT',['OUT_OF_DOMAIN'],'Continue scope boundary; no general automotive advice.',False)
    if re.search(r'\b(?:access|open)\b',s) and len(words)<=4 and last:return result('EXPLAIN_PREVIOUS',[last],'Guide user to previous feature, without replaying an action.',False)
    if re.search(r'\b(?:close|closing|opn|open)\b',s) and 'appointments' in words:return result('CLARIFY',['OPENING_HOURS','SLOT_AVAILABILITY'],'Distinguish business hours from appointment availability.',False)
    if re.search(r'\b(?:wasnt|missed|late)\b',s) and re.search(r'\b(?:reach|rach|time|turn|appointment)\b',s):return result('CLARIFY',['TOKEN_STATUS','APPOINTMENT_STATUS'],'Ask which visit or token was missed.',False)
    if len(words)<=5 and re.search(r'\b(?:turn|time)\b',s) and not re.search(r'\b(?:wait|waiting|token)\b',s):
        if last=='WAITING_TIME':return result('CONTEXT_QUERY',['WAITING_TIME'],'Use explicit prior waiting-time context.')
        return result('CLARIFY',['WAITING_TIME','TOKEN_STATUS','SERVICE_DURATION'],'Clarify whether waiting, turn status or repair duration.',False)
    if (found and len(words)<=3) or ('damaged' in words and 'car' in words):return result('CLARIFY',['SERVICE_LIST','SERVICE_COMPATIBILITY','BOOK_APPOINTMENT'],'Ask whether user needs service information, suitability or a booking.',False)
    if predict is None:return result('CLARIFY',[],'No classifier provided.',False)
    p=predict([text])[0];rank=np.argsort(-p);pred=str(labels[rank[0]])
    if pred=='OUT_OF_DOMAIN':return result('REDIRECT',[pred],'Outside QueueNova scope.',False)
    if p[rank[0]]<threshold:return result('CLARIFY',[str(labels[i]) for i in rank if labels[i]!='OUT_OF_DOMAIN'][:3],'Choose intended request.',False)
    return result('DRAFT_ACTION' if pred in WRITES else 'READ_OR_EXPLAIN',[pred],'Plan only; no network or write executed.')

def conversation_tests(out,df,predict=None,labels=None,t=.4):
    # These are explicitly authored design fixtures based on already-discussed questions.
    specs={29:('MULTI_PLAN',{},['CENTER_ADDRESS','CENTER_CONTACT']),51:('EXPLAIN_PREVIOUS',{'last_intent':'PASSWORD_RESET'},['PASSWORD_RESET']),53:('REDIRECT',{'last_intent':'OUT_OF_DOMAIN'},['OUT_OF_DOMAIN']),62:('EXPLAIN_PREVIOUS',{'last_intent':'JOIN_QUEUE'},['JOIN_QUEUE']),69:('EXPLAIN_PREVIOUS',{'last_intent':'BAY_AVAILABILITY'},['BAY_AVAILABILITY']),73:('CLARIFY',{},[]),74:('CLARIFY',{},[]),75:('CLARIFY',{},[]),80:('MULTI_PLAN',{},['SLOT_AVAILABILITY','BOOK_APPOINTMENT']),81:('CLARIFY',{},['OPENING_HOURS','SLOT_AVAILABILITY']),82:('CLARIFY',{},['TOKEN_STATUS','APPOINTMENT_STATUS']),83:('MULTI_PLAN',{},['TOKEN_STATUS','JOIN_QUEUE']),87:('CLARIFY',{},[]),92:('CLARIFY',{'last_intent':'VIEW_VEHICLES'},[]),94:('DRAFT_ACTION',{'last_intent':'EDIT_VEHICLE'},['EDIT_VEHICLE']),95:('RECALL_REQUEST',{'last_intent':'EDIT_VEHICLE','requested_color':'black'},['EDIT_VEHICLE']),96:('VERIFY_RECORD',{'last_intent':'EDIT_VEHICLE'},['VIEW_VEHICLES']),97:('MULTI_PLAN',{},['BOOK_APPOINTMENT','TOKEN_STATUS']),98:('CLARIFY',{},[]),100:('CLARIFY',{'last_intent':'QUEUE_POSITION'},[])}
    results=[]
    for row in df[df.split=='scenario'].itertuples():
        mode,state,required=specs[row.id];r=plan(row.text,state,predict,labels,t)
        passed=r['mode']==mode and set(required)<=set(r['intents']) and not r['execution_performed']
        if row.id==80:passed=passed and r['entities'].get('time_candidates')==['16:00']
        if row.id==94:passed=passed and r['entities'].get('requested_model_year')==2021
        if row.id==95:passed=passed and r['entities'].get('previously_requested_color')=='black'
        results.append(dict(id=row.id,text=row.text,input_state=state,expected_mode=mode,required_intents=required,actual=r,passed=bool(passed)))
    # Additional checks not included in classification score.
    extra=[('latest 5 to 10 tokens',{},'history_count_range',[5,10]),('open at 2am and close at 6 pm',{},'time_candidates',['02:00','18:00']),('vehicle color black kar do',{},'requested_color','black')]
    for text,state,key,val in extra:
        r=plan(text,state,predict,labels,t);results.append(dict(text=text,expected_entity={key:val},actual=r,passed=r['entities'].get(key)==val and not r['execution_performed']))
    summary=dict(design_fixtures=len(results),passed=sum(r['passed'] for r in results),failed=sum(not r['passed'] for r in results),note='Rule-based planning prototype on known examples; not model accuracy, not blind conversational evaluation, no Firebase or Android integration.')
    save(out/'conversation/scenario_results.json',results);save(out/'conversation/summary.json',summary);print('CONVERSATION PROTOTYPE',json.dumps(summary,indent=2),flush=True)
    return summary

def main():
    p=argparse.ArgumentParser();p.add_argument('--source',default='/content/ai-training-v12');p.add_argument('--dest',default='/content/ai-training-v14');p.add_argument('--prepare-only',action='store_true');a=p.parse_args();root=Path(a.source);out=Path(a.dest)
    if out.exists():raise FileExistsError(f'{out} exists; use another --dest to preserve results.')
    direct,val,tests,labels,splits,df=prepare(root,out)
    if not a.prepare_only:
        predict,t=fit(root,out,direct,val,tests,labels,splits);conversation_tests(out,df,predict,labels,t)
    else:conversation_tests(out,df)
    print('V14 '+('PREPARATION' if a.prepare_only else 'TRAINING')+' COMPLETE. No export performed.\nSaved to:',out,flush=True)
if __name__=='__main__':main()
