#!/home/dom/.local/share/play-tools/bin/python
"""Push the store listing text and graphics in deployment/ to Google Play.

Reads copy from deployment/store-listing.md and uploads images, replacing any
already on the listing. Opens one edit and commits it. Usage:
  scripts/play-listing.py [--dry-run]
"""
import re
import sys
from pathlib import Path

from google.oauth2 import service_account
from googleapiclient.discovery import build
from googleapiclient.http import MediaFileUpload

PACKAGE = "com.pinktakhyper.bindi_reminders"
LANGUAGE = "en-AU"
KEY = Path.home() / ".config/google-play/service-account.json"
ROOT = Path(__file__).resolve().parent.parent
DEPLOY = ROOT / "deployment"

IMAGES = {
    "icon": ["ic_launcher-playstore.png"],
    "featureGraphic": ["feature_graphic.png"],
    "phoneScreenshots": [
        "two-part_phone_graphics.page_1.png",
        "two-part_phone_graphics.page_2.png",
        "phone_graphics.unlock.png",
        "phone_graphics.history.png",
    ],
    "sevenInchScreenshots": ["tablet_graphics.today.png"],
    "tenInchScreenshots": ["tablet_graphics.today.png"],
}


def section(markdown, heading):
    pattern = rf"## {re.escape(heading)}[^\n]*\n\n```\n(.*?)\n```"
    return re.search(pattern, markdown, re.S).group(1).strip()


def main():
    dry = "--dry-run" in sys.argv
    md = (DEPLOY / "store-listing.md").read_text()
    listing = {
        "language": LANGUAGE,
        "title": section(md, "App name"),
        "shortDescription": section(md, "Short description"),
        "fullDescription": section(md, "Full description"),
    }
    assert len(listing["title"]) <= 30
    assert len(listing["shortDescription"]) <= 80
    assert len(listing["fullDescription"]) <= 4000
    if dry:
        print(listing)
        return
    creds = service_account.Credentials.from_service_account_file(
        KEY, scopes=["https://www.googleapis.com/auth/androidpublisher"])
    api = build("androidpublisher", "v3", credentials=creds, cache_discovery=False)
    edit = api.edits().insert(packageName=PACKAGE, body={}).execute()["id"]
    api.edits().listings().update(
        packageName=PACKAGE, editId=edit, language=LANGUAGE, body=listing).execute()
    for image_type, names in IMAGES.items():
        api.edits().images().deleteall(
            packageName=PACKAGE, editId=edit, language=LANGUAGE,
            imageType=image_type).execute()
        for name in names:
            api.edits().images().upload(
                packageName=PACKAGE, editId=edit, language=LANGUAGE,
                imageType=image_type,
                media_body=MediaFileUpload(DEPLOY / name, mimetype="image/png"),
            ).execute()
            print("uploaded", image_type, name)
    api.edits().commit(packageName=PACKAGE, editId=edit).execute()
    print("committed")


main()
