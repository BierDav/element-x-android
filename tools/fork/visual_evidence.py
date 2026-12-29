"""Fail a pull request that neither shows its change nor says that nothing visible changed."""

import os
import re
import sys

# Upstream's changes arrive in a pull request that fork-kit writes.
SYNC_BRANCH = "fork-kit/sync"
COMMENT = re.compile(r"<!--.*?(?:-->|\Z)", re.DOTALL)
# GitHub shows an attached video from its bare address.
PICTURE = re.compile(r"!\[[^\]]*\]\([^)\s]+[^)]*\)|<(?:img|video)\b[^>]*\bsrc=|https://github\.com/user-attachments/assets/[\w-]+")
NOTHING_VISIBLE = re.compile(r"^[^\w\n]*No visible change[^\w\n]*:[^\w\n]*\w", re.IGNORECASE | re.MULTILINE)


def has_evidence(body, branch=""):
    if branch == SYNC_BRANCH:
        return True
    text = COMMENT.sub("", body)
    return bool(PICTURE.search(text) or NOTHING_VISIBLE.search(text))


if __name__ == "__main__":
    if not has_evidence(os.environ.get("BODY", ""), os.environ.get("BRANCH", "")):
        sys.exit(
            "::error::Add pictures or a recording to the description, or the line "
            "'No visible change: <reason>'. See docs/skills/test-element-x-app.md."
        )
