<div align="center">

<img src="docs/assets/icon.svg" width="84" height="84" alt="QsQuickLaunch Icon" />

# qs-quick-launch (Control Center Quick Launch)

**Zero-root, ~25 KB Quick Settings launcher for Android & Xiaomi HyperOS — up to 6 on-demand tiles for instant lockscreen camera capture or launching any installed app.**

[简体中文](README.md) | **English**

[![License: MITNC-1.1](https://img.shields.io/badge/License-MITNC--1.1-red.svg)](LICENSE)
[![Zero Root](https://img.shields.io/badge/Root-Not%20Required-brightgreen.svg)](#3-step-quickstart)
[![Offline CI](https://img.shields.io/badge/CI-Java%20%2B%20Hygiene-brightgreen.svg)](.github/workflows/ci.yml)

[Why This Exists](#why-this-exists) · [3-Step Quickstart](#3-step-quickstart) · [Research & Alternatives](docs/RESEARCH.md) · [Offline Build](#offline-verification--build)

</div>

---

## Why This Exists

Want instant one-tap access to your camera (even on the lockscreen) and a handful of favorite apps from the Control Center — without bloat, ads, background services, or root?

- **~25 KB, zero background drain**: Every tile uses `ACTIVE_TILE=true` and zero third-party dependencies.
- **6 on-demand slots**: Slot 1 starts ready for Camera capture; Slots 2–6 stay disabled (`android:enabled="false"`) until bound via the searchable app picker so unbound slots never clutter your Quick Settings editor.
- **Android 14–17 ready**: Uses `startActivityAndCollapse(PendingIntent)` with `FLAG_IMMUTABLE` (with API 29–33 fallback), lockscreen secure camera routing, and `unlockAndRun()` for normal apps.

## Architecture

<p align="center">
  <img src="docs/assets/architecture-overview.svg" alt="QsCameraTile Architecture" width="100%" />
</p>

## 3-Step Quickstart

1. Install `QsCameraTile.apk` (no root or Xposed required).
2. Open **Control Center Quick Launch**, pick a Camera mode or search/bind any installed app to Slots 1–6.
3. Tap **Add to Control Center** on any bound slot (Android 13+ one-tap prompt) or drag it in manually from the Control Center editor. Long-press any tile anytime to rebind.

## Offline Verification & Build

```bash
make check
mkdir -p .envs/config && cp .env.example .envs/config/build.env
chmod 600 .envs/config/build.env
ALLOW_NEW_KEYSTORE=1 ./build.sh
```

## License & Disclaimer

Licensed under [MITNC-1.1](LICENSE) (MIT + No Capture License, `LicenseRef-MITNC-1.1`); see [NOTICE](NOTICE). Built purely on public Android SDK APIs.
