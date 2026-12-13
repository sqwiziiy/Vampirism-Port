# Vampirism Port

**Unofficial Fabric port · Minecraft 1.20.1**

A Fabric port of the Vampirism gameplay mod. The original Vampirism project and authors retain their respective credits and rights. This is an independent, unofficial project; it is not affiliated with or endorsed by the original authors or Mojang.

## Installation

Use Minecraft **1.20.1**, Java **17 or newer**, Fabric Loader **0.19.0 or newer**, and the required mods listed below. The exact versions used for the current candidate were Fabric Loader 0.19.5, Fabric API 0.91.0+1.20.1, Cardinal Components API 5.2.2, Trinkets 3.7.1, and TerraBlender 3.0.1.7. Newer compatible versions are not claimed as tested.

Required dependencies: Fabric API; Cardinal Components API modules required by the descriptor; Trinkets; and TerraBlender. These are external mod dependencies: the Vampirism Port JAR does not nest them. JEI, Jade, Fabric Permissions API, and Cloth Config are optional/recommended integrations where supported by their metadata.

Guide-API VP Fabric is a separate optional mod and JAR. The `.7` candidate is **2.2.6-fabric.7**; it is not bundled into this mod.

Public download and source links are pending repository cutover and owner approval. Do not treat this local preparation copy as a public release.

## Server setting

The per-world server option `allowFactionResetWithoutDeath` defaults to `false` in `serverconfig/vampirism-server.properties`. Setting it to `true` lets eligible faction members leave the faction without the ritual death. Hardcore worlds remain nonlethal. The option is read as server configuration and requires a server restart after changing it.

## Current validation limits

This candidate has not completed connected-client checks for the Altar/Injection Chair confirmation screens, all death-message/game-mode permutations, or multiplayer restart/privacy scenarios. The inherited selected GameTest set retains three failures: two Iron Golem targeting cases and one converted-villager REST/sleep case. These are not represented as fixed.

## Project status and support

This source export is a review candidate. Public source, issue tracker and download links remain pending approval and repository cutover. When reporting a problem, include the game/mod versions, a concise reproduction and relevant redacted logs. Back up saves before testing; never attach player data, tokens, private profiles or unrelated logs.

## Credits and licensing

Original Vampirism authors and contributors retain their credits. Mentality (sqwiziiy) is credited only for the Fabric port contributions. The project includes components and resources under different terms; use the preserved per-component license and notice files rather than treating a package-level metadata list as one license for every file. Exact public distribution and source/relink conditions remain subject to the project’s release review.
