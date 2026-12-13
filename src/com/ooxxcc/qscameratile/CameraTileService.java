package com.ooxxcc.qscameratile;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.text.TextUtils;
import android.util.Log;
import android.widget.Toast;

/**
 * 多槽位控制中心快捷启动磁贴基类（槽位 1~6 共用）：
 * - 零 Root、零 Xposed，原生兼容 HyperOS 控制中心与 Android 14–17。
 * - 支持绑定相机（拍照/录像/自拍/小米相机，含锁屏免解锁安全直拍）或任意已安装应用。
 */
public class CameraTileService extends TileService {

    public static final String TAG = "QsQuickLaunch";
    public static final String PREF_NAME = "qs_camera_tile_cfg";
    public static final String KEY_SECURE_LOCKSCREEN = "secure_lockscreen";
    public static final int MAX_SLOTS = 6;

    protected int getSlotIndex() {
        return 1;
    }

    public static String keyMode(int slot) {
        return slot == 1 ? "launch_mode" : ("slot_" + slot + "_mode");
    }

    public static String keyPkg(int slot) {
        return "slot_" + slot + "_pkg";
    }

    public static String keyLabel(int slot) {
        return "slot_" + slot + "_label";
    }

    public static Class<? extends CameraTileService> serviceClassForSlot(int slot) {
        switch (slot) {
            case 2: return AppTile2Service.class;
            case 3: return AppTile3Service.class;
            case 4: return AppTile4Service.class;
            case 5: return AppTile5Service.class;
            case 6: return AppTile6Service.class;
            default: return CameraTileService.class;
        }
    }

    public static boolean isSlotConfigured(SharedPreferences prefs, int slot) {
        if (slot == 1) return true; // 槽位 1 默认预置为相机
        String mode = prefs.getString(keyMode(slot), "");
        if (TextUtils.isEmpty(mode)) return false;
        if (LaunchRouter.MODE_APP.equals(mode)) {
            return !TextUtils.isEmpty(prefs.getString(keyPkg(slot), ""));
        }
        return true;
    }

    public static String getSlotLabel(SharedPreferences prefs, int slot) {
        String custom = prefs.getString(keyLabel(slot), "");
        if (!TextUtils.isEmpty(custom)) return custom;
        String mode = prefs.getString(keyMode(slot), slot == 1 ? LaunchRouter.MODE_STILL : "");
        if (TextUtils.isEmpty(mode)) return "空槽位 " + slot;
        return defaultCameraLabel(mode, slot);
    }

    public static String defaultCameraLabel(String mode, int slot) {
        if (!LaunchRouter.isCameraMode(mode)) return "快捷应用 " + slot;
        String norm = LaunchRouter.normalizeMode(mode);
        if (LaunchRouter.MODE_MIUI_DIRECT.equals(norm)) return "小米相机";
        if (LaunchRouter.MODE_STILL.equals(norm)) return "相机";
        return "相机·" + LaunchRouter.modeDisplayLabel(norm);
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        syncTileState();
    }

    @Override
    public void onTileAdded() {
        super.onTileAdded();
        syncTileState();
    }

    @Override
    public void onClick() {
        super.onClick();
        int slot = getSlotIndex();
        SharedPreferences prefs = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        String defaultMode = slot == 1 ? LaunchRouter.MODE_STILL : "";
        String mode = prefs.getString(keyMode(slot), defaultMode);
        String pkg = prefs.getString(keyPkg(slot), "");
        boolean allowSecure = prefs.getBoolean(KEY_SECURE_LOCKSCREEN, true);

        if (TextUtils.isEmpty(mode)) {
            // 未绑定的空槽位：点击直接进入配置页绑定应用
            openConfigActivity();
            return;
        }

        final LaunchRouter.LaunchSpec spec = LaunchRouter.resolve(mode, pkg, isLocked(), allowSecure);
        Runnable launchAction = new Runnable() {
            @Override
            public void run() {
                launchTarget(spec);
            }
        };

        if (spec.requiresUnlock) {
            unlockAndRun(launchAction);
        } else {
            launchAction.run();
        }
    }

    private void syncTileState() {
        Tile tile = getQsTile();
        if (tile == null) return;
        int slot = getSlotIndex();
        SharedPreferences prefs = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        String mode = prefs.getString(keyMode(slot), slot == 1 ? LaunchRouter.MODE_STILL : "");
        String pkg = prefs.getString(keyPkg(slot), "");
        String label = getSlotLabel(prefs, slot);
        boolean isCam = TextUtils.isEmpty(mode) ? (slot == 1) : LaunchRouter.isCameraMode(mode);

        boolean targetMissing = false;
        if (LaunchRouter.MODE_APP.equals(mode)) {
            targetMissing = TextUtils.isEmpty(pkg)
                    || getPackageManager().getLaunchIntentForPackage(pkg) == null;
        }

        tile.setLabel(label);
        tile.setIcon(Icon.createWithResource(this, isCam ? R.drawable.ic_qs_camera : R.drawable.ic_qs_app));
        if (TextUtils.isEmpty(mode)) {
            tile.setSubtitle("点击绑定");
            tile.setState(Tile.STATE_UNAVAILABLE);
        } else if (targetMissing) {
            tile.setSubtitle("目标已卸载 · 请重绑");
            tile.setState(Tile.STATE_UNAVAILABLE);
        } else {
            tile.setSubtitle(LaunchRouter.modeDisplayLabel(mode));
            // 启动器型磁贴无开关态，保持 STATE_INACTIVE（仅视觉可点）
            tile.setState(Tile.STATE_INACTIVE);
        }
        tile.updateTile();
    }

    @SuppressWarnings("deprecation")
    private void openConfigActivity() {
        try {
            Intent i = new Intent(this, ConfigActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            collapseAndStart(i, getSlotIndex() * 10 + 1);
        } catch (Throwable t) {
            Log.e(TAG, "openConfigActivity failed", t);
        }
    }

    private void launchTarget(LaunchRouter.LaunchSpec spec) {
        try {
            Intent intent = buildLaunchIntent(this, spec);
            if (intent == null) {
                Toast.makeText(getApplicationContext(), "找不到目标应用，请长按磁贴重新绑定", Toast.LENGTH_SHORT).show();
                return;
            }
            collapseAndStart(intent, getSlotIndex());
        } catch (Throwable t) {
            Log.e(TAG, "launchTarget failed: " + t.getMessage(), t);
            Toast.makeText(getApplicationContext(), "无法启动目标应用: " + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    @SuppressWarnings("deprecation")
    private void collapseAndStart(Intent intent, int reqCode) {
        if (Build.VERSION.SDK_INT >= 34) {
            PendingIntent pi = PendingIntent.getActivity(
                    this,
                    reqCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            startActivityAndCollapse(pi);
        } else {
            startActivityAndCollapse(intent);
        }
    }

    public static Intent buildLaunchIntent(Context ctx, LaunchRouter.LaunchSpec spec) {
        if (spec.isCustomApp) {
            if (TextUtils.isEmpty(spec.targetPackage)) return null;
            Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(spec.targetPackage);
            if (launch == null) return null;
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            return launch;
        }
        Intent intent = new Intent(spec.action);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (!TextUtils.isEmpty(spec.targetPackage)) {
            intent.setPackage(spec.targetPackage);
            if (ctx.getPackageManager().resolveActivity(intent, 0) == null) {
                intent.setPackage(null);
            }
        }
        if (spec.frontCamera) {
            intent.putExtra("android.intent.extras.CAMERA_FACING", 1);
            intent.putExtra("android.intent.extras.LENS_FACING_FRONT", 1);
            intent.putExtra("android.intent.extra.USE_FRONT_CAMERA", true);
        }
        return intent;
    }
}
