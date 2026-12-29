package com.bestsyncstar.dj;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;

public class StopSignBackgroundView extends View {
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stopRedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stopBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stopTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint brandTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public StopSignBackgroundView(Context context) {
        super(context);
        bgPaint.setColor(Color.rgb(8, 10, 16));
        stopRedPaint.setStyle(Paint.Style.FILL);
        stopRedPaint.setColor(Color.argb(175, 210, 26, 42));
        stopBorderPaint.setStyle(Paint.Style.STROKE);
        stopBorderPaint.setColor(Color.argb(190, 255, 255, 255));

        stopTextPaint.setColor(Color.argb(200, 255, 255, 255));
        stopTextPaint.setTextAlign(Paint.Align.CENTER);
        stopTextPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        brandTextPaint.setColor(Color.argb(225, 255, 214, 48));
        brandTextPaint.setTextAlign(Paint.Align.CENTER);
        brandTextPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        canvas.drawRect(0, 0, w, h, bgPaint);
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float r = Math.min(w, h) * 0.42f;

        Path oct = TornadoStopIntroView.octagon(cx, cy, r);
        canvas.drawPath(oct, stopRedPaint);
        stopBorderPaint.setStrokeWidth(Math.max(4f, r * 0.05f));
        canvas.drawPath(oct, stopBorderPaint);

        stopTextPaint.setTextSize(r * 0.38f);
        canvas.drawText("STOP", cx, cy - r * 0.06f, stopTextPaint);

        brandTextPaint.setTextSize(r * 0.20f);
        canvas.drawText("Best Sync Star", cx, cy + r * 0.28f, brandTextPaint);
    }
}
