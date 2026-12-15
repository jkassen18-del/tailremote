import stat
import tempfile
import unittest
import zipfile
from pathlib import Path

from prepare_input import safe_apk_entries, validate_public_https_url


class SafeArchiveTests(unittest.TestCase):
    def test_accepts_apk_entries_and_ignores_other_files(self):
        with tempfile.TemporaryDirectory() as directory:
            archive_path = Path(directory) / "valid.xapk"
            with zipfile.ZipFile(archive_path, "w") as archive:
                archive.writestr("base.apk", b"not-executed")
                archive.writestr("icon.png", b"image")
            with zipfile.ZipFile(archive_path) as archive:
                entries = safe_apk_entries(archive)
            self.assertEqual([entry.filename for entry in entries], ["base.apk"])

    def test_rejects_path_traversal(self):
        with tempfile.TemporaryDirectory() as directory:
            archive_path = Path(directory) / "traversal.xapk"
            with zipfile.ZipFile(archive_path, "w") as archive:
                archive.writestr("../outside.apk", b"bad")
            with zipfile.ZipFile(archive_path) as archive:
                with self.assertRaisesRegex(ValueError, "Unsafe archive path"):
                    safe_apk_entries(archive)

    def test_rejects_symlink_entries(self):
        with tempfile.TemporaryDirectory() as directory:
            archive_path = Path(directory) / "symlink.xapk"
            info = zipfile.ZipInfo("linked.apk")
            info.create_system = 3
            info.external_attr = (stat.S_IFLNK | 0o777) << 16
            with zipfile.ZipFile(archive_path, "w") as archive:
                archive.writestr(info, "target.apk")
            with zipfile.ZipFile(archive_path) as archive:
                with self.assertRaisesRegex(ValueError, "symlink rejected"):
                    safe_apk_entries(archive)

    def test_rejects_non_https_download_urls(self):
        with self.assertRaisesRegex(ValueError, "must be HTTPS"):
            validate_public_https_url("http://example.com/file.xapk")

    def test_rejects_embedded_url_credentials(self):
        with self.assertRaisesRegex(ValueError, "embedded credentials"):
            validate_public_https_url("https://user:password@example.com/file.xapk")

    def test_rejects_archives_without_apks(self):
        with tempfile.TemporaryDirectory() as directory:
            archive_path = Path(directory) / "empty.zip"
            with zipfile.ZipFile(archive_path, "w") as archive:
                archive.writestr("readme.txt", "nothing")
            with zipfile.ZipFile(archive_path) as archive:
                with self.assertRaisesRegex(ValueError, "No APK files"):
                    safe_apk_entries(archive)


if __name__ == "__main__":
    unittest.main()
