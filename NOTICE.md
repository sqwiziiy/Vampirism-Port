# Notices and component license map

This distribution is an unofficial independent Fabric port. Copyright (c) 2026 Mentality (sqwiziiy) applies only to original port contributions. Preserve all upstream copyright notices and the complete license texts below.

## Vampirism Port combined code

The proposed GPL-3.0-only designation applies to the combined Vampirism Port code only if the exact relationship with Night Config qualifies under LGPL-3.0 §4 and the corresponding-source/relink conditions are satisfied. The original Vampirism code notice is `CODE_LICENSE` (LGPL-3.0). The GPL-covered sit contribution retains its original GPL-3.0 notice in `LICENSE`; the radial-menu contribution retains BSD-3-Clause in `META-INF/licenses/Vampirism-radialmenu-BSD-3-Clause.txt`. These component notices are not replaced by a blanket claim over non-code assets.

## Bundled libraries

- Cardinal Components API 5.2.2 modules: MIT; preserve each embedded `LICENSE_cardinal_components_*` notice. Upstream: https://github.com/Ladysnake/Cardinal-Components-API/tree/5.2.2
- Trinkets 3.7.1: MIT; preserve `LICENSE_trinkets`. Upstream: https://github.com/emilyploszaj/trinkets/tree/3.7.1
- Night Config core and TOML 3.6.7: LGPL-3.0; this package must include the complete LGPL text at `META-INF/licenses/Night-Config-LGPL-3.0.txt` and corresponding source/relink materials. Exact artifacts: https://repo.maven.apache.org/maven2/com/electronwill/night-config/core/3.6.7/ and https://repo.maven.apache.org/maven2/com/electronwill/night-config/toml/3.6.7/

## Non-code resources

- Six shipped procedural sound files: CC0 1.0 dedication only to the extent of the owner's rights. Two teleport recordings listed by a prior candidate are no longer shipped; their prior dedication is not revoked. See `assets/vampirism/sounds/port/CC0-DEDICATION.txt`.
- Five recorded replacement sound clips from four BigSoundBank recordings: CC0 as declared by the source pages. Preserve the clip/source/transform details in `assets/vampirism/sounds/port/SOURCE-ATTRIBUTION.txt`.
- Seven retained legacy CC sound files: retain original `assets/vampirism/sounds/cc/LICENSE.txt` verbatim and the supplemental `assets/vampirism/sounds/cc/ATTRIBUTION.txt`. The upstream notice says “CC Attribution” for four sources and “CC0” for the grinder's two sources; the exact historic CC Attribution version is not stated in that notice.
- Texture grant: preserve `assets/vampirismguide/textures/LICENCE.txt` verbatim. It governs only the described textures.
- `assets/vampirism/sounds/reserved/LICENSE.txt` is preserved verbatim as a historical notice; no reserved sound bytes are present in the reviewed candidate.

The descriptor's `license` array is a package-level index, not an SPDX license expression. The two `LicenseRef-Vampirism-*` labels are local descriptive identifiers defined by these notices and the component files; they are not claims of registered SPDX identifiers.

## Separate Guide-API VP Fabric component

Guide-API VP Fabric remains MIT and is distributed as a separate JAR. Preserve its separate `LICENSE.md`, `NOTICE.md`, `AUTHORS.md` and `CONTRIBUTIONS.md`, including original copyright notices. Its MIT license is not folded into the Vampirism Port code license.

## Release metadata status

The current build property says `mod_license=LGPL-3.0`, while the main descriptor lists component license identifiers including `GPL-3.0-only`. These fields are intentionally unchanged pending the owner-approved combined-work and public distribution route; neither field is treated here as a legal conclusion or a blanket license for every component.
