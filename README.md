<div align="center">

<img src="src/main/resources/assets/vampirism_port/icon.png" alt="Vampirism Port" width="96" />

# Vampirism Port

**Choose your path. Become a vampire or fight as a hunter.**

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-558B2F?style=flat-square)
![Fabric](https://img.shields.io/badge/Loader-Fabric-DBB68B?style=flat-square)
![Status](https://img.shields.io/badge/Release-Beta-CC7832?style=flat-square)
[![GitHub](https://img.shields.io/badge/GitHub-Releases-24292F?style=flat-square&logo=github)](https://github.com/sqwiziiy/Vampirism-Port/releases)
[![Modrinth](https://img.shields.io/badge/Modrinth-Project-1BD96A?style=flat-square&logo=modrinth)](https://modrinth.com/project/zzuNkG1Z)
![In development since](https://img.shields.io/badge/In%20development%20since-April%202026-607D8B?style=flat-square)

</div>

An unofficial Fabric port of [Vampirism](https://github.com/TeamLapen/Vampirism) for Minecraft 1.20.1.

## Features

- Play as a vampire or vampire hunter, with distinct abilities and skill trees.
- Follow faction progression and explore rituals, equipment and specialized crafting.
- Recruit minions and take part in village faction conflicts.
- Discover the Vampire Forest and other Vampirism content.
- Add the optional English and Russian in-game guidebook with Guide-API VP Fabric.

## Installation

1. Install Minecraft **1.20.1** with Java 17 and Fabric Loader 0.19.0 or later.
2. Install [Fabric API](https://modrinth.com/mod/fabric-api) and [TerraBlender](https://modrinth.com/mod/terrablender).
3. Download Vampirism Port from [GitHub Releases](https://github.com/sqwiziiy/Vampirism-Port/releases) and place the JAR in your `mods` folder.

Cardinal Components API, Trinkets and Night Config are included in the mod JAR; do not install separate copies for this mod. The in-game guidebook is optional and requires the separate Guide-API VP Fabric JAR ([Modrinth project](https://modrinth.com/mod/guide-api-vp-fabric), [GitHub fallback](https://github.com/sqwiziiy/Guide-API-VP-Fabric/releases/tag/v2.2.6-fabric.7)).

## Configuration

Server settings are available in `serverconfig/vampirism-server.properties` within the world folder.

### Configuration menu and HUD

Install [Mod Menu 7.2.2](https://modrinth.com/mod/modmenu/version/lEkperf6) to open the Vampirism configuration hub from the mod list. Install [Cloth Config 11.1.118](https://modrinth.com/mod/cloth-config/version/J3FLptsi) as well to edit client, global common, and world settings through the interface. Neither is required to run Vampirism. Current-world settings can only be edited from a private local single-player world. The new-world defaults section is a separate template for future local worlds; it never replaces existing world settings. Dedicated and remote servers are still configured directly.

Use **HUD Editor** in the hub to reposition and resize Vampirism's own HUD, including the faction-level indicator, without moving other mods' displays. The editor supports presets and saves a client-only layout. Without Mod Menu, assign **Open HUD Editor** in Controls (unbound by default); Cloth Config is not needed to use the HUD Editor. See the [RC.8 release notes](docs/releases/1.10.15-rc.8.md) for all changes.

### Optional shader fog compatibility

Vampirism's own fog works without shaders. The RC.8 adapter targets Iris 1.7.6 for Minecraft 1.20.1. Stock BSL computes its own fog and does not consume Vampirism's custom range automatically. For BSL 10.1.10, there is an explicit opt-in route using a new private shader-pack copy generated from the exact [original BSL archive](https://modrinth.com/shader/bsl-shaders/version/7va59jcf):

```sh
python3 tools/make_private_bsl_fog.py "/path/to/original-BSL.zip" "./BSL-10.1.10-Vampirism-RC8-private.zip"
```

Run the script from the source checkout or matching source archive, place the generated ZIP in your local `shaderpacks` folder, and select it through Iris. It verifies the original archive's SHA-256, never edits the input, and refuses to overwrite an existing destination. The private copy is not included in the mod and must not be redistributed. Other Iris versions and shader packs are not automatically supported. See the [tested version combination and verification guide](docs/RC8_SHADER_FOG.ru.md).

### Disguise presets

To apply a preset, stop the server, back up the world’s `serverconfig/vampirism-server.properties`, replace only matching keys in that file, then restart. Keep unrelated settings and comments; do not add duplicate keys or replace the whole file.

New server configs use the Immersive behavior defaults below. Existing explicit values are preserved: a saved `false` remains `false`. Older partial config files receive `true` only for these five keys when they are first added; a complete older config that already lists them as `false` stays in Classic behavior until you change those values. The five behavior keys are independent of the six optional chat/TAB display modes.

**Classic** keeps the legacy faction disguise presentation and leaves the five port-specific disguise effects off. `chatFactionColorMode=LEGACY` follows `factionColorInChat`; `chatLordPrefixMode=LEGACY` follows both `factionColorInChat` and `lordPrefixInChat`.

```properties
balance.vaDisguiseMobsTreatAsHuman=false
balance.vaDisguiseSuppressMovementSpeed=false
balance.vaDisguiseSuppressAttackDamage=false
balance.vaDisguiseSuppressAttackSpeed=false
balance.vaDisguiseSuppressNaturalArmor=false
chatFactionColorMode=LEGACY
chatFactionPrefixMode=NEVER
chatLordPrefixMode=LEGACY
tabFactionColorMode=NEVER
tabFactionPrefixMode=NEVER
tabLordPrefixMode=NEVER
```

**Immersive** keeps the five behavior defaults enabled and hides faction decoration while a disguise is active. When not disguised, `HIDE_WHEN_DISGUISED` shows the player’s actual faction presentation, including the configured TAB color, faction prefix and lord title. Use `NEVER` for any individual decoration you do not want.

```properties
balance.vaDisguiseMobsTreatAsHuman=true
balance.vaDisguiseSuppressMovementSpeed=true
balance.vaDisguiseSuppressAttackDamage=true
balance.vaDisguiseSuppressAttackSpeed=true
balance.vaDisguiseSuppressNaturalArmor=true
chatFactionColorMode=HIDE_WHEN_DISGUISED
chatFactionPrefixMode=HIDE_WHEN_DISGUISED
chatLordPrefixMode=HIDE_WHEN_DISGUISED
tabFactionColorMode=HIDE_WHEN_DISGUISED
tabFactionPrefixMode=HIDE_WHEN_DISGUISED
tabLordPrefixMode=HIDE_WHEN_DISGUISED
```

To keep all six chat and TAB decorations hidden at all times, use this optional display block instead of either preset’s six display values:

```properties
chatFactionColorMode=NEVER
chatFactionPrefixMode=NEVER
chatLordPrefixMode=NEVER
tabFactionColorMode=NEVER
tabFactionPrefixMode=NEVER
tabLordPrefixMode=NEVER
```

Disguise availability and timing are independent of these presets: `balance.vaDisguiseEnabled` defaults to `true`; `balance.vaDisguiseDuration` defaults to 60 seconds (inclusive 1–10,000); `balance.vaDisguiseInfinite` defaults to `false`; and `balance.vaDisguiseCooldown` defaults to 60 seconds (inclusive 0–10,000, where zero disables the cooldown). Set infinite mode separately if desired; it lasts until manually toggled off or another existing cancellation condition. The mob option affects Vampirism-owned zombie, skeleton and Creeper behavior. The suppression options affect Vampirism-owned passive bonuses only. Display settings affect presentation, not faction identity or permissions, and do not prevent a modified client from inspecting information it receives. These settings do not remove worn gear, foreign modifiers or active effects.

## Support

Report issues at the [issue tracker](https://github.com/sqwiziiy/Vampirism-Port/issues). Include your Minecraft and mod versions, steps to reproduce the issue, and relevant logs with personal information removed.

This is a beta release. Back up your worlds before updating.

## Credits

- **Original Vampirism:** [TeamLapen](https://github.com/TeamLapen), maxanier, cheaterpaul and contributors.
- **Fabric port:** [Mentality (sqwiziiy)](https://github.com/sqwiziiy).

See [AUTHORS.md](AUTHORS.md) and [NOTICE.md](NOTICE.md) for additional credits and component notices.

## License

See [LICENSE](LICENSE), [LICENSE_vampirism-port](LICENSE_vampirism-port), [NOTICE.md](NOTICE.md) and [SOURCE-AND-RELINK.md](SOURCE-AND-RELINK.md) for license texts, third-party notices and corresponding source/relink materials.
