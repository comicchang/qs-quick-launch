package com.ooxxcc.qscameratile;

import android.app.PendingIntent;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

/**
 * 控制中心「ADB 调试」真实开关磁贴：
 * - 亮起（ACTIVE）：USB 调试 / 无线调试 / 开发者选项至少有一项开启；
 * - 熄灭（INACTIVE）：三项均已真实关闭；
 * - 点击需先解锁，点击后真实关闭全部调试开关或恢复上次快照。
 */
public final class AdbToggleTileService extends TileService {

    private final Handler mMain = new Handler(Looper.getMainLooper());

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
        Runnable action = () -> new Thread(() -> {
            AdbSettingsController.ToggleResult res = AdbSettingsController.toggle(getApplicationContext());
            mMain.post(() -> {
                syncTileState();
                Toast.makeText(getApplicationContext(), res.message, Toast.LENGTH_SHORT).show();
                if (!res.success && res.needsPermission) {
                    openDeveloperSettingsFallback();
                }
            });
        }, "qs-adb-toggle").start();

        if (isLocked()) {
            unlockAndRun(action);
        } else {
            action.run();
        }
    }

    private void syncTileState() {
        Tile tile = getQsTile();
        if (tile == null) return;
        AdbSettingsController.State st = AdbSettingsController.readState(getApplicationContext());
        tile.setLabel("ADB 调试");
        tile.setIcon(Icon.createWithResource(this, R.drawable.ic_qs_adb));
        tile.setSubtitle(st.shortSubtitle());
        tile.setState(st.anyEnabled() ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.updateTile();
    }

    @SuppressWarnings("deprecation")
    private void openDeveloperSettingsFallback() {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (Build.VERSION.SDK_INT >= 34) {
                PendingIntent pi = PendingIntent.getActivity(
                        this,
                        91,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                startActivityAndCollapse(pi);
            } else {
                startActivityAndCollapse(intent);
            }
        } catch (Throwable ignored) {
        }
    }
}
