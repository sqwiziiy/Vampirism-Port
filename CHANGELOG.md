# Vampirism Port 1.10.15-rc.5

Bug fixes for Minecraft 1.20.1 on Fabric.

- Prevent duplicate generated village totems within a structure start, including the Lithostitched alternate jigsaw path; preserve existing worlds.
- Correct vampire invisibility synchronization, rendering and entity visibility checks.
- Remove legacy slot artwork, assignments and tags from the shared Trinkets inventory; keep faction equipment and slots supplied by other mods.
- Add clickable Guide-API VP Fabric download links to the optional library notice.

See [full release notes](docs/releases/1.10.15-rc.5.md) and [refinement compatibility notes](docs/trinkets-compatibility.md).

# Vampirism Port 1.10.15-rc.4

See the [RC.4 release notes](docs/releases/1.10.15-rc.4.md).

# Vampirism Port 1.10.15-rc.3

First public beta for Minecraft 1.20.1 on Fabric.

- Play through the vampire and hunter factions, with faction progression, abilities, equipment and skill trees.
- Explore Vampirism content including minions, village conflicts, the Vampire Forest and specialized crafting.
- Optionally install Guide-API VP Fabric for the English and Russian in-game guidebook.
- Server setting `allowFactionResetWithoutDeath` lets eligible players return to human form without ritual death when enabled; it is disabled by default, and Hardcore reversion remains nonlethal.

Install with Java 17, Fabric Loader 0.19.0 or later, Fabric API and TerraBlender on Minecraft 1.20.1. Cardinal Components API, Trinkets and Night Config are included in the main JAR. The guidebook library is a separate optional download.

This is a beta. Back up worlds before updating. Known limitations include Iron Golem faction-target acquisition and occasional converted-villager daytime sleep behavior. Multiplayer behavior has not been exhaustively tested. This release does not claim complete Forge parity.
