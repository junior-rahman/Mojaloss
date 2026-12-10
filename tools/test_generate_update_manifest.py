"""Offline fixture checks: this does not validate a real APK or publish anything."""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import tempfile
import unittest

import generate_update_manifest as manifest


class UpdateManifestTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)
        self.apk = self.root / "MojaLoss-Sage-0.1.11-debug.apk"
        self.apk.write_bytes(b"local metadata fixture; not an Android package")
        self.notes = self.root / "notes.txt"
        self.notes.write_text("Fixture release notes", encoding="utf-8")
        self.output = self.root / "update.json"
        self.args = argparse.Namespace(apk=self.apk, version_code=12, version_name="0.1.11", min_sdk=26,
            application_id=manifest.APPLICATION_ID, installed_version_code=11,
            verified_certificate_sha256=manifest.CERTIFICATE_SHA256,
            expected_sha256=hashlib.sha256(self.apk.read_bytes()).hexdigest())

    def fields(self):
        size, digest = manifest.verified_identity(self.args)
        return dict(versionCode=12, versionName="0.1.11", minSdk=26, applicationId=manifest.APPLICATION_ID,
            assetName=self.apk.name, size=size, sha256=digest, notes="Fixture release notes")

    def cli(self):
        return ["--apk", str(self.apk), "--version-code", "12", "--version-name", "0.1.11", "--min-sdk", "26",
            "--application-id", manifest.APPLICATION_ID, "--installed-version-code", "11",
            "--verified-certificate-sha256", manifest.CERTIFICATE_SHA256,
            "--expected-sha256", self.args.expected_sha256]

    def test_generates_then_revalidates_exact_frozen_fixture_bytes(self):
        self.assertEqual(0, manifest.main(["generate", *self.cli(), "--notes-file", str(self.notes), "--output", str(self.output)]))
        fields = json.loads(self.output.read_text(encoding="utf-8"))
        self.assertEqual(self.fields(), fields)
        self.assertEqual(0, manifest.main(["validate", *self.cli(), "--manifest", str(self.output)]))

    def test_changed_frozen_bytes_are_rejected(self):
        self.apk.write_bytes(b"changed bytes")
        with self.assertRaises(manifest.InvalidRelease):
            manifest.verified_identity(self.args)

    def test_wrong_package_signer_filename_version_and_downgrade_are_rejected(self):
        for field, value in [("application_id", "com.other.app"), ("verified_certificate_sha256", "b" * 64),
                ("version_code", 11), ("version_code", 2_147_483_648), ("version_name", "preview"), ("min_sdk", 25)]:
            with self.subTest(field=field, value=value):
                args = argparse.Namespace(**vars(self.args))
                setattr(args, field, value)
                with self.assertRaises(manifest.InvalidRelease):
                    manifest.verified_identity(args)
        self.apk.rename(self.root / "renamed.apk")
        self.args.apk = self.root / "renamed.apk"
        with self.assertRaises(manifest.InvalidRelease):
            manifest.verified_identity(self.args)

    def test_rebuild_identity_is_pinned_and_original_package_or_signer_rejected(self):
        self.assertEqual("com.mojaloss.android.rebuild", manifest.APPLICATION_ID)
        self.assertEqual("3d7ae182c0cb3a7498fb654d3ac180fcd7b9c71742d0f22214bb521c36faeae6",
                         manifest.CERTIFICATE_SHA256)
        for field, value in [
                ("application_id", "com.mojaloss.android.debug"),
                ("verified_certificate_sha256", "dd4c36aace6f8c030ea40a5783015040987c94e2353b7ea48ea8522d6152d9d1")]:
            with self.subTest(field=field):
                args = argparse.Namespace(**vars(self.args))
                setattr(args, field, value)
                with self.assertRaises(manifest.InvalidRelease):
                    manifest.verified_identity(args)

    def test_manifest_for_original_package_is_rejected_under_rebuild_identity(self):
        size, digest = manifest.verified_identity(self.args)
        fields = self.fields()
        fields["applicationId"] = "com.mojaloss.android.debug"
        with self.assertRaises(manifest.InvalidRelease):
            manifest.validate_fields(fields, self.args, size, digest)

    def test_metadata_types_unknown_fields_wrong_values_and_oversized_notes_fail(self):
        size, digest = manifest.verified_identity(self.args)
        for field, value in [("versionCode", "12"), ("versionCode", True), ("size", size + 1),
                ("sha256", "b" * 64), ("notes", "x" * 20_001), ("downloadUrl", "https://evil.example")]:
            with self.subTest(field=field):
                fields = self.fields()
                fields[field] = value
                with self.assertRaises(manifest.InvalidRelease):
                    manifest.validate_fields(fields, self.args, size, digest)

    def test_duplicate_manifest_fields_fail(self):
        with self.assertRaises(manifest.InvalidRelease):
            json.loads('{"versionCode":12,"versionCode":13}', object_pairs_hook=manifest.no_duplicate_keys)

    def test_empty_or_oversized_apk_and_metadata_size_are_rejected(self):
        self.apk.write_bytes(b"")
        with self.assertRaises(manifest.InvalidRelease):
            manifest.sha256_file(self.apk)
        with self.apk.open("wb") as target:
            target.truncate(manifest.MAX_APK_BYTES + 1)
        with self.assertRaises(manifest.InvalidRelease):
            manifest.sha256_file(self.apk)
        with self.assertRaises(manifest.InvalidRelease):
            manifest.encode_manifest({"notes": "🌳" * manifest.MAX_MANIFEST_BYTES})


if __name__ == "__main__":
    unittest.main()
