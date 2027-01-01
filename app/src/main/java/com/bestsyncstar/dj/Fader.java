package com.bestsyncstar.dj;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** Álló vagy fekvő tolópotméter 0..1 értékkel; dupla koppintás: alapérték. */
final class Fader extends View {
    interface Listener { void changed(float value); }

    private final String label;
    private final boolean vertical;
    private final int color;
    private final float initial;
    private final Listener listener;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private long lastDown;
    private boolean dragging;
    private float value;

    Fader(Context c, String label, boolean vertical, int color, float initial, Listener listener) {
        super(c);
        this.label = label;
        this.vertical = vertical;
        this.color = color;
        this.initial = this.value = initial;
        this.listener = listener;
    }

    void show(float v) {
        value = Math.max(0, Math.min(1, v));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density;
        float w = getWidth(), h = getHeight(), text = 11 * d, pad = 8 * d;
        float length = (vertical ? h - text : w) - 2 * pad;
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(4 * d);
        paint.setColor(0xFF2A303D);
        if (vertical) {
            float y = pad + (1 - value) * length;
            c.drawLine(w / 2, pad, w / 2, pad + length, paint);
            paint.setColor(color);
            c.drawRoundRect(w / 2 - 12 * d, y - 6 * d, w / 2 + 12 * d, y + 6 * d, 4 * d, 4 * d, paint);
        } else {
            float x = pad + value * length, y = h / 2;
            c.drawLine(pad, y, pad + length, y, paint);
            paint.setColor(color);
            c.drawRoundRect(x - 7 * d, y - 13 * d, x + 7 * d, y + 13 * d, 4 * d, 4 * d, paint);
        }
        paint.setColor(0xFF9AA3B5);
        paint.setTextSize(text);
        paint.setTextAlign(vertical ? Paint.Align.CENTER : Paint.Align.LEFT);
        c.drawText(label, vertical ? w / 2 : pad, vertical ? h - 2 * d : text, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float d = getResources().getDisplayMetrics().density, pad = 8 * d;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            getParent().requestDisallowInterceptTouchEvent(true);
            dragging = e.getEventTime() - lastDown >= 300;
            lastDown = dragging ? e.getEventTime() : 0;
            if (!dragging) {
                show(initial);
                listener.changed(value);
            }
        }
        if (!dragging) return true;
        show(vertical ? 1 - (e.getY() - pad) / (getHeight() - 11 * d - 2 * pad)
                : (e.getX() - pad) / (getWidth() - 2 * pad));
        listener.changed(value);
        return true;
    }
}
