"""Offline intent and dialogue test; never executes a transaction."""
import json
from pathlib import Path
import numpy as np
from Nova_AI_V14_Human_Training import load_baseline
from Nova_AI_V19_Dialogue import Dialogue, POLICY
root=Path(__file__).resolve().parent
labels=np.array(json.loads((root/'models/labels.json').read_text()))
policy=POLICY
predict=load_baseline(root,labels)
nova=Dialogue(predict,labels,policy)
if __name__=='__main__':
    print('Nova AI V19 — offline dialogue planner. Type exit to stop, start over to reset.')
    while True:
        try:q=input('You: ').strip()
        except (EOFError,KeyboardInterrupt):break
        if q.lower()=='exit':break
        if not q:continue
        r=nova.respond(q);print('Nova AI:',r['message']);print(json.dumps(r,indent=2,ensure_ascii=False))
