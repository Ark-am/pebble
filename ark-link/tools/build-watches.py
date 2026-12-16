#!/usr/bin/env python3
"""Build and stage Pebble Store updates separately from the Play release."""
import hashlib
import json
from pathlib import Path
import subprocess
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "watch-output"
PACKAGE = "com.arkam.companion"
PLAY = f"https://play.google.com/store/apps/details?id={PACKAGE}"
# Existing store identities must survive a companion migration.
APPS = {
    "phone-dialer": ("8269f312-4d4c-4149-95fa-9f5042fcf467", "535ac1ed5b164fcbac2ddc85"),
    "phone-sound-mode": ("9e7fbef8-d934-4538-ae25-11f29029b3a4", "phone-sound-mode_a3e613e0ba964d40820b6b88"),
    "phone-voice-commands": ("01430625-332e-46aa-b212-89d36377c0a5", "phone-voice-commands_d748d62b5c664410a7fd62bb"),
}
NOTES = {
    "phone-dialer": "The Recent calls list now shows the last 50 calls you started with Phone Dialer. You can clear them on your phone.",
    "phone-sound-mode": "Allow Do Not Disturb access to change the ringer. You can leave contacts and calls off.",
    "phone-voice-commands": "Texts open as drafts for review and sending on your phone. Choose whether to allow calls and contacts.",
}


def verify(pbw, package, uuid):
    expected = package["pebble"]
    with ZipFile(pbw) as bundle:
        if bundle.testzip() is not None:
            raise ValueError(f"Corrupt PBW: {pbw}")
        info = json.loads(bundle.read("appinfo.json"))
        if (info["uuid"] != uuid or info["versionLabel"] != package["version"]
                or info["messageKeys"] != expected["messageKeys"]
                or info["targetPlatforms"] != expected["targetPlatforms"]
                or info["companionApp"]["android"] != {"url": PLAY, "apps": [{"package": PACKAGE}]}):
            raise ValueError(f"Wrong identity, protocol, platforms or companion in {pbw}")
        if "configurable" in expected.get("capabilities", []):
            bundle.getinfo("pebble-js-app.js")
        for platform in expected["targetPlatforms"]:
            manifest = json.loads(bundle.read(f"{platform}/manifest.json"))
            for section in ("application", "resources"):
                entry = manifest[section]
                size = bundle.getinfo(f"{platform}/{entry['name']}").file_size
                if not size or size != entry["size"]:
                    raise ValueError(f"Invalid {platform} {section} in {pbw}")


def main():
    assets = {}
    lines = ["# Ark-Link · Pebble Store updates", "",
             f"1. Confirm [Ark-Link]({PLAY}) is available on Google Play.",
             "2. In the Pebble developer dashboard, upload each PBW as an update to its existing listing. "
             "Use the matching description and release notes. Keep the existing artwork.",
             "3. Confirm each listing shows the new version and links to Ark-Link. "
             "Replace the old APK links on the Ark-am website with the Google Play link.",
             "4. Ask users to update their watch apps, install Ark-Link and enable the apps they use. "
             "Choose permissions again in Ark-Link. The previous Android apps can then be removed.", "",
             "Only the updated watch apps route messages to `com.arkam.companion`. "
             "These files are for the Pebble Store. Google Play receives the Android App Bundle separately."]
    for name, (uuid, store_id) in APPS.items():
        source = ROOT.parent / name
        package = json.loads((source / "package.json").read_text())
        subprocess.run(["pebble", "build"], cwd=source, check=True)
        pbw = source / "build" / f"{name}.pbw"
        verify(pbw, package, uuid)
        version = package["version"]
        filename = f"{name}-{version}.pbw"
        description = (source if name == "phone-voice-commands" else source / "store/screenshots") / "STORE_DESCRIPTION.txt"
        if PLAY not in description.read_text():
            raise ValueError(f"Missing Google Play URL in {description}")
        assets[filename] = pbw.read_bytes()
        assets[f"{name}-description.txt"] = description.read_bytes()
        assets[f"{name}-release-notes.txt"] = (
            f"Install Ark-Link from Google Play and enable {package['pebble']['displayName']}. {NOTES[name]}\n"
        ).encode()
        lines.extend(["", f"## {package['pebble']['displayName']} {version}", "",
                      f"[Existing listing](https://apps.repebble.com/{store_id}) · `{uuid}`", "",
                      f"Upload `{filename}` and copy `{name}-description.txt` and `{name}-release-notes.txt`."])
    assets["README.md"] = ("\n".join(lines) + "\n").encode()
    assets["SHA256SUMS"] = "".join(
        f"{hashlib.sha256(data).hexdigest()}  {name}\n" for name, data in sorted(assets.items())
    ).encode()
    OUT.mkdir(exist_ok=True)
    old_files = [f.name for f in OUT.glob("*.pbw") if f.name not in assets]
    if old_files:
        raise ValueError(f"Move older PBWs out of {OUT} before packaging: {old_files}")
    for name, data in assets.items():
        (OUT / name).write_bytes(data)
    print(f"Verified {len(APPS)} Pebble packages and staged updates in {OUT}")


if __name__ == "__main__":
    main()
