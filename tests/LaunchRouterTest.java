package com.ooxxcc.qscameratile;

/**
 * LaunchRouter 行为契约单元测试（纯 JVM 运行）。
 */
public final class LaunchRouterTest {

    private static int sPassed = 0;

    public static void main(String[] args) {
        testUnlockedCameraModes();
        testLockedSecureAndUnlockRequired();
        testWirelessAdbModes();
        testCustomAppMode();
        testUnknownModeFallback();
        System.out.println("ALL " + sPassed + " TESTS PASSED");
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) throw new AssertionError("ASSERT FAILED: " + msg);
    }

    private static void testUnlockedCameraModes() {
        LaunchRouter.LaunchSpec still = LaunchRouter.resolve(LaunchRouter.MODE_STILL, false, true);
        assertTrue(!still.isCustomApp && LaunchRouter.ACTION_STILL.equals(still.action) && !still.requiresUnlock,
                "Unlocked STILL should use standard still action");

        LaunchRouter.LaunchSpec video = LaunchRouter.resolve(LaunchRouter.MODE_VIDEO, false, true);
        assertTrue(!video.isCustomApp && LaunchRouter.ACTION_VIDEO.equals(video.action) && !video.frontCamera,
                "Unlocked VIDEO should use video action");

        LaunchRouter.LaunchSpec selfie = LaunchRouter.resolve(LaunchRouter.MODE_SELFIE, false, true);
        assertTrue(!selfie.isCustomApp && LaunchRouter.ACTION_STILL.equals(selfie.action) && selfie.frontCamera,
                "Unlocked SELFIE should set frontCamera=true");

        LaunchRouter.LaunchSpec miui = LaunchRouter.resolve(LaunchRouter.MODE_MIUI_DIRECT, false, true);
        assertTrue(!miui.isCustomApp && LaunchRouter.PKG_MIUI_CAMERA.equals(miui.targetPackage),
                "MIUI_DIRECT should target com.android.camera");
        sPassed++;
    }

    private static void testLockedSecureAndUnlockRequired() {
        LaunchRouter.LaunchSpec secure = LaunchRouter.resolve(LaunchRouter.MODE_STILL, true, true);
        assertTrue(LaunchRouter.ACTION_STILL_SECURE.equals(secure.action) && !secure.requiresUnlock,
                "Locked + allowSecure must use STILL_IMAGE_CAMERA_SECURE without unlock");

        LaunchRouter.LaunchSpec lockedNoSecure = LaunchRouter.resolve(LaunchRouter.MODE_VIDEO, true, false);
        assertTrue(LaunchRouter.ACTION_VIDEO.equals(lockedNoSecure.action) && lockedNoSecure.requiresUnlock,
                "Locked + !allowSecure must require unlock");

        // 回归：锁屏+安全直拍开启时，录像模式不得静默退化为拍照，必须要求解锁并走 ACTION_VIDEO
        LaunchRouter.LaunchSpec lockedVideoSecure = LaunchRouter.resolve(LaunchRouter.MODE_VIDEO, true, true);
        assertTrue(LaunchRouter.ACTION_VIDEO.equals(lockedVideoSecure.action) && lockedVideoSecure.requiresUnlock,
                "Locked + allowSecure + VIDEO must require unlock and keep ACTION_VIDEO");

        LaunchRouter.LaunchSpec lockedSelfieSecure = LaunchRouter.resolve(LaunchRouter.MODE_SELFIE, true, true);
        assertTrue(LaunchRouter.ACTION_STILL_SECURE.equals(lockedSelfieSecure.action)
                        && lockedSelfieSecure.frontCamera && !lockedSelfieSecure.requiresUnlock,
                "Locked + allowSecure + SELFIE should use secure still with frontCamera=true");

        LaunchRouter.LaunchSpec lockedMiuiSecure = LaunchRouter.resolve(LaunchRouter.MODE_MIUI_DIRECT, true, true);
        assertTrue(LaunchRouter.ACTION_STILL_SECURE.equals(lockedMiuiSecure.action)
                        && LaunchRouter.PKG_MIUI_CAMERA.equals(lockedMiuiSecure.targetPackage)
                        && !lockedMiuiSecure.requiresUnlock,
                "Locked + allowSecure + MIUI_DIRECT should preserve MIUI camera package");
        sPassed++;
    }

    private static void testWirelessAdbModes() {
        assertTrue(LaunchRouter.isWirelessAdbMode(LaunchRouter.MODE_WIRELESS_ADB_TOGGLE),
                "WIRELESS_ADB_TOGGLE must be recognized as wireless ADB mode");
        assertTrue(LaunchRouter.isWirelessAdbMode(LaunchRouter.MODE_WIRELESS_ADB_SETTINGS),
                "WIRELESS_ADB_SETTINGS must be recognized as wireless ADB mode");
        assertTrue(!LaunchRouter.isCameraMode(LaunchRouter.MODE_WIRELESS_ADB_TOGGLE),
                "WIRELESS_ADB_TOGGLE must not be treated as camera mode");
        assertTrue("无线 ADB 开关".equals(LaunchRouter.modeDisplayLabel(LaunchRouter.MODE_WIRELESS_ADB_TOGGLE)),
                "toggle label mismatch");
        assertTrue("无线调试页面".equals(LaunchRouter.modeDisplayLabel(LaunchRouter.MODE_WIRELESS_ADB_SETTINGS)),
                "settings label mismatch");

        LaunchRouter.LaunchSpec toggleUnlocked = LaunchRouter.resolve(
                LaunchRouter.MODE_WIRELESS_ADB_TOGGLE, false, true);
        assertTrue(toggleUnlocked.isWirelessAdbToggle && !toggleUnlocked.isCustomApp
                && !toggleUnlocked.requiresUnlock, "Unlocked wireless ADB toggle spec mismatch");

        LaunchRouter.LaunchSpec toggleLocked = LaunchRouter.resolve(
                LaunchRouter.MODE_WIRELESS_ADB_TOGGLE, true, true);
        assertTrue(toggleLocked.isWirelessAdbToggle && toggleLocked.requiresUnlock,
                "Locked wireless ADB toggle must require unlock even when secure camera is enabled");

        LaunchRouter.LaunchSpec settingsLocked = LaunchRouter.resolve(
                LaunchRouter.MODE_WIRELESS_ADB_SETTINGS, true, true);
        assertTrue(settingsLocked.isWirelessAdbSettings
                && LaunchRouter.PKG_SETTINGS.equals(settingsLocked.targetPackage)
                && settingsLocked.requiresUnlock,
                "Locked wireless ADB settings must require unlock and target com.android.settings");
        sPassed++;
    }

    private static void testCustomAppMode() {
        LaunchRouter.LaunchSpec unlockedApp = LaunchRouter.resolve(
                LaunchRouter.MODE_APP, "com.example.demo", false, true);
        assertTrue(unlockedApp.isCustomApp && "com.example.demo".equals(unlockedApp.targetPackage)
                        && !unlockedApp.requiresUnlock,
                "Unlocked APP mode should launch custom package directly");

        LaunchRouter.LaunchSpec lockedApp = LaunchRouter.resolve(
                LaunchRouter.MODE_APP, "com.example.demo", true, true);
        assertTrue(lockedApp.isCustomApp && lockedApp.requiresUnlock,
                "Locked APP mode must require unlock before launching arbitrary app");

        LaunchRouter.LaunchSpec emptyApp = LaunchRouter.resolve(
                LaunchRouter.MODE_APP, "", false, true);
        assertTrue(!emptyApp.isCustomApp && LaunchRouter.ACTION_STILL.equals(emptyApp.action),
                "Empty custom pkg must safely fall back to STILL camera");
        sPassed++;
    }

    private static void testUnknownModeFallback() {
        assertTrue(LaunchRouter.MODE_STILL.equals(LaunchRouter.normalizeMode("invalid_mode")),
                "Unknown mode must safely normalize to STILL");
        assertTrue("拍照".equals(LaunchRouter.modeDisplayLabel(null)),
                "Null mode label should default to 拍照");
        assertTrue("快捷启动".equals(LaunchRouter.modeDisplayLabel(LaunchRouter.MODE_APP)),
                "APP mode label should be 快捷启动");
        sPassed++;
    }
}
