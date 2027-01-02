import json
import os
import sys
import time
from pathlib import Path
import requests

MOBSF_URL = os.environ.get("MOBSF_URL", "http://127.0.0.1:8000").rstrip("/")
MOBSF_API_KEY = os.environ["MOBSF_API_KEY"]
TARGET_FILE = Path(os.environ["TARGET_FILE"])
REPORT_DIR = Path(os.environ.get("REPORT_DIR", "mobsf-reports"))
RUN_ID = os.environ.get("GITHUB_RUN_ID", str(int(time.time())))
RUN_URL = os.environ.get("GITHUB_RUN_URL", "")
HEADERS = {"Authorization": MOBSF_API_KEY}

REPORT_DIR.mkdir(parents=True, exist_ok=True)

if not TARGET_FILE.exists():
    sys.exit(f"Target file not found: {TARGET_FILE}")

print(f"Uploading {TARGET_FILE.name} to MobSF...")
with TARGET_FILE.open("rb") as f:
    upload_res = requests.post(
        f"{MOBSF_URL}/api/v1/upload",
        files={"file": (TARGET_FILE.name, f, "application/octet-stream")},
        headers=HEADERS,
        timeout=300,
    )
upload_res.raise_for_status()
upload_data = upload_res.json()
file_hash = upload_data["hash"]

print("Running MobSF static analysis...")
scan_res = requests.post(
    f"{MOBSF_URL}/api/v1/scan",
    data={"hash": file_hash, "re_scan": "0"},
    headers=HEADERS,
    timeout=600,
)
scan_res.raise_for_status()

print("Fetching JSON and PDF reports...")
json_res = requests.post(
    f"{MOBSF_URL}/api/v1/report_json",
    data={"hash": file_hash},
    headers=HEADERS,
    timeout=180,
)
json_res.raise_for_status()
report = json_res.json()
(REPORT_DIR / "mobsf-report.json").write_text(json.dumps(report, indent=2), encoding="utf-8")

pdf_res = requests.post(
    f"{MOBSF_URL}/api/v1/download_pdf",
    data={"hash": file_hash},
    headers=HEADERS,
    timeout=180,
)
if pdf_res.ok:
    (REPORT_DIR / "mobsf-report.pdf").write_bytes(pdf_res.content)

appsec = report.get("appsec", {}) if isinstance(report.get("appsec"), dict) else {}
high_list = appsec.get("high", []) if isinstance(appsec.get("high"), list) else []
warn_list = appsec.get("warning", []) if isinstance(appsec.get("warning"), list) else []
info_list = appsec.get("info", []) if isinstance(appsec.get("info"), list) else []
score = appsec.get("security_score", report.get("security_score", None))

top_findings = []
for item in (high_list[:5] + warn_list[:5]):
    if isinstance(item, dict):
        top_findings.append({
            "title": str(item.get("title", "Finding"))[:140],
            "severity": "high" if item in high_list else "warning",
            "section": str(item.get("section", ""))[:60],
        })

payload = {
    "scanner": "mobsf",
    "status": "completed",
    "fileName": TARGET_FILE.name,
    "fileHash": file_hash,
    "appName": str(report.get("app_name", "Suro Music")),
    "appVersion": str(report.get("version_name", "")),
    "securityScore": int(score) if isinstance(score, (int, float)) else None,
    "highCount": len(high_list),
    "warningCount": len(warn_list),
    "infoCount": len(info_list),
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
doc_ref = db.collection("suro_security").document("mobsf")
doc_ref.set(payload)
doc_ref.collection("history").document(RUN_ID).set(payload)
print("Synced MobSF report summary to Firestore suro_security/mobsf.")
