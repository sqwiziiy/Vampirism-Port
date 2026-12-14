#!/usr/bin/env python3
"""Publish one already-reviewed GitHub release asset to its configured Modrinth project."""

from __future__ import annotations

import argparse
import hashlib
import http.client
import json
import os
import re
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid
import zipfile
from pathlib import Path
from typing import Any

API = "https://api.modrinth.com/v2"
USER_AGENT = "sqwiziiy-vampirism-release-uploader/1.0 (GitHub Actions)"
MAX_READ_ATTEMPTS = 3


class PublishError(RuntimeError):
    pass


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        raise PublishError("Modrinth API attempted a redirect; refusing to forward credentials.")


def sha(path: Path, algorithm: str) -> str:
    digest = hashlib.new(algorithm)
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


def git(root: Path, *args: str) -> str:
    try:
        return subprocess.check_output(["git", *args], cwd=root, text=True, stderr=subprocess.DEVNULL).strip()
    except (subprocess.CalledProcessError, FileNotFoundError) as exc:
        raise PublishError("Required Git metadata could not be verified.") from exc


def tagged_file(root: Path, tag: str, name: str) -> str:
    try:
        return subprocess.check_output(["git", "show", f"{tag}:{name}"], cwd=root, text=True, stderr=subprocess.DEVNULL)
    except (subprocess.CalledProcessError, FileNotFoundError) as exc:
        raise PublishError(f"The release tag does not contain required metadata: {name}.") from exc


def properties(text: str) -> dict[str, str]:
    values: dict[str, str] = {}
    for line in text.splitlines():
        line = line.strip()
        if not line or line.startswith(("#", "!")):
            continue
        match = re.match(r"([^:=\s]+)\s*[:=]\s*(.*)$", line)
        if match:
            values[match.group(1)] = match.group(2).strip()
    return values


def expand_gradle_placeholders(text: str, values: dict[str, str]) -> str:
    expanded = dict(values)
    expanded.setdefault("version", values.get("mod_version", ""))
    return re.sub(r"\$\{([^}]+)\}", lambda match: expanded.get(match.group(1), match.group(0)), text)


def sums_entry(path: Path, filename: str) -> str:
    matches = []
    for line in path.read_text(encoding="utf-8").splitlines():
        match = re.fullmatch(r"([0-9a-fA-F]{64})\s+\*?([^\s]+)", line.strip())
        if match and Path(match.group(2)).name == filename and match.group(2) == filename:
            matches.append(match.group(1).lower())
    if len(matches) != 1:
        raise PublishError("SHA256SUMS must contain exactly one entry for the selected production JAR.")
    return matches[0]


def normalize_dependencies(value: Any, label: str) -> tuple[tuple[str, str], ...]:
    if value is None:
        value = []
    if not isinstance(value, list):
        raise PublishError(f"{label} dependencies are malformed.")
    normalized = []
    for dependency in value:
        if not isinstance(dependency, dict):
            raise PublishError(f"{label} contains a malformed dependency record.")
        project_id = dependency.get("project_id")
        dependency_type = dependency.get("dependency_type")
        if not isinstance(project_id, str) or not project_id or not isinstance(dependency_type, str) or dependency_type not in {
            "required", "optional", "incompatible", "embedded"
        }:
            raise PublishError(f"{label} contains a dependency without a valid project identity/type.")
        normalized.append((project_id, dependency_type))
    if len(set(normalized)) != len(normalized):
        raise PublishError(f"{label} contains duplicate dependency identities.")
    return tuple(sorted(normalized))


def validate_version_record_shape(record: Any) -> dict[str, Any]:
    if not isinstance(record, dict):
        raise PublishError("Modrinth version list contains a non-object record.")
    for key in ("id", "name", "version_number", "project_id"):
        if not isinstance(record.get(key), str) or not record[key]:
            raise PublishError(f"Modrinth version record has invalid {key}.")
    if not isinstance(record.get("version_type"), str) or record["version_type"] not in {"release", "beta", "alpha"}:
        raise PublishError("Modrinth version record has an invalid release channel.")
    for key in ("game_versions", "loaders"):
        values = record.get(key)
        if not isinstance(values, list) or any(not isinstance(value, str) for value in values):
            raise PublishError(f"Modrinth version record has malformed {key}.")
    if not isinstance(record.get("environment"), str):
        raise PublishError("Modrinth version record has invalid environment metadata.")
    normalize_dependencies(record.get("dependencies"), "Modrinth version record")
    files = record.get("files")
    if not isinstance(files, list):
        raise PublishError("Modrinth version record has malformed files.")
    for file in files:
        if not isinstance(file, dict) or not isinstance(file.get("filename"), str) or not file["filename"]:
            raise PublishError("Modrinth version record contains a malformed file entry.")
        if not isinstance(file.get("hashes"), dict):
            raise PublishError("Modrinth file entry has malformed hashes.")
        if "primary" in file and file["primary"] is not None and not isinstance(file["primary"], bool):
            raise PublishError("Modrinth file entry has invalid primary-file metadata.")
    return record


def validate_version_record(record: Any, package: dict[str, Any]) -> None:
    record = validate_version_record_shape(record)
    differences = []
    for key, expected in (("version_number", package["version"]),
                          ("project_id", package["project_id"]), ("version_type", package["version_type"])):
        if record.get(key) != expected:
            differences.append(key)

    game_versions = record["game_versions"]
    loaders = record["loaders"]
    if sorted(set(game_versions)) != sorted(package["game_versions"]):
        differences.append("game_versions")
    if sorted(set(loaders)) != sorted(package["loaders"]):
        differences.append("loaders")
    if record["environment"] != package["environment"]:
        differences.append("environment")
    actual_dependencies = normalize_dependencies(record.get("dependencies"), "Existing version")
    expected_dependencies = normalize_dependencies(package["dependencies"], "Configured")
    if actual_dependencies != expected_dependencies:
        differences.append("dependencies")

    files = record["files"]
    if not files:
        raise PublishError("Modrinth version record has no production file.")
    primaries = [file for file in files if file.get("primary") is True]
    if len(primaries) > 1:
        raise PublishError("Modrinth version record designates multiple primary files.")
    primary = primaries[0] if primaries else files[0]
    if primary.get("filename") != package["filename"]:
        differences.append("primary filename")
    hashes = primary.get("hashes", {})
    if hashes.get("sha1") != package["sha1"]:
        differences.append("primary SHA-1")
    if hashes.get("sha512") != package["sha512"]:
        differences.append("primary SHA-512")
    if differences:
        raise PublishError("Modrinth version metadata differs from this release: " + ", ".join(differences) + ".")


def validate_package(root: Path, config: dict[str, Any], release: dict[str, Any], tag: str,
                     channel: str, jar: Path, checksums: Path) -> dict[str, Any]:
    if os.environ.get("GITHUB_REPOSITORY") != config["github_repository"]:
        raise PublishError("Workflow repository identity does not match the configured public project.")
    if not re.fullmatch(r"v[0-9A-Za-z._-]{1,100}", tag):
        raise PublishError("Invalid release tag format.")
    if release.get("tagName") != tag or release.get("isDraft") is not False:
        raise PublishError("The selected GitHub release is missing, mismatched, or still a draft.")
    if git(root, "cat-file", "-t", f"refs/tags/{tag}") != "tag":
        raise PublishError("The selected Git ref is not an annotated tag.")
    commit = git(root, "rev-parse", f"refs/tags/{tag}^{{commit}}")
    if not re.fullmatch(r"[0-9a-f]{40}", commit):
        raise PublishError("The annotated release tag did not resolve to a commit.")

    props = properties(tagged_file(root, tag, "gradle.properties"))
    version = props.get(config["version_property"])
    if not version or tag != f"v{version}":
        raise PublishError("Release tag and version in tagged Gradle metadata do not match.")
    expected_name = f"{config['archive_base_name']}-{version}.jar"
    assets = release.get("assets")
    if not isinstance(assets, list):
        raise PublishError("GitHub release asset metadata is unavailable.")
    listed = [asset for asset in assets if asset.get("name") == expected_name]
    if len(listed) != 1 or listed[0].get("state", "uploaded") != "uploaded":
        raise PublishError("The published release must contain exactly one expected production JAR.")
    if len([a for a in assets if a.get("name") == "SHA256SUMS" and a.get("state", "uploaded") == "uploaded"]) != 1:
        raise PublishError("The published release must contain exactly one uploaded SHA256SUMS asset.")
    source_name = f"{config['archive_base_name']}-{version}{config['source_suffix']}"
    if len([a for a in assets if a.get("name") == source_name and a.get("state", "uploaded") == "uploaded"]) != 1:
        raise PublishError("The matching source/relink archive is missing from this GitHub release.")
    if jar.name != expected_name or not jar.is_file():
        raise PublishError("Downloaded JAR does not match the expected release asset.")
    expected_hash = sums_entry(checksums, expected_name)
    actual_hash = sha(jar, "sha256")
    if actual_hash != expected_hash:
        raise PublishError("Production JAR SHA-256 does not match the attached SHA256SUMS.")
    gh_digest = listed[0].get("digest")
    if gh_digest and gh_digest != f"sha256:{actual_hash}":
        raise PublishError("Downloaded JAR SHA-256 differs from GitHub release asset digest.")
    if listed[0].get("size") is not None and int(listed[0]["size"]) != jar.stat().st_size:
        raise PublishError("Downloaded JAR size differs from GitHub release metadata.")

    descriptor_text = tagged_file(root, tag, "src/main/resources/fabric.mod.json")
    descriptor_text = expand_gradle_placeholders(descriptor_text, props)
    if re.search(r"\$\{[^}]+\}", descriptor_text):
        raise PublishError("Tagged fabric.mod.json contains unresolved Gradle placeholders.")
    descriptor = json.loads(descriptor_text)
    if descriptor.get("id") != config["mod_id"] or descriptor.get("version") != version:
        raise PublishError("Tagged fabric.mod.json id/version does not match the release configuration.")
    descriptor_dependencies = descriptor.get("depends", {})
    if descriptor_dependencies.get("minecraft") != "1.20.1" or "fabricloader" not in descriptor_dependencies:
        raise PublishError("Tagged descriptor is not the expected Fabric 1.20.1 mod.")

    try:
        with zipfile.ZipFile(jar) as archive:
            roots = [name for name in archive.namelist() if name == "fabric.mod.json"]
            if len(roots) != 1:
                raise PublishError("JAR must contain exactly one root fabric.mod.json.")
            packaged_text = archive.read("fabric.mod.json").decode("utf-8")
            if re.search(r"\$\{[^}]+\}", packaged_text):
                raise PublishError("Packaged JAR descriptor contains unresolved placeholders.")
            packaged = json.loads(packaged_text)
    except (zipfile.BadZipFile, KeyError, UnicodeDecodeError, json.JSONDecodeError) as exc:
        raise PublishError("Production JAR is invalid or its root descriptor cannot be read.") from exc
    if packaged.get("id") != config["mod_id"] or packaged.get("version") != version:
        raise PublishError("Packaged JAR descriptor does not match the tagged project identity/version.")
    packaged_depends = packaged.get("depends", {})
    if packaged_depends.get("minecraft") != "1.20.1" or "fabricloader" not in packaged_depends:
        raise PublishError("Packaged JAR does not declare Fabric and Minecraft 1.20.1 metadata.")

    prerelease = release.get("isPrerelease")
    if not isinstance(prerelease, bool):
        raise PublishError("GitHub release prerelease state is unavailable.")
    if channel == "auto":
        if not config.get("allow_auto_channel"):
            raise PublishError("This project requires an explicitly selected Modrinth release channel.")
        selected = "beta" if prerelease else "release"
    elif channel in {"release", "beta", "alpha"}:
        selected = channel
    else:
        raise PublishError("Unsupported Modrinth release channel.")
    if (selected == "release") == prerelease:
        raise PublishError("Selected Modrinth channel conflicts with the GitHub prerelease state.")
    if selected == "alpha" and channel != "alpha":
        raise PublishError("Alpha publishing must be explicitly selected.")

    changelog = release.get("body")
    if not isinstance(changelog, str) or not changelog.strip():
        raise PublishError("Published GitHub release notes are empty; refusing to create a blank Modrinth changelog.")
    release_url = release.get("url")
    if not isinstance(release_url, str) or not release_url.startswith("https://github.com/"):
        raise PublishError("GitHub release URL is missing or not on github.com.")
    changelog = changelog.strip() + f"\n\nMatching source archive and SHA256SUMS: {release_url}"

    return {
        "project_id": config["project_id"],
        "mod_id": config["mod_id"],
        "version": version,
        "filename": expected_name,
        "sha256": actual_hash,
        "sha1": sha(jar, "sha1"),
        "sha512": sha(jar, "sha512"),
        "version_type": selected,
        "changelog": changelog,
        "dependencies": config["dependencies"],
        "game_versions": ["1.20.1"],
        "loaders": ["fabric"],
        "environment": "client_and_server",
        "commit": commit,
        "size": jar.stat().st_size,
        "must_already_exist": version in config.get("versions_that_must_already_exist", []),
    }


class ModrinthClient:
    def __init__(self, token: str, opener: Any | None = None):
        if not token:
            raise PublishError("MODRINTH_TOKEN is missing; no Modrinth request was made.")
        self._token = token
        self._opener = opener or urllib.request.build_opener(NoRedirect())

    def request(self, method: str, path: str, body: bytes | None = None,
                content_type: str | None = None, safe_read: bool = False) -> tuple[int, bytes]:
        if not path.startswith("/") or ".." in path:
            raise PublishError("Invalid Modrinth API path.")
        url = API + path
        if urllib.parse.urlsplit(url).hostname != "api.modrinth.com":
            raise PublishError("Refusing to send a Modrinth token outside the official API host.")
        attempts = MAX_READ_ATTEMPTS if safe_read else 1
        for attempt in range(attempts):
            headers = {"Authorization": self._token, "User-Agent": USER_AGENT}
            if content_type:
                headers["Content-Type"] = content_type
            req = urllib.request.Request(url, data=body, headers=headers, method=method)
            try:
                with self._opener.open(req, timeout=30) as response:
                    return response.status, response.read()
            except urllib.error.HTTPError as exc:
                if safe_read and (exc.code == 429 or 500 <= exc.code <= 599) and attempt + 1 < attempts:
                    delay = min(int(exc.headers.get("Retry-After", "1")), 10) if exc.code == 429 else 2 ** attempt
                    time.sleep(max(delay, 1))
                    continue
                return exc.code, exc.read()
            except (urllib.error.URLError, TimeoutError, http.client.HTTPException, OSError) as exc:
                if safe_read and attempt + 1 < attempts:
                    time.sleep(2 ** attempt)
                    continue
                if method == "POST":
                    raise PublishError("Upload result is ambiguous; perform a version-list read before any retry.") from exc
                raise PublishError(f"Modrinth {method} request failed; refusing to continue.") from exc
        raise PublishError("Safe Modrinth read exhausted its bounded retry budget.")

    def find_existing(self, project_id: str, version: str) -> list[dict[str, Any]]:
        query = urllib.parse.urlencode({"include_changelog": "false"})
        code, body = self.request("GET", f"/project/{project_id}/version?{query}", safe_read=True)
        if code != 200:
            raise PublishError(f"Cannot reliably inspect existing Modrinth versions (HTTP {code}); upload stopped.")
        try:
            response = json.loads(body)
        except json.JSONDecodeError as exc:
            raise PublishError("Modrinth version-list response was invalid; upload stopped.") from exc
        if not isinstance(response, list):
            raise PublishError("Modrinth version-list response was not a list; upload stopped.")
        records = [validate_version_record_shape(record) for record in response]
        return [record for record in records if record["version_number"] == version]

    @staticmethod
    def matching_existing(items: list[dict[str, Any]], package: dict[str, Any]) -> bool:
        if not items:
            return False
        if len(items) != 1:
            raise PublishError("Multiple Modrinth version records share this version number; refusing to select or modify one.")
        validate_version_record(items[0], package)
        return True

    def reconcile_ambiguous_post(self, package: dict[str, Any]) -> bool:
        try:
            existing = self.find_existing(package["project_id"], package["version"])
            if self.matching_existing(existing, package):
                return True
        except PublishError as exc:
            raise PublishError(
                "POST outcome remains ambiguous and the version list could not confirm the result. "
                "Inspect the Modrinth dashboard before any later dispatch."
            ) from exc
        raise PublishError(
            "POST outcome remains ambiguous and no matching version is visible. "
            "Inspect the Modrinth dashboard before any later dispatch; do not retry automatically."
        )

    def upload(self, package: dict[str, Any], jar: Path) -> str:
        existing = self.find_existing(package["project_id"], package["version"])
        if self.matching_existing(existing, package):
            return "already-present-identical"
        if package.get("must_already_exist"):
            raise PublishError("This owner-confirmed previously uploaded version is not visible to authenticated read; no duplicate upload was attempted.")
        boundary = "----modrinth-" + uuid.uuid4().hex
        metadata = {
            "name": package["version"],
            "version_number": package["version"],
            "changelog": package["changelog"],
            "dependencies": package["dependencies"],
            "game_versions": ["1.20.1"],
            "version_type": package["version_type"],
            "loaders": ["fabric"],
            "featured": False,
            "project_id": package["project_id"],
            "file_parts": ["primary"],
            "primary_file": "primary",
            "environment": "client_and_server",
        }
        with jar.open("rb") as stream:
            file_bytes = stream.read()
        chunks = [
            f"--{boundary}\r\nContent-Disposition: form-data; name=\"data\"\r\nContent-Type: application/json\r\n\r\n".encode(),
            json.dumps(metadata, separators=(",", ":")).encode(),
            f"\r\n--{boundary}\r\nContent-Disposition: form-data; name=\"primary\"; filename=\"{package['filename']}\"\r\nContent-Type: application/java-archive\r\n\r\n".encode(),
            file_bytes,
            f"\r\n--{boundary}--\r\n".encode(),
        ]
        request_body = b"".join(chunks)
        try:
            code, body = self.request("POST", "/version", request_body, f"multipart/form-data; boundary={boundary}")
        except PublishError as exc:
            self.reconcile_ambiguous_post(package)
            return "created-but-response-lost-confirmed"
        if code != 200:
            if code >= 500:
                self.reconcile_ambiguous_post(package)
                return "created-but-server-error-confirmed"
            raise PublishError(f"Modrinth rejected version upload (HTTP {code}); no automatic retry.")
        try:
            response = json.loads(body)
        except json.JSONDecodeError as exc:
            self.reconcile_ambiguous_post(package)
            return "created-but-response-unreadable-confirmed"
        try:
            validate_version_record(response, package)
        except PublishError:
            self.reconcile_ambiguous_post(package)
            return "created-but-response-reconciled"
        return "created-and-verified"


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--config", type=Path, required=True)
    parser.add_argument("--release-json", type=Path, required=True)
    parser.add_argument("--tag", required=True)
    parser.add_argument("--channel", choices=("auto", "release", "beta", "alpha"), required=True)
    parser.add_argument("--jar", type=Path, required=True)
    parser.add_argument("--checksums", type=Path, required=True)
    parser.add_argument("--owner-approved", action="store_true")
    parser.add_argument("--publish", action="store_true")
    args = parser.parse_args()
    try:
        config = json.loads(args.config.read_text(encoding="utf-8"))
        release = json.loads(args.release_json.read_text(encoding="utf-8"))
        package = validate_package(Path.cwd(), config, release, args.tag, args.channel, args.jar, args.checksums)
        if not args.publish:
            print(f"Validated {package['filename']} ({package['sha256']}); no Modrinth request made.")
            return 0
        if not args.owner_approved:
            raise PublishError("Explicit owner approval flag is required.")
        token = os.environ.get("MODRINTH_TOKEN", "")
        client = ModrinthClient(token)
        result = client.upload(package, args.jar)
        print(f"Modrinth publication result: {result}")
        return 0
    except (PublishError, OSError, json.JSONDecodeError, KeyError, ValueError) as exc:
        print(f"Modrinth publication stopped: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
