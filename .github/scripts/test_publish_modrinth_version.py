import json
import os
import sys
import tempfile
import unittest
import urllib.error
import urllib.parse
import zipfile
from pathlib import Path
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).parent))
import publish_modrinth_version as publisher


class Response:
    def __init__(self, value, status=200):
        self.status = status
        self.data = json.dumps(value).encode()

    def read(self):
        return self.data

    def __enter__(self):
        return self

    def __exit__(self, *args):
        return False


class FakeOpener:
    def __init__(self, results):
        self.results = list(results)
        self.methods = []
        self.requests = []

    def open(self, request, timeout=30):
        self.methods.append(request.get_method())
        self.requests.append(request)
        result = self.results.pop(0)
        if isinstance(result, Exception):
            raise result
        return Response(result)


class PublishModrinthTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)
        self.config = json.loads((Path(__file__).parent.parent / "modrinth-release.json").read_text())
        self.version = "1.10.15-rc.4" if self.config["allow_auto_channel"] else "2.2.6-fabric.8"
        self.tag = f"v{self.version}"
        self.jar = self.root / f"{self.config['archive_base_name']}-{self.version}.jar"
        with zipfile.ZipFile(self.jar, "w") as archive:
            archive.writestr("fabric.mod.json", json.dumps({"id": self.config["mod_id"], "version": self.version,
                "depends": {"minecraft": "1.20.1", "fabricloader": ">=0.19.0"}}))
        self.checksums = self.root / "SHA256SUMS"
        self.checksums.write_text(f"{publisher.sha(self.jar, 'sha256')}  {self.jar.name}\n")
        self.release = {"tagName": self.tag, "isDraft": False,
            "isPrerelease": self.config["allow_auto_channel"], "body": f"Notes for {self.version}",
            "url": f"https://github.com/{self.config['github_repository']}/releases/tag/{self.tag}",
            "assets": [{"name": self.jar.name, "size": self.jar.stat().st_size, "state": "uploaded"},
                {"name": f"{self.config['archive_base_name']}-{self.version}{self.config['source_suffix']}", "state": "uploaded"},
                {"name": "SHA256SUMS", "state": "uploaded"}]}
        self.package = {"project_id": self.config["project_id"], "version": self.version,
            "filename": self.jar.name, "sha1": publisher.sha(self.jar, "sha1"),
            "sha512": publisher.sha(self.jar, "sha512"),
            "version_type": "beta" if self.config["allow_auto_channel"] else "release",
            "game_versions": ["1.20.1"], "loaders": ["fabric"], "environment": "client_and_server",
            "dependencies": self.config["dependencies"]}

    def tearDown(self):
        self.temp.cleanup()

    def validate(self, channel=None, release=None, sums=None, descriptor=None):
        channel = channel or ("beta" if self.config["allow_auto_channel"] else "release")
        with patch.dict(os.environ, {"GITHUB_REPOSITORY": self.config["github_repository"]}), \
             patch.object(publisher, "git", side_effect=["tag", "a" * 40]), \
             patch.object(publisher, "tagged_file", side_effect=lambda root, tag, name: (
                 f"{self.config['version_property']}={self.version}\n" if name == "gradle.properties" else
                 descriptor or json.dumps({"id": self.config["mod_id"], "version": "${version}",
                     "depends": {"minecraft": "1.20.1", "fabricloader": ">=0.19.0"}}))):
            return publisher.validate_package(self.root, self.config, release or self.release, self.tag, channel,
                self.jar, sums or self.checksums)

    def record(self, **overrides):
        record = {"id": "version-id", "name": "Display title", "version_number": self.package["version"],
            "project_id": self.package["project_id"], "version_type": self.package["version_type"],
            "game_versions": ["1.20.1"], "loaders": ["fabric"], "environment": "client_and_server",
            "dependencies": [dict(d, version_id=None, file_name=None) for d in reversed(self.package["dependencies"])],
            "files": [{"filename": self.package["filename"], "hashes": {"sha1": self.package["sha1"],
                "sha512": self.package["sha512"]}, "primary": True}]}
        record.update(overrides)
        return record

    def test_positive_main_beta_or_guide_release_channel(self):
        channel = "beta" if self.config["allow_auto_channel"] else "release"
        self.assertEqual(self.validate(channel=channel)["version_type"], channel)
        if self.config["allow_auto_channel"]:
            self.assertEqual(self.validate(channel="auto")["version_type"], "beta")

    def test_guide_auto_is_rejected(self):
        if self.config["allow_auto_channel"]:
            self.skipTest("Main permits prerelease auto channel")
        with self.assertRaisesRegex(publisher.PublishError, "explicitly selected"):
            self.validate(channel="auto")

    def test_checksum_draft_and_invalid_metadata_rejected(self):
        bad_sums = self.root / "bad-sums"
        bad_sums.write_text("0" * 64 + "  " + self.jar.name + "\n")
        with self.assertRaisesRegex(publisher.PublishError, "SHA-256"):
            self.validate(sums=bad_sums)
        with self.assertRaisesRegex(publisher.PublishError, "draft"):
            self.validate(release=dict(self.release, isDraft=True))
        bad_descriptor = json.dumps({"id": "wrong", "version": "${version}", "depends": {"minecraft": "1.20.1"}})
        with self.assertRaisesRegex(publisher.PublishError, "fabric.mod.json"):
            self.validate(descriptor=bad_descriptor)

    def test_malformed_packaged_metadata_rejected(self):
        with zipfile.ZipFile(self.jar, "w") as archive:
            archive.writestr("fabric.mod.json", json.dumps({"id": "wrong", "version": self.version,
                "depends": {"minecraft": "1.20.1", "fabricloader": "*"}}))
        self.release["assets"][0]["size"] = self.jar.stat().st_size
        self.checksums.write_text(f"{publisher.sha(self.jar, 'sha256')}  {self.jar.name}\n")
        with self.assertRaisesRegex(publisher.PublishError, "Packaged JAR descriptor"):
            self.validate()

    def test_missing_token_sends_no_request(self):
        opener = FakeOpener([])
        with self.assertRaisesRegex(publisher.PublishError, "MODRINTH_TOKEN"):
            publisher.ModrinthClient("", opener)
        self.assertEqual(opener.methods, [])

    def test_unpaginated_list_finds_match_after_first_hundred(self):
        versions = [self.record(version_number=f"old-{n}") for n in range(125)]
        versions[120] = self.record()
        opener = FakeOpener([versions])
        found = publisher.ModrinthClient("fake-token", opener).find_existing(self.package["project_id"], self.version)
        self.assertEqual(len(found), 1)
        self.assertEqual(opener.methods, ["GET"])
        query = urllib.parse.parse_qs(urllib.parse.urlsplit(opener.requests[0].full_url).query)
        self.assertEqual(query, {"include_changelog": ["false"]})

    def test_unpaginated_list_with_no_match(self):
        opener = FakeOpener([[self.record(version_number=f"old-{n}") for n in range(125)]])
        self.assertEqual(publisher.ModrinthClient("fake-token", opener).find_existing(self.package["project_id"], self.version), [])
        self.assertEqual(opener.methods, ["GET"])

    def test_malformed_list_and_records_fail_closed(self):
        with self.assertRaisesRegex(publisher.PublishError, "not a list"):
            publisher.ModrinthClient("fake-token", FakeOpener([{"bad": True}])).find_existing(self.package["project_id"], self.version)
        with self.assertRaisesRegex(publisher.PublishError, "non-object"):
            publisher.ModrinthClient("fake-token", FakeOpener([[None]])).find_existing(self.package["project_id"], self.version)

    def test_no_primary_uses_first_file_and_null_dependency_fields_are_ignored(self):
        record = self.record(files=[
            {"filename": self.package["filename"], "hashes": {"sha1": self.package["sha1"], "sha512": self.package["sha512"]}},
            {"filename": "extra.jar", "hashes": {"sha1": "other", "sha512": "other"}, "primary": False}])
        self.assertTrue(publisher.ModrinthClient.matching_existing([record], self.package))

    def test_duplicate_version_records_fail_closed(self):
        with self.assertRaisesRegex(publisher.PublishError, "Multiple Modrinth version records"):
            publisher.ModrinthClient.matching_existing([self.record(), self.record()], self.package)

    def test_metadata_mismatch_cases_fail_closed(self):
        wrong_channel = "release" if self.package["version_type"] == "beta" else "beta"
        cases = [
            {"version_type": wrong_channel}, {"game_versions": ["1.20.2"]}, {"loaders": ["forge"]},
            {"environment": "server_only"}, {"dependencies": []},
            {"files": [{"filename": "wrong.jar", "hashes": {"sha1": self.package["sha1"], "sha512": self.package["sha512"]}, "primary": True}]},
            {"files": [{"filename": self.package["filename"], "hashes": {"sha1": "wrong", "sha512": self.package["sha512"]}, "primary": True}]},
            {"files": [
                {"filename": "wrong-primary.jar", "hashes": {"sha1": "x", "sha512": "y"}, "primary": True},
                {"filename": self.package["filename"], "hashes": {"sha1": self.package["sha1"], "sha512": self.package["sha512"]}, "primary": False}]}]
        for overrides in cases:
            with self.subTest(overrides=overrides), self.assertRaises(publisher.PublishError):
                publisher.ModrinthClient.matching_existing([self.record(**overrides)], self.package)

    def test_identical_existing_version_is_noop(self):
        opener = FakeOpener([[self.record()]])
        result = publisher.ModrinthClient("fake-token", opener).upload(dict(self.package), self.jar)
        self.assertEqual(result, "already-present-identical")
        self.assertEqual(opener.methods, ["GET"])

    def test_conflicting_existing_version_stops_before_post(self):
        record = self.record(files=[{"filename": "other.jar", "hashes": {"sha1": "x", "sha512": "y"}, "primary": True}])
        opener = FakeOpener([[record]])
        with self.assertRaises(publisher.PublishError):
            publisher.ModrinthClient("fake-token", opener).upload(dict(self.package), self.jar)
        self.assertEqual(opener.methods, ["GET"])

    def test_hidden_owner_confirmed_version_is_not_uploaded(self):
        opener = FakeOpener([[]])
        package = dict(self.package, version=self.config["versions_that_must_already_exist"][0], must_already_exist=True)
        with self.assertRaisesRegex(publisher.PublishError, "previously uploaded"):
            publisher.ModrinthClient("fake-token", opener).upload(package, self.jar)
        self.assertEqual(opener.methods, ["GET"])

    def test_successful_post_checks_response_metadata_and_hashes(self):
        package = dict(self.package, changelog="notes")
        opener = FakeOpener([[], self.record()])
        result = publisher.ModrinthClient("fake-token", opener).upload(package, self.jar)
        self.assertEqual(result, "created-and-verified")
        self.assertEqual(opener.methods, ["GET", "POST"])
        body = opener.requests[-1].data
        self.assertEqual(urllib.parse.urlsplit(opener.requests[-1].full_url).hostname, "api.modrinth.com")
        for marker in (b'"version_type":"beta"' if package["version_type"] == "beta" else b'"version_type":"release"',
                       b'"loaders":["fabric"]', b'"game_versions":["1.20.1"]',
                       b'"environment":"client_and_server"'):
            self.assertIn(marker, body)

    def test_ambiguous_post_matching_read_reconciles_without_retry(self):
        opener = FakeOpener([[], urllib.error.URLError("interrupted"), [self.record()]])
        result = publisher.ModrinthClient("fake-token", opener).upload(dict(self.package, changelog="notes"), self.jar)
        self.assertEqual(result, "created-but-response-lost-confirmed")
        self.assertEqual(opener.methods, ["GET", "POST", "GET"])

    def test_ambiguous_post_without_matching_read_requires_dashboard_check(self):
        opener = FakeOpener([[], urllib.error.URLError("interrupted"), []])
        with self.assertRaisesRegex(publisher.PublishError, "Inspect the Modrinth dashboard"):
            publisher.ModrinthClient("fake-token", opener).upload(dict(self.package, changelog="notes"), self.jar)
        self.assertEqual(opener.methods, ["GET", "POST", "GET"])


if __name__ == "__main__":
    unittest.main()
