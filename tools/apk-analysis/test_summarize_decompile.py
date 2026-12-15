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

    def test_empty_source_directory_returns_empty_index(self):
        with tempfile.TemporaryDirectory() as directory:
            result = summarize(Path(directory))
            self.assertEqual(result["java_files_scanned"], 0)
            self.assertEqual(result["files"], [])


if __name__ == "__main__":
    unittest.main()
