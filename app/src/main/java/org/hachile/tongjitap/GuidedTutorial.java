package org.hachile.tongjitap;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.*;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import java.util.function.IntConsumer;

@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
final class GuidedTutorial {
    final LinearLayout root;
    private final Activity host;
    private final IntConsumer finished;
    private final Runnable copyGroup;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int track = -1, step;
    private int duration = 50, delay = 500, repeats = 2;
    private SpeedConfig config = new SpeedConfig();
    private float speed = 1;
    private MediaPlayer player;
    private AudioFocusRequest audioFocus;
    private AlertDialog dialog;
    private FrameLayout stage;
    private LinearLayout page, help;
    private View target;
    private Button continueButton;
    private boolean closed;

    GuidedTutorial(Activity host, Bundle state, IntConsumer finished, Runnable copyGroup) {
        this.host = host; this.finished = finished; this.copyGroup = copyGroup; root = Ui.column(host); root.setBackgroundColor(Ui.BG);
        if (state != null) {
            track = state.getInt("guide.track", -1); step = state.getInt("guide.step", 0);
            duration = state.getInt("guide.duration", 50); delay = state.getInt("guide.delay", 500); repeats = state.getInt("guide.repeats", 2);
            speed = state.getFloat("guide.speed", 1);
        }
        if (track < -1 || track > 2) track = -1;
        step = Math.max(0, Math.min(step, total())); render();
    }
    void save(Bundle state) {
        state.putInt("guide.track", track); state.putInt("guide.step", step);
        state.putInt("guide.duration", duration); state.putInt("guide.delay", delay); state.putInt("guide.repeats", repeats); state.putFloat("guide.speed", speed);
    }
    void pause() {
        if (player != null && player.isPlaying()) player.pause();
        if (audioFocus != null) { host.getSystemService(AudioManager.class).abandonAudioFocusRequest(audioFocus); audioFocus = null; }
    }
    void close() { closed = true; handler.removeCallbacksAndMessages(null); if (dialog != null) dialog.dismiss(); pause(); if (player != null) { player.release(); player = null; } }
    private int total() { return track == Tabs.RELAY ? 4 : 5; }
    private String name() { return BlueUi.tabLabel(track); }
    private void next() { step++; render(); }
    private void render() {
        if (closed) return; handler.removeCallbacksAndMessages(null); root.removeAllViews(); root.setOrientation(LinearLayout.VERTICAL); target = null;
        if (track == -1) { chooser(); return; }
        if (step >= total()) { completion(); return; }
        boolean landscape = host.getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        if (landscape) root.setOrientation(LinearLayout.HORIZONTAL);
        stage = new FrameLayout(host); root.addView(stage,landscape ? new LinearLayout.LayoutParams(0,-1,1) : new LinearLayout.LayoutParams(-1,0,1));
        ScrollView scroll = new ScrollView(host); scroll.setFillViewport(true); page = Ui.column(host); int p = Ui.dp(host,20); page.setPadding(p,p,p,p);
        scroll.addView(page); stage.addView(scroll);
        page.addView(Ui.title(host,name())); page.addView(Ui.text(host,"新手练习：示例内容不会保存到实际配置",Ui.MUTED)); Ui.gap(page,16);
        help = Ui.card(host); int h = Ui.dp(host,16); help.setPadding(h,h,h,h);
        ScrollView helpScroll = new ScrollView(host) {
            @Override protected void onMeasure(int width, int height) {
                if (!landscape) {
                    int available = root.getHeight() > 0 ? root.getHeight() : host.getResources().getDisplayMetrics().heightPixels;
                    height = MeasureSpec.makeMeasureSpec(Math.min(MeasureSpec.getSize(height), available * 45 / 100), MeasureSpec.AT_MOST);
                }
                super.onMeasure(width, height);
            }
        };
        helpScroll.addView(help); root.addView(helpScroll,landscape ? new LinearLayout.LayoutParams(0,-1,1) : new LinearLayout.LayoutParams(-1,-2));
        if (track == 0) loop(); else if (track == 1) stride(); else relay();
        help.addView(Ui.button(host,"退出教程",false,v -> leave()));
        if (target != null) {
            View focus = target; CoachOverlay shade = new CoachOverlay(host,focus); stage.addView(shade,new FrameLayout.LayoutParams(-1,-1));
            root.post(() -> { if (!closed && focus.isAttachedToWindow()) { focus.requestRectangleOnScreen(new Rect(0,0,focus.getWidth(),focus.getHeight()),true); shade.invalidate(); focus.requestFocus(); } });
        }
    }
    private void chooser() {
        ScrollView scroll = new ScrollView(host); LinearLayout choices = Ui.column(host); int p=Ui.dp(host,24); choices.setPadding(p,p,p,p); scroll.addView(choices); root.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
        choices.addView(Ui.title(host,"你想先学哪个功能？")); Ui.gap(choices,12);
        choices.addView(Ui.text(host,"选一个，跟着高亮提示亲手试一遍。其他教程随时可以在“更多”查看。",Ui.MUTED)); Ui.gap(choices,24);
        String[] labels = {"设置连点步骤", "滑动调整音乐倍速", "设置 Wi-Fi 定时任务"};
        BlueUi.Mark.Kind[] icons = {BlueUi.Mark.Kind.TARGET, BlueUi.Mark.Kind.NOTE, BlueUi.Mark.Kind.WIFI};
        for (int choice : Tabs.ORDER) {
            if (choice == Tabs.MORE) continue;
            LinearLayout card = BlueUi.group(host);
            card.addView(new BlueUi.Row(host, L.t(labels[choice]), "", () -> {
                track = choice;
                step = 0;
                render();
            }, true, icons[choice]));
            choices.addView(card);
            Ui.gap(choices, 12);
        }
        choices.addView(Ui.button(host,"稍后再学",false,v->leave()));
    }
    private void completion() {
        pause(); ScrollView scroll=new ScrollView(host); LinearLayout done=Ui.column(host);int p=Ui.dp(host,24);done.setPadding(p,p,p,p);scroll.addView(done);root.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
        done.addView(Ui.title(host,"练习完成")); Ui.gap(done,16);
        done.addView(Ui.heading(host,name()));
        done.addView(Ui.text(host,"其他工具的教程可以在“更多”中随时查看。",Ui.INK));
        done.addView(Ui.button(host,"QQ 交流群："+MainActivity.QQ_GROUP,true,v->copyGroup.run()));
        done.addView(Ui.button(host,"开始使用",true,v->finished.accept(track)));
        done.addView(Ui.button(host,"查看其他教程",false,v->{track=-1;step=0;render();}));
    }
    private void leave() { pause(); finished.accept(track < 0 ? 0 : track); }
    private void hint(String text) { help.addView(Ui.heading(host,(step+1)+" / "+total())); help.addView(Ui.text(host,text,Ui.INK)); }
    private Button action(String label, int at, Runnable click) {
        Button button=Ui.button(host,label,true,v->click.run()); button.setEnabled(step==at); page.addView(button); if(step==at)target=button;return button;
    }
    private void loop() {
        action("选择应用", 0, () -> Ui.dialog(host, "目标应用")
                .setItems(new String[]{L.t("示例计数器")}, (d, i) -> next()).show());
        if (step > 0) page.addView(Ui.text(host, "示例计数器", Ui.INK));
        action("添加步骤", 1, this::timing);
        if (step > 1) page.addView(Ui.text(host, host.getString(R.string.tap_timing, duration, delay), Ui.MUTED));
        action("循环次数", 2, this::loops);
        if (step > 2) page.addView(Ui.text(host, "× " + repeats, Ui.BLUE));
        action("打开悬浮控制面板", 3, this::next);
        if (step == 4) {
            action("开始", 4, () -> Ui.dialog(host, "示例计数器")
                    .setMessage(L.t("模拟点击次数") + "  " + repeats)
                    .setPositiveButton("完成", (d, i) -> next()).show());
        }
        String[] tips = {"选择示例应用。实际运行时切出目标应用就会停止。",
                "这里已选好示例坐标。设置每次按住和等待的时间。",
                "选择整组步骤要重复多少次。", "打开控制面板。实际使用时需先开启无障碍服务。",
                "在目标应用内点开始。练习只会显示预计点击次数。"};
        hint(tips[step]);
    }
    private void timing() {
        LinearLayout form=Ui.column(host); EditText press=number(form,"按住时长（毫秒）",duration), wait=number(form,"等待时间（毫秒）",delay);
        showForm("编辑按住和等待时间",form,()->{int a=positive(press,1,10000),b=positive(wait,0,3600000);duration=a;delay=b;});
    }
    private void loops() { LinearLayout form=Ui.column(host);EditText count=number(form,"循环次数",repeats);showForm("设置循环次数",form,()->repeats=positive(count,1,100000)); }
    private EditText number(LinearLayout form,String label,int value){form.addView(Ui.text(host,label,Ui.MUTED));EditText e=new EditText(host);e.setTextSize(Ui.BODY_SP);e.setText(String.valueOf(value));e.setContentDescription(L.t(label));e.setInputType(InputType.TYPE_CLASS_NUMBER);e.setSelectAllOnFocus(true);form.addView(e);return e;}
    private int positive(EditText field,int min,int max){try{int n=Integer.parseInt(field.getText().toString());if(n<min||n>max)throw new NumberFormatException();return n;}catch(NumberFormatException e){field.setError(L.t("请输入范围内的整数")+" ("+min+"–"+max+")");throw new IllegalArgumentException();}}
    private void showForm(String title,LinearLayout form,Runnable save){int p=Ui.dp(host,20);form.setPadding(p,p,p,p);dialog=Ui.dialog(host,title).setView(form).setNegativeButton("取消",null).setPositiveButton("保存",null).create();dialog.show();dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{try{save.run();dialog.dismiss();next();}catch(IllegalArgumentException ignored){}});}
    private void stride() {
        action("曲库",0,()->{dialog=Ui.dialog(host,"添加音乐").setMessage("正式使用时，可以导入本地音频或添加网易云歌单。现在先用一段示例节拍练习。").setNegativeButton("取消",null).setPositiveButton("载入示例节拍",(d,w)->next()).show();});
        page.addView(Ui.text(host,step>0?"示例节拍":"先从曲库添加音乐",Ui.INK));
        action("播放",1,()->{play();next();});
        GesturePad pad=new GesturePad(host,config,value->{speed=value; if(player!=null&&player.isPlaying())player.setPlaybackParams(new PlaybackParams().setSpeed(value).setPitch(config.preservePitch?1:value));if(continueButton!=null)continueButton.setEnabled(Math.abs(value-1)>.04f);});
        pad.setSpeed(speed);pad.setEnabled(step==2);pad.setLocked(step!=2);page.addView(pad,new LinearLayout.LayoutParams(-1,Ui.dp(host,210)));if(step==2)target=pad;
        action("调速设置",3,()->dialog=SettingsDialog.show(host,config,updated->{config=updated;handler.post(this::next);}));
        action("暂停",4,()->{pause();next();});
        String[] tips={"打开曲库，先载入示例节拍。自己的音乐也从这里添加。","点击播放，听听这段节拍。","在亮着的调速区域左右滑动，亲手改变一次倍速，再点“继续”。","打开调速设置，试着调整速度范围或手势，再点保存。","点击暂停结束练习。正式播放时也可以在后台或用耳机控制。"};hint(tips[step]);
        continueButton=null;if(step==2){continueButton=Ui.button(host,"继续",true,v->next());continueButton.setEnabled(Math.abs(speed-1)>.04f);help.addView(continueButton);}
    }
    private void play() {
        try {
            audioFocus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setOnAudioFocusChangeListener(change -> { if (change < 0) pause(); }, handler).build();
            if (host.getSystemService(AudioManager.class).requestAudioFocus(audioFocus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
                throw new IllegalStateException("Preview audio focus unavailable");
            if (player == null) { player = MediaPlayer.create(host, R.raw.tutorial_beat); if (player != null) player.setLooping(true); }
            if (player == null) throw new IllegalStateException("Preview audio unavailable");
            player.setVolume(.35f,.35f); player.start();
        } catch (RuntimeException e) { pause(); Toast.makeText(host,L.t("暂时无法试听，仍可练习调速"),Toast.LENGTH_LONG).show(); }
    }
    private void relay() {
        action("关闭 Wi-Fi", 0, this::next);
        action("15 分钟", 1, this::next);
        action("开始计时", 2, this::next);
        if (step == 3) action("取消定时", 3, this::next);
        String[] tips = {"选择到时要执行的动作，练习不会更改网络。",
                "选择等待时间。", "开始一次定时。Android 10 及以上到时需点通知确认。",
                "点此取消计时。取消后不会再收到提醒。"};
        hint(tips[step]);
    }
}
