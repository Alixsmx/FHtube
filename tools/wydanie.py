"""Pliki wydania: dist/fhtube.json, który czyta aktualizator w aplikacji, i opis.md dla GitHuba.
Użycie: python3 tools/wydanie.py 1.1.0 dist (w dist leżą już APK)."""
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

changes, version = {}, None
for line in (ROOT / "CHANGELOG.md").read_text(encoding="utf-8").splitlines():
    if line.startswith("## "):
        version = line[3:].strip()
        changes[version] = []
    elif line.startswith("- ") and version:
        changes[version].append(line[2:])
if next(iter(changes), None) != name:
    sys.exit(f"CHANGELOG.md nie zaczyna się od {name}")


def apk(abi):
    file = dist / f"FHTube_{name}_{abi}.apk"
    return [f"{REPO}/releases/download/v{name}/{file.name}"], file.stat().st_size


package = {}
package["downloadUrlList"], package["downloadSize"] = apk("universal")
for abi in ("arm64-v8a", "armeabi-v7a", "x86"):
    package[f"downloadUrlList_{abi}"], package[f"downloadSize_{abi}"] = apk(abi)
manifest = {"package": package}
for version in list(changes)[:4]:
    manifest[version] = {"versionCode": code(version), "changelog": [line.replace("**", "") for line in changes[version]]}
(dist / "fhtube.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

link = f"{REPO}/releases/download/v{name}/FHTube_{name}_"
pathlib.Path("opis.md").write_text("\n".join([
    f"### [⬇️ Pobierz FHTube {name}]({link}universal.apk)", "",
    *(f"- {line}" for line in changes[name]), "",
    f"Mniejsze pliki: [nowe telefony]({link}arm64-v8a.apk) · [starsze telefony]({link}armeabi-v7a.apk) · [x86]({link}x86.apk)", ""]), encoding="utf-8")
