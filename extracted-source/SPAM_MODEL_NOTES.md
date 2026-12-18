# SMS Nova on-device Persian spam model

This source snapshot includes a compact, local linear model in `app/src/main/assets/spam.lin` and its integrity/version manifest.

## Integration

- `SpamTextNormalizer.kt` ports normalizer v1 from `sms-spam-dataset-main`.
- `SpamFeatureExtractor.kt` ports word 1–3 grams and character 1–4 grams.
- `LinearSpamModel.kt` reads the `GLM1` gzip/binary model format and validates the manifest SHA-256, byte size, normalizer version, and feature version before loading.
- `SpamFilter.kt` combines the model with the existing blocked-number, whitelist, and user-keyword rules.
- `SmsReceiver` and `SmsRepository` use the same filter. Known contacts, banking-like messages, and OTP messages are protected from automatic classification; explicit user block/keyword rules remain in force.

## First-pass model provenance

The supplied data file contained 9,242 rows. After normalizing, dropping empty rows, merging exact normalized duplicates, and discarding texts that had contradictory labels, 9,146 unique rows remained (6,405 spam and 2,741 ham).

The included first-pass linear classifier was trained with a weighted logistic-loss SGD model over the same TF-IDF word/character feature design. It is exported in the compact format consumed by the Android reader. This is a compatible first-pass model, not a byte-for-byte output of the supplied ML.NET Trainer; retraining with the original .NET Trainer may produce different weights and metrics.

Five-fold stratified cross-validation on the deduplicated dataset produced:

- Macro accuracy (balanced accuracy): 95.02%.
- AUC: 0.9887.
- Operating threshold: 0.68684.
- Held-out ham classified as spam: 3.98%.
- Held-out spam caught: 93.91%.

The supplied probe set was also checked: all 16 ham probes scored below the operating threshold, and all 5 spam probes scored above it. These are dataset/probe results, not a guarantee of real-world accuracy. The dataset may not represent every sender, campaign, or newer scam pattern.

## Important limitations

- Model scores are local to the current dataset and should be validated with real-world, consented examples before aggressive automatic deletion. SMS Nova currently routes spam to its existing spam conversation state; it does not delete message contents.
- The current `BankingClassifier` is heuristic. The protection rule reduces false positives but cannot prove a message is genuine or safe.
- The model is optional at runtime: if the asset or manifest is missing, incompatible, or fails integrity checks, the existing rule-based filter remains active.
- Keep the normalizer/feature versions in sync with any future model retraining. Increment versions whenever their behavior changes.
