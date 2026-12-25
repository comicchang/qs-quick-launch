package com.ooxxcc.qscameratile;

/**
 * 纯 Java 控制中心快捷启动路由决策器（无 Android 依赖，便于单元测试）：
 *
 * 支持 7 种模式：
 * - STILL: 系统拍照（锁屏且开启安全直拍时切至 STILL_IMAGE_CAMERA_SECURE）
 * - VIDEO: 系统录像（VIDEO_CAMERA）
 * - SELFIE: 前置自拍（附带标准前置镜头 extras）
 * - MIUI_DIRECT: 直达小米相机主包（com.android.camera）
 * - WIRELESS_ADB_TOGGLE: 无线 ADB（adb_wifi_enabled）一键开关
 * - WIRELESS_ADB_SETTINGS: 直达系统「无线调试」设置页（降级至开发者选项）
 * - APP: 启动任意指定包名的已安装应用（锁屏时自动引导解锁后拉起）
 */
public final class LaunchRouter {

    public static final String MODE_STILL = "still";
    public static final String MODE_VIDEO = "video";
    public static final String MODE_SELFIE = "selfie";
    public static final String MODE_MIUI_DIRECT = "miui_direct";
    public static final String MODE_WIRELESS_ADB_TOGGLE = "wireless_adb_toggle";
    public static final String MODE_WIRELESS_ADB_SETTINGS = "wireless_adb_settings";
    public static final String MODE_APP = "app";

    public static final String ACTION_STILL = "android.media.action.STILL_IMAGE_CAMERA";
    public static final String ACTION_STILL_SECURE = "android.media.action.STILL_IMAGE_CAMERA_SECURE";
    public static final String ACTION_VIDEO = "android.media.action.VIDEO_CAMERA";
    public static final String ACTION_SUB_SETTINGS = "android.settings.action.SUB_SETTINGS";
    public static final String ACTION_DEV_SETTINGS = "android.settings.APPLICATION_DEVELOPMENT_SETTINGS";
    public static final String PKG_MIUI_CAMERA = "com.android.camera";
    public static final String PKG_SETTINGS = "com.android.settings";
    public static final String CLS_SUB_SETTINGS = "com.android.settings.SubSettings";
    public static final String FRAGMENT_WIRELESS_DEBUGGING =
            "com.android.settings.development.WirelessDebuggingFragment";

    public static final class LaunchSpec {
        public final boolean isCustomApp;
        public final boolean isWirelessAdbToggle;
        public final boolean isWirelessAdbSettings;
        public final String action;
        public final String targetPackage;
        public final boolean frontCamera;
        public final boolean requiresUnlock;

        public LaunchSpec(boolean isCustomApp, boolean isWirelessAdbToggle, boolean isWirelessAdbSettings,
                          String action, String targetPackage,
                          boolean frontCamera, boolean requiresUnlock) {
            this.isCustomApp = isCustomApp;
            this.isWirelessAdbToggle = isWirelessAdbToggle;
            this.isWirelessAdbSettings = isWirelessAdbSettings;
            this.action = action;
            this.targetPackage = targetPackage;
            this.frontCamera = frontCamera;
            this.requiresUnlock = requiresUnlock;
        }
    }

    public static String normalizeMode(String rawMode) {
        if (MODE_VIDEO.equals(rawMode)) return MODE_VIDEO;
        if (MODE_SELFIE.equals(rawMode)) return MODE_SELFIE;
        if (MODE_MIUI_DIRECT.equals(rawMode)) return MODE_MIUI_DIRECT;
        if (MODE_WIRELESS_ADB_TOGGLE.equals(rawMode)) return MODE_WIRELESS_ADB_TOGGLE;
        if (MODE_WIRELESS_ADB_SETTINGS.equals(rawMode)) return MODE_WIRELESS_ADB_SETTINGS;
        if (MODE_APP.equals(rawMode)) return MODE_APP;
        return MODE_STILL;
    }

    public static boolean isCameraMode(String rawMode) {
        String mode = normalizeMode(rawMode);
        return MODE_STILL.equals(mode)
                || MODE_VIDEO.equals(mode)
                || MODE_SELFIE.equals(mode)
                || MODE_MIUI_DIRECT.equals(mode);
    }

    public static boolean isWirelessAdbMode(String rawMode) {
        String mode = normalizeMode(rawMode);
        return MODE_WIRELESS_ADB_TOGGLE.equals(mode) || MODE_WIRELESS_ADB_SETTINGS.equals(mode);
    }

    public static String modeDisplayLabel(String rawMode) {
        String mode = normalizeMode(rawMode);
        if (MODE_VIDEO.equals(mode)) return "录像";
        if (MODE_SELFIE.equals(mode)) return "自拍";
        if (MODE_MIUI_DIRECT.equals(mode)) return "小米相机";
        if (MODE_WIRELESS_ADB_TOGGLE.equals(mode)) return "无线 ADB 开关";
        if (MODE_WIRELESS_ADB_SETTINGS.equals(mode)) return "无线调试页面";
        if (MODE_APP.equals(mode)) return "快捷启动";
        return "拍照";
    }

    public static LaunchSpec resolve(String rawMode, boolean isDeviceLocked, boolean allowSecureLockscreen) {
        return resolve(rawMode, null, isDeviceLocked, allowSecureLockscreen);
    }

    public static LaunchSpec resolve(String rawMode, String customPkg,
                                     boolean isDeviceLocked, boolean allowSecureLockscreen) {
        String mode = normalizeMode(rawMode);
        if (MODE_WIRELESS_ADB_TOGGLE.equals(mode)) {
            return new LaunchSpec(false, true, false, null, null, false, isDeviceLocked);
        }
        if (MODE_WIRELESS_ADB_SETTINGS.equals(mode)) {
            return new LaunchSpec(false, false, true, ACTION_SUB_SETTINGS, PKG_SETTINGS, false, isDeviceLocked);
        }
        if (MODE_APP.equals(mode)) {
            String pkg = customPkg == null ? "" : customPkg.trim();
            if (!pkg.isEmpty()) {
                return new LaunchSpec(true, false, false, null, pkg, false, isDeviceLocked);
            }
            // 未配置包名时安全回退为系统拍照
            mode = MODE_STILL;
        }

        // 锁屏安全直拍仅针对拍照类模式；录像模式需先解锁，避免录像磁贴静默降级为拍照
        if (isDeviceLocked && allowSecureLockscreen && !MODE_VIDEO.equals(mode)) {
            String pkg = MODE_MIUI_DIRECT.equals(mode) ? PKG_MIUI_CAMERA : null;
            boolean front = MODE_SELFIE.equals(mode);
            return new LaunchSpec(false, false, false, ACTION_STILL_SECURE, pkg, front, false);
        }

        boolean needsUnlock = isDeviceLocked;
        if (MODE_VIDEO.equals(mode)) {
            return new LaunchSpec(false, false, false, ACTION_VIDEO, null, false, needsUnlock);
        }
        if (MODE_SELFIE.equals(mode)) {
            return new LaunchSpec(false, false, false, ACTION_STILL, null, true, needsUnlock);
        }
        if (MODE_MIUI_DIRECT.equals(mode)) {
            return new LaunchSpec(false, false, false, ACTION_STILL, PKG_MIUI_CAMERA, false, needsUnlock);
        }
        return new LaunchSpec(false, false, false, ACTION_STILL, null, false, needsUnlock);
    }
}
