#!/home/dom/.local/share/play-tools/bin/python
"""Upload the release AAB to a Google Play track as a draft release.

Usage: scripts/play-upload.py [track] [status]   (defaults: internal draft)
"""
import sys
from pathlib import Path

from google.oauth2 import service_account
from googleapiclient.discovery import build
from googleapiclient.http import MediaFileUpload

PACKAGE = "com.pinktakhyper.bindi_reminders"
KEY = Path.home() / ".config/google-play/service-account.json"
AAB = Path(__file__).resolve().parent.parent / "app/build/outputs/bundle/release/app-release.aab"

track = sys.argv[1] if len(sys.argv) > 1 else "internal"
status = sys.argv[2] if len(sys.argv) > 2 else "draft"
creds = service_account.Credentials.from_service_account_file(
    KEY, scopes=["https://www.googleapis.com/auth/androidpublisher"])
api = build("androidpublisher", "v3", credentials=creds, cache_discovery=False)
edit = api.edits().insert(packageName=PACKAGE, body={}).execute()["id"]
bundle = api.edits().bundles().upload(
    packageName=PACKAGE, editId=edit,
    media_body=MediaFileUpload(AAB, mimetype="application/octet-stream", resumable=True),
).execute()
print("uploaded versionCode", bundle["versionCode"])
api.edits().tracks().update(
    packageName=PACKAGE, editId=edit, track=track,
    body={"track": track, "releases": [{
        "status": status,
        "versionCodes": [str(bundle["versionCode"])],
    }]},
).execute()
api.edits().commit(packageName=PACKAGE, editId=edit).execute()
print("committed to", track, status)
