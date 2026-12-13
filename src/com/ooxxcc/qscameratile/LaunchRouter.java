package com.ooxxcc.qscameratile;

/**
 * 纯 Java 控制中心快捷启动路由决策器（无 Android 依赖，便于单元测试）：
 *
 * 支持 5 种模式：
 * - STILL: 系统拍照（锁屏且开启安全直拍时切至 STILL_IMAGE_CAMERA_SECURE）
 * - VIDEO: 系统录像（VIDEO_CAMERA）
 * - SELFIE: 前置自拍（附带标准前置镜头 extras）
 * - MIUI_DIRECT: 直达小米相机主包（com.android.camera）
 * - APP: 启动任意指定包名的已安装应用（锁屏时自动引导解锁后拉起）
 */
public final class LaunchRouter {

    public static final String MODE_STILL = "still";
    public static final String MODE_VIDEO = "video";
    public static final String MODE_SELFIE = "selfie";
    public static final String MODE_MIUI_DIRECT = "miui_direct";
    public static final String MODE_APP = "app";

    public static final String ACTION_STILL = "android.media.action.STILL_IMAGE_CAMERA";
    public static final String ACTION_STILL_SECURE = "android.media.action.STILL_IMAGE_CAMERA_SECURE";
    public static final String ACTION_VIDEO = "android.media.action.VIDEO_CAMERA";
    public static final String PKG_MIUI_CAMERA = "com.android.camera";

    public static final class LaunchSpec {
        public final boolean isCustomApp;
        public final String action;
        public final String targetPackage;
        public final boolean frontCamera;
        public final boolean requiresUnlock;

        public LaunchSpec(boolean isCustomApp, String action, String targetPackage,
                          boolean frontCamera, boolean requiresUnlock) {
            this.isCustomApp = isCustomApp;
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
        if (MODE_APP.equals(rawMode)) return MODE_APP;
        return MODE_STILL;
    }

    public static boolean isCameraMode(String rawMode) {
        return !MODE_APP.equals(normalizeMode(rawMode));
    }

    public static String modeDisplayLabel(String rawMode) {
        String mode = normalizeMode(rawMode);
        if (MODE_VIDEO.equals(mode)) return "录像";
        if (MODE_SELFIE.equals(mode)) return "自拍";
        if (MODE_MIUI_DIRECT.equals(mode)) return "小米相机";
        if (MODE_APP.equals(mode)) return "快捷启动";
        return "拍照";
    }

    public static LaunchSpec resolve(String rawMode, boolean isDeviceLocked, boolean allowSecureLockscreen) {
        return resolve(rawMode, null, isDeviceLocked, allowSecureLockscreen);
    }

    public static LaunchSpec resolve(String rawMode, String customPkg,
                                     boolean isDeviceLocked, boolean allowSecureLockscreen) {
        String mode = normalizeMode(rawMode);
        if (MODE_APP.equals(mode)) {
            String pkg = customPkg == null ? "" : customPkg.trim();
            if (!pkg.isEmpty()) {
                return new LaunchSpec(true, null, pkg, false, isDeviceLocked);
            }
            // 未配置包名时安全回退为系统拍照
            mode = MODE_STILL;
        }

        // 锁屏安全直拍仅针对拍照类模式；录像模式需先解锁，避免录像磁贴静默降级为拍照
        if (isDeviceLocked && allowSecureLockscreen && !MODE_VIDEO.equals(mode)) {
            String pkg = MODE_MIUI_DIRECT.equals(mode) ? PKG_MIUI_CAMERA : null;
            boolean front = MODE_SELFIE.equals(mode);
            return new LaunchSpec(false, ACTION_STILL_SECURE, pkg, front, false);
        }

        boolean needsUnlock = isDeviceLocked;
        if (MODE_VIDEO.equals(mode)) {
            return new LaunchSpec(false, ACTION_VIDEO, null, false, needsUnlock);
        }
        if (MODE_SELFIE.equals(mode)) {
            return new LaunchSpec(false, ACTION_STILL, null, true, needsUnlock);
        }
        if (MODE_MIUI_DIRECT.equals(mode)) {
            return new LaunchSpec(false, ACTION_STILL, PKG_MIUI_CAMERA, false, needsUnlock);
        }
        return new LaunchSpec(false, ACTION_STILL, null, false, needsUnlock);
    }
}
