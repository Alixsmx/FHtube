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


def released(file):
    if not (dist / file).is_file():
        sys.exit(f"dist: brak {file}")
    return f"{REPO}/releases/download/v{name}/{file}"


# Stałe nazwy: github.com/…/releases/latest/download/<nazwa> zawsze prowadzi do najnowszej wersji.
def name_as(old, new):
    if (dist / old).is_file():
        (dist / old).rename(dist / new)


for abi, new in (("universal", "FHTube-telefon"), ("arm64-v8a", "FHTube-telefon-arm64-v8a"), ("armeabi-v7a", "FHTube-telefon-armeabi-v7a"), ("x86", "FHTube-telefon-x86")):
    name_as(f"FHTube_{name}_{abi}.apk", f"{new}.apk")
name_as(f"FHTubeTV_{name}.apk", "FHTube-TV.apk")
name_as(f"FHTuneTV_{tune}.apk", "FHTube-TV-muzyka.apk")


def apk(abi):
    file = "FHTube-telefon.apk" if abi == "universal" else f"FHTube-telefon-{abi}.apk"
    return [released(file)], (dist / file).stat().st_size


package = {}
package["downloadUrlList"], package["downloadSize"] = apk("universal")
for abi in ("arm64-v8a", "armeabi-v7a", "x86"):
    package[f"downloadUrlList_{abi}"], package[f"downloadSize_{abi}"] = apk(abi)
notes = {v: {"versionCode": code(v), "changelog": [line.replace("**", "") for line in changes[v]]} for v in list(changes)[:4]}


def write(file, data):
    (dist / file).write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


tv, music = released("FHTube-TV.apk"), released("FHTube-TV-muzyka.apk")
setup, portable = "FHTube-Windows-instalator.exe", released("FHTube-Windows-bez-instalacji.zip")
write("fhtube.json", {"package": package, **notes})
write("fhtube-tv.json", {"package": {"downloadUrl": tv, "downloadUrl_standard": tv, "meetuneVersion": tune, "downloadUrl_meetune": music}, **notes})
write("fhtube-pc.json", {"version": name, "changelog": notes[name]["changelog"],
                         "windows": {"url": released(setup), "sha256": hashlib.sha256((dist / setup).read_bytes()).hexdigest()}})



def row(what, file, who):
    return f"| **{what}** | [⬇️ {file}]({released(file)}) | {who}, {(dist / file).stat().st_size / 1e6:.0f} MB |"


pathlib.Path("opis.md").write_text("\n".join([
    "| Urządzenie | Pobierz | |", "| :-- | :-- | :-- |",
    row("Telefon", "FHTube-telefon.apk", "Android 7 lub nowszy"),
    row("Telewizor", "FHTube-TV.apk", "Android TV i Google TV"),
    row("Komputer", setup, "Windows 10 i 11"), "",
    *(f"- {line}" for line in changes[name]), "",
    "<details><summary>Inne pliki</summary>", "",
    f"- [Windows bez instalowania]({portable}): rozpakuj i uruchom `fhtube.exe`",
    f"- [Muzyka na telewizor]({music}): FHTube TV pobierze ją też sam",
    *(f"- [Telefon, mniejszy plik: {abi}]({apk(abi)[0][0]})" for abi in ("arm64-v8a", "armeabi-v7a", "x86")), "",
    "</details>", "",
    "Windows pokazuje „System Windows ochronił ten komputer”? To dlatego, że program nie ma płatnego podpisu cyfrowego. Kliknij „Więcej informacji”, potem „Uruchom mimo to”.", ""]), encoding="utf-8")
