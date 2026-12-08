# Clash Meta Alpha (3D Earth × Liquid Glass UI)

**简体中文** | [English](README_EN.md)

[![Release](https://img.shields.io/github/v/release/ellis-li-lhc/ClashMetaForAndroid-Alpha?label=Release&color=007AFF)](https://github.com/ellis-li-lhc/ClashMetaForAndroid-Alpha/releases/latest)
[![License](https://img.shields.io/badge/License-GPL--3.0-green.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%205.0%2B-34C759.svg)](https://github.com/ellis-li-lhc/ClashMetaForAndroid-Alpha/releases/latest)

基于 [MetaCubeX/ClashMetaForAndroid](https://github.com/MetaCubeX/ClashMetaForAndroid) 二次开发的 Android 客户端，完整保留 **Mihomo (Clash.Meta)** 底层内核与 VPN 服务能力，将界面全面重构为 **OpenGL ES 2K 3D 卫星地球 + Apple Liquid Glass（液态玻璃）** 现代视觉体验。

> 采用 `alpha` 变体包名（`com.github.metacubex.clash.alpha`），桌面显示为 **Clash Meta Alpha**，可与官方版 **Clash Meta** 在同一台手机上完美共存。

## 界面预览

<table>
  <thead>
    <tr>
      <th align="center" width="25%">概览（3D 地球）</th>
      <th align="center" width="25%">代理（节点测速）</th>
      <th align="center" width="25%">配置（订阅管理）</th>
      <th align="center" width="25%">设置（核心网络）</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center" width="25%"><img src="readme-image/overview.jpg" width="100%" alt="概览页" /></td>
      <td align="center" width="25%"><img src="readme-image/proxy.jpg" width="100%" alt="代理页" /></td>
      <td align="center" width="25%"><img src="readme-image/profiles.jpg" width="100%" alt="配置页" /></td>
      <td align="center" width="25%"><img src="readme-image/settings.jpg" width="100%" alt="设置页" /></td>
    </tr>
  </tbody>
</table>

## 核心特性

- **原生 OpenGL ES 3D 卫星地球（100% 离线、零地图 SDK 依赖）**
  - 内置 **NASA 2K Blue Marble（浅色地形）** 与 **Black Marble（暗夜城市灯光）** 纹理，随深浅色主题平滑渐变；
  - 物理菲涅尔大气蓝光光晕、阻尼惯性拖拽旋转、双指缩放、距离自适应镜头（跨洋节点自动拉远同框）；
  - 3D 空间渐变大圆光弧、实时流动数据包与地球表面浮动城市标签，支持直接点击地球节点信标切换出口。
- **Apple Liquid Glass 风格 Jetpack Compose 重构**
  - 四 Tab 悬浮液态玻璃胶囊底栏（**概览 / 代理 / 配置 / 设置**），告别反复返回的长菜单层级；
  - 概览页内置可折叠磨砂玻璃仪表盘、实时上下行 Bezier 速率波形与 `规则 / 全局 / 直连` 分段控制器；
  - 代理页支持即时搜索、延迟排序、单/双列切换、语义化延迟徽章与一键测速；
  - 配置页采用卡片式订阅流量条与快捷操作胶囊；设置页采用 iOS 分组圆角卡片并完整打通原版网络/分应用代理/覆写/Meta 特性。
- **完整继承 Mihomo 内核能力与透明构建**
  - 零修改 `core/` 与 `service/` 核心代理与 TUN 逻辑，支持 VLESS、Reality、Hysteria2、TUIC、Trojan、Shadowsocks、WireGuard 等全协议；
  - 全部 Release APK 均通过 GitHub Actions 云端公开构建，源码与构建日志完全可审计。

## 下载安装

前往 [Releases 页面（最新版直达）](https://github.com/ellis-li-lhc/ClashMetaForAndroid-Alpha/releases/latest) 下载对应架构的 APK：

- 绝大多数现代 Android 手机推荐下载 `*-arm64-v8a-release.apk`；
- 不确定设备架构时可下载 `*-universal-release.apk`。

## 系统要求

- Android 5.0+（推荐 Android 10+）
- 支持 `arm64-v8a`、`armeabi-v7a`、`x86`、`x86_64` 架构

## 本地编译

1. 拉取代码及子模块：

   ```bash
   git clone --recurse-submodules https://github.com/ellis-li-lhc/ClashMetaForAndroid-Alpha.git
   ```

2. 准备环境：**JDK 17 或 21**、**Android SDK 35**、**NDK `29.0.14206865`**、**CMake `3.22.1`**、**Go 1.26**。

3. 在项目根目录创建 `local.properties`：

   ```properties
   sdk.dir=/path/to/android-sdk
   # 可选：开发阶段仅编译单一架构以加速构建（发全架构 Release 时删除此行）
   abi.filters=arm64-v8a
   ```

4. （可选）如需正式签名，创建 `signing.properties` 并放置 `release.keystore` 于项目根目录：

   ```properties
   keystore.password=<store password>
   key.alias=<key alias>
   key.password=<key password>
   ```

5. 构建 APK：

   ```bash
   ./gradlew app:assembleAlphaRelease
   ```

## 致谢与开源协议

- 本项目基于 [MetaCubeX/ClashMetaForAndroid](https://github.com/MetaCubeX/ClashMetaForAndroid)（原 [Kr328/ClashForAndroid](https://github.com/Kr328/ClashForAndroid)）与 [MetaCubeX/mihomo](https://github.com/MetaCubeX/mihomo) 修改，遵循 **GNU General Public License v3.0 (GPL-3.0)** 开源协议，详见 [LICENSE](LICENSE) 与 [NOTICE](NOTICE)。
- 3D 地球昼/夜 2K 卫星贴图源自 **NASA Visible Earth (Blue Marble & Black Marble)**，属于 Public Domain（公有领域）。
