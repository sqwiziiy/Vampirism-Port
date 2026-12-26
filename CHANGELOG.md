# Vampirism Port 1.10.15-rc.8

New configuration tools, rendering compatibility and bug fixes for Minecraft 1.20.1 on Fabric.

- Add a dedicated Vampirism configuration hub via optional Mod Menu, with client, global common, current local-world and new-world template settings via optional Cloth Config. Include localized descriptions, units, validation and a compatibility overview.
- Add a built-in HUD Editor with five independently configurable Vampirism HUD groups (including the faction level), drag and multi-selection, nine anchors, snapping, precision movement, scale, built-in and named presets. Keep the Classic layout by default and allow access through an unbound-by-default custom key.
- Preserve vampire-area fog rules while fixing transitions and preventing overrides of higher-priority camera effects. Add a version-specific optional Iris 1.7.6 adapter and a script for generating a private, opt-in BSL 10.1.10 compatibility copy; the stock shader pack is unchanged.
- Keep the established DBNO pose from being replaced by the ordinary standing pose while downed, addressing repeated eye-height and camera changes without changing falling or revival physics.
- Prevent fictitious falls and repeated landing effects when a sleeping player is held in an occupied coffin, while preserving ordinary physics after waking.
- Clarify player and NPC Dark Blood Projectile settings. Allow fractional seconds for the player's existing base cooldown, down to 0.05 seconds (one tick), without changing existing defaults or whole-second behavior.
- Add experimental, configurable weak human heart loot: a 70% conditional fallback when an eligible hunter's ordinary heart roll fails, plus a separate 20% roll in five selected built-in chest tables. The ordinary heart chance is unchanged; disabling the option restores the previous loot rules.

See the [full release notes](docs/releases/1.10.15-rc.8.md).

# Vampirism Port 1.10.15-rc.7

Bug fixes for Minecraft 1.20.1 on Fabric.

- Restore the local player's coffin sleep position and pose after client movement updates, without changing remote-player sleep placement.
- Match the selection and collision geometry of all three gravestones to their models and horizontal facing.
- Restore the Advanced Biter skill: stop continuous creature feeding at one remaining blood point and restore the original 25% double-yield chance.
- Restore two-part placement for newly placed large gravestones; preserve existing single-block gravestones without automatic conversion or replacement of their neighbors.

- Nearby idle faction combatants assist an attacked ally, even when the aggressor is disguised. This optional behavior is enabled by default; disable `factionAllyAssist` in the world server configuration to keep the original retaliation behavior.
- Add `showFeedingTargetBloodAmount` (enabled by default) to hide the extra target blood meter and numeric reserve without changing bite progress or feeding mechanics.

- Color lord titles and their brackets in chat and the player list with the selected faction name color, while preserving the configured disguise and display policies.
- Synchronize crossbow bolt impact and release state for observers, preserve normal impact shake, restore the standard tracking distance and retain the shooter in the spawn packet.

See the [full release notes](docs/releases/1.10.15-rc.7.md).

# Vampirism Port 1.10.15-rc.6

Bug fixes for Minecraft 1.20.1 on Fabric.

- Restore progressive skill resets from the GUI while preserving earned skill points, including lord-level awards.
- Remove stale village raid bossbars when players leave, die, respawn or the raid unloads or ends.
- Restore raid bell glowing and show the remaining opposing faction count to each side during the final-phase notification.
- Convert empty glass bottles anywhere in the main inventory when collecting overflow blood, preserving hotbar priority and the auto-conversion setting.

See the [full release notes](docs/releases/1.10.15-rc.6.md).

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
