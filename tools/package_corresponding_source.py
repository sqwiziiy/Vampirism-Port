#!/usr/bin/env python3
"""Build the Main corresponding-source archive for a checked-out Git revision."""

from __future__ import annotations

import argparse
import email.utils
import gzip
import hashlib
import io
import pathlib
import shutil
import subprocess
import tarfile
import tempfile
import time
import urllib.error
import urllib.request
from datetime import datetime, timezone


MAVEN_BASE = "https://repo.maven.apache.org/maven2/com/electronwill/night-config"
PREFIX = "vampirism-port-"
RETRYABLE_HTTP_STATUSES = frozenset({429, 500, 502, 503, 504})
MAX_FETCH_ATTEMPTS = 3
MAX_TOTAL_RETRY_DELAY_SECONDS = 8.0


class SourceFetchError(RuntimeError):
    """A pinned corresponding-source dependency could not be fetched safely."""


def module_for_artifact(filename: str) -> str:
    if filename.startswith("core-"):
        return "core"
    if filename.startswith("toml-"):
        return "toml"
    raise ValueError(f"Unexpected Night Config artifact: {filename}")


def _retry_after_seconds(value: str | None, now: datetime | None = None) -> float | None:
    if not value:
        return None
    value = value.strip()
    if value.isdecimal():
        return float(value)
    try:
        retry_at = email.utils.parsedate_to_datetime(value)
    except (TypeError, ValueError, OverflowError):
        return None
    if retry_at.tzinfo is None:
        retry_at = retry_at.replace(tzinfo=timezone.utc)
    current_time = now or datetime.now(timezone.utc)
    return max(0.0, (retry_at - current_time).total_seconds())


def urlopen_with_bounded_retry(request: urllib.request.Request):
    """Retry only transient HTTP responses, with a small total wait budget."""
    url = request.full_url
    total_wait = 0.0
    for attempt in range(1, MAX_FETCH_ATTEMPTS + 1):
        try:
            return urllib.request.urlopen(request, timeout=30)
        except urllib.error.HTTPError as error:
            if error.code not in RETRYABLE_HTTP_STATUSES:
                error.close()
                raise SourceFetchError(f"HTTP {error.code} from {url}; not retrying.") from error
            if attempt == MAX_FETCH_ATTEMPTS:
                error.close()
                raise SourceFetchError(
                    f"HTTP {error.code} from {url} after {attempt} attempts."
                ) from error

            headers = error.headers
            retry_after = headers.get("Retry-After") if headers is not None else None
            delay = _retry_after_seconds(retry_after)
            if delay is None:
                delay = min(float(2 ** (attempt - 1)), 4.0)
            remaining_budget = MAX_TOTAL_RETRY_DELAY_SECONDS - total_wait
            if delay > remaining_budget:
                error.close()
                raise SourceFetchError(
                    f"HTTP {error.code} from {url}; Retry-After/backoff {delay:g}s "
                    f"exceeds the remaining {remaining_budget:g}s retry budget."
                ) from error
            error.close()
            time.sleep(delay)
            total_wait += delay


def copy_verified_dependencies_from_archive(
    archive_path: pathlib.Path,
    source_root_name: str,
    provenance: pathlib.Path,
    expected: dict[str, str],
) -> None:
    """Reuse only exact, hash-verified dependency files from a prior source package."""
    with tarfile.open(archive_path, mode="r:gz") as cached_archive:
        members = cached_archive.getmembers()
        for filename, digest in expected.items():
            member_name = f"{source_root_name}/third-party/night-config-provenance/{filename}"
            matches = [member for member in members if member.name == member_name]
            if len(matches) != 1 or not matches[0].isfile():
                raise ValueError(f"Expected exactly one regular cached member: {member_name}")
            stream = cached_archive.extractfile(matches[0])
            if stream is None:
                raise ValueError(f"Unable to read cached dependency: {member_name}")
            with stream:
                data = stream.read()
            actual = hashlib.sha256(data).hexdigest()
            if actual != digest:
                raise ValueError(f"SHA-256 mismatch for cached {filename}: expected {digest}, got {actual}")
            (provenance / filename).write_bytes(data)


def sha256(path: pathlib.Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--revision", required=True)
    parser.add_argument("--version", required=True)
    parser.add_argument("--output", required=True, type=pathlib.Path)
    parser.add_argument("--dependency-archive", type=pathlib.Path,
                        help="Reuse checksum-verified dependency bytes from a prior corresponding-source archive")
    args = parser.parse_args()

    output = args.output.resolve()
    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="vampirism-source-") as temporary:
        temp = pathlib.Path(temporary)
        source_root = temp / f"{PREFIX}{args.version}"
        source_root.mkdir()
        archived = subprocess.run(
            ["git", "archive", "--format=tar", f"--prefix={source_root.name}/", args.revision],
            check=True,
            stdout=subprocess.PIPE,
        ).stdout
        with tarfile.open(fileobj=io.BytesIO(archived), mode="r:") as source_tar:
            source_tar.extractall(temp, filter="data")

        provenance = source_root / "third-party/night-config-provenance"
        manifest = provenance / "SHA256SUMS"
        expected: dict[str, str] = {}
        for raw in manifest.read_text(encoding="ascii").splitlines():
            digest, relative = raw.split(maxsplit=1)
            relative = relative.lstrip("* ")
            if len(digest) != 64 or any(c not in "0123456789abcdef" for c in digest):
                raise ValueError(f"Invalid SHA-256 entry: {raw}")
            if pathlib.PurePosixPath(relative).name != relative:
                raise ValueError(f"Unexpected provenance path: {relative}")
            module_for_artifact(relative)
            expected[relative] = digest

        if args.dependency_archive:
            copy_verified_dependencies_from_archive(
                args.dependency_archive, source_root.name, provenance, expected
            )
            print(f"SOURCE_DEPENDENCY_CACHE_OK {args.dependency_archive}")
        else:
            for filename, digest in expected.items():
                module = module_for_artifact(filename)
                url = f"{MAVEN_BASE}/{module}/3.6.7/{filename}"
                destination = provenance / filename
                request = urllib.request.Request(url, headers={"User-Agent": "vampirism-corresponding-source/1"})
                with urlopen_with_bounded_retry(request) as response, destination.open("wb") as target:
                    shutil.copyfileobj(response, target)
                actual = sha256(destination)
                if actual != digest:
                    raise ValueError(f"SHA-256 mismatch for {filename}: expected {digest}, got {actual}")

        for module in ("core", "toml"):
            artifact = provenance / f"{module}-3.6.7.jar"
            for suffix, command in ((".sha1", "sha1sum"), (".sha256", "sha256sum")):
                sidecar = provenance / f"{module}-3.6.7.jar{suffix}"
                actual = subprocess.check_output([command, str(artifact)], text=True).split()[0]
                if sidecar.read_text(encoding="ascii").strip() != actual:
                    raise ValueError(f"Upstream {suffix} sidecar does not match {artifact.name}")

        raw_tar = temp / "source.tar"
        with tarfile.open(raw_tar, mode="w", format=tarfile.PAX_FORMAT) as archive:
            for path in sorted(source_root.rglob("*")):
                relative = path.relative_to(temp).as_posix()
                info = archive.gettarinfo(str(path), arcname=relative)
                info.uid = info.gid = 0
                info.uname = info.gname = ""
                info.mtime = 0
                if path.is_file():
                    with path.open("rb") as stream:
                        archive.addfile(info, stream)
                elif path.is_dir():
                    archive.addfile(info)
                else:
                    raise ValueError(f"Unsupported source member: {relative}")
        with raw_tar.open("rb") as source, output.open("wb") as destination:
            with gzip.GzipFile(fileobj=destination, mode="wb", filename="", mtime=0) as compressed:
                shutil.copyfileobj(source, compressed)
    print(f"SOURCE_ARCHIVE_OK {output} sha256={sha256(output)}")


if __name__ == "__main__":
    main()
