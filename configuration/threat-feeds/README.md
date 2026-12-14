# Operator threat-feed files

Put CSV files here to load your own indicators. The `feed-importer` service
(Compose profile `threat-feeds`) reads every `*.csv` file in this folder at each run.
Each file becomes its own source, `local:<file name>`.

Header and columns:

```csv
kind,value,classification,confidence
domain,phish.example.invalid,phishing,0.9
url,https://login.example.invalid/verify,phishing,0.8
phone,+91 90000 00000,scam,0.7
payment_identifier,fraud@examplebank,fraud,0.7
```

- `kind`: `domain`, `url`, `phone` or `payment_identifier`
- `classification`: `phishing`, `malware`, `scam`, `spam`, `fraud` or `malicious`
- `confidence`: 0 to 1. It is a trust weight, not a calibrated probability.

Only add data you are allowed to use. Do not put personal data here: these indicators are
published to every phone through `/api/v1/threats/delta`.
