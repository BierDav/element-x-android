import importlib.util
import json
from pathlib import Path
import unittest
from xml.etree import ElementTree

spec = importlib.util.spec_from_file_location("schmaeh", Path(__file__).parents[1] / "schmaeh.py")
schmaeh = importlib.util.module_from_spec(spec)
spec.loader.exec_module(schmaeh)


class AndroidCatalogueTest(unittest.TestCase):
    def test_android_escaping_and_argument_order(self):
        node = ElementTree.fromstring(r"""<string>"It\'s %2$s\n%1$d%%"</string>""")
        entry = schmaeh.convert(node)
        self.assertEqual(entry, {"kind": "template", "source": "It's {{arg2_s}}\n{{arg1_d}}%%"})
        self.assertEqual(schmaeh.slots(entry), {"arg2_s", "arg1_d"})

    def test_plural_preserves_quantity_and_format_arguments(self):
        node = ElementTree.fromstring('<plurals><item quantity="one">Once</item><item quantity="other">%d times</item></plurals>')
        entry = schmaeh.convert(node)
        self.assertEqual(entry["source"], "{quantity, plural, one {Once} other {{arg1_d} times}}")
        self.assertEqual(entry["args"], [{"name": "quantity", "type": "number"}, {"name": "arg1_d", "type": "string"}])

    def test_catalogue_matches_shipped_sources(self):
        resources = schmaeh.collect()
        self.assertEqual(json.loads(schmaeh.CATALOG.read_text())["entries"], resources["en"])
        self.assertIn("string.screen_chat_appearance_suffix", resources["de"])
        self.assertNotIn("string.google_api_key", resources["en"])
