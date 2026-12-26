"""Section 6 candidate export. Input is preprocessed float32 features, not raw text.
Run --check-only for NumPy/reference parity without TensorFlow. Run --export
only after approving the candidate; checks actual interpreter on every case.
"""
import argparse, json, re, unicodedata, hashlib
from pathlib import Path
import numpy as np
import pandas as pd
from Nova_AI_V14_Human_Training import load_baseline,save
from Nova_AI_V16_Dialogue import evaluate
from Nova_AI_V19_Dialogue import POLICY

class Features:
    def __init__(self,root):
        self.z=np.load(root/'models/linear_model.npz',allow_pickle=False)
        self.w=json.loads((root/'models/word_vocabulary.json').read_text());self.c=json.loads((root/'models/char_vocabulary.json').read_text());self.meta=json.loads((root/'models/metadata.json').read_text())
        self.dim=len(self.w)+len(self.c)
        assert self.z['weights'].shape==(len(self.z['labels']),self.dim)
        assert sorted(self.w.values())==list(range(len(self.w))) and sorted(self.c.values())==list(range(len(self.c)))
    def encode(self,text):
        tokens=[w[:48] for w in re.findall(r'[a-z0-9]+',unicodedata.normalize('NFKC',str(text)).lower())[:32]]
        wf={'w:'+w for w in tokens}|{'b:'+a+' '+b for a,b in zip(tokens,tokens[1:])};cf=set()
        for w in tokens:
            w='^'+w+'$'
            for n in range(2,6):cf.update('c:'+w[i:i+n] for i in range(len(w)-n+1))
        blocks=[]
        for feats,vocab,idf,key in [(wf,self.w,self.z['word_idf'],'word_weight'),(cf,self.c,self.z['char_idf'],'char_weight')]:
            x=np.zeros(len(vocab),dtype=np.float64)
            idx=[vocab[k] for k in feats if k in vocab];x[idx]=idf[idx];norm=np.linalg.norm(x)
            if norm:x/=norm
            blocks.append(x*self.meta[key])
        return np.concatenate(blocks).astype(np.float32)
    def probabilities(self,x):
        logits=x@self.z['weights'].T+self.z['bias'];logits-=logits.max(axis=1,keepdims=True);ex=np.exp(logits);return ex/ex.sum(axis=1,keepdims=True)

def compare(reference,actual,labels):
    assert reference.shape==actual.shape and np.isfinite(actual).all()
    y=np.full(len(reference),'OUT_OF_DOMAIN');_,a=evaluate(reference,y,labels,POLICY);_,b=evaluate(actual,y,labels,POLICY)
    return dict(rows=len(reference),max_abs_probability_error=float(np.max(np.abs(reference-actual))),top1_mismatches=int((a.predicted!=b.predicted).sum()),policy_decision_mismatches=int((a.decision!=b.decision).sum()),probability_sum_max_error=float(np.max(np.abs(actual.sum(axis=1)-1))))
def passed(r):return r['max_abs_probability_error']<=1e-5 and not r['top1_mismatches'] and not r['policy_decision_mismatches'] and r['probability_sum_max_error']<=1e-5

def run(root,out,export):
    root,out=Path(root),Path(out);out.mkdir(parents=True,exist_ok=False)
    labels=np.array(json.loads((root/'models/labels.json').read_text()));f=Features(root);predict=load_baseline(root,labels);assert np.array_equal(labels,f.z['labels'])
    texts=[];sets={}
    for name,path in [('historical',root/'dataset/independent_test.csv'),('v17',root/'V17_Standalone.csv'),('human_reserved',root/'dataset/human_test.csv'),('calibration',root/'dataset/calibration.csv'),('human_calibration',root/'dataset/human_cal.csv')]:
        vals=pd.read_csv(path,keep_default_na=False).text.tolist();sets[name]=len(vals);texts.extend(vals)
    edge=['','!!!','ＴＯＫＥＮ １２','CAR car Car','é','  oil   change! ','x'*120,' '.join(['queue']*50),'\t\n','12345'];texts.extend(edge);sets['edge']=len(edge)
    reference=predict(texts);x=np.stack([f.encode(t) for t in texts]);actual=f.probabilities(x)
    report={'input_shape':[1,f.dim],'input_dtype':'float32','output_shape':[1,len(labels)],'output_dtype':'float32','test_sets':sets,'numpy_parity':compare(reference,actual,labels),'tflite_exported':False,'tflite_verified':False,'model_sha256':hashlib.sha256((root/'models/linear_model.npz').read_bytes()).hexdigest()}
    save(out/'parity_report.json',report);assert passed(report['numpy_parity']),report
    if export:
        import tensorflow as tf
        # One dense classifier and softmax, fitted weights only. No retraining.
        model=tf.keras.Sequential([tf.keras.Input(batch_shape=(1,f.dim),dtype=tf.float32),tf.keras.layers.Dense(len(labels),activation='softmax')]);model.layers[-1].set_weights([f.z['weights'].T,f.z['bias']]);converter=tf.lite.TFLiteConverter.from_keras_model(model);converter.target_spec.supported_ops=[tf.lite.OpsSet.TFLITE_BUILTINS];blob=converter.convert();path=out/'nova_v19.tflite';path.write_bytes(blob);report['tflite_exported']=True
        interpreter=tf.lite.Interpreter(model_path=str(path),num_threads=1);interpreter.allocate_tensors();i=interpreter.get_input_details()[0];o=interpreter.get_output_details()[0];assert list(i['shape'])==[1,f.dim] and i['dtype']==np.float32 and list(o['shape'])==[1,len(labels)] and o['dtype']==np.float32
        results=[]
        for row in x:
            interpreter.set_tensor(i['index'],row[None,:]);interpreter.invoke();results.append(interpreter.get_tensor(o['index'])[0].copy())
        report['tflite_parity']=compare(reference,np.stack(results),labels);report['tflite_verified']=passed(report['tflite_parity']);report['tflite_sha256']=hashlib.sha256(blob).hexdigest();report['tflite_size_bytes']=len(blob);save(out/'parity_report.json',report);assert report['tflite_verified'],report
        # Android must implement identical preprocessing separately; no dialogue logic inside TFLite.
        import shutil
        for name in ('labels.json','word_vocabulary.json','char_vocabulary.json','metadata.json'):shutil.copyfile(root/'models'/name,out/name)
        np.asarray(f.z['word_idf'],dtype='<f4').tofile(out/'word_idf.f32le');np.asarray(f.z['char_idf'],dtype='<f4').tofile(out/'char_idf.f32le');save(out/'policy.json',POLICY)
    print(json.dumps(report,indent=2))
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('--source',default=str(Path(__file__).resolve().parent));p.add_argument('--out',required=True);g=p.add_mutually_exclusive_group(required=True);g.add_argument('--check-only',action='store_true');g.add_argument('--export',action='store_true');a=p.parse_args();run(a.source,a.out,a.export)
