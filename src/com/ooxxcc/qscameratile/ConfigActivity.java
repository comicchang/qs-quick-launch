package com.ooxxcc.qscameratile;

import android.app.Activity;
import android.app.Dialog;
import android.app.StatusBarManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Bundle;
import android.service.quicksettings.TileService;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

import com.ooxxcc.evaui.EvaUi;

/**
 * 控制中心快捷启动配置页（深色圆角卡片风格）：
 * - 管理 6 个独立控制中心快捷按钮槽位（槽位 1 默认预置为相机，槽位 2~6 绑定应用后按需启用）。
 * - 响应桌面启动与控制中心长按磁贴（ACTION_QS_TILE_PREFERENCES）。
 */
public class ConfigActivity extends Activity {

    private EvaUi ui;
    private LinearLayout mSlotsContainer;
    private Switch mSecureSwitch;
    private TextView mAdbStatusText;
    private TextView mAdbPermChip;
    private TextView mAdbToggleBtn;
    private TextView mAdbHintText;
    private List<AppOption> mCachedApps;
    private String mAppLoadError;

    private static final class AppOption {
        final String mode;
        final String pkg;
        final String label;
        final String labelLower;
        final String pkgLower;
        final Drawable icon;

        AppOption(String mode, String pkg, String label, Drawable icon) {
            this.mode = mode;
            this.pkg = pkg != null ? pkg : "";
            this.label = label != null ? label : "";
            this.labelLower = this.label.toLowerCase(Locale.ROOT);
            this.pkgLower = this.pkg.toLowerCase(Locale.ROOT);
            this.icon = icon;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ui = EvaUi.of(this);
        ui.applyWindow(this);
        buildUi();
        renderAdbCard();
        renderSlots();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // 每次返回页面清掉应用列表缓存并重绘槽位，及时反映应用安装/卸载变化
        mCachedApps = null;
        renderAdbCard();
        if (mSlotsContainer != null) {
            renderSlots();
        }
    }

    @Override
    protected void onDestroy() {
        mCachedApps = null;
        super.onDestroy();
    }

    private void buildUi() {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(ui.bg);
        outer.addView(ui.hazardBar(5));

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(ui.bg);
        page.setPadding(dp(14), dp(12), dp(14), dp(28));
        ui.resetSectionCounter();

        if (ui.isEva()) {
            LinearLayout telemetryRow = new LinearLayout(this);
            telemetryRow.setOrientation(LinearLayout.HORIZONTAL);
            telemetryRow.setGravity(Gravity.CENTER_VERTICAL);
            telemetryRow.addView(ui.mono("MAGI-06 // QS.LAUNCH", 10f, ui.accent, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView themeBtn = ui.chip(EvaUi.themeModeLabel(this), ui.surface, ui.text, ui.borderBright);
            themeBtn.setOnClickListener(v -> {
                EvaUi.cycleThemeMode(this);
                recreate();
            });
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.rightMargin = dp(6);
            telemetryRow.addView(themeBtn, tlp);

            telemetryRow.addView(ui.chip("NO-ROOT", ui.greenSoft, ui.green, ui.green));
            page.addView(telemetryRow, lpMatchWrap(0, dp(10)));

            LinearLayout header = new LinearLayout(this);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);
            View rail = new View(this);
            rail.setBackgroundColor(ui.accent);
            LinearLayout.LayoutParams railLp = new LinearLayout.LayoutParams(dp(3), dp(36));
            railLp.rightMargin = dp(10);
            header.addView(rail, railLp);

            LinearLayout titleBox = new LinearLayout(this);
            titleBox.setOrientation(LinearLayout.VERTICAL);
            TextView titleTv = makeText("QS.LAUNCH", 23, ui.text, true);
            if (Build.VERSION.SDK_INT >= 21) titleTv.setLetterSpacing(0.08f);
            titleBox.addView(titleTv);
            TextView sub = ui.mono("NERV TILE MATRIX // 锁屏安全相机 + 最多 6 个任意应用快捷磁贴", 10f, ui.muted, false);
            sub.setPadding(0, dp(2), 0, 0);
            titleBox.addView(sub);
            header.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            page.addView(header, lpMatchWrap(0, dp(10)));
            page.addView(ui.headerRule(), lpMatchWrap(0, dp(10)));
        } else {
            LinearLayout topBar = new LinearLayout(this);
            topBar.setOrientation(LinearLayout.HORIZONTAL);
            topBar.setGravity(Gravity.CENTER_VERTICAL);
            topBar.addView(makeText("快捷磁贴启动", 22, ui.text, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            topBar.addView(ui.chip("免 Root", ui.greenSoft, ui.green, ui.green));
            page.addView(topBar, lpMatchWrap(dp(4), dp(4)));

            page.addView(makeText("锁屏安全相机与最多 6 个控制中心快捷应用槽位", 12.5f, ui.muted, false),
                    lpMatchWrap(0, dp(12)));
        }

        // 3 步引导卡片
        LinearLayout guideCard = ui.card(ui.accent);
        guideCard.setPadding(dp(14), dp(10), dp(12), dp(10));
        guideCard.addView(ui.mono(ui.pick("BRIEFING // QUICK START", "使用说明"), ui.isEva() ? 9.5f : 12.5f, ui.accent, true));
        TextView guideBody = makeText(
                "3 步上手：1. 槽位 1 默认已配相机  2. 点槽位 2~6 选择任意应用后自动激活  3. 点「添加到控制中心」一键放入；长按磁贴可随时换绑。",
                11.5f, ui.muted, false);
        guideBody.setPadding(0, dp(4), 0, 0);
        guideCard.addView(guideBody);
        page.addView(guideCard, lpMatchWrap(0, dp(4)));

        // 分组：通用选项
        page.addView(ui.sectionHeader("通用选项", "POLICY"));
        LinearLayout optCard = ui.card();
        SharedPreferences prefs = getSharedPreferences(CameraTileService.PREF_NAME, Context.MODE_PRIVATE);
        mSecureSwitch = new Switch(this);
        mSecureSwitch.setChecked(prefs.getBoolean(CameraTileService.KEY_SECURE_LOCKSCREEN, true));
        mSecureSwitch.setOnCheckedChangeListener((b, isChecked) ->
                getSharedPreferences(CameraTileService.PREF_NAME, Context.MODE_PRIVATE)
                        .edit().putBoolean(CameraTileService.KEY_SECURE_LOCKSCREEN, isChecked).apply());
        optCard.addView(ui.switchRow("CAM", ui.accent,
                "锁屏下拉免解锁直接拍照",
                "仅对拍照/自拍/小米相机生效；录像与普通应用需先解锁", mSecureSwitch));
        page.addView(optCard, lpMatchWrap(0, dp(4)));

        // 分组：ADB 调试真实开关磁贴
        page.addView(ui.sectionHeader("系统调试开关磁贴", "ADB TOGGLE"));
        LinearLayout adbCard = makeCard();
        LinearLayout adbTop = new LinearLayout(this);
        adbTop.setOrientation(LinearLayout.HORIZONTAL);
        adbTop.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout adbInfo = new LinearLayout(this);
        adbInfo.setOrientation(LinearLayout.VERTICAL);
        adbInfo.addView(makeText("ADB 与开发者选项", 15, ui.text, true));
        mAdbStatusText = makeText("检测中…", 12, ui.muted, false);
        mAdbStatusText.setPadding(0, dp(2), 0, 0);
        adbInfo.addView(mAdbStatusText);
        adbTop.addView(adbInfo, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        mAdbPermChip = ui.chip("检测中", ui.surface, ui.muted, ui.border);
        adbTop.addView(mAdbPermChip);
        adbCard.addView(adbTop);

        mAdbHintText = makeText("", 11, ui.muted, false);
        mAdbHintText.setPadding(0, dp(8), 0, 0);
        adbCard.addView(mAdbHintText);

        LinearLayout adbBtnRow = new LinearLayout(this);
        adbBtnRow.setOrientation(LinearLayout.HORIZONTAL);
        mAdbToggleBtn = makeSmallButton("关闭 ADB", ui.accent, ui.textOnAccent);
        mAdbToggleBtn.setOnClickListener(v -> toggleAdbNow());
        LinearLayout.LayoutParams atLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        atLp.rightMargin = dp(8);
        adbBtnRow.addView(mAdbToggleBtn, atLp);

        TextView addAdbTileBtn = makeSmallButton("添加到控制中心", ui.surface, ui.text);
        addAdbTileBtn.setOnClickListener(v -> requestAddAdbTile());
        adbBtnRow.addView(addAdbTileBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        adbCard.addView(adbBtnRow, lpMatchWrap(dp(10), 0));
        page.addView(adbCard, lpMatchWrap(0, dp(4)));

        // 分组：6 个槽位
        page.addView(ui.sectionHeader("控制中心快捷槽位", "SLOTS 01-06"));
        LinearLayout slotsCard = makeCard();
        mSlotsContainer = new LinearLayout(this);
        mSlotsContainer.setOrientation(LinearLayout.VERTICAL);
        slotsCard.addView(mSlotsContainer);
        page.addView(slotsCard);

        // 界面风格（标准界面 ↔ EVA 主题切换）
        ui.addAppearanceSection(this, page);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(ui.bg);
        scroll.addView(page);
        outer.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        ui.applyEdgeToEdge(outer, scroll, false);
        setContentView(outer);
    }

    private void renderSlots() {
        mSlotsContainer.removeAllViews();
        SharedPreferences prefs = getSharedPreferences(CameraTileService.PREF_NAME, Context.MODE_PRIVATE);
        PackageManager pm = getPackageManager();

        for (int slot = 1; slot <= CameraTileService.MAX_SLOTS; slot++) {
            final int slotIndex = slot;
            boolean configured = CameraTileService.isSlotConfigured(prefs, slot);
            String mode = prefs.getString(CameraTileService.keyMode(slot), slot == 1 ? LaunchRouter.MODE_STILL : "");
            String pkg = prefs.getString(CameraTileService.keyPkg(slot), "");
            String label = CameraTileService.getSlotLabel(prefs, slot);

            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setPadding(dp(12), dp(12), dp(12), dp(12));
            item.setBackground(rounded(ui.surface, 0, 14));

            // 第一行：图标 + 标题/说明 + 状态标签
            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            ImageView iconView = new ImageView(this);
            iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            Drawable appDrawable = null;
            if (configured && LaunchRouter.MODE_APP.equals(mode) && !TextUtils.isEmpty(pkg)) {
                try {
                    appDrawable = pm.getApplicationIcon(pkg);
                } catch (Throwable ignored) {
                }
            }
            if (appDrawable != null) {
                iconView.setImageDrawable(appDrawable);
            } else {
                iconView.setImageResource(LaunchRouter.isCameraMode(mode) && configured
                        ? R.drawable.ic_qs_camera
                        : R.drawable.ic_qs_app);
            }
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(34), dp(34));
            ilp.rightMargin = dp(10);
            top.addView(iconView, ilp);

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.addView(makeText("槽位 " + slot + " · " + label, 15, ui.text, true));
            boolean appMissing = configured && LaunchRouter.MODE_APP.equals(mode)
                    && (TextUtils.isEmpty(pkg) || pm.getLaunchIntentForPackage(pkg) == null);
            String detail;
            if (!configured) {
                detail = "未绑定（已隐藏，不会出现在控制中心列表）";
            } else if (appMissing) {
                detail = "目标应用已卸载或不可启动：" + pkg;
            } else if (LaunchRouter.MODE_APP.equals(mode)) {
                detail = "启动应用：" + pkg;
            } else {
                detail = "相机模式：" + LaunchRouter.modeDisplayLabel(mode);
            }
            TextView detailTv = makeText(detail, 11, appMissing ? ui.amber : ui.muted, false);
            detailTv.setPadding(0, dp(2), 0, 0);
            info.addView(detailTv);
            top.addView(info, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView stateChip = ui.chip(
                    !configured ? ui.pick("OFF", "未绑定") : (appMissing ? ui.pick("MISSING", "缺失") : ui.pick("ACTIVE", "已启用")),
                    !configured ? ui.card : (appMissing ? ui.redSoft : ui.greenSoft),
                    !configured ? ui.muted : (appMissing ? ui.red : ui.green),
                    !configured ? ui.border : (appMissing ? ui.red : ui.green));
            top.addView(stateChip);
            item.addView(top, lpMatchWrap(0, dp(10)));

            // 第二行：操作按钮
            LinearLayout btns = new LinearLayout(this);
            btns.setOrientation(LinearLayout.HORIZONTAL);

            TextView pickBtn = makeSmallButton(configured ? "更换绑定" : "选择目标",
                    configured ? ui.card : ui.accent,
                    configured ? ui.text : ui.textOnAccent);
            pickBtn.setOnClickListener(v -> showPickerDialog(slotIndex));
            LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            b1.rightMargin = dp(6);
            btns.addView(pickBtn, b1);

            if (configured) {
                TextView addBtn = makeSmallButton("添加到控制中心", ui.accent, ui.textOnAccent);
                addBtn.setOnClickListener(v -> requestAddTileForSlot(slotIndex));
                LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.2f);
                b2.rightMargin = dp(6);
                btns.addView(addBtn, b2);

                TextView testBtn = makeSmallButton("测试", ui.card, ui.text);
                testBtn.setOnClickListener(v -> testLaunchSlot(slotIndex));
                LinearLayout.LayoutParams b3 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.65f);
                if (slotIndex > 1) b3.rightMargin = dp(6);
                btns.addView(testBtn, b3);

                if (slotIndex > 1) {
                    TextView clearBtn = makeSmallButton("清空", ui.card, ui.muted);
                    clearBtn.setOnClickListener(v -> clearSlot(slotIndex));
                    LinearLayout.LayoutParams b4 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.65f);
                    btns.addView(clearBtn, b4);
                }
            }
            item.addView(btns);

            mSlotsContainer.addView(item, lpMatchWrap(0, slot < CameraTileService.MAX_SLOTS ? dp(10) : 0));
        }
    }

    private void showPickerDialog(final int slot) {
        final Dialog dialog = new Dialog(this);
        Window w = dialog.getWindow();
        if (w != null) {
            w.requestFeature(Window.FEATURE_NO_TITLE);
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(ui.chamfer(ui.card, ui.borderBright, ui.p.cutDp, true, 0));
        box.addView(ui.hazardBar(4));

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(dp(16), dp(12), dp(16), dp(14));
        if (ui.isEva()) {
            inner.addView(ui.mono("SLOT 0" + slot + " // BIND TARGET", 10f, ui.accent, true));
        }
        inner.addView(makeText("为槽位 " + slot + " 选择快捷目标", 16, ui.text, true), lpMatchWrap(dp(3), dp(10)));
        box.addView(inner);
        box = inner;

        EditText search = new EditText(this);
        search.setHint("搜索已安装应用名称或包名…");
        search.setHintTextColor(ui.muted);
        search.setTextColor(ui.text);
        search.setTextSize(14);
        search.setSingleLine(true);
        search.setPadding(dp(12), dp(9), dp(12), dp(9));
        search.setBackground(rounded(ui.surface, 0, 10));
        box.addView(search, lpMatchWrap(0, dp(10)));

        final LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);

        final List<AppOption> allOptions = buildPickerOptions();
        if (!TextUtils.isEmpty(mAppLoadError)) {
            TextView errTv = makeText("读取已安装应用失败：" + mAppLoadError + "（点此重试）", 12, ui.amber, false);
            errTv.setPadding(dp(10), dp(8), dp(10), dp(8));
            errTv.setBackground(rounded(ui.surface, 0, 10));
            errTv.setOnClickListener(v -> {
                mCachedApps = null;
                dialog.dismiss();
                showPickerDialog(slot);
            });
            box.addView(errTv, lpMatchWrap(0, dp(8)));
        }
        final List<View> optionViews = new ArrayList<>(allOptions.size());
        for (final AppOption opt : allOptions) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(9), dp(10), dp(9));
            row.setBackground(rounded(ui.surface, 0, 10));

            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if (opt.icon != null) {
                iv.setImageDrawable(opt.icon);
            } else {
                iv.setImageResource(LaunchRouter.isCameraMode(opt.mode)
                        ? R.drawable.ic_qs_camera
                        : R.drawable.ic_qs_app);
            }
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(30), dp(30));
            ilp.rightMargin = dp(10);
            row.addView(iv, ilp);

            LinearLayout txt = new LinearLayout(this);
            txt.setOrientation(LinearLayout.VERTICAL);
            txt.addView(makeText(opt.label, 14, ui.text, true));
            String subText = LaunchRouter.MODE_APP.equals(opt.mode)
                    ? opt.pkg
                    : ("相机快捷模式 · " + LaunchRouter.modeDisplayLabel(opt.mode));
            txt.addView(makeText(subText, 11, ui.muted, false));
            row.addView(txt, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    bindSlot(slot, opt);
                    dialog.dismiss();
                }
            });
            listBox.addView(row, lpMatchWrap(0, dp(6)));
            optionViews.add(row);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.addView(listBox);
        box.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(360)));

        TextView closeBtn = makeSmallButton("取消", ui.surface, ui.muted);
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        box.addView(closeBtn, lpMatchWrap(dp(10), 0));

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String q = s == null ? "" : s.toString().trim().toLowerCase(Locale.ROOT);
                for (int i = 0; i < allOptions.size(); i++) {
                    AppOption o = allOptions.get(i);
                    boolean match = q.isEmpty() || o.labelLower.contains(q) || o.pkgLower.contains(q);
                    optionViews.get(i).setVisibility(match ? View.VISIBLE : View.GONE);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        dialog.setContentView((View) box.getParent());
        if (w != null) {
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(0.65f);
        }
        dialog.show();
    }

    private List<AppOption> buildPickerOptions() {
        List<AppOption> result = new ArrayList<>();
        // 顶部固定 4 个常用相机快捷动作
        result.add(new AppOption(LaunchRouter.MODE_STILL, "", "相机 · 默认拍照", null));
        result.add(new AppOption(LaunchRouter.MODE_VIDEO, "", "相机 · 直接录像", null));
        result.add(new AppOption(LaunchRouter.MODE_SELFIE, "", "相机 · 前置自拍", null));
        result.add(new AppOption(LaunchRouter.MODE_MIUI_DIRECT, LaunchRouter.PKG_MIUI_CAMERA, "相机 · 直达小米相机", null));

        if (mCachedApps == null) {
            mCachedApps = loadInstalledApps();
        }
        result.addAll(mCachedApps);
        return result;
    }

    private List<AppOption> loadInstalledApps() {
        mAppLoadError = null;
        PackageManager pm = getPackageManager();
        Map<String, AppOption> map = new LinkedHashMap<>();
        try {
            Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> list = pm.queryIntentActivities(query, 0);
            if (list != null) {
                for (ResolveInfo ri : list) {
                    if (ri.activityInfo == null || ri.activityInfo.packageName == null) continue;
                    String pkg = ri.activityInfo.packageName;
                    if (getPackageName().equals(pkg) || map.containsKey(pkg)) continue;
                    CharSequence cs = ri.loadLabel(pm);
                    String label = TextUtils.isEmpty(cs) ? pkg : cs.toString();
                    Drawable icon = null;
                    try {
                        icon = ri.loadIcon(pm);
                    } catch (Throwable ignored) {
                    }
                    map.put(pkg, new AppOption(LaunchRouter.MODE_APP, pkg, label, icon));
                }
            }
        } catch (Throwable t) {
            mAppLoadError = t.getClass().getSimpleName();
        }
        List<AppOption> out = new ArrayList<>(map.values());
        final Collator collator = Collator.getInstance();
        Collections.sort(out, new Comparator<AppOption>() {
            @Override
            public int compare(AppOption a, AppOption b) {
                int c = collator.compare(a.label, b.label);
                return c != 0 ? c : a.pkg.compareTo(b.pkg);
            }
        });
        return out;
    }

    private void bindSlot(int slot, AppOption opt) {
        String tileLabel = LaunchRouter.isCameraMode(opt.mode)
                ? CameraTileService.defaultCameraLabel(opt.mode, slot)
                : opt.label;
        getSharedPreferences(CameraTileService.PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(CameraTileService.keyMode(slot), opt.mode)
                .putString(CameraTileService.keyPkg(slot), opt.pkg)
                .putString(CameraTileService.keyLabel(slot), tileLabel)
                .apply();
        setTileComponentEnabled(slot, true);
        requestTileRefresh(slot);
        renderSlots();
        Toast.makeText(this, "槽位 " + slot + " 已绑定：" + tileLabel + "，可点击「添加到控制中心」", Toast.LENGTH_SHORT).show();
    }

    private void clearSlot(int slot) {
        if (slot <= 1) return;
        getSharedPreferences(CameraTileService.PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(CameraTileService.keyMode(slot))
                .remove(CameraTileService.keyPkg(slot))
                .remove(CameraTileService.keyLabel(slot))
                .apply();
        setTileComponentEnabled(slot, false);
        renderSlots();
        Toast.makeText(this, "槽位 " + slot + " 已清空并隐藏", Toast.LENGTH_SHORT).show();
    }

    private void setTileComponentEnabled(int slot, boolean enabled) {
        try {
            ComponentName cn = new ComponentName(this, CameraTileService.serviceClassForSlot(slot));
            getPackageManager().setComponentEnabledSetting(
                    cn,
                    enabled ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                            : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP);
        } catch (Throwable ignored) {
        }
    }

    private void requestTileRefresh(int slot) {
        try {
            TileService.requestListeningState(this, new ComponentName(this, CameraTileService.serviceClassForSlot(slot)));
        } catch (Throwable ignored) {
        }
    }

    private void testLaunchSlot(int slot) {
        SharedPreferences prefs = getSharedPreferences(CameraTileService.PREF_NAME, Context.MODE_PRIVATE);
        String mode = prefs.getString(CameraTileService.keyMode(slot), LaunchRouter.MODE_STILL);
        String pkg = prefs.getString(CameraTileService.keyPkg(slot), "");
        LaunchRouter.LaunchSpec spec = LaunchRouter.resolve(mode, pkg, false, true);
        try {
            Intent i = CameraTileService.buildLaunchIntent(this, spec);
            if (i != null) {
                startActivity(i);
            } else {
                Toast.makeText(this, "无法找到目标应用", Toast.LENGTH_SHORT).show();
            }
        } catch (Throwable t) {
            Toast.makeText(this, "拉起失败: " + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void requestAddTileForSlot(int slot) {
        SharedPreferences prefs = getSharedPreferences(CameraTileService.PREF_NAME, Context.MODE_PRIVATE);
        String mode = prefs.getString(CameraTileService.keyMode(slot), LaunchRouter.MODE_STILL);
        final String label = CameraTileService.getSlotLabel(prefs, slot);
        int iconRes = LaunchRouter.isCameraMode(mode) ? R.drawable.ic_qs_camera : R.drawable.ic_qs_app;
        requestAddTileService(new ComponentName(this, CameraTileService.serviceClassForSlot(slot)), label, iconRes);
    }

    private void requestAddAdbTile() {
        requestAddTileService(new ComponentName(this, AdbToggleTileService.class), "ADB 调试", R.drawable.ic_qs_adb);
    }

    private void renderAdbCard() {
        if (mAdbStatusText == null) return;
        AdbSettingsController.State st = AdbSettingsController.readState(this);
        boolean granted = AdbSettingsController.hasWriteSecureSettings(this);
        boolean anyOn = st.anyEnabled();
        mAdbStatusText.setText("当前状态：" + st.summary());
        mAdbStatusText.setTextColor(anyOn ? ui.yellow : ui.green);

        mAdbPermChip.setText(granted ? "已授权" : "需授权");
        mAdbPermChip.setTextColor(granted ? ui.green : ui.yellow);
        mAdbPermChip.setBackground(ui.chamfer(granted ? ui.greenSoft : ui.yellowSoft,
                granted ? ui.green : ui.yellow, ui.p.cutDp));

        if (anyOn) {
            mAdbToggleBtn.setText("真实关闭 ADB");
            mAdbToggleBtn.setBackground(rounded(ui.accent, 0, 10));
            mAdbToggleBtn.setTextColor(ui.textOnAccent);
        } else {
            mAdbToggleBtn.setText("恢复 ADB 开关");
            mAdbToggleBtn.setBackground(rounded(ui.greenSoft, ui.green, 10));
            mAdbToggleBtn.setTextColor(ui.green);
        }

        if (granted) {
            mAdbHintText.setText("点击磁贴可真实关闭 USB 调试、无线调试与开发者选项，再次点击自动恢复原快照。");
        } else {
            mAdbHintText.setText("免 Root 一次性授权：adb shell pm grant " + getPackageName()
                    + " android.permission.WRITE_SECURE_SETTINGS");
        }
    }

    private void toggleAdbNow() {
        mAdbToggleBtn.setEnabled(false);
        new Thread(() -> {
            AdbSettingsController.ToggleResult res = AdbSettingsController.toggle(getApplicationContext());
            try {
                TileService.requestListeningState(this, new ComponentName(this, AdbToggleTileService.class));
            } catch (Throwable ignored) {
            }
            runOnUiThread(() -> {
                mAdbToggleBtn.setEnabled(true);
                renderAdbCard();
                Toast.makeText(this, res.message, Toast.LENGTH_SHORT).show();
            });
        }, "qs-adb-ui-toggle").start();
    }

    private void requestAddTileService(ComponentName cn, final String label, int iconRes) {
        if (Build.VERSION.SDK_INT < 33) {
            Toast.makeText(this, "请下拉控制中心 -> 点编辑 -> 手动拖入「" + label + "」", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            StatusBarManager sbm = getSystemService(StatusBarManager.class);
            if (sbm == null) {
                Toast.makeText(this, "请在控制中心编辑页手动拖入「" + label + "」", Toast.LENGTH_LONG).show();
                return;
            }
            sbm.requestAddTileService(
                    cn,
                    label,
                    Icon.createWithResource(this, iconRes),
                    getMainExecutor(),
                    new Consumer<Integer>() {
                        @Override
                        public void accept(Integer code) {
                            if (code == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED) {
                                Toast.makeText(ConfigActivity.this, "已将「" + label + "」添加到控制中心！", Toast.LENGTH_SHORT).show();
                            } else if (code == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
                                Toast.makeText(ConfigActivity.this, "控制中心中已存在「" + label + "」", Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(ConfigActivity.this, "未添加（也可在控制中心编辑页手动拖入）", Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
        } catch (Throwable t) {
            Toast.makeText(this, "请求弹窗失败，请在控制中心编辑页手动添加", Toast.LENGTH_LONG).show();
        }
    }

    private LinearLayout makeCard() {
        LinearLayout card = ui.card();
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        return card;
    }

    private TextView makeSmallButton(String label, int bgColor, int fgColor) {
        TextView tv = makeText(label, 12, fgColor, true);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(8), dp(9), dp(8), dp(9));
        tv.setBackground(rounded(bgColor, 0, 10));
        return tv;
    }

    private TextView makeText(String text, float sp, int color, boolean bold) {
        return ui.text(text, sp, color, bold);
    }

    private Drawable rounded(int fill, int stroke, int radiusDp) {
        return ui.rounded(fill, stroke, radiusDp);
    }

    private LinearLayout.LayoutParams lpMatchWrap(int top, int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = top;
        lp.bottomMargin = bottom;
        return lp;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
