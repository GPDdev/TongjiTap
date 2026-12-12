package org.hachile.tongjitap;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Summary of the actual sequence, including all waits except the final one. */
@android.annotation.SuppressLint("ViewConstructor") // Created programmatically with a validated draft.
final class TapSummary extends FrameLayout {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path pointer = new Path();

    TapSummary(Context context, Store.Draft draft) {
        super(context);
        int[] colors = Ui.dark ? new int[]{0xff193876, 0xff274eac} : new int[]{0xff1d4dcc, 0xff4077f2};
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        bg.setCornerRadius(Ui.dp(context, 24));
        setBackground(bg);
        setClipToOutline(true);
        setWillNotDraw(false);
        LinearLayout body = Ui.column(context);
        boolean compact = getResources().getConfiguration().screenHeightDp < 800;
        int padding = Ui.dp(context, compact ? 14 : 22);
        body.setPadding(Ui.dp(context, 22), padding, Ui.dp(context, 110), padding);
        int count = draft.steps.size();
        TextView caption = Ui.text(context, L.t("计划点击次数"), 0xffe0ebff);
        body.addView(caption);
        Ui.gap(body, 3);
        TextView total = Ui.title(context, String.format(java.util.Locale.getDefault(), "%,d", (long) count * draft.loops));
        total.setTextColor(Color.WHITE);

        String detail = count == 0 ? L.t("添加步骤后可估算时长") : estimate(context, draft);
        TextView estimate = Ui.text(context, detail, 0xffe6eeff);
        if (compact && L.language.equals("zh") && (long) count * draft.loops < 10000
                && getResources().getConfiguration().screenWidthDp >= 380
                && getResources().getConfiguration().fontScale <= 1.05f) {
            LinearLayout row = MusicUi.row(context);
            row.addView(total);
            estimate.setPadding(Ui.dp(context, 14), 0, 0, 0);
            row.addView(estimate);
            body.addView(row);
        } else {
            body.addView(total);
            Ui.gap(body, 6);
            body.addView(estimate);
        }
        addView(body, new LayoutParams(-1, -2));
    }

    private static String estimate(Context context, Store.Draft draft) {
        long cycle = 0;
        for (ClickStep step : draft.steps) cycle += step.durationMs + step.waitMs;
        long duration = cycle * draft.loops - draft.steps.get(draft.steps.size() - 1).waitMs;
        long seconds = (duration + 999) / 1000;
        return context.getString(R.string.tap_estimate, String.format(java.util.Locale.ROOT,
                "%02d:%02d", seconds / 60, seconds % 60));
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float scale = getResources().getDisplayMetrics().density;
        canvas.save();
        canvas.translate(getWidth() - 74 * scale, getHeight() * .46f);
        canvas.scale(scale, scale);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f);
        for (int i = 0; i < 5; i++) {
            paint.setColor(Color.argb(115 - 20 * i, 214, 239, 255));
            canvas.drawCircle(0, 0, 16 + i * 17, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x46ffffff);
        canvas.drawCircle(0, 0, 17, paint);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(0, 0, 6, paint);
        pointer.reset();
        pointer.moveTo(8, 9); pointer.lineTo(46, 24); pointer.lineTo(31, 29);
        pointer.lineTo(26, 46); pointer.close();
        paint.setStyle(Paint.Style.FILL_AND_STROKE);
        paint.setStrokeWidth(3);
        paint.setStrokeJoin(Paint.Join.ROUND);
        canvas.drawPath(pointer, paint);
        canvas.restore();
    }
}
