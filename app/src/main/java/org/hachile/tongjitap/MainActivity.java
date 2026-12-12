package org.hachile.tongjitap;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.net.Uri;
import android.view.Gravity;
import java.util.List;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.*;
import java.util.ArrayList;
import java.util.Collections;

@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
public final class MainActivity extends androidx.activity.ComponentActivity {
    static final String QQ_GROUP = "934139029";
    static final String PROJECT_URL = "https://github.com/GPDdev/TongjiTap";
    private Store store;
    private Store.Draft draft;
    private TextView permission;
    private WifiTimerPage wifiTimer;
    private boolean historyOpen;
    private BlueUi.Row checkRow;
    private LinearLayout editor;
    private boolean consentShowing;
    private ScreenshotImport screenshotImport;
    private AppPreferences preferences;
    private StridePage stride;
    private int selectedTab;
    private GuidedTutorial tutorial;
    private UpdateChecker updater;
    private boolean promptShowing, updatePresented;
    private String pendingVersion;
    private final androidx.activity.OnBackPressedCallback tutorialBack = new androidx.activity.OnBackPressedCallback(false) {
        @Override public void handleOnBackPressed() { exitTutorial(); }
    };
    private Bundle restoredState;
    private boolean resumed;
    private final ArrayList<Button> unavailableMoves = new ArrayList<>();
    private final Runnable stateObserver = this::refreshStatus;
    private final Runnable configObserver = this::render;

    @Override protected void attachBaseContext(android.content.Context base) { super.attachBaseContext(AppPreferences.wrap(base)); }
    @Override public void onCreate(Bundle state) {
        setTheme(R.style.AppTheme); super.onCreate(state); L.init(this); Ui.apply(this); store = new Store(this);
        preferences = new AppPreferences(this); restoredState = state;
        wifiTimer = new WifiTimerPage(this);
        getOnBackPressedDispatcher().addCallback(this, tutorialBack);
        if (state == null) preferences.launch();
        selectedTab = state == null ? getIntent().getIntExtra("tab", 0) : state.getInt("tab", 0);
        selectedTab = Tabs.restore(selectedTab);
        if (Intent.ACTION_SEND.equals(getIntent().getAction())) selectedTab = Tabs.STRIDE;
        updater = new UpdateChecker();
        updatePresented = state != null && state.getBoolean("updatePresented");
        if (state != null && state.getBoolean("guide.open")) renderTutorial();
        screenshotImport = new ScreenshotImport(this, store, this::editable, this::render, state);
        render();
    }
    @Override public void onResume() {
        super.onResume(); resumed = true; TapService.stateObserver = stateObserver; TapService.configObserver = configObserver;
        render(); if (!store.accepted()) showConsent(); else { checkForUpdate(); maybePrompts(); }
    }
    @Override public void onPause() {
        resumed = false;
        if (tutorial != null) tutorial.pause();
        if (TapService.stateObserver == stateObserver) TapService.stateObserver = null;
        if (TapService.configObserver == configObserver) TapService.configObserver = null;
        super.onPause();
    }
    @Override public void onDestroy() {
        screenshotImport.close(); if (tutorial != null) tutorial.close(); if (updater != null) updater.close(); if (stride != null) stride.onDestroy(); super.onDestroy();
    }
    @Override protected void onStop() { if (stride != null) stride.onStop(); super.onStop(); }
    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state); screenshotImport.saveState(state); state.putInt("tab", selectedTab); state.putBoolean("guide.open", tutorial != null); state.putBoolean("updatePresented", updatePresented);
        if (tutorial != null) tutorial.save(state);
        if (stride != null) stride.onSaveInstanceState(state);
    }
    @Override public void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        screenshotImport.onResult(request, result, data);
        if (request == 100) { if (stride == null) stride = new StridePage(this, restoredState); stride.onActivityResult(request, result, data); }
    }

    private boolean busy() { return TapService.alive() != null && TapService.alive().isRunning(); }
    private boolean editable() {
        if (busy()) { toast(L.t("请先停止运行，再修改配置")); return false; }
        return true;
    }
    private void render() {
        tutorialBack.setEnabled(false);
        permission = null; editor = null; checkRow = null; unavailableMoves.clear();
        if (store.accepted() && (!preferences.tutorialDone() || tutorial != null)) { renderTutorial(); return; }
        LinearLayout shell = Ui.column(this); shell.setBackgroundColor(Ui.BG);
        FrameLayout content = new FrameLayout(this); shell.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        shell.addView(BlueUi.navigation(this, selectedTab, tab -> { selectedTab = tab; render(); }));
        installRoot(shell, BlueUi.tabLabel(selectedTab));
        if (selectedTab == Tabs.STRIDE && store.accepted()) {
            if (stride == null) stride = new StridePage(this, restoredState);
            if (stride.root.getParent() != null) ((android.view.ViewGroup) stride.root.getParent()).removeView(stride.root);
            content.addView(stride.root); stride.applyScreenFlag(); if (resumed) stride.onStart();
        } else {
            getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); LinearLayout page = Ui.column(this);
            int p = Ui.dp(this, 20);
            int inset = Math.max(p, (getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 620)) / 2);
            page.setPadding(inset, p, inset, p); scroll.setVerticalScrollBarEnabled(false); scroll.addView(page); content.addView(scroll);
            if (selectedTab == Tabs.RELAY) wifiTimer.render(page);
            else if (selectedTab == Tabs.MORE) morePage(page);
            else loopPage(page);
        }
    }
    private void installRoot(View root, String paneTitle) {
        setContentView(root);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()); view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            } else view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(), insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        }); root.requestApplyInsets();
        root.post(() -> {
            androidx.core.view.ViewCompat.setAccessibilityPaneTitle(root, paneTitle);
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                WindowInsetsController c = getWindow().getInsetsController();
                int flags = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                if (c != null) c.setSystemBarsAppearance(Ui.dark ? 0 : flags, flags);
            } else getWindow().getDecorView().setSystemUiVisibility(Ui.dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | (android.os.Build.VERSION.SDK_INT >= 27 ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));
        });
    }
    private void loopPage(LinearLayout page) {
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(Ui.title(this, L.t("连点器")), new LinearLayout.LayoutParams(0, -2, 1));
        TextView help = Ui.text(this, L.t("教程"), Ui.BLUE);
        help.setGravity(Gravity.CENTER);
        help.setMinHeight(Ui.dp(this, 48));
        help.setMinWidth(Ui.dp(this, 64));
        help.setBackground(BlueUi.ripple(this, android.graphics.Color.TRANSPARENT, 14));
        help.setOnClickListener(v -> tutorialFor(Tabs.LOOP));
        header.addView(help);
        page.addView(header);
        Ui.gap(page, 16);
        ScreenInfo screen = ScreenInfo.read(this);
        try {
            draft = store.load(screen);
        } catch (IllegalStateException error) {
            draft = null;
            page.addView(Ui.text(this, error.getMessage(), Ui.MUTED));
            page.addView(Ui.button(this, "重设本地配置", false, v -> reset()));
            return;
        }
        page.addView(new TapSummary(this, draft));
        Ui.gap(page, 12);
        editor = Ui.column(this);
        page.addView(editor);
        LinearLayout configuration = BlueUi.group(this);
        TapTarget target = TapTarget.resolve(this, store.target());
        BlueUi.Row app = new BlueUi.Row(this, L.t("目标应用"), target == null ? L.t("选择应用") : target.label,
                this::chooseTarget, false, BlueUi.Mark.Kind.TARGET);
        app.value.setTextColor(Ui.BLUE);
        configuration.addView(app);
        BlueUi.divider(configuration);
        configuration.addView(new BlueUi.Row(this, L.t("循环次数"), String.valueOf(draft.loops),
                this::editLoops, false, BlueUi.Mark.Kind.REPEAT));
        BlueUi.divider(configuration);
        BlueUi.Row access = new BlueUi.Row(this, L.t("无障碍服务"), L.t("未开启"),
                this::permissions, false, BlueUi.Mark.Kind.SHIELD);
        permission = access.value;
        configuration.addView(access);
        editor.addView(configuration);
        Ui.gap(editor, 10);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(Ui.heading(this, L.t("点击步骤")), new LinearLayout.LayoutParams(0, -2, 1));
        if (!draft.steps.isEmpty()) {
            TextView clear = Ui.text(this, L.t("清空"), Ui.BLUE);
            clear.setMinWidth(Ui.dp(this, 56));
            clear.setMinHeight(Ui.dp(this, 48));
            clear.setGravity(Gravity.CENTER);
            clear.setOnClickListener(v -> reset());
            bar.addView(clear);
            TextView add = Ui.text(this, L.t("添加步骤"), Ui.BLUE);
            add.setMinHeight(Ui.dp(this, 48));
            add.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
            add.setGravity(Gravity.CENTER);
            add.setBackground(BlueUi.ripple(this, Ui.TONAL, 16));
            add.setOnClickListener(v -> addStep());
            bar.addView(add);
        }
        editor.addView(bar);
        Ui.gap(editor, 6);
        boolean matches = screen.matches(draft);
        if (!matches) {
            editor.addView(Ui.text(this, L.t("屏幕尺寸或方向已变化，请清空并重新取点。"), Ui.MUTED));
            if (draft.steps.isEmpty()) editor.addView(Ui.button(this, "清空并重设", false, v -> reset()));
        }
        if (draft.steps.isEmpty() && matches) {
            LinearLayout empty = BlueUi.group(this);
            int p = Ui.dp(this, 16);
            empty.setPadding(p, Ui.dp(this, 6), p, p);

            empty.addView(Ui.button(this, "从截图添加步骤", true, v -> screenshotImport.open(-1)));
            LinearLayout methods = new LinearLayout(this);
            methods.addView(Ui.button(this, "输入坐标", false, v -> editStep(-1)), Ui.actionParams(this));
            methods.addView(Ui.button(this, "悬浮窗选点", false, v -> openPanel(true)), Ui.actionParams(this));
            empty.addView(methods);
            editor.addView(empty);
        } else if (!draft.steps.isEmpty()) {
            LinearLayout steps = BlueUi.group(this);
            for (int i = 0; i < draft.steps.size(); i++) {
                if (i != 0) BlueUi.divider(steps);
                addStepCard(steps, i);
            }
            editor.addView(steps);
            Ui.gap(editor, 8);
            Button panel = Ui.button(this, "打开悬浮控制面板", true, v -> openPanel(false));
            if (!matches) unavailableMoves.add(panel);
            editor.addView(panel);
        }
        refreshStatus();
    }

    private void addStep() {
        Ui.dialog(this, "添加步骤").setItems(new String[]{"从截图添加步骤", "输入坐标", "悬浮窗选点"},
                (d, i) -> {
                    if (i == 0) screenshotImport.open(-1);
                    else if (i == 1) editStep(-1);
                    else openPanel(true);
                }).show();
    }

    private void chooseTarget() {
        if (!editable()) return;
        List<TapTarget> apps = TapTarget.installed(this);
        if (apps.isEmpty()) {
            Ui.dialog(this, "选择应用").setMessage(L.t("暂无支持的应用。系统应用和微信不可选。"))
                    .setPositiveButton("知道了", null).show();
            return;
        }
        String[] labels = new String[apps.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = apps.get(i).label;
        Ui.dialog(this, "选择应用").setItems(labels, (dialog, index) -> {
            if (!editable()) return;
            try {
                store.target(apps.get(index).name);
                render();
            } catch (IllegalStateException e) { toast(e.getMessage()); }
        }).setNegativeButton("取消", null).show();
    }

    private void section(LinearLayout page, String label, LinearLayout rows) {
        Ui.gap(page, 22);
        page.addView(Ui.heading(this, label));
        Ui.gap(page, 10);
        page.addView(rows);
    }

    private void morePage(LinearLayout page) {
        page.addView(Ui.title(this, L.t("更多")));
        Ui.gap(page, 20);
        LinearLayout about = BlueUi.group(this);
        LinearLayout brand = new LinearLayout(this);
        int pad = Ui.dp(this, 16);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        brand.setPadding(pad, pad, pad, pad);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        brand.addView(logo, MusicUi.size(this, 56, 56));
        LinearLayout identity = Ui.column(this);
        identity.setPadding(pad, 0, 0, 0);
        identity.addView(Ui.heading(this, getString(R.string.app_name)));
        identity.addView(Ui.text(this, BuildConfig.VERSION_NAME, Ui.MUTED));
        brand.addView(identity);
        about.addView(brand);
        BlueUi.divider(about);
        TextView history = Ui.text(this, getString(R.string.stable_changes), Ui.MUTED);
        history.setPadding(pad, 0, pad, pad);
        history.setTextIsSelectable(true);
        history.setVisibility(historyOpen ? View.VISIBLE : View.GONE);
        BlueUi.Row expand = new BlueUi.Row(this, L.t("更新日志"), "", () -> {});
        expand.setExpanded(historyOpen);
        expand.setOnClickListener(v -> {
            historyOpen = !historyOpen;
            expand.setExpanded(historyOpen);
            history.setVisibility(historyOpen ? View.VISIBLE : View.GONE);
        });
        about.addView(expand);
        about.addView(history);
        BlueUi.divider(about);
        checkRow = new BlueUi.Row(this, L.t("检查更新"), "", this::manualUpdate);
        about.addView(checkRow);
        BlueUi.divider(about);
        Switch reminder = new Switch(this);
        reminder.setText(L.t("自动更新提醒"));
        reminder.setTextSize(Ui.BODY_SP);
        reminder.setPadding(pad, 0, pad, 0);
        reminder.setMinHeight(Ui.dp(this, 58));
        reminder.setTextColor(Ui.INK);
        reminder.setChecked(preferences.updateReminder());
        reminder.setOnCheckedChangeListener((button, checked) -> {
            preferences.updateReminder(checked);
            pendingVersion = null;
            updatePresented = false;
            updater.reset();
            resetCheckRow();
            if (checked) checkForUpdate();
        });
        about.addView(reminder);
        page.addView(about);
        LinearLayout settings = BlueUi.group(this);
        settings.addView(new BlueUi.Row(this, L.t("语言 / Language"), AppPreferences.languageName(preferences.language()), () -> {
            if (!editable()) return;
            Ui.dialog(this, "语言 / Language").setItems(new String[]{"简体中文", "English", "日本語", "Deutsch"},
                    (d, i) -> { preferences.language(new String[]{"zh", "en", "ja", "de"}[i]); recreate(); }).show();
        }));
        BlueUi.divider(settings);
        settings.addView(new BlueUi.Row(this, L.t("外观"), Ui.dark ? L.t("黑夜模式") : L.t("白天模式"), () -> {
            if (editable()) Ui.dialog(this, "外观").setItems(new String[]{"白天模式", "黑夜模式"},
                    (d, i) -> { preferences.theme(i == 0 ? "light" : "dark"); recreate(); }).show();
        }));
        BlueUi.divider(settings);
        settings.addView(new BlueUi.Row(this, L.t("新手教程"), "", () -> tutorialFor(-1)));
        BlueUi.divider(settings);
        settings.addView(new BlueUi.Row(this, L.t("隐私政策与使用说明"), "", this::fullNotice));
        section(page, L.t("偏好设置"), settings);
        LinearLayout community = BlueUi.group(this);
        community.addView(new BlueUi.Row(this, L.t("QQ 交流群"), QQ_GROUP, this::copyGroup));
        BlueUi.divider(community);
        community.addView(new BlueUi.Row(this, "GitHub", "", () -> openUrl(PROJECT_URL)));
        BlueUi.divider(community);
        community.addView(new BlueUi.Row(this, L.t("开发者个人主页"), "", () -> openUrl("https://home.hachile.org")));
        section(page, L.t("交流与反馈"), community);
        LinearLayout apps = BlueUi.group(this);
        String[] names = {L.t("今刻 / Jinke"), "LiveCue", "ScreenAnswer"};
        String[] repos = {"jinke", "LiveCue", "screenanswer"};
        for (int i = 0; i < names.length; i++) {
            if (i != 0) BlueUi.divider(apps);
            String repo = repos[i];
            apps.addView(new BlueUi.Row(this, names[i], "", () -> openUrl("https://github.com/GPDdev/" + repo)));
        }
        section(page, L.t("更多推荐应用"), apps);
        Ui.gap(page, 14);
        TextView credit = Ui.text(this, "Powered by GPDdev", Ui.BLUE);
        credit.setGravity(Gravity.CENTER);
        credit.setMinHeight(Ui.dp(this, 48));
        credit.setOnClickListener(v -> openUrl(PROJECT_URL));
        page.addView(credit);
    }

    private void resetCheckRow() {
        if (checkRow == null) return;
        checkRow.setEnabled(true);
        checkRow.value.setVisibility(View.GONE);
    }

    private void manualUpdate() {
        checkRow.setEnabled(false);
        checkRow.value.setText(L.t("检查中…"));
        checkRow.value.setVisibility(View.VISIBLE);
        updater.manual(tag -> {
            resetCheckRow();
            if (!resumed || isFinishing() || isDestroyed() || checkRow == null) return;
            boolean newer = ReleaseVersion.newer(tag, BuildConfig.VERSION_NAME);
            String message = tag == null ? L.t("无法连接 GitHub，请稍后重试。")
                    : newer ? L.t("可用版本：") + tag : L.t("当前已是最新版本");
            Ui.dialog(this, "检查更新").setMessage(message)
                    .setNegativeButton("关闭", null)
                    .setPositiveButton(newer ? "下载更新" : "下载最新版", (d, i) -> openUrl(UpdateChecker.DOWNLOAD)).show();
        });
    }

    private void tutorialFor(int tab) {
        if (!editable()) return;
        restoredState = new Bundle();
        restoredState.putInt("guide.track", tab);
        renderTutorial();
    }
    private void renderTutorial() {
        tutorialBack.setEnabled(true);
        if (tutorial == null) tutorial = new GuidedTutorial(this, restoredState, tab -> {
            tutorial.close(); tutorial = null; restoredState = null;
            preferences.finishTutorial(); selectedTab = tab; render(); checkForUpdate(); maybePrompts();
        }, this::copyGroup);
        installRoot(tutorial.root, L.t("新手教程"));
    }
    private void checkForUpdate() {
        if (!store.accepted() || !preferences.tutorialDone() || tutorial != null || !preferences.updateReminder()) return;
        updater.check(version -> { if (preferences.updateReminder()) { pendingVersion = version; maybePrompts(); } });
    }
    private void maybePrompts() {
        if (!resumed || isFinishing() || isDestroyed() || consentShowing || promptShowing || tutorial != null
            || !store.accepted() || !preferences.tutorialDone() || busy()) return;
        if (pendingVersion != null && preferences.updateReminder() && !updatePresented) {
            String version = pendingVersion; pendingVersion = null; updatePresented = true; promptShowing = true;
            AlertDialog prompt = Ui.dialog(this, L.t("发现新版本"))
                .setMessage(L.t("可用版本：") + version + "\n" + L.t("点击下载后，将在浏览器中获取最新版安装包。"))
                .setNegativeButton(L.t("稍后再说"), null)
                .setPositiveButton(L.t("下载更新"), (d, w) -> openUrl(UpdateChecker.DOWNLOAD)).create();
            prompt.setOnDismissListener(d -> promptShowing = false); prompt.show();
        } else maybeStar();
    }
    private void exitTutorial() {
        if (tutorial != null) { tutorial.close(); tutorial = null; restoredState = null; preferences.finishTutorial(); render(); checkForUpdate(); }
    }
    private void maybeStar() {
        if (tutorial != null || promptShowing || !store.accepted() || !preferences.tutorialDone() || !preferences.starDue() || isFinishing()) return;
        preferences.starShown(); promptShowing = true;
        AlertDialog star = Ui.dialog(this, L.t("喜欢循济的话，给个 Star 吧"))
            .setMessage(L.t("如果循济帮到了你，欢迎到 GitHub 点一颗 Star，支持继续开发。谢谢！"))
            .setNegativeButton(L.t("下次再说"), null).setPositiveButton(L.t("前往 GitHub"), (d, w) -> openUrl(PROJECT_URL)).create();
        star.setOnDismissListener(d -> { promptShowing = false; maybePrompts(); }); star.show();
    }
    private void copyGroup() { getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("TongjiTap QQ", QQ_GROUP)); toast(L.t("已复制 QQ 群号 ") + QQ_GROUP); }
    private void openUrl(String url) { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (android.content.ActivityNotFoundException e) { toast(L.t("未找到可打开链接的应用")); } }
    private void addStepCard(LinearLayout group, int index) {
        ClickStep step = draft.steps.get(index);
        String title = "X " + step.x + "     Y " + step.y;
        String details = getString(R.string.tap_timing, step.durationMs, step.waitMs);
        LinearLayout row = MusicUi.row(this);
        int p = Ui.dp(this, 14);
        row.setPadding(p, Ui.dp(this, 10), p, Ui.dp(this, 10));
        row.setBackground(BlueUi.ripple(this, 0, 14));
        TextView number = Ui.text(this, String.valueOf(index + 1), Ui.BLUE);
        number.setGravity(Gravity.CENTER);
        number.setMinWidth(Ui.dp(this, 36));
        number.setMinHeight(Ui.dp(this, 36));
        number.setBackground(Ui.background(this, Ui.TONAL, 18));
        row.addView(number);
        LinearLayout lines = Ui.column(this);
        lines.setPadding(p, 0, p, 0);
        lines.addView(Ui.text(this, title, Ui.INK));
        lines.addView(Ui.text(this, details, Ui.MUTED));
        row.addView(lines, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(new BlueUi.Mark(this, BlueUi.Mark.Kind.NEXT, Ui.MUTED), MusicUi.size(this, 16, 20));
        group.addView(row);
        row.setOnClickListener(view -> {
            if (!editable()) return;
            LinearLayout actions = form();
            AlertDialog menu = Ui.dialog(this, title).setView(actions).setNegativeButton("取消", null).create();
            actions.addView(Ui.button(this, "编辑步骤", true, v -> { menu.dismiss(); editStep(index); }));
            LinearLayout moves = new LinearLayout(this);
            Button up = Ui.button(this, "上移", false, v -> { menu.dismiss(); move(index, -1); });
            Button down = Ui.button(this, "下移", false, v -> { menu.dismiss(); move(index, 1); });
            up.setEnabled(index > 0);
            down.setEnabled(index < draft.steps.size() - 1);
            moves.addView(up, Ui.actionParams(this));
            moves.addView(down, Ui.actionParams(this));
            actions.addView(moves);
            actions.addView(Ui.button(this, "删除", false, v -> {
                menu.dismiss();
                if (editable()) change(() -> draft.steps.remove(index));
            }));
            menu.show();
        });
    }

    private void refreshStatus() {
        if (permission == null) return;
        boolean connected = TapService.alive() != null;
        permission.setText(connected ? L.t("已开启") : L.t("未开启"));
        permission.setTextColor(connected ? Ui.BLUE : Ui.MUTED);
        Ui.enabled(editor, !busy());
        for (Button b : unavailableMoves) b.setEnabled(false);
    }

    private void move(int index, int delta) {
        if (!editable()) return;
        int to = index + delta;
        if (to < 0 || to >= draft.steps.size()) return;
        change(() -> Collections.swap(draft.steps, index, to));
    }
    private void change(Runnable edit) {
        try { edit.run(); store.save(draft); render(); }
        catch (IllegalArgumentException | IllegalStateException e) { toast(e.getMessage()); render(); }
    }
    private LinearLayout form() {
        LinearLayout form = Ui.column(this); int p = Ui.dp(this, 20); form.setPadding(p, p, p, p); return form;
    }
    private EditText number(LinearLayout parent, String label, String value) {
        parent.addView(Ui.text(this, label, Ui.MUTED));
        EditText field = new EditText(this); field.setSingleLine(true); field.setText(value); field.setTextSize(Ui.BODY_SP);
        field.setInputType(InputType.TYPE_CLASS_NUMBER); field.setSelectAllOnFocus(true); field.setMinHeight(Ui.dp(this, 48));
        field.setContentDescription(label); parent.addView(field); Ui.gap(parent, 10); return field;
    }
    private int parse(EditText field, String label) {
        String text = field.getText().toString().trim();
        if (!text.matches("[0-9]+")) throw new IllegalArgumentException(L.t("请填写") + label + L.t("，仅支持整数"));
        try { return Integer.parseInt(text); }
        catch (NumberFormatException e) { throw new IllegalArgumentException(label + L.t("数值过大")); }
    }
    private void editLoops() {
        if (!editable()) return;
        LinearLayout form = form(); EditText input = number(form, L.t("整组循环次数（1～100000）"), String.valueOf(draft.loops));
        AlertDialog dialog = Ui.dialog(this, L.t("循环次数")).setView(form)
            .setNegativeButton(L.t("取消"), null).setPositiveButton(L.t("保存"), null).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!editable()) return;
            try {
                int loops = parse(input, L.t("循环次数"));
                if (loops < 1 || loops > 100000) throw new IllegalArgumentException(L.t("循环次数应为 1～100000"));
                Store.Draft updated = store.load(ScreenInfo.read(this)); updated.loops = loops; store.save(updated);
                dialog.dismiss(); render();
            } catch (IllegalArgumentException | IllegalStateException e) { input.setError(e.getMessage()); }
        })); dialog.show();
    }
    private void editStep(int index) {
        if (!editable()) return;
        if (!ScreenInfo.read(this).matches(draft)) { toast(L.t("屏幕已变化，请清空旧步骤并重新取点")); return; }
        ClickStep old = index < 0 ? null : draft.steps.get(index);
        LinearLayout form = form();
        EditText x = number(form, L.t("X 坐标（屏幕像素）"), old == null ? "" : String.valueOf(old.x));
        EditText y = number(form, L.t("Y 坐标（屏幕像素）"), old == null ? "" : String.valueOf(old.y));
        EditText duration = number(form, L.t("按住时长（1～10000 毫秒）"), old == null ? "50" : String.valueOf(old.durationMs));
        EditText wait = number(form, L.t("释放后等待（0～3600000 毫秒）"), old == null ? "500" : String.valueOf(old.waitMs));
        ScrollView scroll = new ScrollView(this); scroll.addView(form);
        AlertDialog dialog = Ui.dialog(this, index < 0 ? L.t("添加步骤") : L.t("编辑第 ") + (index + 1) + L.t(" 步"))
            .setView(scroll).setNegativeButton(L.t("取消"), null).setPositiveButton(L.t("保存"), null).create();
        form.addView(Ui.button(this, L.t("从截图重新选点"), false, v -> {
            dialog.dismiss(); screenshotImport.open(index);
        }));
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!editable()) return;
            try {
                Store.Draft updated = store.load(ScreenInfo.read(this));
                if (!ScreenInfo.read(this).matches(updated)) throw new IllegalArgumentException(L.t("屏幕已变化，请重新取点"));
                ClickStep step = new ClickStep(parse(x, L.t("X 坐标")), parse(y, L.t("Y 坐标")), parse(duration, L.t("按住时长")), parse(wait, L.t("等待时间")));
                if (index < 0) updated.steps.add(step); else updated.steps.set(index, step);
                store.save(updated); dialog.dismiss(); render();
            } catch (IllegalArgumentException | IllegalStateException e) { toast(e.getMessage()); }
        })); dialog.show();
    }
    private void reset() {
        if (!editable()) return;
        Ui.dialog(this, L.t("清空步骤并重设坐标基准？"))
            .setMessage(L.t("将删除全部点击步骤，保留循环次数。"))
            .setNegativeButton(L.t("取消"), null).setPositiveButton(L.t("清空并重设"), (d, w) -> {
                if (!editable()) return;
                try {
                    Store.Draft fresh = new Store.Draft(ScreenInfo.read(this));
                    if (draft != null) fresh.loops = draft.loops;
                    store.save(fresh); render();
                } catch (IllegalStateException e) { toast(e.getMessage()); }
            }).show();
    }
    private void openPanel(boolean selection) {
        if (!editable()) return;
        if (TapTarget.resolve(this, store.target()) == null) { chooseTarget(); return; }
        if (!store.accepted()) { showConsent(); return; }
        if (draft == null) { toast(L.t("请先重设损坏的配置")); return; }
        TapService service = TapService.alive();
        if (service == null) { permissions(); return; }
        if (!store.runNoticeSeen()) {
            Ui.dialog(this, L.t("首次运行提醒")).setMessage(getString(R.string.run_notice))
                .setNegativeButton(L.t("取消"), null).setPositiveButton(L.t("了解并打开面板"), (d, w) -> {
                    try { store.markRunNotice(); service.showPanel(selection); }
                    catch (IllegalStateException e) { toast(e.getMessage()); }
                }).show();
        } else service.showPanel(selection);
    }
    private void permissions() {
        Ui.dialog(this, L.t("开启前请了解权限"))
            .setMessage(getString(R.string.service_description))
            .setNegativeButton(L.t("取消"), null).setPositiveButton(L.t("前往系统设置"), (d, w) -> {
                try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
                catch (android.content.ActivityNotFoundException e) { toast(L.t("无法打开设置，请手动进入系统辅助功能")); }
            }).show();
    }
    private View noticeView(boolean checkbox) {
        LinearLayout content = form();
        TextView reading = Ui.heading(this, L.t("请下滑并完整阅读隐私政策，读到末尾后才能同意并进入使用。"));
        reading.setTextColor(Ui.BLUE); content.addView(reading); Ui.gap(content, 16);
        TextView text = Ui.text(this, getString(R.string.stable_privacy), Ui.INK);
        text.setTextIsSelectable(true); content.addView(text);
        if (checkbox) {
            CheckBox check = new CheckBox(this); check.setId(android.R.id.checkbox);
            check.setTextSize(Ui.BODY_SP);
            check.setText(L.t("我已阅读并理解功能、权限和风险说明")); check.setMinHeight(Ui.dp(this, 48)); content.addView(check);
        }
        ScrollView scroll = new ScrollView(this); scroll.addView(content); return scroll;
    }
    private void showConsent() {
        if (consentShowing || isFinishing()) return; consentShowing = true;
        View content = noticeView(true);
        AlertDialog dialog = Ui.dialog(this, L.t("使用循济前"))
            .setView(content).setCancelable(false).setNegativeButton(L.t("退出"), (d, w) -> finish())
            .setPositiveButton(L.t("同意并进入"), null).create();
        dialog.setOnDismissListener(d -> consentShowing = false);
        dialog.setOnShowListener(d -> {
            Button agree = dialog.getButton(AlertDialog.BUTTON_POSITIVE); agree.setEnabled(false);
            CheckBox check = content.findViewById(android.R.id.checkbox);
            ScrollView scroll = (ScrollView) content; boolean[] readToEnd = {false}; check.setEnabled(false);
            Runnable update = () -> {
                if (scroll.getHeight() > 0 && scroll.getChildAt(0).getHeight() > 0 && !scroll.canScrollVertically(1)) readToEnd[0] = true;
                check.setEnabled(readToEnd[0]); agree.setEnabled(readToEnd[0] && check.isChecked());
            };
            scroll.setOnScrollChangeListener((view, x, y, oldX, oldY) -> update.run());
            scroll.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> scroll.post(update));
            check.setOnCheckedChangeListener((button, checked) -> update.run()); scroll.post(update);
            agree.setOnClickListener(v -> {
                if (!readToEnd[0] || !check.isChecked()) return;
                try { store.accept(); dialog.dismiss(); render(); checkForUpdate(); maybePrompts(); }
                catch (IllegalStateException e) { toast(e.getMessage()); }
            });
        }); dialog.show();
    }
    private void fullNotice() {
        Ui.dialog(this, L.t("用途、隐私与免责声明")).setView(noticeView(false)).setPositiveButton(L.t("关闭"), null).show();
    }
    private void toast(String message) { Toast.makeText(this, L.t(message), Toast.LENGTH_LONG).show(); }
}
