import json
import os
import sys
import time
from pathlib import Path

REPORT_PATH = Path(os.environ.get("ZAP_JSON_REPORT", "report_json.json"))
TARGET_URL = os.environ.get("SURO_STAGING_URL", "")
RUN_ID = os.environ.get("GITHUB_RUN_ID", str(int(time.time())))
RUN_URL = os.environ.get("GITHUB_RUN_URL", "")

if not REPORT_PATH.exists():
    sys.exit(f"ZAP JSON report not found: {REPORT_PATH}")

data = json.loads(REPORT_PATH.read_text(encoding="utf-8"))
sites = data.get("site", [])
if isinstance(sites, dict):
    sites = [sites]

counts = {"high": 0, "medium": 0, "low": 0, "informational": 0}
top_findings = []
risk_map = {"3": "high", "2": "medium", "1": "low", "0": "informational"}

for site in sites:
    for alert in site.get("alerts", []):
        sev = risk_map.get(str(alert.get("riskcode", "0")), "informational")
        counts[sev] += 1
        if sev in ("high", "medium") and len(top_findings) < 10:
            top_findings.append({
                "title": str(alert.get("name", "Alert"))[:140],
                "severity": sev,
                "section": str(alert.get("cweid", "")),
            })

payload = {
    "scanner": "zap",
    "status": "completed",
    "scanMode": "passive_baseline",
    "targetUrl": TARGET_URL,
    "highCount": counts["high"],
    "mediumCount": counts["medium"],
    "lowCount": counts["low"],
    "infoCount": counts["informational"],
    "topFindings": top_findings,
    "runId": RUN_ID,
    "runUrl": RUN_URL,
    "scannedAtMs": int(time.time() * 1000),
}

sa_json = os.environ.get("FIREBASE_SERVICE_ACCOUNT_JSON", "").strip()
if not sa_json:
    print("FIREBASE_SERVICE_ACCOUNT_JSON not set — skipping Firestore sync (artifacts saved).")
    sys.exit(0)

from google.cloud import firestore
from google.oauth2 import service_account

creds = service_account.Credentials.from_service_account_info(json.loads(sa_json))
db = firestore.Client(credentials=creds, project=creds.project_id)
doc_ref = db.collection("suro_security").document("zap")
doc_ref.set(payload)
doc_ref.collection("history").document(RUN_ID).set(payload)
print("Synced OWASP ZAP baseline summary to Firestore suro_security/zap.")
