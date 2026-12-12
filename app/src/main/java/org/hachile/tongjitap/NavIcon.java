package org.hachile.tongjitap;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

@android.annotation.SuppressLint("ViewConstructor") // Programmatic navigation icon with an explicit tab kind.
final class NavIcon extends View {
    private final int kind; private final boolean selected;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    NavIcon(Context c, int kind, boolean selected) { super(c); this.kind = kind; this.selected = selected; setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c); c.save(); c.scale(getWidth() / 24f, getHeight() / 24f);
        pen.setColor(selected ? Ui.BLUE : Ui.MUTED); pen.setStrokeWidth(1.8f); pen.setStrokeCap(Paint.Cap.ROUND); pen.setStrokeJoin(Paint.Join.ROUND); pen.setStyle(Paint.Style.STROKE);
        if (kind == 0) {
            c.drawArc(3, 2, 17, 16, 45, 275, false, pen);
            path.reset();
            path.moveTo(10, 9); path.lineTo(21, 13); path.lineTo(16, 15);
            path.lineTo(14, 21); path.close();
            if (selected) pen.setStyle(Paint.Style.FILL);
            c.drawPath(path, pen);
        } else if (kind == 1) {
            pen.setStrokeWidth(3.4f);
            c.drawLine(5, 14, 5, 19, pen); c.drawLine(12, 9, 12, 19, pen); c.drawLine(19, 4, 19, 19, pen);
        } else if (kind == 2) {
            c.drawArc(-3, 5, 27, 35, 227, 86, false, pen);
            c.drawArc(2, 10, 22, 30, 227, 86, false, pen);
            c.drawArc(7, 15, 17, 25, 227, 86, false, pen);
            pen.setStyle(Paint.Style.FILL);
            c.drawCircle(12, 20, 1.6f, pen);
        } else {
            if (selected) pen.setStyle(Paint.Style.FILL);
            for (int y = 3; y <= 14; y += 11) for (int x = 3; x <= 14; x += 11) c.drawRoundRect(x, y, x + 7, y + 7, 2, 2, pen);
        }
        c.restore();
    }
}
