import importlib.util
from pathlib import Path
import unittest

spec = importlib.util.spec_from_file_location("live", Path(__file__).parents[1] / "live.py")
live = importlib.util.module_from_spec(spec)
spec.loader.exec_module(live)


class LiveFilesTest(unittest.TestCase):
    def test_compiler_and_watcher_use_the_same_files(self):
        paths = (live.ROOT / "fork/live-sources.txt").read_text().splitlines()
        self.assertEqual(paths, sorted(set(paths)))
        command = live.watch_command()
        self.assertIn("features/home/impl/src", command)
        self.assertIn("app/src", command)
        self.assertNotIn("app/build", command)
        for path in paths:
            self.assertTrue((live.ROOT / path).is_file(), path)
            self.assertIn("/src/main/kotlin/", path)
            if path.endswith("/SemanticColors.kt"):
                self.assertNotIn(path, command)
                continue
            self.assertEqual(command[command.index(path) - 1], "--ignore")
