"""V18 session planner, frozen custom V15 classifier. All actions are proposals only.
Rules are developer-authored; never treat rule routing as model accuracy.
No account records, network access, credentials, or real transactions.
"""
import re
from Nova_AI_V14_Human_Training import norm, WRITES, plan
from Nova_AI_V16_Dialogue import Dialogue as V16

QUEUE={'TOKEN_STATUS','QUEUE_POSITION','WAITING_TIME','JOIN_QUEUE','TOKEN_HISTORY','CANCEL_TOKEN'}
VEHICLE={'VIEW_VEHICLES','EDIT_VEHICLE','REGISTER_VEHICLE','REMOVE_VEHICLE'}
BOOKING={'BOOK_APPOINTMENT','APPOINTMENT_STATUS','SLOT_AVAILABILITY','RESCHEDULE_APPOINTMENT','APPOINTMENT_HISTORY'}
SERVICES={'AC service':r'\b(?:ac|air conditioning|cooling)\b','tyres':r'\b(?:tyres?|tires?|puncture)\b','brakes':r'\bbrakes?\b','car wash':r'\b(?:car wash|washing)\b','engine tuning':r'\b(?:engine tuning|tune up)\b','oil change':r'\boil chang\w*\b','bodywork':r'\b(?:denting|painting|bodywork)\b','alignment':r'\balignment\b'}
COLORS='black|white|red|blue|silver|grey|gray|green|brown|yellow|orange|beige|maroon'

def has(s,pattern):return bool(re.search(pattern,s))

class Dialogue(V16):
    def reset(self):
        super().reset();self.topic=None;self.service=[];self.period=None;self.day=None;self.scope=False;self.requested={}
    def respond(self,text):
        s=norm(text);last=self.context.get('last_intent');topic=self.topic
        def output(mode,intents=(),message='',entities=None):
            intents=list(dict.fromkeys(intents));e=dict(entities or {})
            self.options=[]
            if mode=='CLARIFY':self.options=[i for i in intents if i!='OUT_OF_DOMAIN'][:3]
            if mode in ('DRAFT_ACTION','MULTI_PLAN') and set(intents)&WRITES:self.draft={'intents':intents,'entities':e}
            elif mode!='RECALL_REQUEST':self.draft=None
            if mode not in ('CLARIFY','REDIRECT','DISCARD','RECALL_REQUEST') and intents:
                self.context['last_intent']=intents[-1]
                group=set(intents)
                if group&QUEUE:self.topic='queue'
                elif group&VEHICLE:self.topic='vehicle'
                elif group&BOOKING:self.topic='booking'
                elif group&{'SERVICE_LIST','SERVICE_COMPATIBILITY','SERVICE_PRICE','SERVICE_DURATION','SERVICE_STATUS'}:self.topic='service'
            return dict(mode=mode,intents=intents,message=message,entities=e,execution_performed=False,confirmation_required=bool(set(intents)&WRITES and mode in ('DRAFT_ACTION','MULTI_PLAN','REVIEW_REQUIRED')))
        def read(*intents,entities=None):return output('MULTI_PLAN' if len(intents)>1 else 'READ_OR_EXPLAIN',intents,'Retrieve authorized information for '+', '.join(i.lower().replace('_',' ') for i in intents)+'. Live records are not connected.',entities)
        def draft(intent,entities=None):return output('DRAFT_ACTION',[intent],'Draft only. Select the correct record, verify details and review before submitting. Nothing has changed.',entities)
        # Explicit reset and confirmation delegated to the legacy state machine.
        if s in ('start over','reset conversation','clear chat','new conversation','yes','confirm','haan','han','proceed','ok','okay','no','nahi','never mind','cancel request','cancel draft','nah') or re.fullmatch(r'(?:option )?[1-3]',s) or s in [norm(x.replace('_',' ')) for x in self.options]:
            r=super().respond(text)
            if r['mode'] in ('DRAFT_ACTION','READ_OR_EXPLAIN') and r['intents']:
                i=r['intents'][0]
                if i in QUEUE:self.topic='queue'
                elif i in VEHICLE:self.topic='vehicle'
                elif i in BOOKING:self.topic='booking'
            return r
        # Negation applies to the pending action, not a real appointment cancellation.
        stop=has(s,r'\b(?:rehne do|rehnay do|leave it|forget it|never mind|changed my mind|choro|chhor do)\b')
        neg=has(s,r'\b(?:book na|booking na|don t book|do not book|dont book|not book|book mat|cancel mat|cancel na|don t cancel|do not cancel|dont cancel)\b')
        if (stop and neg) or (neg and not has(s,r'\b(?:but|lekin|magar)\b')):
            return output('DISCARD',message='No request will be submitted. Any pending draft is cleared.')
        # Explicit external topic with no service/queue request; mixed scope is clarified.
        external=has(s,r'\b(?:gaming|laptop|processor|football|worldcup|world cup|cricket|dollar|exchange rate|weather|president|bitcoin|stock market|movie|recipe)\b')
        domain=has(s,r'\b(?:booking|appointment|apointment|queue|token|workshop|service center|mechanic|vehicle|gari|car|bike)\b')
        if external and not domain:
            self.scope=True;return output('REDIRECT',['OUT_OF_DOMAIN'],'I can help with QueueNova services, vehicles, queues and appointments, not that external topic.')
        if external and domain and has(s,r'\b(?:and|aur|also|bhi)\b'):
            return output('CLARIFY',['SERVICE_LIST','BOOK_APPOINTMENT'],'I can handle the QueueNova part. Which service request should we continue?')
        if domain:self.scope=False
        elif self.scope and has(s,r'\b(?:especially|particularly|which one|konsa best|best konsa)\b'):
            return output('REDIRECT',['OUT_OF_DOMAIN'],'That is outside QueueNova scope.')
        # Session context stores requested values, not verified database fields.
        recall=has(s,r'\b(?:what|which|konsa|kaunsa|kon sa|kya)\b') and has(s,r'\b(?:color|colour|rang|year|saal)\b') and has(s,r'\b(?:said|say|told|tell|requested|bola|btaya|bataya|mention|mentioned|rakkhnay)\b')
        if recall:
            key='requested_model_year' if has(s,r'\b(?:year|saal)\b') else 'requested_color'
            if key in self.requested:
                v=self.requested[key];return output('RECALL_REQUEST',['EDIT_VEHICLE'],f'You previously requested {v}. This is not a verified saved change.',{'previously_'+key:v})
            return output('CLARIFY',['EDIT_VEHICLE'],'No such requested value in this session.')
        veh=has(s,r'\b(?:car|cars|vehicle|vehicles|gari|garian|gaari|corolla|civic|bike|motorcycle)\b')
        change=has(s,r'\b(?:update|change|edit|set|krdo|kardo|kar do|kr do|krna|karna|badal|make)\b')
        colors=re.findall(r'\b('+COLORS+r')\b',s)
        year=re.search(r'\b(?:model\s+year|model|year)\s+(?:(?:b|bhi|to|is)\s+)*((?:19|20)\d{2})\b',s)
        if change and (veh or topic=='vehicle' or has(s,r'\b(?:vehicle|model year)\b')) and (colors or year):
            e={}
            # Multiple conflicting colors require clarification unless correction clearly says X not Y.
            if len(set(colors))>1 and not has(s,r'\b'+colors[0]+r'\s+not\s+'+colors[1]+r'\b'):
                return output('CLARIFY',['EDIT_VEHICLE'],'Which single color should be requested?')
            if colors:
                if has(s,r'\bnot\s+'+colors[0]+r'\b'):return output('CLARIFY',['EDIT_VEHICLE'],'Which color do you want instead?')
                e['requested_color']=colors[0]
            if year:e['requested_model_year']=int(year[1])
            self.requested.update(e);self.context.update(e)
            if self.draft and self.draft['intents']==['EDIT_VEHICLE']:e={**self.draft['entities'],**e}
            return draft('EDIT_VEHICLE',e)
        if veh and has(s,r'\b(?:register|registration|add|registered)\b') and has(s,r'\b(?:how|kese|kaise|kesy|new|another|nayi|hoti|can i)\b') and not has(s,r'\b(?:my registered|show|view|dikhao|kitni)\b'):
            return draft('REGISTER_VEHICLE')
        # Explicit split requests: independently classify clearly specified read clauses.
        if has(s,r'\b(?:and|aur|also|bhi)\b'):
            intents=[]
            if has(s,r'\b(?:rate|price|prices|cost|kharcha|charges)\b') and has(s,r'\b(?:service|tyre|tyres|repair|wash|alignment)\b'):intents.append('SERVICE_PRICE')
            if has(s,r'\b(?:booking|appointment|apointment)\b') and has(s,r'\b(?:status|confirmed|active)\b'):intents.append('APPOINTMENT_STATUS')
            if has(s,r'\b(?:center|centre|workshop)\b') and has(s,r'\b(?:number|contact|phone|no|rabta)\b'):intents.append('CENTER_CONTACT')
            if has(s,r'\b(?:center|centre|workshop|address)\b') and has(s,r'\b(?:location|address|pata|map)\b'):intents.append('CENTER_ADDRESS')
            if len(intents)>1:return read(*intents)
        found=[k for k,v in SERVICES.items() if has(s,v)]
        if found:self.service=found
        day=re.search(r'\b(today|tomorrow|kal|aj|aaj|monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b',s)
        period=re.search(r'\b(morning|subha|subah|afternoon|dopahar|dupehar|evening|shaam|sham)\b',s)
        if day:self.day=day[1]
        if period:self.period=period[1]
        e={}
        if self.service:e['service_candidates']=self.service.copy()
        if self.day:e['requested_day_text']=self.day
        if self.period:e['requested_period']=self.period
        if has(s,r'\b(?:book|booking|appointment|apointment)\b') and has(s,r'\b(?:confirm mat|confirm na|do not confirm|don t confirm|not confirm|not submit|without confirming)\b') and not neg:
            return draft('BOOK_APPOINTMENT',e)
        if (topic=='queue' or last in QUEUE) and not has(s,r'\b(?:repair|service|fix|work|booking|appointment|slot)\b'):
            if has(s,r'\b(?:kitni dair|kitna time|kitni der|how long|how much longer|how many minutes|how many mins|more minutes|more mins)\b'):
                return output('CONTEXT_QUERY',['WAITING_TIME'],'Check live queue estimate for the relevant token.',{})
            if has(s,r'\b(?:how many|kitne|kitnay)\b') and has(s,r'\b(?:ahead|before|agay|aage|agaye|log)\b'):
                return output('CONTEXT_QUERY',['QUEUE_POSITION'],'Check live queue position.',{})
        if (topic=='booking' or last=='SLOT_AVAILABILITY') and period and len(s.split())<=9 and not has(s,r'\b(?:cancel|book|reschedule|change|repair|open|close|price)\b'):
            return output('CONTEXT_QUERY',['SLOT_AVAILABILITY'],'Check actual slots matching the requested date and time period.',e)
        if has(s,r'\b(?:slot|slots)\b') and has(s,r'\b(?:free|available|availab\w*|khali|mil|open)\b') and not has(s,r'\b(?:book|cancel|reschedule)\b'):
            return read('SLOT_AVAILABILITY',entities=e)
        if (found or topic=='service' or self.service) and has(s,r'\b(?:not working|theek nai|theek nahi|kharab|bilkul ni|bilkul nhi|no cooling|cooling nahi|cooling nai|stopped working|broken|doesn t work)\b'):
            self.topic='service';return output('CLARIFY',['SERVICE_COMPATIBILITY','SERVICE_LIST','BOOK_APPOINTMENT'],'Do you want to check service suitability, available services, or book a visit? I cannot diagnose the fault.',e)
        # Fall back to the existing model and inherited safe planner for all other messages.
        r=super().respond(text)
        if r['mode']=='CLARIFY' and set(r['intents'])&{'SERVICE_COMPATIBILITY','SERVICE_LIST'} and found:self.topic='service'
        if r['mode'] in ('READ_OR_EXPLAIN','DRAFT_ACTION','CONTEXT_QUERY','MULTI_PLAN'):
            group=set(r['intents'])
            if group&QUEUE:self.topic='queue'
            elif group&VEHICLE:self.topic='vehicle'
            elif group&BOOKING:self.topic='booking'
            elif group&{'SERVICE_LIST','SERVICE_COMPATIBILITY','SERVICE_PRICE','SERVICE_STATUS'}:self.topic='service'
            if group&{'BOOK_APPOINTMENT','SLOT_AVAILABILITY','SERVICE_COMPATIBILITY'}:
                r['entities']={**e,**r['entities']}
                if self.draft:self.draft['entities']=r['entities'].copy()
            if 'EDIT_VEHICLE' in group and r['mode']=='DRAFT_ACTION':self.requested.update({k:v for k,v in r['entities'].items() if k.startswith('requested_')})
        if r['mode']=='REDIRECT':self.scope=True
        return r
