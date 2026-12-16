# Third-party notices

cloudly is licensed under the MIT License (see [LICENSE](LICENSE)). It also contains or uses the third-party components listed below. Full license texts are in [`docs/licenses/`](docs/licenses/).

## Bundled in the APK

| Component | Version | License (SPDX) | Files | Copyright / source |
|---|---|---|---|---|
| PRoot (Termux fork) | 5.1.107.101 | GPL-2.0-or-later | `libproot.so`, `libproot-loader.so` | © STMicroelectronics and PRoot contributors; <https://github.com/termux/proot/tree/v5.1.107.101> |
| talloc (Samba) | 2.5.0 | LGPL-3.0-or-later | `libtalloc.so` | © Andrew Tridgell, Stefan Metzmacher, Samba Team; <https://www.samba.org/ftp/talloc/talloc-2.5.0.tar.gz> |
| libandroid-shmem (Termux) | 0.7 | BSD-3-Clause | `libandroid-shmem.so` | © 2013 Sergii Pylypenko, © 2017 Fredrik Fornwall; <https://github.com/termux/libandroid-shmem> |
| Google Sans Flex | 5.000 | OFL-1.1 | `google_sans_flex.ttf` | © 2015 Google LLC |
| Onest | 2.001 | OFL-1.1 | `onest.ttf` | © 2021 The Onest Project Authors |
| Source Serif 4 | 4.005 | OFL-1.1 | `source_serif_display.ttf`, `source_serif_regular.ttf`, `source_serif_semibold.ttf` | © 2014–2023 Adobe; Reserved Font Name "Source" |
| Red Hat Display Bold | 1.30 | OFL-1.1 | `red_hat_display_bold.otf` | © 2024 The Red Hat Project Authors |
| JetBrains Mono | 2.211 | OFL-1.1 | `jetbrains_mono.ttf` | © 2020 The JetBrains Mono Project Authors |
| Chess pieces (celtic set) | — | MIT | `assets/chess/*.png` | © Maurizio Monge; <https://github.com/maurimo/chess-art> (via lichess-org/lila); license text in the APK at `assets/chess/LICENSE.txt` |
| LobeHub Icons | 1.107.0 (`@lobehub/icons-static-svg`) | MIT | provider marks in `ProviderIcons.kt` | © 2023 LobeHub; <https://github.com/lobehub/lobe-icons> |
| CA root certificates | 2026-10-20 | MPL-2.0 | `assets/cacert.pem` | Mozilla `certdata.txt`, extracted with `mk-ca-bundle.pl` |
| AndroidX, Jetpack Compose, Kotlin, kotlinx.coroutines, OkHttp, Coil | see `gradle/libs.versions.toml` | Apache-2.0 | compiled into the APK | respective project authors |
| ZXing Android Embedded + ZXing Core | 4.3.0 / 3.4.1 | Apache-2.0 | compiled into the APK | © 2012–2022 ZXing authors, Journey Mobile; <https://github.com/journeyapps/zxing-android-embedded> |

Note: the Termux package metadata labels `libtalloc` as GPL-3.0; the talloc library source itself is licensed under LGPL-3.0-or-later, which is the license that applies to the bundled `libtalloc.so`.

The provider logos come from LobeHub Icons and remain trademarks of their respective owners; the app uses them only to identify the providers.

## Downloaded at runtime (not redistributed in the APK)

| Component | Version | License | Source |
|---|---|---|---|
| Ubuntu Base | 24.04 | multiple free licenses, see the image | <https://cdimage.ubuntu.com/ubuntu-base/> |
| OpenCode | 1.19.4 | MIT | <https://github.com/anomalyco/opencode> |
| Gilroy free font (optional) | 1.000 | Proprietary free EULA, © 2016 Radomir Tinkov | <https://www.tinkov.info>, downloaded only after the user accepts its EULA |

## Build-only (not in the APK)

| Component | License | Source |
|---|---|---|
| Gradle Wrapper | Apache-2.0 | <https://gradle.org/> |

## GPL and LGPL source availability

PRoot is GPL-2.0-or-later. The bundled `libproot.so` reports version 5.1.107.101, so the exact source is the Termux PRoot tag `v5.1.107.101`: <https://github.com/termux/proot/tree/v5.1.107.101>. The loader source is unchanged in `v5.1.107.104`. The Termux build recipe is at <https://github.com/termux/termux-packages/tree/master/packages/proot>.

talloc is LGPL-3.0-or-later. The exact source is `talloc-2.5.0.tar.gz` from <https://www.samba.org/ftp/talloc/>; the Termux build recipe is at <https://github.com/termux/termux-packages/tree/master/packages/libtalloc>. The library is linked dynamically (`libtalloc.so`), so it can be replaced with a compatible build.

## Full license texts

- MIT — [`LICENSE`](LICENSE)
- Apache-2.0 — [`docs/licenses/Apache-2.0.txt`](docs/licenses/Apache-2.0.txt)
- BSD-3-Clause — [`docs/licenses/BSD-3-Clause-libandroid-shmem.txt`](docs/licenses/BSD-3-Clause-libandroid-shmem.txt)
- GPL-2.0 — [`docs/licenses/GPL-2.0.txt`](docs/licenses/GPL-2.0.txt)
- LGPL-3.0 — [`docs/licenses/LGPL-3.0.txt`](docs/licenses/LGPL-3.0.txt)
- MPL-2.0 — [`docs/licenses/MPL-2.0.txt`](docs/licenses/MPL-2.0.txt)
- SIL OFL 1.1 (Google Sans Flex) — [`docs/licenses/GoogleSansFlex-OFL.txt`](docs/licenses/GoogleSansFlex-OFL.txt)
- SIL OFL 1.1 (JetBrains Mono) — [`docs/licenses/JetBrainsMono-OFL.txt`](docs/licenses/JetBrainsMono-OFL.txt)
- SIL OFL 1.1 (Onest) — [`docs/licenses/Onest-OFL.txt`](docs/licenses/Onest-OFL.txt)
- SIL OFL 1.1 (Source Serif 4) — [`docs/licenses/SourceSerif4-OFL.txt`](docs/licenses/SourceSerif4-OFL.txt)
- SIL OFL 1.1 (Red Hat Display) — [`docs/licenses/RedHatDisplay-OFL.txt`](docs/licenses/RedHatDisplay-OFL.txt)
- MIT (chess pieces) — [`app/src/main/assets/chess/LICENSE.txt`](app/src/main/assets/chess/LICENSE.txt) (bundled in the APK)
- MIT (LobeHub Icons) — [`docs/licenses/LobeHubIcons-MIT.txt`](docs/licenses/LobeHubIcons-MIT.txt)
