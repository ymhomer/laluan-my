"""Audit a signed release APK without installing it. Run from the project root."""
import argparse
import hashlib
import json
import os
import re
import subprocess
import zipfile
from pathlib import Path


def require(condition, message):
    if not condition:
        raise SystemExit(message)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--release", type=Path, help="GitHub REST release JSON for a published release")
    parser.add_argument("--output", type=Path, default=Path("build/audit"))
    args = parser.parse_args()
    config = json.loads(Path("PROJECT.json").read_text())
    version, code = config["version"], config["build"]
    tag = "v" + version
    prerelease = "-" in version
    require(re.fullmatch(r"[0-9]{1,5}(?:\.[0-9]{1,5}){2}(?:-(alpha|beta|rc)\.[1-9][0-9]{0,4})?", version),
            "Invalid release version")
    apk = args.apk
    require(apk.name == f"LaluanMY-{tag}-build{code}.apk", "Unexpected APK name")
    require(0 < apk.stat().st_size <= 256 * 1024 ** 2, "Unsupported APK size")
    digest = "sha256:" + hashlib.sha256(apk.read_bytes()).hexdigest()
    if args.release:
        release = json.loads(args.release.read_text())
        require(release["tag_name"] == tag and not release["draft"] and release["published_at"],
                "Expected a published release of " + tag)
        require(release["prerelease"] == prerelease, "Incorrect pre-release flag")
        assets = [a for a in release["assets"] if a["name"] == apk.name and a["state"] == "uploaded"]
        require(len(assets) == 1 and assets[0].get("digest") == digest
                and assets[0]["size"] == apk.stat().st_size, "Published APK digest or size mismatch")
    tools = Path(os.environ["ANDROID_HOME"]) / "build-tools/35.0.0"
    info = subprocess.check_output([tools / "aapt2", "dump", "badging", apk], text=True)
    require(info.startswith(f"package: name='com.laluan.my' versionCode='{code}' versionName='{version}'"),
            "Unexpected package ID or version")
    verified = subprocess.check_output([tools / "apksigner", "verify", "--print-certs", apk], text=True)
    signers = re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([0-9a-f]{64})$", verified, re.M)
    require(len(signers) == 1, "Expected one APK signer")
    pin = os.getenv("LALUAN_SIGNER_SHA256", "").replace(":", "").lower()
    require(not pin or signers[0] == pin, "APK signer does not match the configured certificate")
    with zipfile.ZipFile(apk) as package:
        for name in ["CHANGELOG.md", "LICENSE", "NOTICE"]:
            require(package.read("assets/" + name) == Path(name).read_bytes(), "Stale asset " + name)
    notes = Path("CHANGELOG.md").read_text(encoding="utf-8").split("\n## ", 2)[1]
    title, _, body = notes.partition("\n")
    require(re.fullmatch(re.escape(f"{version} · Build {code} — ") + r"\d{4}-\d{2}-\d{2}", title),
            "Changelog heading mismatch")
    args.output.mkdir(parents=True, exist_ok=True)
    metadata = dict(tag=tag, build=code, prerelease=prerelease, name=apk.name, digest=digest,
                    size=apk.stat().st_size, signer_pinned=bool(pin), published_checked=bool(args.release))
    (args.output / "release.json").write_text(json.dumps(metadata, indent=2) + "\n")
    (args.output / "Release.md").write_text("# Laluan MY " + title + "\n\n" + body.strip() +
        f"\n\n### Installation\n\nInstall **{apk.name}** on Android 8.0 or later. "
        "Keep the existing installation to retain your data. The app checks for later updates from Build 31 onward.\n"
        f"\nSHA-256\n\n    {digest[7:]}\n", encoding="utf-8")
    print(json.dumps(metadata, indent=2))


if __name__ == "__main__":
    main()
