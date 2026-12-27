"""Restore release assets without ever treating Android app changes as OTA-capable."""
import io
import json
import re
import subprocess
import sys
import zipfile
from pathlib import Path

HOSTS = Path("fork/overdub")
UPDATES = Path("fork/build/overdub/updates")


def native_changes(tag):
    # Compare against what shipped, including across multiple pushes and merges.
    paths = subprocess.check_output(["git", "diff", "--no-renames", "--name-only", "-z", tag, "HEAD"]).decode().split("\0")
    return [path for path in paths if path and not (
        path.startswith((".github/", "docs/", "tools/fork/"))
        or (path.startswith("fork/src/androidMain/kotlin/") and path.endswith(".kt"))
        or path in (".fork-kit.toml", ".gitignore", "README.md")
    )]


def restore():
    releases = subprocess.check_output(["gh", "release", "list", "--exclude-drafts", "--limit", "30", "--json", "tagName"])
    tags = sorted((r["tagName"] for r in json.loads(releases) if re.fullmatch(r"nightly-[0-9]{10}", r["tagName"])), reverse=True)
    if not tags:
        sys.exit("::error::No native release yet. A signed APK must ship first.")
    for tag in tags[:7]:
        changes = native_changes(tag)
        if changes:
            if tag == tags[0]:
                sys.exit(f"::error::Native build required. {len(changes)} file(s) changed outside Overdub since {tag}, including {changes[0]}.")
            print(f"Support starts after {tag} because the native app changed.")
            break
        data = subprocess.check_output(["gh", "release", "download", tag, "--pattern", "overdub.zip", "--output", "-"])
        dest = HOSTS / tag.removeprefix("nightly-")
        dest.mkdir(parents=True)
        with zipfile.ZipFile(io.BytesIO(data)) as archive:
            for name in ("android.manifest", "android.libraries"):
                (dest / name).write_bytes(archive.read(name))
        print(f"Restored {tag}")


def build_id(folder):
    with (folder / "android.manifest").open() as manifest:
        return manifest.readline().strip()


def build():
    subprocess.run(["overdub", "update", "--project", "fork"], check=True)
    verify()


def verify():
    # Overdub emits one linked patch per distinct host, even if several nightlies share it.
    expected = {build_id(folder) for folder in HOSTS.iterdir()}
    actual = {build_id(HOSTS / patch.parent.name) for patch in UPDATES.glob("*/android.ovd")}
    if not actual or actual != expected:
        sys.exit("::error::Missing updates for one or more native builds.")


if __name__ == "__main__":
    build() if sys.argv[1:] == ["--build"] else restore()
