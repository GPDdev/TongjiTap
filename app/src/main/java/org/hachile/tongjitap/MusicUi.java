package org.hachile.tongjitap;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

final class MusicUi {
    static int BG, SURFACE, LINE, TEXT, MUTED, ACCENT;
    static void apply() { BG = Ui.BG; SURFACE = Ui.SURFACE; LINE = Ui.LINE; TEXT = Ui.INK; MUTED = Ui.MUTED; ACCENT = Ui.BLUE; }
    static int dp(Context c, float value) { return Math.round(c.getResources().getDisplayMetrics().density * value); }

    static TextView text(Context c, String label, int size, int color) {
        TextView v = Ui.text(c, label, color); v.setTextSize(size >= 24 ? Ui.TITLE_SP : size >= 20 ? Ui.SUBTITLE_SP : Ui.BODY_SP);
        v.setGravity(Gravity.CENTER_VERTICAL); v.setFontFeatureSettings("tnum"); return v;
    }

    static Button button(Context c, String label, Runnable action) {
        return Ui.button(c, label, false, v -> action.run());
    }
    static TextView metadata(Context c, String label, int size, int color) {
        TextView v=Ui.literalText(c,label,color); v.setTextSize(size>=20?Ui.SUBTITLE_SP:Ui.BODY_SP);
        v.setGravity(Gravity.CENTER_VERTICAL); return v;
    }

    static LinearLayout column(Context c) { LinearLayout v = new LinearLayout(c); v.setOrientation(LinearLayout.VERTICAL); return v; }
    static LinearLayout row(Context c) { LinearLayout v = new LinearLayout(c); v.setGravity(Gravity.CENTER_VERTICAL); return v; }
    static LinearLayout.LayoutParams size(Context c, int w, int h) {
        return new LinearLayout.LayoutParams(w < 0 ? w : dp(c, w), h < 0 ? h : dp(c, h));
    }

    @android.annotation.SuppressLint("ViewConstructor") // Programmatic media control with action and description.
    static final class Icon extends View {
        String symbol;
        final boolean primary;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        Icon(Context c, String symbol, String description, boolean primary, Runnable action) {
            super(c); this.symbol = symbol; this.primary = primary;
            setContentDescription(description); setFocusable(true); setClickable(true);
            boolean step = symbol.equals("plus") || symbol.equals("minus");
            int fill = primary ? ACCENT : step ? SURFACE : android.graphics.Color.TRANSPARENT;
            setBackground(BlueUi.ripple(c, fill, 48));
            setTooltipText(description);
            setOnClickListener(v -> action.run());
        }
        void symbol(String value, String description) {
            if (value.equals(symbol) && description.contentEquals(getContentDescription())) return;
            symbol = value;
            setContentDescription(description);
            setTooltipText(description);
            invalidate();
        }

        @Override public void setEnabled(boolean enabled) {
            if (isEnabled() == enabled) return;
            super.setEnabled(enabled);
            setAlpha(enabled ? 1f : .52f);
            invalidate();
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.save(); canvas.translate(getWidth() / 2f, getHeight() / 2f);
            float unit = getResources().getDisplayMetrics().density * (primary ? 1.1f : .85f);
            canvas.scale(unit, unit);
            p.setColor(!isEnabled() ? MUTED : primary ? Ui.ON_BLUE : TEXT);
            p.setStrokeWidth(2.2f); p.setStrokeCap(Paint.Cap.ROUND); p.setStyle(Paint.Style.STROKE);
            path.reset();
            switch (symbol) {
                case "minus": case "plus":
                    p.setColor(isEnabled() ? ACCENT : MUTED);
                    p.setStrokeWidth(2.8f);
                    canvas.drawLine(-10, 0, 10, 0, p);
                    if (symbol.equals("plus")) canvas.drawLine(0, -10, 0, 10, p);
                    break;
                case "play":
                    p.setStyle(Paint.Style.FILL); path.moveTo(-6, -11); path.lineTo(11, 0); path.lineTo(-6, 11); path.close(); canvas.drawPath(path, p); break;
                case "pause":
                    p.setStyle(Paint.Style.FILL); canvas.drawRoundRect(-8, -10, -3, 10, 1, 1, p); canvas.drawRoundRect(3, -10, 8, 10, 1, 1, p); break;
                case "prev": case "next":
                    if (symbol.equals("prev")) canvas.scale(-1, 1);
                    p.setStyle(Paint.Style.FILL); path.moveTo(-8, -9); path.lineTo(5, 0); path.lineTo(-8, 9); path.close(); canvas.drawPath(path, p); canvas.drawRect(7, -9, 10, 9, p); break;
                case "settings":
                    for (int y = -8; y <= 8; y += 8) {
                        int knob = y == 0 ? 5 : -4;
                        canvas.drawLine(-11, y, knob - 3, y, p);
                        canvas.drawLine(knob + 3, y, 11, y, p);
                        canvas.drawCircle(knob, y, 3, p);
                    }
                    break;
                case "lock":
                    canvas.drawRoundRect(-8, -1, 8, 11, 3, 3, p); canvas.drawArc(-5, -12, 5, 6, 180, 180, false, p); break;
                default:
                    p.setStyle(Paint.Style.FILL); p.setTextSize(16); p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextAlign(Paint.Align.CENTER); canvas.drawText(symbol, 0, 6, p);
            }
            canvas.restore();
        }
        @Override public CharSequence getAccessibilityClassName() { return Button.class.getName(); }
    }
}
