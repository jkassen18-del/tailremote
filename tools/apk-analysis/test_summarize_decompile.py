import tempfile
import unittest
from pathlib import Path

from summarize_decompile import summarize


class SanitisedSummaryTests(unittest.TestCase):
    def test_indexes_relevant_classes_and_methods_without_string_values(self):
        with tempfile.TemporaryDirectory() as directory:
            source_dir = Path(directory)
            relevant = source_dir / "com" / "connectsdk" / "PairingClient.java"
            relevant.parent.mkdir(parents=True)
            relevant.write_text(
                'public class PairingClient {\n'
                '  public void beginPairing() {\n'
                '    String token = "PRIVATE_PAIRING_TOKEN";\n'
                '  }\n'
                '}\n',
                encoding="utf-8",
            )
            ignored = source_dir / "com" / "example" / "Unrelated.java"
            ignored.parent.mkdir(parents=True)
            ignored.write_text("public class Unrelated {}", encoding="utf-8")

            result = summarize(source_dir)

            self.assertEqual(result["java_files_scanned"], 2)
            self.assertEqual(result["relevant_files_indexed"], 1)
            self.assertEqual(result["files"][0]["classes"], ["PairingClient"])
            serialised = str(result)
            self.assertNotIn("PRIVATE_PAIRING_TOKEN", serialised)
            self.assertIn("beginPairing", serialised)

    def test_indexes_amazon_whisperlink_transport_classes(self):
        with tempfile.TemporaryDirectory() as directory:
            source_dir = Path(directory)
            whisper = source_dir / "com" / "amazon" / "whisperlink" / "internal" / "DiscoveryManager.java"
            whisper.parent.mkdir(parents=True)
            whisper.write_text(
                "public class DiscoveryManager {\n"
                "  public void startSearch() { }\n"
                "}\n",
                encoding="utf-8",
            )
            result = summarize(source_dir)
            self.assertEqual(result["relevant_files_indexed"], 1)
            self.assertEqual(result["files"][0]["classes"], ["DiscoveryManager"])
            self.assertIn("startSearch", str(result))

    def test_indexes_app_pairing_call_sites_without_source_or_literals(self):
        with tempfile.TemporaryDirectory() as directory:
            source_dir = Path(directory)
            app = source_dir / "com" / "casttv" / "PairingActivity.java"
            app.parent.mkdir(parents=True)
            app.write_text(
                "package com.casttv;\n"
                "import com.connectsdk.device.SimpleDevicePicker;\n"
                "class PairingActivity {\n"
                "  public void openPicker() {\n"
                "    SimpleDevicePicker picker = new SimpleDevicePicker(this);\n"
                '    String pin = "SENSITIVE_PIN_LITERAL";\n'
                "  }\n"
                "}\n",
                encoding="utf-8",
            )
            sdk = source_dir / "com" / "connectsdk" / "device" / "SimpleDevicePicker.java"
            sdk.parent.mkdir(parents=True)
            sdk.write_text(
                "package com.connectsdk.device;\n"
                "public class SimpleDevicePicker { public void showPicker() {} }\n",
                encoding="utf-8",
            )

            result = summarize(source_dir)
            sites = [
                site for site in result["cross_reference_call_sites"]
                if site["target"] == "SimpleDevicePicker"
            ]
            self.assertTrue(any(site["file"].endswith("PairingActivity.java") and site["kind"] == "import" for site in sites))
            self.assertTrue(any(site["file"].endswith("PairingActivity.java") and site["kind"] == "construction" for site in sites))
            self.assertTrue(any(site["method"] == "openPicker" for site in sites))
            serialised = str(result)
            self.assertNotIn("SENSITIVE_PIN_LITERAL", serialised)
            self.assertNotIn("String pin", serialised)
            self.assertTrue(result["application_class_files"])

    def test_empty_source_directory_returns_empty_index(self):
        with tempfile.TemporaryDirectory() as directory:
            result = summarize(Path(directory))
            self.assertEqual(result["java_files_scanned"], 0)
            self.assertEqual(result["files"], [])
            self.assertEqual(result["cross_reference_call_sites"], [])


if __name__ == "__main__":
    unittest.main()
