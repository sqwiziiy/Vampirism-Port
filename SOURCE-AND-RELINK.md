# Corresponding source and relinking

The main release workflow creates the source archive from the same reviewed annotated Git tag as the binary. The archive is generated from the tracked tree with git archive; it includes the complete Vampirism Port source, tests, build files, Gradle wrapper, exact Night Config 3.6.7 source tree, original Maven artifacts/source JARs/POMs/checksums, the scoped source patch, and the relinking helper. The Guide-API VP Fabric source is delivered separately with its own JAR.

For a matching local release candidate, verify the release SHA256SUMS before use. Do not pair a source archive from another tag with a binary. The tag is required to match the version in gradle.properties; the workflow checks the annotated tag and reviewed commit before packaging.

## Rebuild and relink Night Config

From the main repository root, Java 17 and the checked-in wrapper build the exact nested modules used by the port:

    cd third-party/night-config-3.6.7
    env JAVA_HOME=/usr/lib/jvm/java-17-openjdk PATH=/usr/lib/jvm/java-17-openjdk/bin:$PATH ./gradlew --no-daemon --max-workers=1 clean :core:jar :toml:jar --console=plain
    cd ../../
    python3 tools/relink_nested_libraries.py \
      --input build/libs/vampirism-port-1.10.15.jar \
      --core third-party/night-config-3.6.7/core/build/libs/nightconfig-core-3.6.7.jar \
      --toml third-party/night-config-3.6.7/toml/build/libs/nightconfig-toml-3.6.7.jar \
      --output build/libs/vampirism-port-relinked-local.jar

The helper changes only META-INF/jars/core-3.6.7.jar and META-INF/jars/toml-3.6.7.jar in the output copy, retains nested Fabric metadata and verifies the other outer ZIP entry contents. The previously reviewed rebuild showed identical class entries inside the rebuilt nested JARs; only their manifests and Fabric metadata differed. It does not claim whole-JAR byte identity.

Preserve the complete license/notice files in the repository and embedded libraries. The release tag contains source and build materials; the draft attaches the matching source archive and checksums alongside the binary. The exact combined-work license metadata and any applicable LGPLv3 §4 distribution conditions remain an owner/legal decision. Technical source availability and relinking evidence are not legal clearance.
