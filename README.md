<div align="center">

<img src="docs/icon.png" alt="CubeLiteX icon" width="160" />

# CubeLiteX

**A fast, offline-first speedcubing timer, 3D cube solver and algorithm trainer for Android.**

![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-3ddc84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
![Version](https://img.shields.io/badge/version-1.0.0-2dd4bf)
![License](https://img.shields.io/badge/license-MIT-blue)

<br>

<img src="docs/screenshot.jpg" alt="CubeLiteX timer screen" width="260" />

</div>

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

```mermaid
flowchart TD
    MA["MainActivity<br/>header, nav pill, backdrop"]

    subgraph UI["Screens (Jetpack Compose)"]
        TS["TimerScreen"]
        HS["HistoryScreen"]
        SS["SolveScreen"]
        VS["ViewScreen"]
        AS["AlgsScreen"]
        ST["SettingsScreen"]
    end

    subgraph VM["State"]
        APP["AppVM"]
        SVM["SolveVM"]
        VVM["ViewVM"]
    end

    subgraph ENG["Engines"]
        SCR["Scrambler<br/>(TNoodle)"]
        SOL["Solver<br/>(Kociemba)"]
        MTH["Methods<br/>Beginner / CFOP / Roux"]
        SIM["CubeSim / Facelets"]
        CH["CrossHint"]
    end

    subgraph SCAN["Camera scan"]
        SD["ScanDialog<br/>(CameraX)"]
        SM["ScanMath"]
    end

    subgraph DATA["Data"]
        STO["Store<br/>(SharedPreferences + JSON)"]
        AD["AlgData / AlgSets"]
        AST["Assets<br/>fonts + background"]
        SIG["Signer / ShareCard"]
    end

    subgraph UIKIT["UI kit"]
        UI["Ui.kt<br/>cardBox, FitLine, SoftSlider"]
        TH["Themes"]
        NET["ScrambleNet / Cube3D / AlgDiagram"]
    end

    MA --> TS & HS & SS & VS & AS & ST
    TS & HS & ST --> APP
    SS --> SVM
    VS --> VVM
    AS --> APP

    APP --> SCR
    APP --> STO
    APP --> SIG
    SVM --> SOL
    SVM --> MTH
    SVM --> SD
    SD --> SM
    SM --> SIM
    SOL --> SIM
    MTH --> SOL
    APP --> CH
    AS --> AD
    ST --> AST

    TS --> NET
    SS --> NET
    VS --> NET
    UI --- TH
    TS & HS & SS & ST --> UI
```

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
