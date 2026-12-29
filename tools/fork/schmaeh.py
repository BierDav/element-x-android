"""Generate Element's Schmäh source catalog and optionally seed it with existing Android translations."""
import argparse
from collections import defaultdict
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
CATALOG = ROOT / "app/src/main/assets/schmaeh/catalog.json"
PROJECT = "element-x-android"
FILES = {"localazy.xml", "translations.xml", "temporary.xml", "strings_sas.xml"}
FORMAT = re.compile(r"%(?:(\d+)\$)?([sd])|%%")
ESCAPES = {"n": "\n", "r": "\r", "t": "\t", '"': '"', "'": "'", "\\": "\\", "@": "@", "?": "?"}


def text(node):
    raw = "".join(node.itertext()).strip()
    if raw.startswith('"') and raw.endswith('"'):
        raw = raw[1:-1]
    return re.sub(r"\\(u[\da-fA-F]{4}|.)", lambda m: chr(int(m[1][1:], 16)) if m[1].startswith("u")
                  else ESCAPES.get(m[1], m[0]), raw)


def convert(node):
    args = set()

    def message(item, plural):
        value = text(item)
        if plural:
            value = value.replace("'", "''").replace("#", "'#'")
        position = 0

        def slot(m):
            nonlocal position
            if m[0] == "%%":
                return m[0]
            if not m[1]:
                position += 1
            name = f"arg{m[1] or position}_{m[2]}"
            args.add(name)
            return "{" + name + "}" if plural else "{{" + name + "}}"
        return FORMAT.sub(slot, value)

    if node.tag == "plurals":
        forms = {item.attrib["quantity"]: message(item, True) for item in node}
        if "other" not in forms:
            return None
        pattern = "{quantity, plural, " + " ".join(k + " {" + v + "}" for k, v in forms.items()) + "}"
        return {"kind": "icu", "source": pattern, "args": [{"name": "quantity", "type": "number"}] + [
            {"name": name, "type": "string"} for name in sorted(args)]}
    source = message(node, False)
    return {"kind": "template" if args else "text", "source": source}


def collect():
    resources = defaultdict(dict)
    paths = subprocess.check_output(["git", "ls-files", "*/src/*/res/values*/*.xml"], cwd=ROOT, text=True)
    for path in sorted(paths.splitlines(), key=lambda p: "/overdubApk/" in p):
        xml = ROOT / path
        if xml.name not in FILES or not re.search(r"/src/(main|overdubApk)/res/values[^/]*/", path):
            continue
        tag = xml.parent.name[7:].replace("-r", "-") or "en"
        locale = "id" if tag == "in" else tag
        for el in ET.parse(xml).getroot():
            if el.tag not in ("string", "plurals") or el.get("translatable") == "false":
                continue
            key = el.tag + "." + el.attrib["name"]
            entry = convert(el)
            if entry and entry["source"] and not entry["source"].startswith("@string/"):
                resources[locale][key] = entry
    return resources


def slots(entry):
    return set(re.findall(r"\{(arg\d+_[sd])\}", entry["source"]))


def encode(obj):
    return json.dumps(obj, sort_keys=True, ensure_ascii=False, separators=(",", ":"))


def cli(*args, data=None):
    cmd = ["schmaeh", *args]
    return json.loads(subprocess.check_output(cmd, text=True, input=encode(data) if data is not None else None))


def seed(resources, catalog, commit):
    digest = hashlib.sha256(encode(catalog).encode()).hexdigest()
    result = cli("catalogs", "import", PROJECT, "--git-commit", commit, "--catalog", "@-", data=catalog)
    if result["catalog"] != digest:
        raise ValueError("The server returned a different catalog")
    print(digest, result["entries"], flush=True)
    source = catalog["entries"]
    for locale, messages in sorted(resources.items(), key=lambda pair: (pair[0] not in ("de", "en"), pair[0])):
        existing = {d["key"] for d in cli("drafts", "list", PROJECT, digest, locale)["drafts"]}
        pending = []
        invalid = []
        for key, entry in messages.items():
            if key not in source or key in existing:
                continue
            if slots(entry) != slots(source[key]):
                invalid.append(key)
                continue
            pending.append((key, entry["source"]))
        if invalid:
            print(locale, "incompatible", *invalid, file=sys.stderr)
        for start in range(0, len(pending), 500):
            cli("drafts", "save", PROJECT, digest, locale, "--messages", "@-", data=dict(pending[start:start+500]))
        print(locale, len(existing), "+", len(pending), flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--seed", action="store_true", help="Import into Schmäh and publish missing translations")
    options = parser.parse_args()
    resources = collect()
    # The source language is British English. Publish en as well so English can be edited live.
    catalog = {"v": 1, "sourceLocale": "en-GB", "entries": resources["en"]}
    CATALOG.parent.mkdir(parents=True, exist_ok=True)
    CATALOG.write_text(encode(catalog) + "\n")
    print(len(resources["en"]), "keys,", len(resources), "locales", flush=True)
    if options.seed:
        seed(resources, catalog, subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip())
