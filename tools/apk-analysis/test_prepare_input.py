import stat
import tempfile
import unittest
import zipfile
from pathlib import Path

from prepare_input import safe_apk_entries, validate_public_https_url


class SafeArchiveTests(unittest.TestCase):
    def _archive(self, directory: str, name: str, entries: list[tuple[str, bytes]]) -> Path:
        path = Path(directory) / name
        with zipfile.ZipFile(path, "w") as archive:
            for entry_name, payload in entries:
                archive.writestr(entry_name, payload)
        return path

    def test_accepts_apk_entries_and_ignores_other_files(self):
        with tempfile.TemporaryDirectory() as directory:
            archive_path = self._archive(directory, "valid.xapk", [
                ("base.apk", b"not-executed"),
                ("icon.png", b"image"),
            ])
            with zipfile.ZipFile(archive_path) as archive:
                entries = safe_apk_entries(archive)
            self.assertEqual([entry.filename for entry in entries], ["base.apk"])

    def test_rejects_path_traversal(self):
        with tempfile.TemporaryDirectory() as directory:
            archive_path = self._archive(directory, "traversal.xapk", [("../outside.apk", b"bad")])
            with zipfile.ZipFile(archive_path) as archive:
                with self.assertRaisesRegex(ValueError, "Unsafe archive path"):
                    safe_apk_entries(archive)

    def test_rejects_windows_style_path(self):
        with tempfile.TemporaryDirectory() as directory:
            archive_path = self._archive(directory, "windows-path.xapk", [(r"..\\outside.apk", b"bad")])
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

    def test_rejects_duplicate_archive_entries(self):
        with tempfile.TemporaryDirectory() as directory:
            archive_path = Path(directory) / "duplicate.xapk"
            with zipfile.ZipFile(archive_path, "w") as archive:
                archive.writestr("base.apk", b"one")
                archive.writestr("base.apk", b"two")
            with zipfile.ZipFile(archive_path) as archive:
                with self.assertRaisesRegex(ValueError, "Duplicate archive entry"):
                    safe_apk_entries(archive)

    def test_rejects_non_https_download_urls(self):
        with self.assertRaisesRegex(ValueError, "must be HTTPS"):
            validate_public_https_url("http://example.com/file.xapk")

    def test_rejects_embedded_url_credentials(self):
        with self.assertRaisesRegex(ValueError, "embedded credentials"):
            validate_public_https_url("https://user:password@example.com/file.xapk")

    def test_rejects_non_default_https_port(self):
        with self.assertRaisesRegex(ValueError, "default HTTPS port"):
            validate_public_https_url("https://example.com:8443/file.xapk")

    def test_rejects_archives_without_apks(self):
        with tempfile.TemporaryDirectory() as directory:
            archive_path = self._archive(directory, "empty.zip", [("readme.txt", b"nothing")])
            with zipfile.ZipFile(archive_path) as archive:
                with self.assertRaisesRegex(ValueError, "No APK files"):
                    safe_apk_entries(archive)


if __name__ == "__main__":
    unittest.main()
