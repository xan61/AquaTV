"""Check public examples and parse the scripts embedded in both web UIs."""
from pathlib import Path
import json
import re
import subprocess
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
for xml in (root / "app/src/main").rglob("*.xml"):
    ET.parse(xml)
widget = root / "integrations/zabbix"
config = json.loads((widget / "aquatv.example.json").read_text(encoding="utf-8"))
if not config["screens"] or any(s["pin"] != "ЗАМЕНИТЬ" or s["operators"] for s in config["screens"]):
    raise ValueError("Example configuration must have placeholder PINs and no operators")
module = widget / "modules/aquatv"
manifest = json.loads((module / "manifest.json").read_text(encoding="utf-8"))
for kind, names in manifest["assets"].items():
    for name in names:
        path = module / "assets" / kind / name
        if not path.is_file():
            raise FileNotFoundError(path)
        if kind == "js":
            subprocess.run(["node", "--check", str(path)], check=True)
for path in [root / "app/src/main/assets/local.html", root / "integrations/panel/aquatv.php"]:
    source = path.read_text(encoding="utf-8").replace("<?= $nonce ?>", "demo")
    scripts = re.findall(r"<script[^>]*>(.*?)</script>", source, re.S)
    if not scripts:
        raise ValueError(f"No scripts found in {path}")
    for script in scripts:
        subprocess.run(["node", "--check"], input=script, text=True, check=True)
print("PASS: XML, widget manifest and assets, example config, embedded JavaScript")
