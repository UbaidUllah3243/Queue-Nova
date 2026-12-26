"""V19 release candidate: conservative fallback confidence gate. No writes."""
from Nova_AI_V18_Dialogue import Dialogue as V18
from Nova_AI_V14_Human_Training import norm
import re

POLICY={'threshold':0.55,'margin':0.25,'ood_threshold':0.4,'ood_margin':0.15}

class Dialogue(V18):
    def respond(self,text):
        # Ambiguous references to the next token can mean own ticket ID or turn order.
        # Ask for explicit distinction rather than trusting the classifier's confidence.
        s=norm(text)
        if (re.search(r'\b(?:next|agla|agli)\b',s) and
            re.search(r'\b(?:token|ticket|number|numbr)\b',s) and
            re.search(r'\b(?:my|mine|mera|meri|me|i)\b',s) and
            not re.search(r'\b(?:book|join|cancel|delete|remove|history|qr|when|time|minutes|dair)\b',s)):
            self.draft=None;self.options=['QUEUE_POSITION','TOKEN_STATUS']
            return dict(mode='CLARIFY',intents=self.options.copy(),message='Do you mean whether your turn is next, or the number/status of your own token?',entities={},execution_performed=False,confirmation_required=False)
        return super().respond(text)
