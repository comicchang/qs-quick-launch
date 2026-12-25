<div align="center">

<img src="docs/assets/icon.svg" width="84" height="84" alt="QsQuickLaunch Icon" />

# qs-quick-launch（控制中心快捷启动）

**零 Root、零 Xposed、仅 25 KB：在控制中心添加「锁屏安全相机」和最多 6 个任意已安装应用的快捷启动按钮**

**简体中文** | [English](README.en.md)

[![License: MITNC-1.1](https://img.shields.io/badge/License-MITNC--1.1-red.svg)](LICENSE)
[![Zero Root](https://img.shields.io/badge/Root-Not%20Required-brightgreen.svg)](#三步上手)
[![Android 10–17](https://img.shields.io/badge/Android-10%E2%80%9317%20%2F%20HyperOS-blue.svg)](#工作原理)
[![Offline CI](https://img.shields.io/badge/CI-Java%20%2B%20Hygiene-brightgreen.svg)](.github/workflows/ci.yml)

[解决什么问题](#解决什么问题) · [三步上手](#三步上手) · [与同类项目对比](#与开源同类项目怎么选) · [常见问题](#常见问题-faq) · [离线构建](#离线验证与构建)

</div>

---

## 解决什么问题

有时候只想在任意界面下拉控制中心，**一秒直接拉起相机抓拍**（哪怕锁屏不用解锁），或者顺手把扫一扫、计算器、录音机、微信等 3–5 个最常用的 App 钉在控制中心里，但又不想装体积臃肿、带广告或需要后台常驻/Root 权限的第三方工具。

**QsCameraTile** 是一款极简、零 Root、零广告的纯原生控制中心快捷启动工具：

- **极致轻量零耗电**：整个安装包仅 **~25 KB**，零第三方依赖，所有磁贴声明为 `ACTIVE_TILE`，平时后台完全不运行。
- **6 个按需启用的槽位**：默认只显示槽位 1（相机直拍），槽位 2–6 默认隐藏不污染控制中心待选列表；你在 App 里给某个槽位绑定任意应用后，它才自动启用并支持一键加入控制中心。
- **专治 Android 14–17 崩溃**：原生使用 `startActivityAndCollapse(PendingIntent)` + `FLAG_IMMUTABLE`（同时兼容 Android 10–13），并按锁屏安全相机 / 解锁后拉起普通应用自动分流。
- **长按直达修改**：在控制中心里长按任意一个磁贴，直接回到设置页换绑应用或切换拍照/录像/自拍模式。

## 工作原理

<p align="center">
  <img src="docs/assets/architecture-overview.svg" alt="QsCameraTile 架构图" width="100%" />
</p>

## 三步上手

1. **安装应用**：直接安装 `QsCameraTile.apk`（**不需要 Root，不需要 Xposed**）。
2. **给槽位绑定相机或任意 App**：打开桌面图标「控制中心快捷启动」：
   - 槽位 1 默认已绑定「标准拍照」，可点击 **「选择应用/相机」** 改成录像、前置自拍、小米相机直启，或者换成任意已安装应用。
   - 槽位 2–6 点「选择应用/相机」，在顶部搜索框找到任意已安装 App 点选绑定，该槽位会自动激活。
3. **一键加到控制中心**：点对应槽位里的 **「添加到控制中心」**，在系统弹窗里点确认即可（也支持在控制中心右上角点编辑手动拖入）。

## 与开源同类项目怎么选？

我们同样调研了社区已有的优秀方案（详细对比与 HyperOS 控制中心三层架构分析见 [docs/RESEARCH.md](docs/RESEARCH.md)）：

| 方案 | 特点 | 适合谁 |
|---|---|---|
| **QsCameraTile（本项目）** | 25 KB、零依赖、零后台、支持 6 槽位任意 App + 锁屏安全相机、原生适配 API 34–37 | 想要极致干净省电、只需要相机 + 几个常用 App 入口的用户 |
| [wizzwuz/QuickSetTiles](https://github.com/wizzwuz/QuickSetTiles) | 开源 Jetpack Compose，支持超多磁贴、URL/Intent、分屏、Shizuku 深层页面 | 需要 10+ 个复杂快捷方式/深层 Activity 的进阶玩家 |
| [flxholle/QuickTiles](https://github.com/flxholle/QuickTiles) | 开源隐私友好工具磁贴合集 | 除 App 外还需要多种系统开关磁贴的用户 |

## 常见问题 FAQ

**为什么不能放到 HyperOS 控制中心最上面那种 2×1 大磁贴？**
Android 公开的第三方 `TileService` 接口只能放进控制中心下方的标准小磁贴区；顶部 2×1 大磁贴和系统插件卡片在 HyperOS 侧受系统签名限制，零 Root 应用无法越权占用（技术取证见 [docs/RESEARCH.md](docs/RESEARCH.md)）。

**锁屏状态下点普通应用磁贴会发生什么？**
如果绑的是相机模式且开启了「锁屏直拍」，会走系统安全相机免解锁直接拍照；如果绑的是普通 App，系统会自动弹出解锁界面，解锁后立即打开该应用。

## 目录结构

| 路径 | 用途 |
|---|---|
| `src/com/ooxxcc/qscameratile/LaunchRouter.java` | 纯 Java 路由决策器（锁屏安全相机 / 4 种相机模式 / 任意 App 模式，可 JVM 直测） |
| `src/com/ooxxcc/qscameratile/CameraTileService.java` | 槽位 1 及多槽位共享基类（`AppTile2Service`–`AppTile6Service` 继承） |
| `src/com/ooxxcc/qscameratile/ConfigActivity.java` | 深色卡片 6 槽位配置页 + 可搜索应用选择器 + 一键添加磁贴 |
| `docs/RESEARCH.md` | Android & HyperOS 控制中心架构分析与社区开源方案调研 |
| `tests/LaunchRouterTest.java` | 路由逻辑行为单元测试（4 组） |
| `tests/test_repo_hygiene.py` | 脱敏、二进制白名单与 `inject_dex.py` 自动化门禁 |

## 离线验证与构建

```bash
# 1. 运行 Java 路由单测（4 组）+ Python 脱敏与卫生门禁
make check

# 2. 本地构建 APK
mkdir -p .envs/config && cp .env.example .envs/config/build.env
chmod 600 .envs/config/build.env
ALLOW_NEW_KEYSTORE=1 ./build.sh
```

## 开源协议与免责声明

本项目采用 [MITNC-1.1](LICENSE)（MIT + No Capture License，`LicenseRef-MITNC-1.1`）许可协议，详见 [NOTICE](NOTICE)。全部使用 Android 公开标准 API，不分发任何 OEM 专有 APK、签名私钥或用户数据。
