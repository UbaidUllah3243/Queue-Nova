Nova AI V19 — final verification candidate, frozen V15 classifier

Run in the existing Colab notebook, not original V1 export cells:
  python Evaluate_V19.py --out /content/v19-recheck
  python Export_V19_TFLite.py --check-only --out /content/v19-export-readiness
  python Interactive_V19.py
Use new output directories on reruns. No TensorFlow needed for check-only.

V19 deliberately raises fallback confidence to 0.55 and margin to 0.25, and
clarifies ambiguous next-ticket questions. Historical errors informed policy;
all results are diagnostic. 132/132 direct historical routes vs 162/171 for V18.
Coverage drops from 73.08% to 56.41%. Raw classifier accuracy remains 87.92%.
All previous 83 scripted turns pass, 28/30 newly authored checks pass. Failures:
rescheduling follow-up 'make it after lunch' and external anthem question.
These are preserved rather than tuned away. No blind human evaluation.
No live Firebase access, actual booking, verified factual answers or writes.

Section 6 preparation: the export script has a locally tested NumPy feature
parity check, but TensorFlow is unavailable in the local environment. Actual
conversion and TFLite interpreter verification have NOT been performed.
Only after approval and successful Colab check, run:
  python Export_V19_TFLite.py --export --out /content/v19-tflite
This exports only the trained linear classifier (Dense + Softmax built-ins).
The input is a 23409-dimensional preprocessed float32 feature vector, not text.
Android Java must reproduce NFKC ASCII tokenization (32 tokens, 48 chars each),
binary word uni/bigrams and boundary char 2-5 grams, separate IDF and L2 norms,
block weights and concatenation; then port the dialogue logic separately.
Check Java prediction parity before deployment. The interpreter report must pass.
Retain the notebook, V14-V18 backups, dataset provenance and original training
scripts for viva. No claim that rule regression is neural model accuracy.
