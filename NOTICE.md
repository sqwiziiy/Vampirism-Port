# Notices and component licenses

Vampirism Port is an unofficial Fabric port of Vampirism. Original Vampirism authors and contributors retain their respective credits and rights. Copyright (c) 2026 Mentality (sqwiziiy) applies only to original Fabric-port contributions.

## Code and bundled libraries

The combined Vampirism Port code is distributed under GPL-3.0-only. Night Config core and TOML 3.6.7 remain LGPL-3.0 components. For the applicable LGPL-3.0 §4(d)(0) route, each combined-work release is accompanied by the Minimal Corresponding Source under LGPL-3.0 and the Corresponding Application Code in a form and under terms that permit recipients to modify Night Config, recombine or relink the application with a modified linked version, and debug those modifications, subject to the complete GPL and LGPL terms. The matching source archive contains the full Main application source, build inputs, exact Night Config source, patch/rebuild materials and relinking helper; see `SOURCE-AND-RELINK.md`.

The complete GNU GPL text is in `LICENSE`; the original Vampirism code license is preserved in `CODE_LICENSE` and `src/guidebook/resources/META-INF/licenses/Vampirism-CODE-LICENSE-LGPL-3.0.txt`. The sit contribution retains its GPL notice at `src/guidebook/resources/META-INF/licenses/Vampirism-sit-GPL-3.0.txt`; the radial-menu contribution retains BSD-3-Clause at `src/guidebook/resources/META-INF/licenses/Vampirism-radialmenu-BSD-3-Clause.txt`.

Cardinal Components API and Trinkets are MIT-licensed bundled libraries; their notices are retained in the nested library JARs. The complete Night Config license is at `src/main/resources/META-INF/licenses/Night-Config-LGPL-3.0.txt`; the JAR also carries a prominent use/relink notice at `src/main/resources/META-INF/licenses/Night-Config-NOTICE.txt`. This notice describes the distribution route and does not replace the complete license texts or determine their legal applicability.

## Sounds and textures

- Six currently shipped procedural sounds have a CC0 1.0 dedication limited to rights the port author holds; see `src/main/resources/assets/vampirism/sounds/port/CC0-DEDICATION.txt`.
- Five source-derived sound files have source-specific credits and CC0 records in `src/main/resources/assets/vampirism/sounds/port/SOURCE-ATTRIBUTION.txt`.
- Seven retained legacy sound files preserve the original notice at `src/main/resources/assets/vampirism/sounds/cc/LICENSE.txt` and credits at `src/main/resources/assets/vampirism/sounds/cc/ATTRIBUTION.txt`. The original notice uses “CC Attribution” for four sources without stating a historic version; no version is inferred here.
- The scoped Vampire Guide texture grant is preserved at `src/guidebook/resources/assets/vampirismguide/textures/LICENCE.txt` and applies only to the textures it describes.

The historical reserved-sound notice remains at `src/main/resources/assets/vampirism/sounds/reserved/LICENSE.txt`; it does not add a license to other assets.

## Separate Guide-API VP Fabric library

Guide-API VP Fabric is a separate optional JAR under the MIT license. Its complete license and project notices are maintained in that project's own `LICENSE.md`, `AUTHORS.md` and `NOTICE.md`.
