# Clash Meta Alpha (3D Earth × Liquid Glass UI)

**English** | [简体中文](README.md)

[![Release](https://img.shields.io/github/v/release/ellis-li-lhc/ClashMetaForAndroid-Alpha?label=Release&color=007AFF)](https://github.com/ellis-li-lhc/ClashMetaForAndroid-Alpha/releases/latest)
[![License](https://img.shields.io/badge/License-GPL--3.0-green.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%205.0%2B-34C759.svg)](https://github.com/ellis-li-lhc/ClashMetaForAndroid-Alpha/releases/latest)

A modern UI redesign of [MetaCubeX/ClashMetaForAndroid](https://github.com/MetaCubeX/ClashMetaForAndroid) powered by the **Mihomo (Clash.Meta)** core, featuring a hardware-accelerated **OpenGL ES 2K 3D Satellite Earth** and an **Apple Liquid Glass** interface built with Jetpack Compose.

> Uses the `alpha` application ID (`com.github.metacubex.clash.alpha`) and launcher name **Clash Meta Alpha**, so it installs cleanly side-by-side with the official **Clash Meta** app without conflicts.

## Screenshots

<table>
  <thead>
    <tr>
      <th align="center" width="25%">Overview (3D Earth)</th>
      <th align="center" width="25%">Proxies (Delay Test)</th>
      <th align="center" width="25%">Profiles (Traffic)</th>
      <th align="center" width="25%">Settings (Core & Net)</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center" width="25%"><img src="readme-image/overview.jpg" width="100%" alt="Overview" /></td>
      <td align="center" width="25%"><img src="readme-image/proxy.jpg" width="100%" alt="Proxies" /></td>
      <td align="center" width="25%"><img src="readme-image/profiles.jpg" width="100%" alt="Profiles" /></td>
      <td align="center" width="25%"><img src="readme-image/settings.jpg" width="100%" alt="Settings" /></td>
    </tr>
  </tbody>
</table>

## Highlights

- **Native OpenGL ES 2K 3D Satellite Earth (100% Offline, Zero Map SDKs)**
  - Bundled with public-domain **NASA 2K Blue Marble (Day)** and **Black Marble (Night City Lights)** textures with smooth shader crossfade between light and dark themes.
  - Physical Fresnel atmospheric rim glow, inertial touch-drag rotation, pinch-to-zoom, and distance-aware auto-framing that keeps both local origin and trans-oceanic exit nodes in view.
  - 3D elevated gradient geodesic routing arcs, animated data packets, floating surface city labels, and direct tap-to-switch city beacons.
- **Apple Liquid Glass UI in Jetpack Compose**
  - Floating translucent 4-tab dock (**Overview / Proxies / Profiles / Settings**) eliminating repetitive back-and-forth navigation.
  - Collapsible frosted-glass dashboard sheet with real-time Bezier speed sparkline and segmented `Rule / Global / Direct` mode switcher.
  - Fast proxy search, sort-by-latency, 1/2-column layout toggle, color-coded latency pills, wallet-style subscription cards, and iOS-inspired grouped settings.
- **Untouched Mihomo Core & Transparent Builds**
  - Zero modifications to `core/` or `service/` proxy/VPN logic—full support for VLESS, Reality, Hysteria2, TUIC, Trojan, Shadowsocks, WireGuard, and more.
  - 100% open-source with all Release APKs built publicly via GitHub Actions for full auditability.

## Download & Install

Grab the latest signed APK from the [Latest Release](https://github.com/ellis-li-lhc/ClashMetaForAndroid-Alpha/releases/latest) page:

- For most modern Android phones, download `*-arm64-v8a-release.apk`.
- If you are unsure about your device architecture, download `*-universal-release.apk`.

## Requirements

- Android 5.0+ (Android 10+ recommended)
- Architectures: `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`

## Build from Source

1. Clone the repository with submodules:

   ```bash
   git clone --recurse-submodules https://github.com/ellis-li-lhc/ClashMetaForAndroid-Alpha.git
   ```

2. Install **JDK 17 or 21**, **Android SDK 35**, **NDK `29.0.14206865`**, **CMake `3.22.1`**, and **Go 1.26**.

3. Create `local.properties` in the project root:

   ```properties
   sdk.dir=/path/to/android-sdk
   # Optional: limit ABI during local development for faster builds
   abi.filters=arm64-v8a
   ```

4. (Optional) Configure `signing.properties` and place `release.keystore` in the project root:

   ```properties
   keystore.password=<store password>
   key.alias=<key alias>
   key.password=<key password>
   ```

5. Build the APK:

   ```bash
   ./gradlew app:assembleAlphaRelease
   ```

## Credits & License

- Built upon [MetaCubeX/ClashMetaForAndroid](https://github.com/MetaCubeX/ClashMetaForAndroid) (originally [Kr328/ClashForAndroid](https://github.com/Kr328/ClashForAndroid)) and [MetaCubeX/mihomo](https://github.com/MetaCubeX/mihomo), licensed under the **GNU General Public License v3.0 (GPL-3.0)**. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
- 2K Day & Night Earth textures are sourced from **NASA Visible Earth (Blue Marble & Black Marble)**, in the Public Domain.
