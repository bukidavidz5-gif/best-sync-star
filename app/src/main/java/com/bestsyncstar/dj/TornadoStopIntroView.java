package com.bestsyncstar.dj;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;

public class TornadoStopIntroView extends View {
    public static final long MIN_DURATION_MS = 3500L;

    private final Paint skyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cityPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tornadoPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stopRedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stopBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stopTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint brandTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final long startMs = System.currentTimeMillis();
    private boolean finished = false;

    public TornadoStopIntroView(Context context) {
        super(context);
        skyPaint.setColor(Color.rgb(12, 16, 26));
        cityPaint.setColor(Color.rgb(24, 30, 44));
        tornadoPaint.setStyle(Paint.Style.STROKE);
        tornadoPaint.setStrokeCap(Paint.Cap.ROUND);
        tornadoPaint.setColor(Color.argb(185, 130, 145, 175));

        stopRedPaint.setStyle(Paint.Style.FILL);
        stopRedPaint.setColor(Color.rgb(218, 26, 42));

        stopBorderPaint.setStyle(Paint.Style.STROKE);
        stopBorderPaint.setColor(Color.WHITE);

        stopTextPaint.setColor(Color.WHITE);
        stopTextPaint.setTextAlign(Paint.Align.CENTER);
        stopTextPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        brandTextPaint.setColor(Color.rgb(255, 214, 48));
        brandTextPaint.setTextAlign(Paint.Align.CENTER);
        brandTextPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        setClickable(true);
    }

    public static Path octagon(float cx, float cy, float radius) {
        Path p = new Path();
        for (int i = 0; i < 8; i++) {
            double rad = Math.toRadians(22.5 + i * 45.0);
            float x = cx + (float) (Math.cos(rad) * radius);
            float y = cy + (float) (Math.sin(rad) * radius);
            if (i == 0) p.moveTo(x, y);
            else p.lineTo(x, y);
        }
        p.close();
        return p;
    }

    private void finishIntro() {
        if (finished) return;
        finished = true;
        setVisibility(GONE);
        if (getParent() instanceof ViewGroup) {
            ((ViewGroup) getParent()).removeView(this);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (finished) return;
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        long elapsed = System.currentTimeMillis() - startMs;
        if (elapsed >= MIN_DURATION_MS) {
            finishIntro();
            return;
        }

        float t = elapsed / 1000f;
        canvas.drawRect(0, 0, w, h, skyPaint);

        float horizonY = h * 0.74f;
        int buildings = 14;
        float bw = w / (float) buildings;
        for (int i = 0; i < buildings; i++) {
            float bh = h * (0.10f + ((i * 37) % 19) * 0.01f);
            canvas.drawRect(i * bw + 2f, horizonY - bh, (i + 1) * bw - 2f, h, cityPaint);
        }

        float tornadoBaseX = w * 0.68f + (float) Math.sin(t * 2.2f) * (w * 0.06f);
        float tornadoTopY = h * 0.10f;
        int rings = 18;
        for (int rIdx = 0; rIdx < rings; rIdx++) {
            float frac = rIdx / (float) (rings - 1);
            float y = tornadoTopY + frac * (horizonY - tornadoTopY);
            float halfWidth = 10f + frac * (w * 0.095f);
            float sway = (float) Math.sin(t * 9f + rIdx * 0.55f) * (8f + frac * 14f);
            tornadoPaint.setStrokeWidth(2.2f + frac * 4.5f);
            canvas.drawLine(tornadoBaseX + sway - halfWidth, y, tornadoBaseX + sway + halfWidth, y, tornadoPaint);
        }

        float impactProgress = Math.min(1f, elapsed / 650f);
        float eased = 1f - (1f - impactProgress) * (1f - impactProgress);
        float signCx = -w * 0.35f + (w * 0.42f - (-w * 0.35f)) * eased;
        float signCy = h * 0.48f + (impactProgress < 1f ? (float) Math.sin(t * 45f) * 6f : (float) Math.sin(t * 18f) * 2.5f);
        float signRadius = Math.min(w, h) * 0.27f;

        canvas.save();
        canvas.rotate(-28f * (1f - eased), signCx, signCy);
        Path oct = octagon(signCx, signCy, signRadius);
        canvas.drawPath(oct, stopRedPaint);
        stopBorderPaint.setStrokeWidth(Math.max(4f, signRadius * 0.06f));
        canvas.drawPath(oct, stopBorderPaint);

        stopTextPaint.setTextSize(signRadius * 0.42f);
        canvas.drawText("STOP", signCx, signCy - signRadius * 0.08f, stopTextPaint);

        brandTextPaint.setTextSize(signRadius * 0.21f);
        canvas.drawText("Best Sync Star", signCx, signCy + signRadius * 0.30f, brandTextPaint);
        canvas.restore();

        postInvalidateDelayed(20);
    }
}
