<div align="center">

<img src="docs/icon.png" alt="CubeLiteX icon" width="160" />

# CubeLiteX

**A fast, offline-first speedcubing timer, 3D cube solver and algorithm trainer for Android.**

![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-3ddc84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
![Version](https://img.shields.io/badge/version-1.0.0-2dd4bf)
![License](https://img.shields.io/badge/license-MIT-blue)

<br>

**📱 This is the native Kotlin version (Jetpack Compose).**<br>
The original WebView (HTML) version is here: **[codeberg.org/glmrk09/CubeLiteX](https://codeberg.org/glmrk09/CubeLiteX)**

</div>

---

## Two versions of CubeLiteX

| | **Kotlin (this repo)** | **WebView (HTML)** |
|---|---|---|
| Built with | Kotlin, Jetpack Compose, Material 3 | HTML app packaged as an APK in a native WebView |
| Repo | [github.com/glmrkk09/CubeLiteX](https://github.com/glmrkk09/CubeLiteX) | [codeberg.org/glmrk09/CubeLiteX](https://codeberg.org/glmrk09/CubeLiteX) |
| Scrambles | TNoodle (WCA-style): 3x3, 2x2, 4x4, Square-1, FTO | 3x3, 2x2, 4x4 |
| Extras | Camera cube scan, CFOP / Roux / Beginner / FMC solver, signed share links with **Try in the app**, themes and fonts | Timer, stats, algorithm trainer, 3D viewer and solver |
| License | MIT (see below) | Its own license, see its repo |

Both are free, with no ads and no account, and keep your data on your phone.

---

## Features

### Timer
- WCA-style **scrambles** for 3x3, 2x2, 4x4, Square-1 and Face-Turning Octahedron (via TNoodle) plus a **Cross Trainer** mode
- Hold-to-start with colour feedback (red, then green), optional **inspection**, **Zen mode**, hidden time while solving
- Scramble line with **copy**, **hint** (sends the scramble to the solver) and **new scramble** buttons
- **Scramble net preview** card. Tap it and the same card flies to the centre and grows; tap again and it flies back
- Live stats: Deviation, Mean, Best, Count, Recent results, **Ao5 / Ao12 / Ao50 / Ao100**
- +2 / DNF / Delete after each solve and a **New Personal Best** banner

### History and stats
- Timeline of every solve with PB tags, event filter badges and search
- Collapsible **Stats & progress** with a history chart
- **Share cards** with signed links (ECDSA P-256) in the same format as the web app
- Export and import as text or JSON, with a backup reminder

### Cube Solver
- Enter a scramble or **scan your cube with the camera** (optimal colour assignment, glare rejection, multi-frame median, auto capture, automatic repair of invalid scans)
- Step-by-step **3D cube playback** with speed control
- Solve with **Beginner (layer by layer)**, **CFOP**, **Roux** or **Fewest moves** (Kociemba), each with plain-language explanations per stage
- Algorithm diagrams drawn in-app

### Algorithm trainer
- Practice sets: **F2L, Backslot, Advanced F2L, No-rotation F2L, OLL, PLL, 2-Look OLL, 2-Look PLL, CMLL (Roux), Multislotting, Pseudoslotting, Empty slot**
- Mark algorithms as learned and track progress per set

### Look and feel
- Nord-style design with soft glowing cards, floating icon-only navigation pill
- Many dark and light **themes**, accent colours (Violet, Blue, Green, Pink, Orange, Red, Teal), **Soft / Flat / Sharp** styles
- Google Fonts picker (downloaded and cached) or **your own font**
- Custom **timer background image** with opacity slider (hold the slider to preview it)

---

## Tech stack

| Area | Tool |
|---|---|
| Language | Kotlin (JVM 17) |
| UI | Jetpack Compose, Material 3, Material Icons Extended |
| Architecture | AndroidX ViewModel and Compose state (`AppVM`, `SolveVM`, `ViewVM`) |
| Scrambles | [TNoodle](https://github.com/cubing/tnoodle) libraries (`lib-scrambles`, `min2phase`, `threephase`, `sq12phase`, `fto3phase`) |
| Solving | Own Kociemba-style `Solver`, human-method `Methods` (Beginner, CFOP, Roux) |
| Cube scanning | CameraX (core, camera2, lifecycle, view) and a custom colour-matching pipeline |
| Share links | ZXing core and `java.security` ECDSA signing |
| Storage | SharedPreferences with JSON |
| Build | Gradle (Kotlin DSL), Android Gradle Plugin, `compileSdk 35`, `minSdk 26` |

---

## Architecture

[![Architecture diagram of glmrkk09/cubelitex](https://gitdiagram.com/glmrkk09/cubelitex/diagram.png)](https://gitdiagram.com/glmrkk09/cubelitex?utm_source=readme&utm_medium=picture)

<details>
<summary>Same diagram as text (Mermaid)</summary>

```mermaid
flowchart TD

subgraph group_app["App and timer"]
  node_shell["App shell<br/>[MainActivity.kt]"]
  node_timer["Timer<br/>[TimerScreen.kt]"]
  node_appvm["App state<br/>[AppVM.kt]"]
end

subgraph group_solve["Solve and scan"]
  node_solverui["Solver screen<br/>[SolveScreen.kt]"]
  node_solvevm["Solve state<br/>[SolveVM.kt]"]
  node_scan["Camera scan<br/>[ScanDialog.kt]"]
  node_scanmath["Scan processing<br/>[ScanMath.kt]"]
  node_viewer["3D viewer<br/>[ViewScreen.kt]"]
  node_viewvm["Viewer state<br/>[ViewVM.kt]"]
end

subgraph group_practice["Practice and history"]
  node_history["History and stats<br/>[HistoryScreen.kt]"]
  node_chart["Progress chart<br/>[HistChart.kt]"]
  node_trainer["Algorithm trainer<br/>[AlgsScreen.kt]"]
  node_algdata["Algorithm cases<br/>[AlgData.kt]"]
  node_algsets["Practice sets<br/>[AlgSets.kt]"]
  node_diagram["Algorithm diagrams<br/>[AlgDiagram.kt]"]
end

subgraph group_core["Cube engines"]
  node_scrambler["Scramble generator<br/>[Scrambler.kt]"]
  node_solver["Two-phase solver<br/>[Solver.kt]"]
  node_methods["Human methods<br/>[Methods.kt]"]
  node_facelets["Facelet moves<br/>[Facelets.kt]"]
  node_cubesim["Sticker simulator<br/>[CubeSim.kt]"]
  node_cube3d["3D renderer<br/>[Cube3D.kt]"]
  node_crosshint["Cross hints<br/>[CrossHint.kt]"]
end

subgraph group_data["Data and appearance"]
  node_settings["Settings<br/>[SettingsScreen.kt]"]
  node_store[("Local persistence<br/>[Store.kt]")]
  node_assets["Fonts and backgrounds<br/>[Assets.kt]"]
  node_themes["Themes<br/>[Themes.kt]"]
  node_share["Signed share cards<br/>[ShareCard.kt]"]
  node_signer["ECDSA signing<br/>[Signer.kt]"]
end

node_user(("Speedcuber"))

node_user -->|"opens app"| node_shell
node_shell -->|"routes to"| node_timer
node_shell -->|"routes to"| node_history
node_shell -->|"routes to"| node_solverui
node_shell -->|"routes to"| node_viewer
node_shell -->|"routes to"| node_trainer
node_shell -->|"routes to"| node_settings
node_timer -->|"uses state"| node_appvm
node_history -->|"uses state"| node_appvm
node_settings -->|"updates settings"| node_appvm
node_appvm -->|"requests scramble"| node_scrambler
node_appvm -->|"persists data"| node_store
node_history -->|"renders"| node_chart
node_solverui -->|"controls"| node_solvevm
node_solvevm -->|"solves with"| node_solver
node_solvevm -->|"selects method"| node_methods
node_solvevm -->|"processes scan"| node_scanmath
node_solverui -->|"opens scanner"| node_scan
node_scan -->|"analyzes frames"| node_scanmath
node_scanmath -->|"returns colors"| node_solvevm
node_solverui -->|"renders playback"| node_cube3d
node_shell -->|"creates state"| node_viewvm
node_viewvm -->|"simulates moves"| node_cubesim
node_viewer -->|"renders cube"| node_cube3d
node_trainer -->|"loads cases"| node_algsets
node_algsets -->|"uses algorithm data"| node_algdata
node_trainer -->|"shows diagrams"| node_diagram
node_algsets -->|"builds case state"| node_cubesim
node_settings -->|"manages assets"| node_assets
node_shell -->|"applies theme"| node_themes
node_methods -->|"uses cube model"| node_solver
node_facelets -->|"uses move tables"| node_solver
node_solver -->|"uses simulation"| node_cubesim
node_cube3d -->|"maps stickers"| node_facelets
node_appvm -->|"provides hints"| node_crosshint
node_appvm -->|"creates share cards"| node_share
node_share -->|"signs links"| node_signer
node_settings -->|"imports and exports"| node_store


classDef toneNeutral fill:#f8fafc,stroke:#334155,stroke-width:1.5px,color:#0f172a
classDef toneBlue fill:#dbeafe,stroke:#2563eb,stroke-width:1.5px,color:#172554
classDef toneAmber fill:#fef3c7,stroke:#d97706,stroke-width:1.5px,color:#78350f
classDef toneMint fill:#dcfce7,stroke:#16a34a,stroke-width:1.5px,color:#14532d
classDef toneRose fill:#ffe4e6,stroke:#e11d48,stroke-width:1.5px,color:#881337
classDef toneIndigo fill:#e0e7ff,stroke:#4f46e5,stroke-width:1.5px,color:#312e81
classDef toneTeal fill:#ccfbf1,stroke:#0f766e,stroke-width:1.5px,color:#134e4a
class node_shell,node_timer,node_appvm toneBlue
class node_solverui,node_solvevm,node_scan,node_scanmath,node_viewer,node_viewvm toneAmber
class node_history,node_chart,node_trainer,node_algdata,node_algsets,node_diagram toneMint
class node_scrambler,node_solver,node_methods,node_facelets,node_cubesim,node_cube3d,node_crosshint toneRose
class node_settings,node_store,node_assets,node_themes,node_share,node_signer,node_user toneIndigo
```

</details>

### Timer click flow

```mermaid
sequenceDiagram
    participant U as User
    participant T as Thumbnail card
    participant O as Overlay card
    U->>T: tap
    T-->>T: hidden (slot keeps its size)
    O->>O: scale and move from thumbnail bounds to centre (380 ms)
    U->>O: tap anywhere / Back
    O->>O: scale and move back into the slot (280 ms)
    O-->>T: thumbnail shown again
```

---

## Project structure

```
CubeLiteX/
├── LICENSE                        MIT
├── THIRD_PARTY_LICENSES.md        licenses of bundled libraries
├── docs/                          website, icon, screenshot
├── app/
│   ├── libs/                      TNoodle jars
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── res/                   icons, fonts, backgrounds
│       └── java/com/glmrk/cubelitex/
│           ├── MainActivity.kt    shell, navigation
│           ├── TimerScreen.kt     timer and card animation
│           ├── HistoryScreen.kt   solves, stats, chart
│           ├── SolveScreen.kt     solver UI, camera scan entry
│           ├── ViewScreen.kt      3D viewer
│           ├── AlgsScreen.kt      algorithm trainer
│           ├── SettingsScreen.kt  settings, data, appearance
│           ├── AppVM / SolveVM / ViewVM
│           ├── Solver / Methods / CubeSim / Facelets / CrossHint
│           ├── ScanDialog / ScanMath
│           ├── Scrambler / ScrambleNet / Cube3D / AlgDiagram
│           ├── AlgData / AlgSets
│           ├── Store / Models / Themes / Ui / Assets
│           └── Signer / ShareCard / HistChart / Sheets
├── build.gradle.kts
└── settings.gradle.kts
```

---

## Website

The `docs/` folder is a GitHub Pages site (Settings, Pages, deploy from `main` / `docs`):

- `index.html` is the **site and download page**. It reads the latest GitHub Release, links straight to the APK (size, downloads, SHA-256, release notes) and has a short tutorial.
- `share.html` + `verify.js` is the **share-link verifier**. It is not linked from the site; it only opens from a shared link or QR code. It shows the solve, draws the scrambled cube (`cube.js`), has a **Try in the app** button that opens CubeLiteX through the `cubelitex://scramble?event=…&s=…` deep link so the timer loads that exact scramble. If the app isn't installed, the page asks the visitor to download it (the right build for their phone). It checks the ECDSA P-256 signature of a shared solve in the browser. Live at `https://glmrkk09.github.io/CubeLiteX/share.html`.

**Per-CPU builds.** `./gradlew assembleRelease` makes `app-arm64-v8a-release.apk`, `app-armeabi-v7a-release.apk`, `app-x86_64-release.apk`, `app-x86-release.apk` and `app-universal-release.apk`. Upload them all to the Release. The download page detects the visitor's phone, marks the matching file **Recommended**, greys out the others (still downloadable) and falls back to the Universal file if there is no exact match. Keep the ABI name (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`, `universal`) in each file name.

To publish an update: create a new Release on GitHub and attach the APK. The page picks it up automatically.

---

## Build

1. Install **Android Studio** (current stable) with Android SDK 35.
2. Clone the repo:
   ```bash
   git clone https://github.com/glmrkk09/CubeLiteX.git
   cd CubeLiteX
   ```
3. Open it in Android Studio and let Gradle sync, or from the terminal:
   ```bash
   ./gradlew assembleDebug
   ```
4. Install the APK from `app/build/outputs/apk/debug/` on a device running Android 8.0 or newer.

> The camera is optional (`required=false`). Internet is only used to download the chosen Google Font.

---

## License

CubeLiteX's own source code is released under the **[MIT License](LICENSE)**.

It uses third-party components that keep their own licenses. Full list in **[THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)**:

| Component | License |
|---|---|
| TNoodle libraries (`lib-scrambles`, `min2phase`, `threephase`, `sq12phase`, `fto3phase`, `lib-svglite`) | GPL-3.0 |
| gwt-exporter | Apache-2.0 |
| SLF4J API | MIT |
| ZXing core | Apache-2.0 |
| AndroidX (Jetpack Compose, Activity, Lifecycle, Core KTX, CameraX) and Material Icons | Apache-2.0 |
| Google Fonts used in the app (Nunito, Pacifico, Comfortaa, Poppins, Fredoka, Indie Flower, Inter, Baloo 2, Quicksand, Caveat, Patrick Hand) | SIL OFL 1.1 |
| Roboto Mono | Apache-2.0 |

> **Note:** the TNoodle jars are GPL-3.0, so a built APK that bundles them is a combined work and must be distributed in compliance with GPL-3.0 (source offer, license notices). The MIT license on CubeLiteX's own code does not change that.
> The background artwork is not covered by MIT.

Rubik's Cube is a registered trademark of Rubik's Brand Ltd. This is an independent project and is not affiliated with or endorsed by them or by the WCA.

---

<div align="center">

Made by [glmrk](https://github.com/glmrkk09) · TikTok [@glmrk89](https://www.tiktok.com/@glmrk89)

</div>
