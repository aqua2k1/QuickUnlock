package io.github.libxposed.example.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Draws only lengths; has no access to a controller or credential buffer. */
public final class PinIndicator {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public void draw(Canvas canvas, View host, int total, int entered, int color) {
        float density = host.getResources().getDisplayMetrics().density;
        float width = host.getWidth() - host.getPaddingLeft() - host.getPaddingRight();
        float height = host.getHeight() - host.getPaddingTop() - host.getPaddingBottom();
        if (width <= 0 || height <= 0 || total <= 0) return;

        float cell = Math.min(32f * density, width / total);
        float radius = Math.min(5f * density, Math.min(cell * 0.25f, height * 0.25f));
        float startX = host.getPaddingLeft() + width / 2f - cell * (total - 1) / 2f;
        float centerY = host.getPaddingTop() + height / 2f;
        paint.setColor(color);
        paint.setStrokeWidth(Math.min(1.5f * density, radius * 0.4f));

        int save = canvas.save();
        try {
            canvas.clipRect(host.getPaddingLeft(), host.getPaddingTop(),
                    host.getWidth() - host.getPaddingRight(),
                    host.getHeight() - host.getPaddingBottom());
            for (int i = 0; i < total; i++) {
                paint.setStyle(i < entered ? Paint.Style.FILL : Paint.Style.STROKE);
                canvas.drawCircle(startX + i * cell, centerY, radius, paint);
            }
        } finally {
            canvas.restoreToCount(save);
        }
    }
}
