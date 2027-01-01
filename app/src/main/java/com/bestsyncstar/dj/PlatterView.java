package com.bestsyncstar.dj;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** Forgó korong; ujjal megfogható és tekerhető. */
final class PlatterView extends View {
    private final Deck deck;
    private final int color;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private double lastAngle;

    PlatterView(Context c, Deck deck, int color) {
        super(c);
        this.deck = deck;
        this.color = color;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy) * 0.96f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF161A23);
        canvas.drawCircle(cx, cy, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(r * 0.05f);
        paint.setColor(color);
        canvas.drawCircle(cx, cy, r * 0.96f, paint);
        paint.setStrokeWidth(1);
        paint.setColor(0xFF2A303D);
        for (float g = 0.45f; g < 0.9f; g += 0.07f) canvas.drawCircle(cx, cy, r * g, paint);
        // 33 1/3 fordulat percenként
        double a = deck.pos / Dsp.RATE * (100.0 / 3 / 60) * 2 * Math.PI;
        paint.setStrokeWidth(r * 0.06f);
        paint.setColor(0xFFFFFFFF);
        canvas.drawLine(cx + (float) Math.sin(a) * r * 0.35f, cy - (float) Math.cos(a) * r * 0.35f,
                cx + (float) Math.sin(a) * r * 0.9f, cy - (float) Math.cos(a) * r * 0.9f, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        canvas.drawCircle(cx, cy, r * 0.28f, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        double angle = Math.atan2(e.getX() - getWidth() / 2.0, getHeight() / 2.0 - e.getY());
        synchronized (deck) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    getParent().requestDisallowInterceptTouchEvent(true);
                    deck.scratching = true;
                    break;
                case MotionEvent.ACTION_MOVE:
                    double d = Math.IEEEremainder(angle - lastAngle, 2 * Math.PI);
                    deck.seek(deck.pos + d / (2 * Math.PI) * 1.8 * Dsp.RATE);
                    break;
                default:
                    deck.scratching = false;
            }
        }
        lastAngle = angle;
        return true;
    }
}
