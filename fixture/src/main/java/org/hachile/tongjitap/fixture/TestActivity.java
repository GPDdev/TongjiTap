package org.hachile.tongjitap.fixture;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;

/** A separate, permission-free target for end-to-end tests of user-selected taps. */
public final class TestActivity extends Activity {
    private TextView counter;
    private int count;

    @Override protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        FrameLayout screen = new FrameLayout(this);
        screen.setBackgroundColor(0xfff7f9fd);
        counter = new TextView(this);
        counter.setTextSize(30);
        counter.setTextColor(0xff152238);
        counter.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams label = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
        counter.setTranslationY(-dp(92));
        screen.addView(counter, label);

        Button add = new Button(this);
        add.setText("加一");
        add.setTextSize(20);
        add.setTextColor(0xffffffff);
        add.setBackgroundTintList(null);
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(20));
        shape.setColor(0xff2155d6);
        add.setBackground(shape);
        add.setOnClickListener(view -> showCount(count + 1));
        screen.addView(add, new FrameLayout.LayoutParams(dp(240), dp(76), Gravity.CENTER));
        setContentView(screen);
        showCount(savedState == null ? 0 : savedState.getInt("count"));
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        showCount(0);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt("count", count);
        super.onSaveInstanceState(out);
    }

    private void showCount(int value) {
        count = value;
        counter.setText("计数 " + value);
    }

    private int dp(int value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }
}
