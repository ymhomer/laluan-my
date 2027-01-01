"""Run the synthetic checks using the Kotlin compiler bundled with Gradle 8.13."""
import json
import datetime as dt
import os
import re
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

root = Path(__file__).resolve().parents[1]
src = root / "app/src/main/java/com/laluan/my"
# Keep the downloadable APK and the repository metadata on the same version.
project = json.loads((root / "PROJECT.json").read_text(encoding="utf-8"))
gradle = (root / "app/build.gradle.kts").read_text(encoding="utf-8")
assert re.search(r'versionCode\s*=\s*(\d+)', gradle)[1] == str(project["build"])
assert re.search(r'versionName\s*=\s*"([^"]+)"', gradle)[1] == project["version"]
for path in src.glob("*.kt"):
    for version in re.findall(r'LaluanMY/([0-9][A-Za-z0-9.\\-]*)', path.read_text(encoding="utf-8")):
        assert version == project["version"], (path.name, version)
assert f"## {project['version']} · Build {project['build']} " in (root / "CHANGELOG.md").read_text(encoding="utf-8")
# Fail early if an otherwise valid build still presents a previous release to users.
history = (root / "CHANGELOG.md").read_text(encoding="utf-8").split("\n## ", 2)[1]
assert history.startswith(f"{project['version']} · Build {project['build']} — ")
readme = (root / "README.md").read_text(encoding="utf-8")
assert f"LaluanMY-v{project['version']}-build{project['build']}.apk" in readme
assert f"Build {project['build']}" in readme.splitlines()[4]
assert f"such as `v{project['version']}`" in readme
assert history.partition("\n")[2].strip() in readme
assert f"Build {project['build']}" in (root / "DEVICE-TESTS.md").read_text(encoding="utf-8").splitlines()[2]
blocks = re.findall(r'const val \w+_LABELS="""(.*?)"""', (src / "Language.kt").read_text(encoding="utf-8"), re.S)
assert blocks and all(len(block.encode("utf-8")) < 60000 for block in blocks)
labels = "\n".join(blocks)
keys = set()
for line in labels.splitlines():
    cells = line.split("|")
    assert len(cells) == 5 and all(cell.strip() for cell in cells), cells[0]
    assert cells[0] not in keys, cells[0]
    keys.add(cells[0])
policy = (src / "CommutePolicy.kt").read_text(encoding="utf-8")
for label in re.findall(r'^    [A-Z_]+\("([^"]+)"\)', policy, flags=re.M):
    assert label in keys, label
for path in src.glob("*.kt"):
    for key in re.findall(r'\btr\("([^"\n]+)"\)', path.read_text(encoding="utf-8")):
        assert key in keys, key
print(f"PASS: version {project['version']} build {project['build']}, {len(keys)} complete label rows", flush=True)
sdk = Path(os.getenv("ANDROID_HOME") or os.environ["ANDROID_SDK_ROOT"])
cache = Path(os.getenv("GRADLE_USER_HOME", Path.home() / ".gradle"))
libs = os.environ.get("LALUAN_GRADLE_LIB")
lib = Path(libs) if libs else next(cache.glob("wrapper/dists/gradle-8.13-bin/*/gradle-8.13/lib"))
classpath = os.pathsep.join(str(item) for item in [
    *lib.glob("kotlin-stdlib-*.jar"), sdk / "platforms/android-36/android.jar"
])
sources = [
    "FuelPrices", "RoadPolicy", "RouteProgress", "TripHistory", "GuidancePresentation", "RerouteDirection",
    "FuelGuidance", "UsualRoute", "SharedDestination", "PlusCode", "PlaceSearch",
    "Language", "TripEdit", "TripActions", "SmartDrive", "CommutePolicy", "ForegroundRecovery", "ReleasePolicy", "JunctionGuidance", "TripExport",
]
checks = sorted((root / "tests").glob("*Check.kt"))
assert checks
with TemporaryDirectory() as directory:
    jar = Path(directory) / "checks.jar"
    subprocess.run([
        "java", "-cp", str(lib / "*"), "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler",
        "-no-stdlib", "-no-reflect", "-classpath", classpath, "-d", jar,
        *(src / (name + ".kt") for name in sources), *checks,
    ], check=True)
    for check in checks:
        subprocess.run(["java", "-cp", str(jar) + os.pathsep + classpath,
                        "com.laluan.my." + check.stem + "Kt"], check=True)

    # Exercise the actual road parsers separately so the minimal JSON fixture
    # adapter cannot shadow Android types in unrelated checks.
    fixtures = root / "tests/fixtures"
    road_jar = Path(directory) / "roads.jar"
    dependencies = os.pathsep.join(str(item) for item in [
        *lib.glob("kotlin-stdlib-*.jar"), *lib.glob("groovy-*.jar")
    ])
    subprocess.run([
        "java", "-cp", str(lib / "*"), "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler",
        "-no-stdlib", "-no-reflect", "-classpath", dependencies, "-d", road_jar,
        src / "RoadPolicy.kt", src / "RouteProgress.kt", src / "RoadData.kt",
        src / "PatchPolicy.kt", src / "LiveData.kt", src / "LiveOverview.kt", src / "PlaceSearch.kt", src / "DoorSearch.kt",
        fixtures / "Adapter.kt", fixtures / "Fixtures.kt", src / "LiveRepository.kt", src / "FuelPrices.kt",
        *sorted((root / "tests/live").glob("*.kt")),
    ], check=True)
    subprocess.run(["java", "-cp", str(road_jar) + os.pathsep + dependencies,
                    "com.laluan.my.FixturesKt"], check=True, cwd=root)

    # Synthetic feeds only. URL.openConnection is intercepted in a separate JVM.
    now = dt.datetime.now(dt.timezone(dt.timedelta(hours=8))).replace(tzinfo=None)
    feeds = {
        "forecast": [dict(location=dict(location_id="Ds001", location_name="Pontian"),
                          date=now.date().isoformat(), min_temp=23, max_temp=32,
                          morning_forecast="Tiada hujan", afternoon_forecast="Hujan", night_forecast="Hujan")],
        "warning": [dict(valid_from=now.isoformat(), valid_to=(now + dt.timedelta(hours=2)).isoformat(),
                         heading_en="Rain", text_en="Pontian")],
        "levels": [dict(b="Synthetic station", c=1.5, d=103.5, e="Pontian", m=1,
                        n="Normal", q=now.strftime("%d/%m/%Y %H:%M"))],
        "flood": [],
    }
    for name, records in feeds.items():
        (Path(directory) / (name + ".json")).write_text(json.dumps(records), encoding="utf-8")
    subprocess.run(["java", "-cp", str(road_jar) + os.pathsep + dependencies,
                    "com.laluan.my.ReplayKt", directory], check=True, cwd=root)
