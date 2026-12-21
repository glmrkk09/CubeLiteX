# Third-party licenses

CubeLiteX's own code is MIT (see `LICENSE`). It bundles and depends on the
components below, which keep their **own** licenses. Please check each
upstream project for the authoritative text and exact version terms.

## Bundled jars (`app/libs/`)

| Component | Used for | License |
|---|---|---|
| [TNoodle](https://github.com/cubing/tnoodle) `lib-scrambles` 0.20.1 | WCA scramble generation | **GPL-3.0** |
| TNoodle `scrambler-min2phase` (min2phase, Shuang Chen) | 3x3 scrambles | **GPL-3.0** |
| TNoodle `scrambler-threephase` (threephase, Shuang Chen) | 4x4 scrambles | **GPL-3.0** |
| TNoodle `scrambler-sq12phase` (sq12phase, Shuang Chen) | Square-1 scrambles | **GPL-3.0** |
| TNoodle `scrambler-fto3phase` | Face-Turning Octahedron scrambles | **GPL-3.0** |
| TNoodle `lib-svglite` | SVG helper used by TNoodle | **GPL-3.0** |
| [gwt-exporter](https://github.com/manolo/gwt-exporter) 2.5.1 | TNoodle dependency | Apache-2.0 |
| [SLF4J](https://www.slf4j.org) API 2.0.20 | Logging facade (TNoodle dependency) | MIT |

> **Important:** the TNoodle jars are GPL-3.0. An APK that bundles them is a
> combined work, so when you distribute such a build you must comply with
> GPL-3.0 for the combined work (offer the corresponding source, keep the
> license notices). The MIT license on CubeLiteX's own source does not remove
> that obligation. If you want a build that is MIT-only, remove the TNoodle
> jars and replace `Scrambler.kt` with your own scramble generator.

## Gradle dependencies

| Component | License |
|---|---|
| [ZXing core](https://github.com/zxing/zxing) 3.5.3 | Apache-2.0 |
| AndroidX Jetpack Compose (ui, foundation, material3, material-icons-extended) | Apache-2.0 |
| AndroidX Activity Compose, Lifecycle ViewModel Compose, Core KTX | Apache-2.0 |
| AndroidX CameraX (core, camera2, lifecycle, view) | Apache-2.0 |
| Kotlin standard library and Kotlin Gradle plugin | Apache-2.0 |
| Material Icons (Google) | Apache-2.0 |

## Fonts (`app/src/main/res/font/`)

Nunito, Pacifico, Comfortaa, Poppins, Fredoka, Indie Flower, Inter, Baloo 2,
Quicksand, Caveat and Patrick Hand are from Google Fonts and licensed under the
**SIL Open Font License 1.1**. Roboto Mono is licensed under **Apache-2.0**.

## Artwork

`about_bg_girl.png` and the timer background picture are artwork that is **not**
covered by the MIT license. They are used by the author. Do not reuse them
without permission from the original artist.

## Trademarks

Rubik's Cube is a registered trademark of Rubik's Brand Ltd. CubeLiteX is an
independent project and is not affiliated with or endorsed by Rubik's Brand Ltd
or the World Cube Association (WCA).
