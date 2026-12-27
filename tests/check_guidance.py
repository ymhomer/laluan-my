"""Run the synthetic checks using the Kotlin compiler bundled with Gradle 8.13."""
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

root = Path(__file__).resolve().parents[1]
src = root / "app/src/main/java/com/laluan/my"
sdk = Path(os.getenv("ANDROID_HOME") or os.environ["ANDROID_SDK_ROOT"])
cache = Path(os.getenv("GRADLE_USER_HOME", Path.home() / ".gradle"))
libs = os.environ.get("LALUAN_GRADLE_LIB")
lib = Path(libs) if libs else next(cache.glob("wrapper/dists/gradle-8.13-bin/*/gradle-8.13/lib"))
classpath = os.pathsep.join(str(item) for item in [
    *lib.glob("kotlin-stdlib-*.jar"), sdk / "platforms/android-36/android.jar"
])
sources = [
    "RouteProgress", "TripHistory", "GuidancePresentation", "RerouteDirection",
    "FuelGuidance", "UsualRoute", "SharedDestination", "PlusCode", "PlaceSearch",
    "Language", "TripEdit",
]
with TemporaryDirectory() as directory:
    jar = Path(directory) / "checks.jar"
    subprocess.run([
        "java", "-cp", str(lib / "*"), "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler",
        "-no-stdlib", "-no-reflect", "-classpath", classpath, "-d", jar,
        *(src / (name + ".kt") for name in sources), root / "tests/GuidancePresentationCheck.kt",
    ], check=True)
    subprocess.run(["java", "-cp", str(jar) + os.pathsep + classpath,
                    "com.laluan.my.GuidancePresentationCheckKt"], check=True)
