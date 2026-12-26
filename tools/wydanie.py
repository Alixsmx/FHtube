"""Pliki wydania: fhtube.json, fhtube-tv.json i fhtube-pc.json, które czytają aktualizatory aplikacji, oraz opis.md.
Użycie: python3 tools/wydanie.py 1.4.0 dist (w dist leżą już wszystkie pliki; dist "-": sprawdza same wersje)."""
import hashlib
import json
import pathlib
import re
import sys

REPO = "https://github.com/Alixsmx/FHtube"
ROOT = pathlib.Path(__file__).resolve().parent.parent
name, dist = sys.argv[1], pathlib.Path(sys.argv[2])


def code(version):
    major, minor, patch = map(int, version.split("."))
    return major * 10000 + minor * 100 + patch


gradle = (ROOT / "mobile/build.gradle").read_text(encoding="utf-8")
if not re.search(rf"^\s*versionCode {code(name)}$", gradle, re.M):
    sys.exit(f"mobile/build.gradle: brak versionCode {code(name)} dla wersji {name}")

for file, line in (("tv/apps/meetube/appinfo.json", f'"version": "{name}"'), ("komputer/Cargo.toml", f'version = "{name}"')):
    if line not in (ROOT / file).read_text(encoding="utf-8"):
        sys.exit(f"{file}: brak {line}")
tune = re.search(r'val meetune = "(.+)"', (ROOT / "tv/android/meetune/build.gradle.kts").read_text(encoding="utf-8")).group(1)

changes, version = {}, None
for line in (ROOT / "CHANGELOG.md").read_text(encoding="utf-8").splitlines():
    if line.startswith("## "):
        version = line[3:].strip()
        changes[version] = []
    elif line.startswith("- ") and version:
        changes[version].append(line[2:])
if next(iter(changes), None) != name:
    sys.exit(f"CHANGELOG.md nie zaczyna się od {name}")
if str(dist) == "-":
    sys.exit()


def apk(abi):
    file = dist / f"FHTube_{name}_{abi}.apk"
    return [f"{REPO}/releases/download/v{name}/{file.name}"], file.stat().st_size


package = {}
package["downloadUrlList"], package["downloadSize"] = apk("universal")
for abi in ("arm64-v8a", "armeabi-v7a", "x86"):
    package[f"downloadUrlList_{abi}"], package[f"downloadSize_{abi}"] = apk(abi)
notes = {v: {"versionCode": code(v), "changelog": [line.replace("**", "") for line in changes[v]]} for v in list(changes)[:4]}


def released(file):
    if not (dist / file).is_file():
        sys.exit(f"dist: brak {file}")
    return f"{REPO}/releases/download/v{name}/{file}"


def write(file, data):
    (dist / file).write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


tv, music = released(f"FHTubeTV_{name}.apk"), released(f"FHTuneTV_{tune}.apk")
setup, portable = f"FHTube-{name}-windows-x64-setup.exe", released(f"FHTube-{name}-windows-x64.zip")
write("fhtube.json", {"package": package, **notes})
write("fhtube-tv.json", {"package": {"downloadUrl": tv, "downloadUrl_standard": tv, "meetuneVersion": tune, "downloadUrl_meetune": music}, **notes})
write("fhtube-pc.json", {"version": name, "changelog": notes[name]["changelog"],
                         "windows": {"url": released(setup), "sha256": hashlib.sha256((dist / setup).read_bytes()).hexdigest()}})

link = f"{REPO}/releases/download/v{name}/FHTube_{name}_"
pathlib.Path("opis.md").write_text("\n".join([
    f"### ⬇️ [Telefon]({link}universal.apk) · [Telewizor]({tv}) · [Windows]({released(setup)})", "",
    *(f"- {line}" for line in changes[name]), "",
    f"Windows bez instalowania: [zip]({portable}) · Muzyka na telewizor: [FHTune TV]({music})", "",
    f"Mniejsze pliki: [nowe telefony]({link}arm64-v8a.apk) · [starsze telefony]({link}armeabi-v7a.apk) · [x86]({link}x86.apk)", ""]), encoding="utf-8")
