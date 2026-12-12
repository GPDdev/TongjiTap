package org.hachile.tongjitap;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.SystemClock;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.view.ViewCompat;
import java.util.Date;
import java.util.Locale;

final class WifiTimerPage {
    private final ComponentActivity activity;
    private final ActivityResultLauncher<String> notifications;
    private final SharedPreferences state;
    private final WifiManager wifi;
    private final ConnectivityManager connectivity;
    private LinearLayout content;
    private TextView radio, transport, remaining;
    private ProgressBar progress;
    private long displayedDeadline;
    private int minutes;
    private boolean enable;

    WifiTimerPage(ComponentActivity activity) {
        this.activity = activity;
        state = WifiTimerReceiver.prefs(activity);
        wifi = activity.getApplicationContext().getSystemService(WifiManager.class);
        connectivity = activity.getSystemService(ConnectivityManager.class);
        minutes = state.getInt("minutes", 30);
        enable = state.getBoolean("enable", false);
        notifications = activity.registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (granted && WifiTimerReceiver.canNotify(activity)) schedule();
            else showBlocked();
        });
    }

    void render(LinearLayout page) {
        WifiTimerReceiver.restore(activity);
        if (!state.contains("enable") && wifi != null) enable = !wifi.isWifiEnabled();
        LinearLayout header = MusicUi.row(activity);
        header.addView(Ui.title(activity, "Wi-Fi"), new LinearLayout.LayoutParams(0, -2, 1));
        TextView settings = Ui.text(activity, activity.getString(R.string.wt_settings), Ui.BLUE);
        settings.setGravity(Gravity.CENTER);
        settings.setMinimumHeight(Ui.dp(activity, 48));
        settings.setPadding(Ui.dp(activity, 10), 0, Ui.dp(activity, 10), 0);
        settings.setBackground(BlueUi.ripple(activity, 0, 12));
        settings.setOnClickListener(v -> open(WifiTimerReceiver.panel(activity)));
        header.addView(settings);
        page.addView(header);
        Ui.gap(page, 16);

        LinearLayout network = MusicUi.row(activity);
        network.addView(new BlueUi.Mark(activity, BlueUi.Mark.Kind.WIFI, Ui.BLUE), MusicUi.size(activity, 44, 44));
        LinearLayout lines = Ui.column(activity);
        lines.setPadding(Ui.dp(activity, 16), 0, 0, 0);
        radio = Ui.heading(activity, "");
        transport = Ui.text(activity, "", Ui.MUTED);
        lines.addView(radio);
        Ui.gap(lines, 4);
        lines.addView(transport);
        network.addView(lines, new LinearLayout.LayoutParams(0, -2, 1));
        updateNetwork();
        page.addView(BlueUi.statusPanel(activity, network));
        Ui.gap(page, 20);
        content = new LinearLayout(activity) {
            @Override protected void onWindowVisibilityChanged(int visibility) {
                super.onWindowVisibilityChanged(visibility);
                removeCallbacks(tick);
                if (visibility == VISIBLE) post(tick);
            }

            @Override protected void onDetachedFromWindow() {
                removeCallbacks(tick);
                super.onDetachedFromWindow();
            }
        };
        content.setOrientation(LinearLayout.VERTICAL);
        page.addView(content);
        showTimer();
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (content == null || !content.isAttachedToWindow()) return;
            if (content.isShown()) {
                updateNetwork();
                WifiTimerReceiver.fireIfDue(activity);
                if (state.getLong("deadline", 0) != displayedDeadline) showTimer();
                if (displayedDeadline != 0) updateCountdown();
            }
            content.postDelayed(this, 1000);
        }
    };

    private void updateNetwork() {
        int current = wifi == null ? WifiManager.WIFI_STATE_UNKNOWN : wifi.getWifiState();
        int status = switch (current) {
            case WifiManager.WIFI_STATE_ENABLED -> R.string.wt_on;
            case WifiManager.WIFI_STATE_DISABLED -> R.string.wt_off;
            case WifiManager.WIFI_STATE_ENABLING, WifiManager.WIFI_STATE_DISABLING -> R.string.wt_switching;
            default -> R.string.wt_unavailable;
        };
        setIfChanged(radio, activity.getString(status));
        NetworkCapabilities caps = connectivity.getNetworkCapabilities(connectivity.getActiveNetwork());
        int network;
        if (caps == null) network = R.string.wt_offline;
        else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) network = R.string.wt_vpn;
        else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            network = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    ? R.string.wt_wifi : R.string.wt_limited;
        }
        else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) network = R.string.wt_mobile;
        else network = R.string.wt_other;
        setIfChanged(transport, activity.getString(network));
    }

    private static void setIfChanged(TextView field, String label) {
        if (!label.contentEquals(field.getText())) field.setText(label);
    }

    private void showTimer() {
        content.removeAllViews();
        displayedDeadline = state.getLong("deadline", 0);
        LinearLayout card = Ui.card(activity);
        content.addView(card);
        int heading = WifiTimerReceiver.NEEDS_CONFIRMATION ? R.string.wt_reminder : R.string.wt_timer;
        card.addView(Ui.heading(activity, activity.getString(heading)));
        Ui.gap(card, 14);
        if (displayedDeadline == 0) showOptions(card);
        else showCountdown(card);
        int help = WifiTimerReceiver.NEEDS_CONFIRMATION ? R.string.wt_help_notice : R.string.wt_help_direct;
        content.addView(Ui.text(activity, activity.getString(help), Ui.MUTED));
    }

    private void showOptions(LinearLayout card) {
        LinearLayout choices = MusicUi.row(activity);
        choices.setBackground(Ui.background(activity, Ui.BG, 14));
        int inset = Ui.dp(activity, 4);
        choices.setPadding(inset, inset, inset, inset);
        for (boolean option : new boolean[]{true, false}) {
            String label = activity.getString(option ? R.string.wt_enable : R.string.wt_disable);
            Button button = Ui.button(activity, label, false, v -> {
                enable = option;
                state.edit().putBoolean("enable", enable).apply();
                select(choices);
            });
            button.setPadding(inset, inset, inset, inset);
            choices.addView(button, new LinearLayout.LayoutParams(0, -2, 1));
        }
        select(choices);
        card.addView(choices);
        Ui.gap(card, 14);
        LinearLayout duration = MusicUi.row(activity);
        duration.addView(Ui.text(activity, activity.getString(R.string.wt_delay), Ui.MUTED),
                new LinearLayout.LayoutParams(0, -2, 1));
        TextView value = Ui.heading(activity, activity.getString(R.string.wt_minutes, minutes));
        value.setTextColor(Ui.BLUE);
        duration.addView(value);
        card.addView(duration);
        SeekBar slider = new SeekBar(activity);
        slider.setMin(1);
        slider.setMax(120);
        slider.setProgress(minutes);
        slider.setThumbTintList(ColorStateList.valueOf(Ui.BLUE));
        slider.setProgressTintList(ColorStateList.valueOf(Ui.BLUE));
        slider.setProgressBackgroundTintList(ColorStateList.valueOf(Ui.LINE));
        slider.setContentDescription(activity.getString(R.string.wt_delay));
        ViewCompat.setStateDescription(slider, value.getText());
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar view, int progress, boolean fromUser) {
                minutes = progress;
                value.setText(activity.getString(R.string.wt_minutes, minutes));
                ViewCompat.setStateDescription(view, value.getText());
            }
            @Override public void onStartTrackingTouch(SeekBar view) {}
            @Override public void onStopTrackingTouch(SeekBar view) {
                state.edit().putInt("minutes", minutes).apply();
            }
        });
        card.addView(slider, new LinearLayout.LayoutParams(-1, Ui.dp(activity, 48)));
        LinearLayout range = MusicUi.row(activity);
        range.addView(Ui.text(activity, activity.getString(R.string.wt_minimum), Ui.MUTED),
                new LinearLayout.LayoutParams(0, -2, 1));
        range.addView(Ui.text(activity, activity.getString(R.string.wt_maximum), Ui.MUTED));
        card.addView(range);
        Ui.gap(card, 12);
        int action = WifiTimerReceiver.NEEDS_CONFIRMATION ? R.string.wt_set_notice : R.string.wt_start;
        Button start = Ui.button(activity, activity.getString(action), true, v -> requestSchedule());
        start.setEnabled(wifi != null);
        card.addView(start);
        int outcome = switch (state.getString("result", "")) {
            case "notified" -> R.string.wt_notified;
            case "requested" -> R.string.wt_requested;
            case "blocked" -> R.string.wt_blocked;
            case "missed" -> R.string.wt_missed;
            case "failed" -> R.string.wt_failed;
            default -> 0;
        };
        if (outcome != 0) {
            Ui.gap(card, 8);
            card.addView(Ui.text(activity, activity.getString(outcome), Ui.MUTED));
        }
    }

    private void select(LinearLayout choices) {
        for (int index = 0; index < choices.getChildCount(); index++) {
            Button button = (Button) choices.getChildAt(index);
            boolean selected = (index == 0) == enable;
            button.setSelected(selected);
            button.setBackground(BlueUi.ripple(activity, selected ? Ui.TONAL : 0, 11));
            button.setTextColor(selected ? Ui.BLUE : Ui.MUTED);
            button.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    private void showCountdown(LinearLayout card) {
        minutes = state.getInt("minutes", minutes);
        enable = state.getBoolean("enable", enable);
        remaining = Ui.title(activity, "");
        remaining.setGravity(Gravity.CENTER);
        remaining.setFontFeatureSettings("tnum");
        remaining.setTextColor(Ui.BLUE);
        card.addView(remaining);
        long left = Math.max(0, displayedDeadline - SystemClock.elapsedRealtime());
        String time = DateFormat.getTimeFormat(activity).format(new Date(System.currentTimeMillis() + left));
        int event = WifiTimerReceiver.NEEDS_CONFIRMATION
                ? (enable ? R.string.wt_remind_on : R.string.wt_remind_off)
                : (enable ? R.string.wt_when_on : R.string.wt_when_off);
        TextView at = Ui.text(activity, activity.getString(event, time), Ui.MUTED);
        at.setGravity(Gravity.CENTER);
        card.addView(at);
        Ui.gap(card, 16);
        progress = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        progress.setProgressTintList(ColorStateList.valueOf(Ui.BLUE));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(Ui.LINE));
        progress.setMax(minutes * 60);
        card.addView(progress);
        updateCountdown();
        Ui.gap(card, 14);
        card.addView(Ui.button(activity, activity.getString(R.string.wt_cancel), false, v -> {
            WifiTimerReceiver.cancel(activity);
            showTimer();
        }));
    }

    private void updateCountdown() {
        long seconds = Math.max(0, displayedDeadline - SystemClock.elapsedRealtime() + 999) / 1000;
        remaining.setText(String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60));
        progress.setProgress((int) seconds);
    }

    private void requestSchedule() {
        if (!WifiTimerReceiver.NEEDS_CONFIRMATION || WifiTimerReceiver.canNotify(activity)) {
            schedule();
        } else if (Build.VERSION.SDK_INT >= 33 && activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            state.edit().putBoolean("enable", enable).putInt("minutes", minutes).apply();
            notifications.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else showBlocked();
    }

    private void schedule() {
        WifiTimerReceiver.start(activity, minutes, enable);
        if (content != null && content.isAttachedToWindow()) showTimer();
    }

    private void showBlocked() {
        Ui.dialog(activity, activity.getString(R.string.wt_reminder))
                .setMessage(activity.getString(R.string.wt_blocked))
                .setPositiveButton(activity.getString(R.string.wt_settings),
                        (dialog, button) -> open(WifiTimerReceiver.notificationSettings(activity)))
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private void open(Intent intent) {
        try {
            activity.startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(activity, R.string.wt_unavailable, Toast.LENGTH_SHORT).show();
        }
    }
}
