"""Bundle one verified Android debug build and the two public integrations."""
from hashlib import sha256
import json
from pathlib import Path
import re
import shutil
import subprocess
from zipfile import ZIP_DEFLATED, ZipFile

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "build" / "mobile"
DEBUG = ROOT / "app/build/outputs/apk/debug"
WIDGET = ROOT / "integrations/zabbix"
PANEL = ROOT / "integrations/panel"


def version(value):
    if not re.fullmatch(r"[0-9]+(?:\.[0-9]+){1,3}(?:-[a-zA-Z0-9.-]+)?", value):
        raise ValueError(f"Unexpected version {value!r}")
    return value


def archive(name, base, files):
    # Explicit list keeps local settings, credentials and databases out of the bundle.
    target = OUT / name
    with ZipFile(target, "x", ZIP_DEFLATED) as z:
        for relative in files:
            path = base / relative
            if path.resolve() != path or not path.is_file():
                raise ValueError(f"Not a regular source file: {relative}")
            z.write(path, relative)
        z.write(ROOT / "LICENSE", "LICENSE")
    with ZipFile(target) as z:
        if z.testzip() or set(z.namelist()) != {*files, "LICENSE"}:
            raise ValueError(f"Invalid archive {name}")


def main():
    meta = json.loads((DEBUG / "output-metadata.json").read_text(encoding="utf-8"))
    item, = meta["elements"]
    if (meta["variantName"], item["outputFile"]) != ("debug", "app-debug.apk"):
        raise ValueError("Expected one debug APK")
    app = version(item["versionName"])
    manifest = WIDGET / "modules/aquatv/manifest.json"
    widget = version(json.loads(manifest.read_text(encoding="utf-8"))["version"])
    commit = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
    OUT.mkdir(parents=True, exist_ok=True)
    if any(OUT.iterdir()):
        raise FileExistsError(f"Use an empty output directory: {OUT}")
    shutil.copyfile(DEBUG / item["outputFile"], OUT / f"AquaTV-{app}-debug.apk")
    shutil.copyfile(ROOT / "LICENSE", OUT / "LICENSE.txt")
    archive(f"AquaTV-PHP-panel-{app}.zip", PANEL, ["aquatv.php", "README.md"])
    module = ["manifest.json", "actions/Command.php", "actions/WidgetView.php",
              "assets/css/widget.css", "assets/js/class.widget.js", "lib/Fleet.php",
              "lib/Screen.php", "views/widget.view.php"]
    archive(f"AquaTV-Zabbix-7.4.7-widget-{widget}.zip", WIDGET,
            ["README.md", "README.ru.md", "aquatv.example.json"] +
            ["modules/aquatv/" + path for path in module])
    (OUT / "BUILD.txt").write_text(
        f"AquaTV {app} DEBUG · {meta['applicationId']} · versionCode {item['versionCode']}\n"
        f"Git {commit}\nZabbix 7.4.7 widget {widget}\n"
        "Только для тестового устройства. Подпись может меняться между сборками.\n"
        "Test device only. The debug signing key can change between builds.\n",
        encoding="utf-8")
    checks = [f"{sha256(p.read_bytes()).hexdigest()}  {p.name}\n" for p in sorted(OUT.iterdir())]
    (OUT / "SHA256SUMS.txt").write_text("".join(checks), encoding="ascii", newline="\n")
    print("".join(checks), end="")


if __name__ == "__main__":
    main()
