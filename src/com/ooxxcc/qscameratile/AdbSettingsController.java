package com.ooxxcc.qscameratile;

import android.Manifest;
import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.provider.Settings;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * 真实系统 ADB / 无线调试 / 开发者选项读写控制器。
 *
 * <p>优先使用标准 {@code WRITE_SECURE_SETTINGS} 权限直接调用 {@link Settings.Global#putInt}（免 Root、毫秒级生效），
 * 未授权时若设备有 {@code su} 则回落到 {@code settings put global}。不做任何伪装或 Hook。</p>
 */
public final class AdbSettingsController {

    public static final String KEY_ADB_ENABLED = "adb_enabled";
    public static final String KEY_ADB_WIFI_ENABLED = "adb_wifi_enabled";
    public static final String KEY_DEV_SETTINGS_ENABLED = "development_settings_enabled";

    private static final String PREF_ADB = "qs_adb_toggle_state";
    private static final String KEY_HAS_SNAP = "has_snap";
    private static final String KEY_SNAP_ADB = "snap_adb";
    private static final String KEY_SNAP_WIFI = "snap_wifi";
    private static final String KEY_SNAP_DEV = "snap_dev";

    public static final class State {
        public final boolean adbEnabled;
        public final boolean adbWifiEnabled;
        public final boolean devSettingsEnabled;

        public State(boolean adbEnabled, boolean adbWifiEnabled, boolean devSettingsEnabled) {
            this.adbEnabled = adbEnabled;
            this.adbWifiEnabled = adbWifiEnabled;
            this.devSettingsEnabled = devSettingsEnabled;
        }

        public boolean anyEnabled() {
            return adbEnabled || adbWifiEnabled || devSettingsEnabled;
        }

        public String summary() {
            if (!anyEnabled()) {
                return "已全部关闭";
            }
            StringBuilder sb = new StringBuilder();
            if (adbEnabled) sb.append("USB 调试");
            if (adbWifiEnabled) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append("无线调试");
            }
            if (devSettingsEnabled) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append("开发者选项");
            }
            return sb.toString();
        }

        public String shortSubtitle() {
            if (!anyEnabled()) return "已关闭";
            if (adbEnabled && adbWifiEnabled) return "USB · 无线";
            if (adbEnabled) return "USB 调试开";
            if (adbWifiEnabled) return "无线调试开";
            return "开发者选项开";
        }
    }

    public static final class ToggleResult {
        public final boolean success;
        public final boolean nowEnabled;
        public final String message;
        public final boolean needsPermission;

        public ToggleResult(boolean success, boolean nowEnabled, String message, boolean needsPermission) {
            this.success = success;
            this.nowEnabled = nowEnabled;
            this.message = message;
            this.needsPermission = needsPermission;
        }
    }

    private AdbSettingsController() {
    }

    public static boolean hasWriteSecureSettings(Context ctx) {
        if (ctx == null) return false;
        return ctx.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static State readState(Context ctx) {
        ContentResolver cr = ctx.getContentResolver();
        boolean adb = Settings.Global.getInt(cr, KEY_ADB_ENABLED, 0) != 0;
        boolean wifi = Settings.Global.getInt(cr, KEY_ADB_WIFI_ENABLED, 0) != 0;
        boolean dev = Settings.Global.getInt(cr, KEY_DEV_SETTINGS_ENABLED, 0) != 0;
        return new State(adb, wifi, dev);
    }

    /** 切换状态：只要三项中有任意一项开启即全部关闭；若全部已关闭则恢复上次快照（默认开 USB 调试 + 开发者选项）。 */
    public static ToggleResult toggle(Context ctx) {
        State cur = readState(ctx);
        if (cur.anyEnabled()) {
            return disableAll(ctx);
        }
        return restoreAll(ctx);
    }

    /** 独立切换无线调试（adb_wifi_enabled）：开启时自动确保开发者选项已打开，关闭时不影响 USB 调试。 */
    public static ToggleResult toggleWirelessAdb(Context ctx) {
        State cur = readState(ctx);
        boolean targetOn = !cur.adbWifiEnabled;
        boolean ok = writeWirelessOnly(ctx, targetOn);
        State after = readState(ctx);
        if (ok && after.adbWifiEnabled == targetOn) {
            return new ToggleResult(true, targetOn,
                    targetOn ? "已开启无线 ADB 调试" : "已关闭无线 ADB 调试", false);
        }
        if (!hasWriteSecureSettings(ctx)) {
            return new ToggleResult(false, after.adbWifiEnabled,
                    "缺少 WRITE_SECURE_SETTINGS 权限，已跳转无线调试设置页", true);
        }
        return new ToggleResult(false, after.adbWifiEnabled,
                (targetOn ? "开启" : "关闭") + "无线 ADB 失败（请确认已连 Wi-Fi）", false);
    }

    private static boolean writeWirelessOnly(Context ctx, boolean enable) {
        ContentResolver cr = ctx.getContentResolver();
        try {
            if (enable) {
                Settings.Global.putInt(cr, KEY_DEV_SETTINGS_ENABLED, 1);
                Settings.Global.putInt(cr, KEY_ADB_WIFI_ENABLED, 1);
            } else {
                Settings.Global.putInt(cr, KEY_ADB_WIFI_ENABLED, 0);
            }
            return true;
        } catch (SecurityException se) {
            return writeWirelessOnlyViaSu(enable);
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean writeWirelessOnlyViaSu(boolean enable) {
        String cmd = enable
                ? ("settings put global " + KEY_DEV_SETTINGS_ENABLED + " 1 && settings put global "
                        + KEY_ADB_WIFI_ENABLED + " 1")
                : ("settings put global " + KEY_ADB_WIFI_ENABLED + " 0");
        Process p = null;
        try {
            p = Runtime.getRuntime().exec("su");
            OutputStream os = p.getOutputStream();
            os.write((cmd + "\nexit\n").getBytes(StandardCharsets.UTF_8));
            os.flush();
            os.close();
            if (!p.waitFor(5, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                return false;
            }
            return p.exitValue() == 0;
        } catch (Throwable t) {
            if (p != null) {
                try { p.destroyForcibly(); } catch (Throwable ignored) { }
            }
            return false;
        }
    }

    /** 真实关闭无线调试、USB 调试与开发者选项，并在关闭前保存原状态快照。 */
    public static ToggleResult disableAll(Context ctx) {
        State cur = readState(ctx);
        if (cur.anyEnabled()) {
            saveSnapshotIfAbsent(ctx, cur);
        }
        boolean ok = writeAll(ctx, false, false, false);
        State after = readState(ctx);
        if (ok && !after.anyEnabled()) {
            return new ToggleResult(true, false, "已真实关闭 ADB 与开发者选项", false);
        }
        if (!hasWriteSecureSettings(ctx)) {
            return new ToggleResult(false, after.anyEnabled(),
                    "缺少 WRITE_SECURE_SETTINGS 权限，请授权或在设置中关闭", true);
        }
        return new ToggleResult(false, after.anyEnabled(),
                "关闭失败，当前仍开启：" + after.summary(), false);
    }

    /** 恢复快照中的开发者选项与调试开关（先开开发者选项，再开 USB/无线调试）。 */
    public static ToggleResult restoreAll(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREF_ADB, Context.MODE_PRIVATE);
        boolean targetDev = true;
        boolean targetAdb = true;
        boolean targetWifi = false;
        if (sp.getBoolean(KEY_HAS_SNAP, false)) {
            targetDev = sp.getBoolean(KEY_SNAP_DEV, true);
            targetAdb = sp.getBoolean(KEY_SNAP_ADB, true);
            targetWifi = sp.getBoolean(KEY_SNAP_WIFI, false);
            if (!targetDev && !targetAdb && !targetWifi) {
                targetDev = true;
                targetAdb = true;
            }
        }
        boolean ok = writeAll(ctx, targetDev, targetAdb, targetWifi);
        State after = readState(ctx);
        if (ok && after.anyEnabled()) {
            sp.edit().putBoolean(KEY_HAS_SNAP, false).apply();
            return new ToggleResult(true, true, "已恢复：" + after.summary(), false);
        }
        if (!hasWriteSecureSettings(ctx)) {
            return new ToggleResult(false, after.anyEnabled(),
                    "缺少 WRITE_SECURE_SETTINGS 权限，请授权或手动打开", true);
        }
        return new ToggleResult(false, after.anyEnabled(),
                "恢复失败，当前状态：" + after.summary(), false);
    }

    private static void saveSnapshotIfAbsent(Context ctx, State cur) {
        SharedPreferences sp = ctx.getSharedPreferences(PREF_ADB, Context.MODE_PRIVATE);
        if (sp.getBoolean(KEY_HAS_SNAP, false)) return;
        sp.edit()
                .putBoolean(KEY_HAS_SNAP, true)
                .putBoolean(KEY_SNAP_ADB, cur.adbEnabled)
                .putBoolean(KEY_SNAP_WIFI, cur.adbWifiEnabled)
                .putBoolean(KEY_SNAP_DEV, cur.devSettingsEnabled)
                .apply();
    }

    private static boolean writeAll(Context ctx, boolean dev, boolean adb, boolean wifi) {
        ContentResolver cr = ctx.getContentResolver();
        try {
            if (dev || adb || wifi) {
                // 恢复时先开开发者选项，再开 USB/无线调试，确保 AdbService 正常拉起 adbd
                Settings.Global.putInt(cr, KEY_DEV_SETTINGS_ENABLED, dev ? 1 : 0);
                Settings.Global.putInt(cr, KEY_ADB_ENABLED, adb ? 1 : 0);
                Settings.Global.putInt(cr, KEY_ADB_WIFI_ENABLED, wifi ? 1 : 0);
            } else {
                // 关闭时先停无线与 USB 调试，再关开发者选项
                Settings.Global.putInt(cr, KEY_ADB_WIFI_ENABLED, 0);
                Settings.Global.putInt(cr, KEY_ADB_ENABLED, 0);
                Settings.Global.putInt(cr, KEY_DEV_SETTINGS_ENABLED, 0);
            }
            return true;
        } catch (SecurityException se) {
            return writeAllViaSu(dev, adb, wifi);
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean writeAllViaSu(boolean dev, boolean adb, boolean wifi) {
        String cmd;
        if (dev || adb || wifi) {
            cmd = "settings put global " + KEY_DEV_SETTINGS_ENABLED + " " + (dev ? 1 : 0) + " && "
                    + "settings put global " + KEY_ADB_ENABLED + " " + (adb ? 1 : 0) + " && "
                    + "settings put global " + KEY_ADB_WIFI_ENABLED + " " + (wifi ? 1 : 0);
        } else {
            cmd = "settings put global " + KEY_ADB_WIFI_ENABLED + " 0 && "
                    + "settings put global " + KEY_ADB_ENABLED + " 0 && "
                    + "settings put global " + KEY_DEV_SETTINGS_ENABLED + " 0";
        }
        Process p = null;
        try {
            p = Runtime.getRuntime().exec("su");
            OutputStream os = p.getOutputStream();
            os.write((cmd + "\nexit\n").getBytes(StandardCharsets.UTF_8));
            os.flush();
            os.close();
            if (!p.waitFor(5, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                return false;
            }
            return p.exitValue() == 0;
        } catch (Throwable t) {
            if (p != null) {
                try { p.destroyForcibly(); } catch (Throwable ignored) { }
            }
            return false;
        }
    }
}
