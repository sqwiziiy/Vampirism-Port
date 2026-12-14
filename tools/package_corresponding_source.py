#!/usr/bin/env python3
"""Build the Main corresponding-source archive for a checked-out Git revision."""

from __future__ import annotations

import argparse
import gzip
import hashlib
import io
import pathlib
import shutil
import subprocess
import tarfile
import tempfile
import urllib.request


MAVEN_BASE = "https://repo.maven.apache.org/maven2/com/electronwill/night-config"
PREFIX = "vampirism-port-"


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
            expected[relative] = digest

        for filename, digest in expected.items():
            module = "core" if filename.startswith("core-") else "toml" if filename.startswith("toml-") else None
            if module is None:
                raise ValueError(f"Unexpected Night Config artifact: {filename}")
            url = f"{MAVEN_BASE}/{module}/3.6.7/{filename}"
            destination = provenance / filename
            request = urllib.request.Request(url, headers={"User-Agent": "vampirism-corresponding-source/1"})
            with urllib.request.urlopen(request, timeout=30) as response, destination.open("wb") as target:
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
