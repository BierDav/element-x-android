"""Rebuild Android-only edits for an isolated, locally signed Overdub development feed."""
from pathlib import Path
import os
import subprocess
import sys
import time

ROOT = Path(__file__).resolve().parents[2]
APK = ROOT / "app/build/outputs/apk/fdroid/debug/app-fdroid-debug.apk"


def watch_command():
    # Keep compiler inputs live. Rebuild on resources, build logic, and Kotlin outside the live build.
    # Native file access events can fill the queue during a build. Sample modifications instead.
    args = ["watchexec", "--poll", "2s", "--postpone", "--debounce", "1200ms", "--on-busy-update", "queue", "--shell=none"]
    # Watching the entire checkout can overflow the event queue on Gradle output alone.
    args += ["--watch", "gradle", "--watch-non-recursive", "."]
    projects = subprocess.check_output(["git", "ls-files", "*/build.gradle.kts"], cwd=ROOT, text=True)
    for build_file in projects.splitlines():
        module = Path(build_file).parent
        args += ["--watch-non-recursive", str(module)]
        if (ROOT / module / "src").is_dir():
            args += ["--watch", str(module / "src")]
    for pattern in ("**/src/main/**", "**/src/debug/**", "**/src/overdubApk/**", "**/src/overdubUi/**", "**/src/fdroid/**",
                    "**/*.gradle.kts", "gradle/**", "gradle.properties", "fork/live-sources.txt"):
        args += ["--filter", pattern]
    for path in (ROOT / "fork/live-sources.txt").read_text().splitlines():
        if path and not path.endswith("/SemanticColors.kt"):
            args += ["--ignore", path]
    return args + ["--", sys.executable, __file__, "--build"]


def build():
    if not os.environ.get("ORG_GRADLE_PROJECT_overdubApkServer", "").startswith("overdub://dev/"):
        raise SystemExit("Set the preview APK server to the checkout's overdub://dev/ link")
    if not os.environ.get("ORG_GRADLE_PROJECT_overdubApkPublicKey"):
        raise SystemExit("Set the preview APK public key")
    key = Path(os.environ["PREVIEW_SIGNING_KEY"]).resolve(strict=True)
    public = Path(os.environ["PREVIEW_FEED"]).resolve()
    init = Path(os.environ["PREVIEW_GRADLE_INIT"]).resolve(strict=True)
    if key.is_relative_to(public) or key.is_relative_to(ROOT):
        raise SystemExit("Keep the preview key outside the public directory and checkout")
    subprocess.run([
        "./gradlew", "--max-workers=3", "--no-configuration-cache", "-Dorg.gradle.unsafe.isolated-projects=false",
        "-Pkotlin.compiler.execution.strategy=in-process", "-PoverdubLocalDev=true", "-PuseLegacyPackaging=true",
        f"-PforkCode={int(time.time())}", "-I", str(init), ":app:assembleFdroidDebug",
    ], check=True)
    subprocess.run(["overdub", "publish-apk", str(APK), "--key", str(key), "--to", str(public)], check=True)


if __name__ == "__main__":
    os.chdir(ROOT)
    if sys.argv[1:] == ["--build"]:
        build()
    elif sys.argv[1:] == ["--watch"]:
        os.execvp("watchexec", watch_command())
    else:
        raise SystemExit("Usage: python3 tools/fork/live.py --build | --watch")
