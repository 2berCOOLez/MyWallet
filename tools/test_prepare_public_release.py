from contextlib import ExitStack
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch
from zipfile import ZipFile

import prepare_public_release as release

class PublicReleaseTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)
        contexts = ExitStack()
        self.addCleanup(contexts.close)
        contexts.enter_context(patch.object(release, "ROOT", self.root))
        contexts.enter_context(patch.object(release, "OUTPUT", self.root / "dist/source.zip"))
        contexts.enter_context(patch.object(release, "approved_binary_hashes", return_value={}))
        subprocess.run(["git", "init", "-q", str(self.root)], check=True)

    def write(self, name, data):
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
        return path

    def test_ignored_tracked_and_untracked_private_files_are_excluded(self):
        self.write(".gitignore", b".idea/\nlocal.properties\ndist/\n")
        self.write(".idea/device.xml", b"private device information")
        self.write("local.properties", b"private SDK path")
        self.write("Main.kt", b"// current source")
        subprocess.run(["git", "add", "-f", ".idea/device.xml"], cwd=self.root, check=True)
        release.main()
        with ZipFile(release.OUTPUT) as archive:
            self.assertEqual({"MyWallet/.gitignore", "MyWallet/Main.kt"}, set(archive.namelist()))
            self.assertTrue(all(info.date_time == (2000, 1, 1, 0, 0, 0) for info in archive.infolist()))

    def test_secret_failure_removes_stale_archive_without_printing_secret(self):
        secret = "ghp_" + "a" * 36
        self.write("Config.kt", secret.encode())
        self.write("dist/source.zip", b"stale archive")
        with self.assertRaises(ValueError) as caught:
            release.main()
        self.assertIn("Config.kt:1: access token", str(caught.exception))
        self.assertNotIn(secret, str(caught.exception))
        self.assertFalse(release.OUTPUT.exists())

    def test_personal_paths_email_and_credentials_are_rejected(self):
        examples = [
            "/" + "Users" + "/private-user/project",
            "test-user" + "@" + "example.org",
            'password = "' + "private-value" + '"',
            "serial=" + "EXAMPLE123",
        ]
        for value in examples:
            with self.subTest(value=value):
                self.write("Config.kt", value.encode())
                with self.assertRaises(ValueError):
                    release.check_sources(["Config.kt"])

    def test_service_tokens_and_database_passwords_are_rejected_without_disclosure(self):
        examples = [
            "sk-proj-" + "a" * 30,
            "npm_" + "a" * 36,
            "sb_secret_" + "a" * 30,
            "eyJ" + "a" * 12 + ".eyJ" + "b" * 12 + "." + "c" * 30,
            "postgresql://user:" + "private-value" + "@db.example.org/wallet",
        ]
        for value in examples:
            with self.subTest(prefix=value[:6]):
                self.write("Config.kt", value.encode())
                with self.assertRaises(ValueError) as caught:
                    release.check_sources(["Config.kt"])
                self.assertNotIn(value, str(caught.exception))

    def test_local_web_deployment_and_dependencies_are_excluded(self):
        self.write("web/iphone/.gitignore", b".openai/\nnode_modules/\n")
        self.write("web/iphone/.openai/hosting.json", b"private deployment binding")
        self.write("web/iphone/node_modules/example/local.txt", b"dependency cache")
        self.write("web/iphone/dist/index.html", b"<!doctype html>")
        paths = release.source_paths()
        self.assertIn("web/iphone/dist/index.html", paths)
        self.assertNotIn("web/iphone/.openai/hosting.json", paths)
        self.assertNotIn("web/iphone/node_modules/example/local.txt", paths)

    def test_symlinks_and_unknown_binary_files_are_rejected(self):
        self.write("data.bin", b"\x00\xff")
        (self.root / "linked.txt").symlink_to(self.root / "data.bin")
        for name in ("data.bin", "linked.txt"):
            with self.subTest(name=name), self.assertRaises(ValueError):
                release.check_sources([name])

    def test_changed_approved_image_is_rejected(self):
        self.write("logo.png", b"changed binary")
        with patch.object(release, "approved_binary_hashes", return_value={"logo.png": "0" * 64}):
            with self.assertRaisesRegex(ValueError, "SHA-256"):
                release.check_sources(["logo.png"])

    def test_archive_keeps_gradle_wrapper_executable(self):
        self.write("gradlew", b"#!/bin/sh\n")
        release.main()
        with ZipFile(release.OUTPUT) as archive:
            self.assertEqual(0o100755, archive.getinfo("MyWallet/gradlew").external_attr >> 16)

if __name__ == "__main__":
    unittest.main()
