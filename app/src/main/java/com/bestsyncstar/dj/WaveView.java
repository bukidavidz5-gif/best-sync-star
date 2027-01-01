package com.bestsyncstar.dj;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** Görgő hullámforma ütemráccsal; húzással tekerhető. */
final class WaveView extends View {
    private static final int HOPS_VISIBLE = 520;
    private final Deck deck;
    private final int color;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float lastX;

    WaveView(Context c, Deck deck, int color) {
        super(c);
        this.deck = deck;
        this.color = color;
        setBackgroundColor(0xFF10131A);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        Track t = deck.track;
        if (t == null) return;
        float w = getWidth(), h = getHeight(), mid = h / 2;
        float perHop = w / HOPS_VISIBLE;
        double center = deck.pos / Dsp.HOP;
        paint.setStrokeWidth(Math.max(1, perHop));
        int from = (int) center - HOPS_VISIBLE / 2;
        for (int i = Math.max(0, from); i < Math.min(t.wave.length, from + HOPS_VISIBLE + 1); i++) {
            float x = (float) (i - center) * perHop + w / 2;
            float a = t.wave[i] * mid * 0.9f;
            paint.setColor(i < center ? (color & 0x00FFFFFF) | 0x66000000 : color);
            canvas.drawLine(x, mid - a, x, mid + a, paint);
        }
        double beat = t.beatFrames() / Dsp.HOP, off = t.offset / Dsp.HOP;
        paint.setStrokeWidth(2);
        for (long n = (long) Math.ceil((from - off) / beat); off + n * beat < from + HOPS_VISIBLE; n++) {
            float x = (float) (off + n * beat - center) * perHop + w / 2;
            paint.setColor(Math.floorMod(n, 4L) == 0 ? 0xCCFFFFFF : 0x44FFFFFF);
            canvas.drawLine(x, 0, x, h, paint);
        }
        paint.setColor(0xFFFF3B5C);
        paint.setStrokeWidth(4);
        canvas.drawLine(w / 2, 0, w / 2, h, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
            synchronized (deck) {
                deck.seek(deck.pos - (e.getX() - lastX) / getWidth() * HOPS_VISIBLE * Dsp.HOP);
            }
        }
        lastX = e.getX();
        return true;
    }
}
