#!/usr/bin/env python3

from __future__ import annotations

import email.utils
import hashlib
import io
import sys
import tarfile
import tempfile
import urllib.error
import urllib.request
from datetime import datetime, timezone
import unittest
from pathlib import Path
from unittest.mock import call, patch

sys.path.insert(0, str(Path(__file__).parent))
import package_corresponding_source as packager


URL = "https://repo.maven.apache.org/maven2/com/electronwill/night-config/core/3.6.7/core-3.6.7-sources.jar"


class SourcePackagerRetryTests(unittest.TestCase):
    def setUp(self) -> None:
        self.request = urllib.request.Request(URL)

    def http_error(self, status: int, headers: dict[str, str] | None = None) -> urllib.error.HTTPError:
        return urllib.error.HTTPError(URL, status, "test response", headers or {}, io.BytesIO())

    def response(self) -> io.BytesIO:
        return io.BytesIO(b"verified bytes are checked by the caller")

    def test_retries_transient_responses_with_capped_backoff(self) -> None:
        with patch.object(packager.urllib.request, "urlopen", side_effect=[
            self.http_error(429), self.http_error(503), self.response()
        ]) as opener, patch.object(packager.time, "sleep") as sleep:
            result = packager.urlopen_with_bounded_retry(self.request)

        self.assertEqual(result.read(), b"verified bytes are checked by the caller")
        self.assertEqual(opener.call_count, 3)
        sleep.assert_has_calls([call(1.0), call(2.0)])

    def test_honors_retry_after_seconds(self) -> None:
        with patch.object(packager.urllib.request, "urlopen", side_effect=[
            self.http_error(429, {"Retry-After": "4"}), self.response()
        ]), patch.object(packager.time, "sleep") as sleep:
            packager.urlopen_with_bounded_retry(self.request)

        sleep.assert_called_once_with(4.0)

    def test_honors_retry_after_http_date(self) -> None:
        fixed_now = 1_800_000_000
        retry_at = email.utils.formatdate(fixed_now + 5, usegmt=True)
        now = datetime.fromtimestamp(fixed_now, timezone.utc)
        self.assertEqual(packager._retry_after_seconds(retry_at, now=now), 5.0)
        with patch.object(packager.urllib.request, "urlopen", side_effect=[
            self.http_error(429, {"Retry-After": "5"}), self.response()
        ]), patch.object(packager.time, "sleep") as sleep:
            packager.urlopen_with_bounded_retry(self.request)

        sleep.assert_called_once_with(5.0)

    def test_retry_after_beyond_total_budget_fails_without_waiting(self) -> None:
        with patch.object(packager.urllib.request, "urlopen", side_effect=[
            self.http_error(429, {"Retry-After": "9"})
        ]) as opener, patch.object(packager.time, "sleep") as sleep:
            with self.assertRaisesRegex(packager.SourceFetchError, "Retry-After/backoff 9s") as raised:
                packager.urlopen_with_bounded_retry(self.request)

        self.assertIn(URL, str(raised.exception))
        opener.assert_called_once()
        sleep.assert_not_called()

    def test_stops_after_three_transient_attempts(self) -> None:
        with patch.object(packager.urllib.request, "urlopen", side_effect=[
            self.http_error(429), self.http_error(429), self.http_error(429)
        ]) as opener, patch.object(packager.time, "sleep") as sleep:
            with self.assertRaisesRegex(packager.SourceFetchError, "after 3 attempts"):
                packager.urlopen_with_bounded_retry(self.request)

        self.assertEqual(opener.call_count, 3)
        sleep.assert_has_calls([call(1.0), call(2.0)])

    def test_does_not_retry_permanent_http_errors(self) -> None:
        with patch.object(packager.urllib.request, "urlopen", side_effect=[
            self.http_error(404)
        ]) as opener, patch.object(packager.time, "sleep") as sleep:
            with self.assertRaisesRegex(packager.SourceFetchError, "HTTP 404.*not retrying"):
                packager.urlopen_with_bounded_retry(self.request)

        opener.assert_called_once()
        sleep.assert_not_called()

    def test_cached_artifact_is_copied_only_after_hash_validation(self) -> None:
        content = b"pinned Night Config artifact"
        digest = hashlib.sha256(content).hexdigest()
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            archive_path = root / "cached-source.tar.gz"
            member_name = "vampirism-port-1.10.15-rc.4/third-party/night-config-provenance/core-3.6.7.jar"
            with tarfile.open(archive_path, "w:gz") as archive:
                info = tarfile.TarInfo(member_name)
                info.size = len(content)
                archive.addfile(info, io.BytesIO(content))
            destination = root / "provenance"
            destination.mkdir()

            packager.copy_verified_dependencies_from_archive(
                archive_path, "vampirism-port-1.10.15-rc.4", destination,
                {"core-3.6.7.jar": digest},
            )
            self.assertEqual((destination / "core-3.6.7.jar").read_bytes(), content)

            with self.assertRaisesRegex(ValueError, "SHA-256 mismatch"):
                packager.copy_verified_dependencies_from_archive(
                    archive_path, "vampirism-port-1.10.15-rc.4", destination,
                    {"core-3.6.7.jar": "0" * 64},
                )

    def test_cached_archive_rejects_missing_member(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            archive_path = root / "cached-source.tar.gz"
            with tarfile.open(archive_path, "w:gz") as archive:
                info = tarfile.TarInfo("other/file.jar")
                info.size = 1
                archive.addfile(info, io.BytesIO(b"x"))
            destination = root / "provenance"
            destination.mkdir()
            with self.assertRaisesRegex(ValueError, "exactly one regular cached member"):
                packager.copy_verified_dependencies_from_archive(
                    archive_path, "vampirism-port-1.10.15-rc.4", destination,
                    {"core-3.6.7.jar": "0" * 64},
                )


if __name__ == "__main__":
    unittest.main()
