# Corresponding source and relinking

Each release pairs its remapped JAR with a corresponding-source archive and `SHA256SUMS` generated from the same reviewed annotated tag. Use only files with matching release versions; do not combine files from different releases. The archive is the corresponding Main application source and includes the build files, Gradle wrapper, exact Night Config 3.6.7 source, checksum-verified Maven binaries/source JARs/POMs and upstream checksums, the source patch and relinking helper. These Maven artifacts are retrieved by fixed coordinates and checked against the committed SHA-256 manifest during release packaging. Guide-API VP Fabric is separate and has its own source archive.

For Vampirism Port `1.10.15-rc.5`, the release assets are `vampirism-port-1.10.15-rc.5.jar`, `vampirism-port-1.10.15-rc.5-corresponding-source.tar.gz` and `SHA256SUMS` on tag `v1.10.15-rc.5`. The source archive is available at [the matching GitHub release asset](https://github.com/sqwiziiy/Vampirism-Port/releases/download/v1.10.15-rc.5/vampirism-port-1.10.15-rc.5-corresponding-source.tar.gz). Verify `SHA256SUMS` before use.

## Rebuild and relink Night Config

Use Java 17 and the checked-in wrapper from the corresponding source archive:

    cd third-party/night-config-3.6.7
    ./gradlew --no-daemon --max-workers=1 :core:jar :toml:jar --console=plain
    cd ../../
    python3 tools/relink_nested_libraries.py \
      --input build/libs/vampirism-port-1.10.15-rc.5.jar \
      --core third-party/night-config-3.6.7/core/build/libs/nightconfig-core-3.6.7.jar \
      --toml third-party/night-config-3.6.7/toml/build/libs/nightconfig-toml-3.6.7.jar \
      --output build/libs/vampirism-port-relinked-local.jar

The helper writes a separate output copy, replacing only the nested core and TOML JARs, retaining their Fabric metadata and verifying the non-target outer ZIP-entry contents. Rebuilt nested JAR manifests and Fabric metadata may differ, so whole-JAR byte identity is not promised.

The release source archive conveys the exact Main Corresponding Application Code and Night Config Minimal Corresponding Source required for the selected LGPL-3.0 §4(d)(0) route. The release license terms permit recipients to modify Night Config, recombine or relink the application with a modified linked version, and debug those modifications, subject to the complete GPL and LGPL conditions. Preserve all complete license and notice files.

## Guide-API VP Fabric source

Guide-API VP Fabric `2.2.6-fabric.7` is a separate optional library. Its matching source archive and `SHA256SUMS` are attached to tag `v2.2.6-fabric.7` in the [Guide GitHub release](https://github.com/sqwiziiy/Guide-API-VP-Fabric/releases/download/v2.2.6-fabric.7/guide-api-vp-fabric-2.2.6-fabric.7-source.tar.gz).
