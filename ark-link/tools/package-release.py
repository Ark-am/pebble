"""Assemble two allowlisted, independently checksummed release archives."""
import hashlib
import json
import re
import shutil
import ssl
import struct
import xml.etree.ElementTree as ET
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED

root = Path(__file__).resolve().parents[1]
outputs = root / "app/build/outputs"
release = root / "release-output"
listing = root / "listing"
watch = root / "watch-output"
site = root / "site"
pkg = "com.arkam.companion"

def check(condition, reason):
    if not condition:
        raise ValueError(reason)

def digest(data):
    return hashlib.sha256(data).hexdigest()

def graphic(path, width, height, alpha=False):
    data = path.read_bytes()
    check(data.startswith(b'\x89PNG\r\n\x1a\n'), path)
    check(struct.unpack(">IIBB", data[16:26]) == (width, height, 8, 6 if alpha else 2), path)
    check(len(data) < (1024**2 if width == height else 8 * 1024**2), path)
    return path

def write_zip(name, sources, folder=""):
    contents = {key: src.read_bytes() if isinstance(src, Path) else src.encode("utf-8")
                for key, src in sorted(sources.items())}
    check(not any(key.endswith((".apk", ".jks", ".p12", ".properties", ".keystore", ".env"))
                  or b"PRIVATE KEY-----" in value for key, value in contents.items()), "Unexpected private file")
    contents["SHA256SUMS"] = "".join(f"{digest(data)}  {key}\n" for key, data in contents.items()).encode()
    if folder:
        contents = {f"{folder}/{key}": data for key, data in contents.items()}
    path = release / name
    with ZipFile(path, "w", compression=ZIP_DEFLATED, compresslevel=9) as z:
        for key, data in contents.items():
            z.writestr(key, data)
    with ZipFile(path) as z:
        check(z.testzip() is None and len(z.namelist()) == len(contents), name)
        for key, data in contents.items():
            check(z.read(key) == data, key)
    print(f"{name}  {len(contents)} files  {path.stat().st_size:,} bytes")
    return path

metadata = json.loads((outputs / "apk/release/output-metadata.json").read_text())
check(metadata["applicationId"] == pkg and metadata["variantName"] == "release", "Wrong APK")
element = metadata["elements"][0]
version = element["versionName"]
title = (listing / "title.txt").read_text().strip()
check(title == "Ark-Link", "Unexpected Play title")
prefix = f"{title}-{version}"
bundle_name = prefix + "-production.aab"
aab = outputs / "bundle/release/app-release.aab"
manifest = (release / "manifest.txt").read_text()
check(f"name='{pkg}'" in manifest and "targetSdkVersion:'36'" in manifest, "Wrong package or target")
check(f"application-label:'{title}'" in manifest, "Android label and Play title differ")
check((root / "app/src/main/res/raw/privacy.txt").read_text().splitlines()[0] == f"# {title}",
      "Check the app name in the privacy policy")
for banned in ["application-debuggable", "READ_CALL_LOG", "WRITE_CALL_LOG", "SEND_SMS", "READ_SMS",
               "RECEIVE_SMS", "RECORD_AUDIO", "QUERY_ALL_PACKAGES", "android.permission.INTERNET"]:
    check(banned not in manifest, f"Unexpected release flag or permission {banned}")
cert = release / "ark-link-upload-certificate.pem"
fingerprint = digest(ssl.PEM_cert_to_DER_cert(cert.read_text()))
check(fingerprint in (release / "verification.log").read_text(), "APK and bundle certificate mismatch")
with ZipFile(aab) as bundle:
    check(bundle.testzip() is None, "Damaged bundle")
    check("BUNDLE-METADATA/com.android.tools.build.obfuscation/proguard.map" in bundle.namelist(), "Mapping missing")
    for name in bundle.namelist():
        if not name.endswith(".so"):
            continue
        elf = bundle.read(name)
        check(elf.startswith(b"\x7fELF") and elf[5] == 1, name)
        # ELF32 and ELF64 program headers have different widths.
        wide = elf[4] == 2
        first, = struct.unpack_from("<Q" if wide else "<I", elf, 32 if wide else 28)
        step, count = struct.unpack_from("<HH", elf, 54 if wide else 42)
        alignments = []
        for header in range(first, first+count*step, step):
            if struct.unpack_from("<I", elf, header)[0] == 1:  # PT_LOAD
                alignments.append(struct.unpack_from("<Q" if wide else "<I",
                    elf, header + (48 if wide else 28))[0])
        check(alignments and min(alignments) >= 16384, f"Invalid ELF alignment for {name}")
        print("16 KB alignment verified:", name)
for field, limit in [("title",30),("short-description",80),("full-description",4000),
                     ("release-notes",500),("app-access",500)]:
    check(0 < len((listing/(field+".txt")).read_text().strip()) <= limit, field)
def field(name):
    return (listing / (name + ".txt")).read_text().strip()

directions = (listing / "first-release.md").read_text()
check(bundle_name in directions and "| Track | Production |" in directions and
      f"| Version code | {element['versionCode']} |" in directions, "Refresh the Production guide")
notes = field("release-notes")
check(notes.startswith("<en-US>") and notes.endswith("</en-US>"), "Release language missing")
screens = sorted((root / "store-screenshots").glob("phone-*.png"))
check(4 <= len(screens) <= 8, "Expected four to eight screenshots")
check([int(re.fullmatch(r"phone-(\d+)-.+\.png", f.name).group(1)) for f in screens]
      == list(range(1, len(screens) + 1)), "Use consecutive screenshot numbers")
alt = dict(pair.split("\n", 1) for pair in field("alt-text").split("\n\n"))
art = [
    ("App icon", "listing/app-icon-512.png", graphic(listing / "app-icon-512.png",512,512,True)),
    ("Feature graphic", "listing/feature-graphic-1024x500.png",
     graphic(listing / "feature-graphic-1024x500.png",1024,500))
]
for i, file in enumerate(screens, 1):
    name = f"store-screenshots/{i:02d}-" + file.name.split("-", 2)[2]
    art.append((f"Phone {i}", name, graphic(file, 1080, 1920)))
check(set(alt) == {label for label, _, _ in art}, "Provide alt text for every graphic")
asset_table = "\n".join(f"| [{label}](../{path}) | {alt[label]} |" for label, path, _ in art)
store = f"""# {title} on Google Play

| Field | Value |
| --- | --- |
| App name | {title} |
| Package | `{pkg}` |
| Developer | Ark-am LLC |
| Default language | English (United States) |
| Suggested category | Tools |
| Support | contact@ark-am.com |
| Website | https://ark-am.com/projects/pebble-apps |
| Privacy policy | https://ark-am.com/ark-companion/privacy.html |

## Short description

{field("short-description")}

## Full description

{field("full-description")}

## Release notes

[English (United States)](release-notes-en-US.txt)

## Graphics and alt text

| Asset | Alt text |
| --- | --- |
{asset_table}
"""
readme = f"""# {title} {version} for Google Play

**Production only** · Version code {element['versionCode']} · `{pkg}` · English (United States)

1. Use the [production setup guide](listing/first-release.md) and [store listing](listing/store-listing.md).
2. Select the [512 px icon](listing/app-icon-512.png), [feature graphic](listing/feature-graphic-1024x500.png) and the {len(screens)} phone images from [store-screenshots](store-screenshots/) in number order.
3. Review [app access](listing/app-access.txt), [watch setup](listing/reviewer-instructions.txt) and [Data safety](listing/data-safety.md) before submitting.
4. In the Production release, select [the signed Android App Bundle](release-output/{bundle_name}) and [English release notes](listing/release-notes-en-US.txt). Extract the ZIP first if uploading directly in Play Console.

The publisher confirms the declarations, countries, price and rollout. The three matching Pebble updates ship separately.
"""
play = {
    "README.md": readme,
    "listing/first-release.md": listing / "first-release.md",
    "listing/store-listing.md": store,
    "listing/release-notes-en-US.txt": listing / "release-notes.txt",
    "release-output/" + bundle_name: aab,
    "release-output/" + cert.name: cert,
    "records/privacy.html": site / "client/public/ark-companion/privacy.html",
}
for _, name, file in art:
    play[name] = file
for file in ("title.txt","short-description.txt","full-description.txt","alt-text.txt",
             "contacts-declaration.txt","app-access.txt","reviewer-instructions.txt","data-safety.md"):
    play["listing/" + file] = listing / file
check(sum(key.endswith(".aab") for key in play) == 1, "Expected exactly one Play bundle")
updates = {}
identities = (root / "app/src/main/java/com/arkam/companion/WatchApp.java").read_text()
for app in ("phone-dialer","phone-sound-mode","phone-voice-commands"):
    project = json.loads((root.parent/app/"package.json").read_text())
    pbw = watch / f"{app}-{project['version']}.pbw"
    with ZipFile(pbw) as z:
        info = json.loads(z.read("appinfo.json"))
        check(z.testzip() is None and info["uuid"] == project["pebble"]["uuid"] and
              info["uuid"] in identities and info["versionLabel"] == project["version"] and
              info["messageKeys"] == project["pebble"]["messageKeys"] and
              info["companionApp"]["android"]["apps"] == [{"package":pkg}], pbw)
    for file in (pbw, watch/(app+"-description.txt"), watch/(app+"-release-notes.txt")):
        updates["pebble-store/" + file.name] = file
updates["pebble-store/README.md"] = watch / "README.md"
updates["website/README.md"] = site / "README.md"
updates["website/client/pages/projects/pebble-apps.js"] = site / "client/pages/projects/pebble-apps.js"
updates["website/client/public/ark-companion/privacy.html"] = site / "client/public/ark-companion/privacy.html"
tests = [ET.parse(t).getroot() for t in (root/"app/build/test-results/testDebugUnitTest").glob("TEST-*.xml")]
check(tests and all(int(t.attrib["errors"])+int(t.attrib["failures"]) == 0 for t in tests), "Unit tests")
print("Unit tests:",sum(int(t.attrib["tests"]) for t in tests))
shutil.copyfile(aab, release/bundle_name)
shutil.copyfile(outputs/"apk/release/app-release.apk", release/(prefix+"-production.apk"))
shutil.copyfile(outputs/"mapping/release/mapping.txt", release/(prefix+"-mapping.txt"))
paths = [write_zip(prefix+"-Play-Store.zip",play,folder=prefix+"-Play-Store"),write_zip(prefix+"-Pebble-and-Website.zip",updates)]
(release/"SHA256SUMS").write_text("".join(f"{digest(p.read_bytes())}  {p.name}\n" for p in paths+[release/bundle_name]))
