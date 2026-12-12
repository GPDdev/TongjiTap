package org.hachile.tongjitap;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.GestureDetector;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.Locale;

@android.annotation.SuppressLint("ViewConstructor") // Programmatic view requiring speed config and callback.
final class GesturePad extends View {
    static final float VALUE_CENTER = .382f;
    private boolean sideControls;
    interface Listener { void onSpeed(float speed); }
    SpeedConfig config;
    float speed = 1f;
    boolean locked;
    private final Listener listener;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final GestureDetector detector;
    private float downX, downY, initial;
    private boolean tracking, dragging, suppressTouch;
    private long downTime, lastUpdate;
    private final int slop;

    GesturePad(Context context, SpeedConfig config, Listener listener) {
        super(context); this.config = config; this.listener = listener;
        setFocusable(true); setClickable(true);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        detector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onDoubleTap(MotionEvent e) {
                if (!locked && GesturePad.this.config.doubleTapReset) update(GesturePad.this.config.clamp(1f));
                tracking = false; suppressTouch = true; return true;
            }
        });
        describe();
    }

    void setSideControls(boolean value) { sideControls = value; invalidate(); }
    void step(float increment) {
        if (!locked) update(config.clamp(speed + increment));
    }
    void setSpeed(float value) { speed = value; describe(); invalidate(); }
    void setLocked(boolean value) { locked = value; tracking = false; describe(); invalidate(); }
    private void describe() {
        String direction = config.vertical ? (config.reverse ? L.t("向下滑动加速，向上减速") : L.t("向上滑动加速，向下减速"))
                : (config.reverse ? L.t("向左滑动加速，向右减速") : L.t("向右滑动加速，向左减速"));
        setContentDescription(String.format(Locale.CHINA, L.t("调速区域，当前 %.2f 倍。%s"), speed,
                locked ? L.t("手势已锁定") : direction + L.t("，可使用辅助功能增减倍速")));
    }

    private void update(float value) {
        if (value == speed) return;
        if (config.haptics && Math.round(value * 20) != Math.round(speed * 20)) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        setSpeed(value); listener.onSpeed(value);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (locked) return false;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
        if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) getParent().requestDisallowInterceptTouchEvent(false);
        if (e.getPointerCount() > 1) { tracking = false; dragging = false; invalidate(); return true; }
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) suppressTouch = false;
        detector.onTouchEvent(e);
        if (suppressTouch) return true;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                tracking = true; dragging = false; initial = speed;
                downX = e.getX(); downY = e.getY(); downTime = e.getEventTime();
                getParent().requestDisallowInterceptTouchEvent(true); break;
            case MotionEvent.ACTION_MOVE:
                if (!tracking) break;
                float delta = config.vertical ? downY - e.getY() : e.getX() - downX;
                float orthogonal = config.vertical ? e.getX() - downX : e.getY() - downY;
                if (!dragging && Math.abs(orthogonal) > slop && Math.abs(orthogonal) > Math.abs(delta)) {
                    tracking = false;
                    getParent().requestDisallowInterceptTouchEvent(false);
                    break;
                }
                if (!dragging) {
                    if (config.holdToDrag && e.getEventTime() - downTime < 200) {
                        if (Math.hypot(e.getX() - downX, e.getY() - downY) > slop) tracking = false;
                        break;
                    }
                    if (Math.abs(delta) <= slop) break;
                    dragging = true;
                }
                if (e.getEventTime() - lastUpdate >= 32) {
                    update(config.drag(initial, delta, config.vertical ? getHeight() : getWidth()));
                    lastUpdate = e.getEventTime();
                }
                invalidate(); break;
            case MotionEvent.ACTION_UP:
                if (tracking && dragging) update(config.drag(initial, config.vertical ? downY - e.getY() : e.getX() - downX,
                        config.vertical ? getHeight() : getWidth()));
                if (tracking && !dragging) performClick();
                tracking = false; dragging = false; invalidate();
                getParent().requestDisallowInterceptTouchEvent(false); break;
            case MotionEvent.ACTION_CANCEL:
                tracking = false; dragging = false; invalidate(); getParent().requestDisallowInterceptTouchEvent(false); break;
        }
        return true;
    }

    @Override public boolean performClick() { super.performClick(); return true; }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.SeekBar");
        info.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_FLOAT, config.min, config.max, speed));
        if (!locked) {
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS);
        }
    }

    @Override public boolean performAccessibilityAction(int action, Bundle args) {
        if (!locked && action == AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId()
                && args != null && args.containsKey(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE)) {
            update(config.clamp(args.getFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE)));
            return true;
        }
        if (!locked && (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD || action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)) {
            update(config.clamp(speed + (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ? .01f : -.01f))); return true;
        }
        return super.performAccessibilityAction(action, args);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth(), height = getHeight();
        float density = getResources().getDisplayMetrics().density;
        float sp = getResources().getDisplayMetrics().scaledDensity;
        float inset = 22 * density;
        int accent = locked ? MusicUi.MUTED : MusicUi.ACCENT;
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setColor(MusicUi.TEXT);
        paint.setTextSize(Ui.SUBTITLE_SP * sp);
        drawLabel(canvas, locked ? L.t("手势已锁定") : L.t("播放倍速"), height * .145f, width - inset * 2);

        paint.setColor(accent);
        paint.setTextSize(Math.min(62 * density, height * .32f));
        float speedWidth = width - (sideControls ? 134 * density : inset * 2);
        drawLabel(canvas, String.format(Locale.US, "%.2f×", speed), height * VALUE_CENTER, speedWidth);

        float left = inset, right = width - inset, baseline = height * .665f;
        float progress = Math.max(0f, Math.min(1f, (speed - config.min) / (config.max - config.min)));
        boolean flipped = config.reverse && !config.vertical;
        float thumb = left + (right - left) * (flipped ? 1f - progress : progress);
        float start = flipped ? right : left;
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(getContext().getColor(R.color.wave));
        paint.setStrokeWidth(3 * density);
        canvas.drawLine(left, baseline, right, baseline, paint);
        paint.setColor(accent);
        canvas.drawLine(start, baseline, thumb, baseline, paint);
        int divisions = width < 330 * density ? 30 : 40;
        for (int i = 0; i <= divisions; i++) {
            float x = left + (right - left) * i / divisions;
            boolean major = i % 5 == 0;
            boolean passed = flipped ? x >= thumb : x <= thumb;
            paint.setColor(passed ? accent : MusicUi.MUTED);
            paint.setAlpha(major ? 200 : 76);
            paint.setStrokeWidth((major ? 1.6f : 1f) * density);
            canvas.drawLine(x, baseline - (major ? 14 : 8) * density, x, baseline - 4 * density, paint);
        }
        paint.setColor(Ui.SURFACE);
        canvas.drawCircle(thumb, baseline, 9 * density, paint);
        paint.setColor(accent);
        canvas.drawCircle(thumb, baseline, 6.5f * density, paint);

        paint.setTypeface(Typeface.DEFAULT);
        paint.setColor(MusicUi.MUTED);
        paint.setTextSize(Ui.BODY_SP * sp);
        float limitsY = baseline + 9 * density - paint.ascent();
        paint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(String.format(Locale.US, "%.2f×", flipped ? config.max : config.min), left, limitsY, paint);
        paint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(String.format(Locale.US, "%.2f×", flipped ? config.min : config.max), right, limitsY, paint);
        if (locked) return;
        String hint = config.vertical ? L.t("上下滑动调速") : L.t("←  左右滑动调速  →");
        if (config.holdToDrag) hint = getContext().getString(config.vertical ? R.string.hold_vertical : R.string.hold_horizontal);
        float limitWidth = paint.measureText("0.00×") + 6 * density;
        float hintCenter = limitsY + (paint.ascent() + paint.descent()) / 2;
        float space = right - left - 2 * limitWidth;
        if (paint.measureText(hint) > space) {
            hintCenter = height - 10 * density - (paint.descent() - paint.ascent()) / 2;
            if (hintCenter + (paint.ascent() - paint.descent()) / 2 < limitsY + paint.descent()) return;
            space = width - 24 * density;
        }
        paint.setTextAlign(Paint.Align.CENTER);
        drawLabel(canvas, hint, hintCenter, space);
    }

    private void drawLabel(Canvas canvas, String text, float centerY, float maxWidth) {
        float measured = paint.measureText(text);
        if (measured > maxWidth && maxWidth > 0) paint.setTextSize(paint.getTextSize() * maxWidth / measured);
        float baseline = centerY - (paint.ascent() + paint.descent()) / 2;
        canvas.drawText(text, getWidth() / 2f, baseline, paint);
    }
}
