"""Check local or downloaded patch assets against the offline public key."""
from pathlib import Path
import hashlib
import json
import subprocess
import sys

root = Path(__file__).resolve().parents[1]
folder, tag = Path(sys.argv[1]), sys.argv[2]
manifest = folder / "update.json"
subprocess.run(["openssl", "dgst", "-sha256", "-verify", root / "patches/public.pub",
                "-signature", folder / "update.sig", manifest], check=True)
record = json.loads(manifest.read_bytes())
assert record["schema"] == 1 and record["app"] == "com.laluan.my" and record["tag"] == tag
p = record["patch"]
n = p["number"]
assert 0 < n <= 999999 and p["mode"] == "cumulative"
assert 0 < p["minBuild"] <= p["maxBuild"] and p["track"] in ("ALPHA", "BETA", "RC", "STABLE")
assert p["file"] == f"LaluanMY-P{n:03d}.lmpatch"
if tag.startswith("patch-"):
    assert tag == f"patch-b{p['minBuild']}-p{n:03d}"
data = (folder / p["file"]).read_bytes()
assert 0 < len(data) == p["size"] <= 262144 and hashlib.sha256(data).hexdigest() == p["sha256"]
rows = json.loads(data)
assert set(rows) <= set("number note tollMetres cameraMetres tolerance previewSeconds hidden periods accent labels fees".split())
assert rows["number"] == n and 300 <= rows["tollMetres"] <= 1500 and 250 <= rows["cameraMetres"] <= 1000
assert 5 <= rows["tolerance"] <= 15 and 3 <= rows["previewSeconds"] <= 6
assert rows["periods"] in ("show", "hide") and rows["accent"] in ("ocean", "teal", "indigo")
if "delta" in record:
    d = record["delta"]
    apk, = folder.glob("*.apk")
    target = int(apk.stem.split("-build")[-1])
    delta = (folder / f"build{d['fromBuild']}-to-{target}.delta").read_bytes()
    assert 0 < len(delta) == d["size"] < apk.stat().st_size * .6
    assert hashlib.sha256(delta).hexdigest() == d["sha256"]
    assert hashlib.sha256(apk.read_bytes()).hexdigest() == d["target"]
print("PASS: signed release manifest and declared payloads for", tag)
