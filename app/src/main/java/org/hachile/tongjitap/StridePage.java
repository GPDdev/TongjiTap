package org.hachile.tongjitap;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.BaseAdapter;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@UnstableApi
final class StridePage extends android.view.ContextThemeWrapper {
    private final Activity host;
    View root;
    private android.view.Window getWindow() { return host.getWindow(); }
    private boolean isDestroyed() { return host.isDestroyed(); }
    private Intent getIntent() { return host.getIntent(); }
    private void setContentView(View view) { root = view; }
    private void startActivityForResult(Intent intent, int request) { host.startActivityForResult(intent, request); }
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private LibraryStore store;
    private SpeedConfig config;
    private List<Track> tracks = new ArrayList<>();
    private ListenableFuture<MediaController> controllerFuture;
    private MediaController controller;
    private GesturePad pad;
    private TextView title, artist, status, elapsed, duration, libraryCount;
    private SeekBar seek;
    private MusicUi.Icon play, previous, next, slower, faster;
    private LinearLayout transport;
    private Button mode, lock, sample;
    private boolean detailsOpen;
    private BlueUi.Row detailsToggle;
    private LinearLayout details;
    private Runnable speedGestureListener;
    private boolean seeking, busy, locked, libraryReadFailed, pendingQueueSync;
    private String bindingId;

    private final Player.Listener listener = new Player.Listener() {
        @Override public void onEvents(Player player, Player.Events events) { render(); }
        @Override public void onPlayerError(PlaybackException error) {
            Track track = currentTrack();
            toast(track != null && track.isLocal() ? L.t("本地文件不可用，请长按歌曲重新绑定音频") : L.t("该在线音频暂不可用，可重试、切歌或绑定本地文件"));
        }
    };
    private final Runnable tick = new Runnable() {
        @Override public void run() { renderProgress(); handler.postDelayed(this, 400); }
    };

    StridePage(Activity host, Bundle state) {
        super(host, R.style.AppTheme); this.host = host;
        store = new LibraryStore(this); config = store.settings();
        if (state != null) {
            bindingId = state.getString("bindingId"); locked = state.getBoolean("locked"); detailsOpen = state.getBoolean("playbackDetails");
        }
        try { tracks = store.load(); } catch (Exception e) { libraryReadFailed = true; toast(L.t("曲库读取失败，已停止写入以保留原数据")); }
        buildUi(); applyScreenFlag();
        if (Intent.ACTION_SEND.equals(getIntent().getAction())) {
            String shared = getIntent().getStringExtra(Intent.EXTRA_TEXT);
            if (shared != null) handler.post(() -> showNetease(shared));
        }
    }

    private void buildUi() {
        LinearLayout page = MusicUi.column(this);
        int gutter = Ui.dp(this, 20);
        page.setPadding(gutter, gutter, gutter, gutter);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(MusicUi.BG);
        scroll.addView(page);
        setContentView(scroll);

        LinearLayout header = MusicUi.row(this);
        header.addView(Ui.title(this, BlueUi.tabLabel(Tabs.STRIDE)), new LinearLayout.LayoutParams(0, -2, 1));
        header.addView(new MusicUi.Icon(this, "settings", L.t("调速设置"), false, this::settings), MusicUi.size(this, 48, 48));
        page.addView(header);

        boolean compact = getResources().getConfiguration().screenHeightDp < 680;
        Ui.gap(page, compact ? 8 : 14);
        page.addView(speedPanel(compact));
        Ui.gap(page, compact ? 12 : 16);
        page.addView(playerPanel(compact));
        Ui.gap(page, compact ? 12 : 16);
        page.addView(libraryPanel());
        render();
    }

    private FrameLayout speedPanel(boolean compact) {
        FrameLayout panel = new FrameLayout(this);
        panel.setBackground(Ui.background(this, Ui.TONAL, 20));
        pad = new GesturePad(this, config, value -> {
            setSpeed(value);
            if (speedGestureListener != null) speedGestureListener.run();
        });
        pad.setSpeed(config.clamp(store.playback.getFloat("speed", 1f)));
        pad.setLocked(locked);
        pad.setSideControls(true);
        float fontScale = getResources().getConfiguration().fontScale;
        int height = Math.max(compact ? 180 : 206, Math.round(102 + 78 * fontScale));
        panel.addView(pad, new FrameLayout.LayoutParams(-1, Ui.dp(this, height)));

        slower = new MusicUi.Icon(this, "minus", getString(R.string.speed_down), false, () -> pad.step(-.05f));
        faster = new MusicUi.Icon(this, "plus", getString(R.string.speed_up), false, () -> pad.step(.05f));
        addSpeedButton(panel, slower, Gravity.START, height);
        addSpeedButton(panel, faster, Gravity.END, height);
        return panel;
    }

    private void addSpeedButton(FrameLayout panel, MusicUi.Icon icon, int gravity, int height) {
        int size = Ui.dp(this, 48);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(size, size, Gravity.TOP | gravity);
        params.topMargin = Math.round(Ui.dp(this, height) * GesturePad.VALUE_CENTER) - size / 2;
        params.leftMargin = params.rightMargin = Ui.dp(this, 12);
        panel.addView(icon, params);
    }

    private LinearLayout playerPanel(boolean compact) {
        LinearLayout panel = BlueUi.group(this);
        LinearLayout nowPlaying = MusicUi.row(this);
        int inset = Ui.dp(this, 16);
        nowPlaying.setPadding(inset, inset, inset, Ui.dp(this, 10));
        nowPlaying.setBackground(BlueUi.ripple(this, android.graphics.Color.TRANSPARENT, 12));
        nowPlaying.setFocusable(true);
        nowPlaying.setOnClickListener(v -> showLibrary());
        FrameLayout tile = new FrameLayout(this);
        tile.setBackground(Ui.background(this, Ui.TONAL, 14));
        int glyph = Ui.dp(this, 26);
        tile.addView(new BlueUi.Mark(this, BlueUi.Mark.Kind.NOTE, Ui.BLUE),
                new FrameLayout.LayoutParams(glyph, glyph, Gravity.CENTER));
        nowPlaying.addView(tile, MusicUi.size(this, 48, 48));
        LinearLayout song = MusicUi.column(this);
        song.setGravity(Gravity.CENTER_VERTICAL);
        song.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);
        title = MusicUi.metadata(this, "", Ui.SUBTITLE_SP, MusicUi.TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine();
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        artist = MusicUi.metadata(this, "", Ui.BODY_SP, MusicUi.MUTED);
        artist.setEllipsize(android.text.TextUtils.TruncateAt.END);
        song.addView(title);
        song.addView(artist);
        nowPlaying.addView(song, new LinearLayout.LayoutParams(0, -2, 1));
        nowPlaying.addView(new BlueUi.Mark(this, BlueUi.Mark.Kind.NEXT, Ui.MUTED), MusicUi.size(this, 16, 20));
        panel.addView(nowPlaying);

        transport = MusicUi.column(this);
        transport.setPadding(inset, 0, inset, Ui.dp(this, 12));
        transport.addView(progressRow());
        LinearLayout controls = MusicUi.row(this);
        controls.setGravity(Gravity.CENTER);
        previous = new MusicUi.Icon(this, "prev", L.t("上一首"), false, () -> skip(false));
        next = new MusicUi.Icon(this, "next", L.t("下一首"), false, () -> skip(true));
        play = new MusicUi.Icon(this, "play", L.t("播放"), true, this::togglePlay);
        controls.addView(previous, MusicUi.size(this, 52, 52));
        LinearLayout.LayoutParams playParams = MusicUi.size(this, 62, 62);
        playParams.leftMargin = playParams.rightMargin = Ui.dp(this, 24);
        controls.addView(play, playParams);
        controls.addView(next, MusicUi.size(this, 52, 52));
        transport.addView(controls, MusicUi.size(this, -1, compact ? 68 : 80));
        panel.addView(transport);

        sample = MusicUi.button(this, getString(R.string.audition_beat), this::playSample);
        LinearLayout.LayoutParams sampleParams = new LinearLayout.LayoutParams(-1, -2);
        sampleParams.setMargins(inset, Ui.dp(this, 4), inset, inset);
        panel.addView(sample, sampleParams);
        return panel;
    }

    private LinearLayout progressRow() {
        LinearLayout times = MusicUi.row(this);
        elapsed = MusicUi.text(this, "0:00", Ui.BODY_SP, MusicUi.MUTED);
        duration = MusicUi.text(this, "–:––", Ui.BODY_SP, MusicUi.MUTED);
        seek = new SeekBar(this);
        seek.setMax(1000);
        seek.setEnabled(false);
        seek.setContentDescription(L.t("歌曲播放进度"));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser && controller != null && controller.getDuration() > 0) {
                    elapsed.setText(time(controller.getDuration() * progress / 1000));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { seeking = true; }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                if (controller != null && controller.getDuration() > 0) {
                    controller.seekTo(controller.getDuration() * bar.getProgress() / 1000);
                }
                seeking = false;
            }
        });
        times.addView(elapsed);
        times.addView(seek, new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1));
        times.addView(duration);
        return times;
    }

    private LinearLayout libraryPanel() {
        LinearLayout panel = BlueUi.group(this);
        BlueUi.Row library = new BlueUi.Row(this, L.t("曲库"), L.t("0 首"), this::showLibrary, false, BlueUi.Mark.Kind.LIBRARY);
        libraryCount = library.value;
        panel.addView(library);
        BlueUi.divider(panel);
        detailsToggle = new BlueUi.Row(this, getString(R.string.playback_details), "", () -> {
            detailsOpen = !detailsOpen;
            render();
            if (detailsOpen) details.post(() -> details.requestRectangleOnScreen(
                    new android.graphics.Rect(0, 0, details.getWidth(), details.getHeight())));
        });
        panel.addView(detailsToggle);
        int inset = Ui.dp(this, 16);
        status = MusicUi.text(this, "", Ui.BODY_SP, MusicUi.MUTED);
        status.setPadding(inset, 0, inset, Ui.dp(this, 8));
        status.setOnClickListener(v -> {
            Track track = currentTrack();
            if (track != null) trackActions(track);
            else showLibrary();
        });
        status.setMinimumHeight(Ui.dp(this, 48));
        panel.addView(status);
        details = Ui.column(this);
        details.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), inset);
        LinearLayout bottom = MusicUi.row(this);
        mode = MusicUi.button(this, L.t("列表循环"), this::cycleMode);
        lock = MusicUi.button(this, locked ? L.t("解锁手势") : L.t("锁定手势"), () -> {
            locked = !locked;
            pad.setLocked(locked);
            lock.setText(locked ? L.t("解锁手势") : L.t("锁定手势"));
            updateSpeedButtons();
        });
        bottom.addView(mode, Ui.actionParams(this));
        bottom.addView(lock, Ui.actionParams(this));
        details.addView(bottom);
        panel.addView(details);
        return panel;
    }

    private void updateSpeedButtons() {
        slower.setEnabled(!locked && pad.speed > config.min);
        faster.setEnabled(!locked && pad.speed < config.max);
    }

    private void playSample() {
        if (!connected() || !tracks.isEmpty() || busy || libraryReadFailed) return;
        List<Track> selection = new ArrayList<>();
        selection.add(new Track("tongjitap:sample", L.t("示例节拍"), "TongjiTap", Track.SAMPLE_URI, false));
        commitLibrary(selection);
        if (!tracks.isEmpty()) controller.play();
    }

    View speedControl() { return pad; }
    boolean speedControlLocked() { return locked; }
    void onUserSpeedChange(Runnable listener) { speedGestureListener = listener; }

    void onStart() {
        if (controllerFuture != null) return;
        controllerFuture = new MediaController.Builder(this, new SessionToken(this, new ComponentName(this, PlaybackService.class))).buildAsync();
        ListenableFuture<MediaController> expected = controllerFuture;
        expected.addListener(() -> {
            if (controllerFuture != expected || isDestroyed()) return;
            try {
                controller = expected.get(); controller.addListener(listener);
                if (pendingQueueSync) commitLibrary(new ArrayList<>(tracks));
                setSpeed(config.clamp(store.playback.getFloat("speed", 1f))); render();
            }
            catch (Exception e) { toast(L.t("播放器连接失败，请重新打开应用")); }
        }, command -> handler.post(command));
        handler.post(tick);
    }

    void onStop() {
        handler.removeCallbacks(tick);
        if (controller != null) { controller.removeListener(listener); controller = null; }
        if (controllerFuture != null) { MediaController.releaseFuture(controllerFuture); controllerFuture = null; }

    }

    void onDestroy() { io.shutdownNow(); onStop(); }
    void onSaveInstanceState(Bundle state) {
        state.putString("bindingId", bindingId); state.putBoolean("locked", locked); state.putBoolean("playbackDetails", detailsOpen);
    }

    void applyScreenFlag() {
        if (config.keepScreenOn) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void settings() {
        SettingsDialog.show(this, config, updated -> {
            config = updated; store.saveSettings(config); pad.config = config; setSpeed(config.clamp(pad.speed)); applyScreenFlag(); pad.invalidate();
        });
    }

    private void setSpeed(float value) {
        value = config.clamp(value); pad.setSpeed(value); store.playback.edit().putFloat("speed", value).apply();
        updateSpeedButtons();
        if (controller != null) controller.setPlaybackParameters(new PlaybackParameters(value, config.preservePitch ? 1f : value));
    }

    private Track currentTrack() {
        if (controller == null || controller.getCurrentMediaItem() == null) return null;
        String id = controller.getCurrentMediaItem().mediaId;
        for (Track track : tracks) if (track.id.equals(id)) return track;
        return null;
    }

    private void render() {
        if (pad == null) return;
        libraryCount.setText(getResources().getQuantityString(R.plurals.track_count, tracks.size(), tracks.size()));
        detailsToggle.setExpanded(detailsOpen);
        details.setVisibility(detailsOpen ? View.VISIBLE : View.GONE);
        Track track = currentTrack();
        boolean empty = tracks.isEmpty();
        sample.setVisibility(empty && !libraryReadFailed ? View.VISIBLE : View.GONE);
        sample.setEnabled(controller != null && !busy);
        transport.setVisibility(empty ? View.GONE : View.VISIBLE);
        previous.setEnabled(controller != null && tracks.size() > 1);
        next.setEnabled(controller != null && tracks.size() > 1);
        play.setEnabled(controller != null);
        mode.setEnabled(controller != null && !empty);
        if (track == null && !empty) track = tracks.get(0);
        title.setText(track == null ? getString(R.string.add_to_library) : track.displayTitle());
        artist.setMaxLines(empty ? 3 : 1);
        artist.setText(track == null ? getString(R.string.track_sources)
                : track.artist.isEmpty() ? L.t("本地音频") : track.artist);
        boolean playing = controller != null && controller.getPlayWhenReady() && controller.getPlayerError() == null
                && controller.getPlaybackState() != Player.STATE_ENDED;
        play.symbol(playing ? "pause" : "play", playing ? L.t("暂停") : L.t("播放"));
        if (controller != null) {
            pad.setSpeed(controller.getPlaybackParameters().speed);
            mode.setText(controller.getShuffleModeEnabled() ? L.t("随机播放") : controller.getRepeatMode() == Player.REPEAT_MODE_ONE ? L.t("单曲循环") : L.t("列表循环"));
        }
        updateSpeedButtons();
        String message = track == null ? L.t("首次使用，先添加你的音乐") : track.isLocal() ? L.t("本地音频，可离线播放") : L.t("网易云在线音频，将使用网络流量");
        if (controller != null && controller.getPlaybackState() == Player.STATE_BUFFERING) message = L.t("正在缓冲…");
        if (controller != null && controller.getPlayerError() != null) message = getString(R.string.audio_retry_or_bind);
        if (busy) message = L.t("正在导入，请稍候…");
        boolean transientStatus = controller != null && (controller.getPlaybackState() == Player.STATE_BUFFERING || controller.getPlayerError() != null);
        status.setVisibility(detailsOpen || transientStatus || busy ? View.VISIBLE : View.GONE);
        status.setText(message); renderProgress();
    }

    private void renderProgress() {
        if (controller == null || seeking || seek == null) return;
        long total = controller.getDuration(), position = controller.getCurrentPosition();
        boolean available = total > 0 && total != C.TIME_UNSET;
        seek.setEnabled(available);
        int progress = available ? (int) Math.min(1000, position * 1000 / total) : 0;
        if (seek.getProgress() != progress) seek.setProgress(progress);
        String currentTime = time(position), totalTime = available ? time(total) : "–:––";
        if (!elapsed.getText().toString().equals(currentTime)) elapsed.setText(currentTime);
        if (!duration.getText().toString().equals(totalTime)) duration.setText(totalTime);
    }

    private static String time(long ms) { long s = Math.max(0, ms / 1000); return String.format(Locale.US, "%d:%02d", s / 60, s % 60); }

    private boolean connected() {
        if (controller != null) return true;
        toast(L.t("播放器正在连接，请稍候")); return false;
    }

    private void togglePlay() {
        if (!connected()) return;
        if (tracks.isEmpty()) { showLibrary(); return; }
        if (controller.getPlayWhenReady() && controller.getPlaybackState() != Player.STATE_ENDED && controller.getPlayerError() == null) controller.pause();
        else {
            if (controller.getPlaybackState() == Player.STATE_IDLE || controller.getPlayerError() != null) controller.prepare();
            if (controller.getPlaybackState() == Player.STATE_ENDED) controller.seekTo(0);
            controller.play();
        }
    }

    private void skip(boolean next) {
        if (!connected() || tracks.isEmpty()) return;
        if (next) controller.seekToNextMediaItem(); else controller.seekToPreviousMediaItem();
        if (controller.getPlaybackState() == Player.STATE_IDLE) controller.prepare();
    }

    private void cycleMode() {
        if (!connected()) return;
        if (controller.getShuffleModeEnabled()) { controller.setShuffleModeEnabled(false); controller.setRepeatMode(Player.REPEAT_MODE_ALL); }
        else if (controller.getRepeatMode() == Player.REPEAT_MODE_ALL) controller.setRepeatMode(Player.REPEAT_MODE_ONE);
        else { controller.setRepeatMode(Player.REPEAT_MODE_ALL); controller.setShuffleModeEnabled(true); }
    }

    private void commitLibrary(List<Track> next) {
        if (libraryReadFailed) { toast(L.t("曲库数据异常，已保留原数据，请先修复后再导入")); return; }
        try { store.save(next); } catch (Exception e) { toast(L.t("曲库保存失败，未更改列表")); return; }
        Track current = currentTrack();
        boolean wasPlaying = controller != null && controller.getPlayWhenReady();
        long position = controller == null ? 0 : controller.getCurrentPosition();
        tracks = next;
        pendingQueueSync = controller == null;
        if (controller != null) {
            if (tracks.isEmpty()) { controller.stop(); controller.clearMediaItems(); }
            else {
                int index = 0; boolean kept = false;
                List<MediaItem> items = new ArrayList<>();
                for (Track t : tracks) {
                    if (current != null && t.id.equals(current.id)) { index = items.size(); kept = true; }
                    items.add(t.mediaItem());
                }
                controller.setMediaItems(items, index, kept ? position : 0); controller.prepare(); controller.setPlayWhenReady(wasPlaying);
            }
        }
        render();
    }

    private void showLibrary() {
        LinearLayout content = MusicUi.column(this); int margin = MusicUi.dp(this, 16); content.setPadding(margin, 0, margin, 0);
        LinearLayout actions = MusicUi.row(this);
        AlertDialog dialog = Ui.dialog(this, L.t("曲库")).setView(content).setNegativeButton(L.t("关闭"), null).create();
        Button local = MusicUi.button(this, L.t("+ 本地音频"), () -> { dialog.dismiss(); pickAudio(null); });
        Button netease = MusicUi.button(this, L.t("+ 网易云歌单"), () -> { dialog.dismiss(); showNetease(""); });
        local.setEnabled(!busy && !libraryReadFailed);
        netease.setEnabled(!busy && !libraryReadFailed);
        if (getResources().getConfiguration().screenWidthDp < 360 || getResources().getConfiguration().fontScale > 1.15f) {
            actions.setOrientation(LinearLayout.VERTICAL);
            actions.addView(local);
            actions.addView(netease);
        } else {
            actions.addView(local, Ui.actionParams(this));
            actions.addView(netease, Ui.actionParams(this));
        }
        content.addView(actions);
        TextView hint = MusicUi.text(this, tracks.isEmpty() ? L.t("添加音乐后就能开始，文件保留在原位置。") : L.t("点击播放，长按绑定本地文件或移除。"), 12, MusicUi.MUTED);
        hint.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        if (libraryReadFailed) hint.setText(L.t("曲库读取失败，已停止写入以保留原数据"));
        content.addView(hint);
        List<Track> snapshot = new ArrayList<>(tracks);
        Track selected = currentTrack();
        ListView list = new ListView(this); list.setDividerHeight(MusicUi.dp(this, 1));
        list.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return snapshot.size(); }
            @Override public Object getItem(int index) { return snapshot.get(index); }
            @Override public long getItemId(int index) { return index; }
            @Override public View getView(int index, View recycled, android.view.ViewGroup parent) {
                Track t = snapshot.get(index); LinearLayout row = MusicUi.column(StridePage.this); row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(MusicUi.dp(StridePage.this, 8), MusicUi.dp(StridePage.this, 10), MusicUi.dp(StridePage.this, 8), MusicUi.dp(StridePage.this, 10));
                boolean current = selected != null && t.id.equals(selected.id);
                TextView name = MusicUi.metadata(StridePage.this, String.format(Locale.CHINA, "%02d  %s", index + 1, t.displayTitle()), Ui.BODY_SP, current ? Ui.BLUE : MusicUi.TEXT);
                if (current) name.setTypeface(Typeface.DEFAULT_BOLD);
                name.setMaxLines(2);
                name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                row.addView(name);
                String credit = t.artist.isEmpty() ? "" : t.artist + " / ";
                row.addView(MusicUi.metadata(StridePage.this, credit + (t.isLocal() ? L.t("本地") : L.t("在线，部分曲目可能受限")), Ui.BODY_SP, MusicUi.MUTED));
                return row;
            }
        });
        list.setOnItemClickListener((parent, view, index, id) -> {
            if (!connected()) return;
            controller.seekTo(index, 0); controller.prepare(); controller.play(); dialog.dismiss();
        });
        list.setOnItemLongClickListener((parent, view, index, id) -> { dialog.dismiss(); trackActions(snapshot.get(index)); return true; });
        if (!tracks.isEmpty()) {
            int maxHeight = Math.max(120, Math.min(380, getResources().getConfiguration().screenHeightDp / 2));
            content.addView(list, MusicUi.size(this, -1, Math.min(maxHeight, tracks.size() * 92)));
        }
        dialog.show();
    }

    private void trackActions(Track track) {
        Ui.dialog(this, track.displayTitle()).setItems(new String[]{L.t("绑定 / 更换本地音频"), L.t("从曲库移除")}, (dialog, choice) -> {
            if (choice == 0) pickAudio(track.id);
            else { List<Track> next = new ArrayList<>(tracks); next.removeIf(t -> t.id.equals(track.id)); commitLibrary(next); }
        }).setNegativeButton(L.t("取消"), null).show();
    }

    private void pickAudio(String id) {
        if (busy) { toast(L.t("正在导入，请稍候")); return; }
        bindingId = id;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*")
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, id == null)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try { startActivityForResult(intent, 100); } catch (android.content.ActivityNotFoundException e) { toast(L.t("系统没有可用的文件选择器")); }
    }

    void onActivityResult(int request, int result, Intent data) {

        if (request != 100 || result != Activity.RESULT_OK || data == null) return;
        List<Uri> uris = new ArrayList<>(); ClipData clip = data.getClipData();
        if (clip != null) for (int i = 0; i < clip.getItemCount(); i++) uris.add(clip.getItemAt(i).getUri());
        else if (data.getData() != null) uris.add(data.getData());
        if (uris.isEmpty()) return;
        String bind = bindingId; bindingId = null; busy = true; render();
        io.execute(() -> {
            List<Track> added = new ArrayList<>(); List<String> errors = new ArrayList<>();
            for (Uri uri : uris) try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                added.add(LocalAudio.read(this, uri));
            } catch (Exception e) { errors.add(e.getMessage() == null ? L.t("文件不可读或无法保留访问权限") : e.getMessage()); }
            handler.post(() -> {
                if (isDestroyed()) return;
                busy = false;
                if (!added.isEmpty()) {
                    if (bind != null) {
                        List<Track> next = new ArrayList<>(tracks);
                        for (int i = 0; i < next.size(); i++) if (next.get(i).id.equals(bind)) next.set(i, next.get(i).withLocal(added.get(0)));
                        commitLibrary(next); toast(L.t("已绑定本地音频"));
                    } else { commitLibrary(LibraryOps.merge(tracks, added)); toast(L.t("已读取 ") + added.size() + L.t(" 首本地音频，同名曲目已尝试匹配")); }
                }
                render();
                if (!errors.isEmpty()) new Ui.LocalDialog(this).setTitle(errors.size() + L.t(" 个文件未导入"))
                        .setMessage(String.join("\n", errors.subList(0, Math.min(3, errors.size())))).setPositiveButton(L.t("知道了"), null).show();
            });
        });
    }

    private void showNetease(String initial) {
        if (busy) { toast(L.t("正在导入，请稍候")); return; }
        EditText input = new EditText(this); input.setText(initial); input.setHint(L.t("粘贴歌单链接、分享文本或数字 ID"));
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        LinearLayout form = MusicUi.column(this); int p = MusicUi.dp(this, 24); form.setPadding(p, 0, p, 0);
        form.addView(MusicUi.text(this, getString(R.string.playlist_availability), Ui.BODY_SP, MusicUi.MUTED));
        form.addView(input, MusicUi.size(this, -1, 96));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(form);
        AlertDialog dialog = Ui.dialog(this, L.t("导入网易云歌单")).setView(scroll).setNegativeButton(L.t("取消"), null).setPositiveButton(L.t("导入"), null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String text = input.getText().toString().trim();
            if (text.isEmpty()) { input.setError(L.t("请输入歌单链接或 ID")); return; }
            dialog.dismiss(); busy = true; render();
            io.execute(() -> {
                try {
                    NeteaseClient.Playlist playlist = new NeteaseClient().fetch(text);
                    handler.post(() -> {
                        if (isDestroyed()) return;
                        busy = false; commitLibrary(LibraryOps.merge(tracks, playlist.tracks));
                        String message = L.t("已导入《") + playlist.name + L.t("》的 ") + playlist.tracks.size() + L.t(" 首歌曲。");
                        if (playlist.total > playlist.tracks.size()) message += L.t("平台只返回了部分曲目（歌单共 ") + playlist.total + L.t(" 首）。");
                        Ui.dialog(this, L.t("歌单已导入")).setMessage(message + "\n" + getString(R.string.playlist_usage))
                                .setPositiveButton(L.t("查看曲库"), (d, which) -> showLibrary()).show();
                    });
                } catch (Exception e) {
                    handler.post(() -> {
                        if (isDestroyed()) return;
                        busy = false; render();
                        new Ui.LocalDialog(this).setTitle(L.t("导入未完成")).setMessage(e instanceof java.net.UnknownHostException ? L.t("无法连接网络，请检查网络后重试") : e.getMessage())
                                .setPositiveButton(L.t("重试"), (d, which) -> showNetease(text)).setNegativeButton(L.t("取消"), null).show();
                    });
                }
            });
        }));
        dialog.show();
    }

    private void toast(String text) { Toast.makeText(this, L.t(text), Toast.LENGTH_LONG).show(); }
}
