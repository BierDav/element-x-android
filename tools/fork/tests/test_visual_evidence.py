import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / "tools/fork"))

from visual_evidence import has_evidence  # noqa: E402


class VisualEvidenceTest(unittest.TestCase):
    def test_the_empty_template_is_not_evidence(self):
        self.assertFalse(has_evidence((ROOT / ".github/pull_request_template.md").read_text(encoding="utf-8")))
        self.assertFalse(has_evidence(""))

    def test_pictures_and_recordings_count(self):
        for body in (
            "| ![Before](https://github.com/user-attachments/assets/1-a) |",
            '<img width="300" src="https://example.org/a.png">',
            "Swipe back:\n\nhttps://github.com/user-attachments/assets/0f-1",
        ):
            self.assertTrue(has_evidence(body), body)
        self.assertFalse(has_evidence("<!-- ![Before](a.png) -->"))
        self.assertFalse(has_evidence("[A link](https://example.org/a.png)"))

    def test_no_visible_change_needs_a_reason(self):
        self.assertTrue(has_evidence("## Visual evidence\n\nNo visible change: only the build changed."))
        self.assertTrue(has_evidence("**No visible change:** only the build changed."))
        self.assertFalse(has_evidence("No visible change:"))
        self.assertFalse(has_evidence("No visible change:\n\n## Try it"))
        self.assertFalse(has_evidence("No visible change"))

    def test_the_upstream_sync_is_exempt(self):
        self.assertTrue(has_evidence("", "fork-kit/sync"))
        self.assertFalse(has_evidence("", "fork-kit/other"))


if __name__ == "__main__":
    unittest.main()
