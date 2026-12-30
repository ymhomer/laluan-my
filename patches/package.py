"""Prepare a cumulative Laluan MY patch for an APK or patch-only release."""
import argparse
import hashlib
import json
import re
import subprocess
from pathlib import Path

parser = argparse.ArgumentParser()
parser.add_argument("file", type=Path)
parser.add_argument("tag")
parser.add_argument("minimum", type=int)
parser.add_argument("maximum", type=int)
parser.add_argument("--track", choices=["ALPHA", "BETA", "RC", "STABLE"], default="ALPHA")
parser.add_argument("--key", required=True, type=Path)
parser.add_argument("--output", required=True, type=Path)
parser.add_argument("--delta", type=Path, help="Optional JSON object with delta metadata")
args = parser.parse_args()
data = args.file.read_bytes()
number = json.loads(data)["number"]
assert 1 <= number <= 999999 and 0 < args.minimum <= args.maximum
assert args.file.name == f"LaluanMY-P{number:03d}.lmpatch" and len(data) <= 262144
assert re.fullmatch(r"v\d+\.\d+\.\d+(-(alpha|beta|rc)\.\d+)?", args.tag) or args.tag == f"patch-b{args.minimum}-p{number:03d}"
assert Path(__file__).resolve().parents[1] not in args.key.resolve().parents
patch = dict(number=number, mode="cumulative", file=args.file.name, track=args.track,
             minBuild=args.minimum, maxBuild=args.maximum, size=len(data), sha256=hashlib.sha256(data).hexdigest())
manifest = dict(schema=1, tag=args.tag, app="com.laluan.my", patch=patch)
if args.delta:
    manifest["delta"] = json.loads(args.delta.read_bytes())
out = args.output
out.mkdir(parents=True, exist_ok=True)
raw = out / "update.json"
sig = out / "update.sig"
raw.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
subprocess.run(["openssl", "dgst", "-sha256", "-sign", args.key, "-out", sig, raw], check=True)
subprocess.run(["openssl", "dgst", "-sha256", "-verify", Path(__file__).with_name("public.pub"),
                "-signature", sig, raw], check=True)
(out / args.file.name).write_bytes(data)
