# 控制中心增加“相机 / 任意应用启动按钮”的技术方案与现有项目调研

本文梳理 Android 与小米 HyperOS 控制中心放置快捷启动按钮的三层架构、多槽位按需启用方案，以及目前社区已有的开源与商业项目对比。

## 1. 社区已有同类项目调研

在造轮子前，先核对了社区已有成熟方案：

| 项目 | 开源 / 形态 | 核心特点 | 局限性 |
|---|---|---|---|
| **QuickSetTiles** (`wizzwuz/QuickSetTiles`) | 开源（GitHub / Kotlin） | 支持创建自定义磁贴启动任意 App（含悬浮搜索菜单）、网页、Activity、快捷方式、文件及分屏组合，支持 Shizuku / Root 命令 | 体积和功能偏重，包含大量非启动器扩展 |
| **QuickTiles** (`flxholle/QuickTiles`) | 开源（GitLab / GitHub） | 隐私友好，提供多种系统与自定义 App / 快捷方式磁贴 | 面向通用杂项开关集合，非专注相机锁屏直拍与极简多槽位 |
| **QuickSettings** (`fauyds/QuickSettings`) | 开源（GitHub） | Material 3 风格自定义快捷设置面板与磁贴创建器 | 偏面板替代，并非纯原生融入 HyperOS 控制中心 |
| **Tile Shortcuts**（Google Play） | 闭源免费增值 | 老牌控制中心任意应用快捷方式工具，支持原图标、网址与深度链接 | 闭源、部分高级槽位/图标能力收费 |

**自研极简版（本项目 `QsCameraTile` v2）的定位**：仅 **~20 KB**、零广告、零后台常驻、纯原生融入 HyperOS 控制中心，同时兼顾**相机锁屏免解锁安全直拍（`STILL_IMAGE_CAMERA_SECURE`）**与**最多 6 个按需启用的任意 App 启动槽位**。

## 2. 控制中心的三层架构对比

| 架构层级 | 对应位置 | 是否需 Root / Xposed | 跨系统版本稳定性 | 适用场景 |
|---|---|---|---|---|
| **层 1：标准 Quick Settings 磁贴**（`TileService`） | 控制中心快捷开关区（1×1 磁贴，可自由拖动排序） | **不需要（零 Root）** | 极高（Android 7–17 / HyperOS 1–4 原生协议） | 95% 日常场景：放相机 + 常用 App 一键直达，支持锁屏安全直拍 |
| **层 2：顶部 2×1 大按钮**（`BigTile` / `ControlCenter`） | 控制中心顶部 Wi-Fi / 移动数据 / 蓝牙大按钮区域 | 需要 Root + Xposed（Hook `com.android.systemui`） | 较低（随 HyperOS 大版本演进） | 强需求把相机放进顶部 2×1 大开关位 |
| **层 3：融合小组件 / 大卡片区**（妙享 / 媒体 / 米家卡片） | 控制中心下半区大卡片容器 | 需要 Root + Xposed 或 `platform` 签名 | 低（依赖 MIUI 私有插件协议） | 强需求放“拍照 / 录像 / 扫码 / 扫文档”四合一独立卡片 |

## 3. 多槽位任意应用磁贴的关键实现（为何不能无限动态创建）

Android 规定每个控制中心按钮必须对应 `AndroidManifest.xml` 中静态声明的独立 `TileService` 组件，因此本项目的最佳实践是：
1. **预声明 6 个槽位，按需动态启用**：槽位 1（`CameraTileService`）默认启用且预置为相机；槽位 2~6（`AppTile2Service` ~ `AppTile6Service`）在清单中默认 `android:enabled="false"`，不污染控制中心编辑列表。当用户绑定应用后，通过 `PackageManager.setComponentEnabledSetting(..., ENABLED, DONT_KILL_APP)` 实时启用并触发 Android 13+ `StatusBarManager.requestAddTileService()` 一键弹窗添加；清空绑定时自动禁用收回。
2. **Android 14+ 安全收起与拉起**：API 34+ 必须使用 `PendingIntent.getActivity(..., FLAG_IMMUTABLE | FLAG_UPDATE_CURRENT)` + `startActivityAndCollapse(PendingIntent)`，避免调用废弃重载触发 `UnsupportedOperationException`。
3. **锁屏分流**：相机模式在锁屏下自动路由至 `STILL_IMAGE_CAMERA_SECURE` 免解锁直拍；任意普通 App 在锁屏下通过 `unlockAndRun()` 引导解锁后自动打开。
