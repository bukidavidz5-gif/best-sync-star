
package com.bestsyncstar.dj;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.media.MediaPlayer;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

public class MainActivity extends Activity {

    MediaPlayer playerA, playerB;

    TextView statusA, statusB, masterStatus;
    SeekBar crossfader;

    final int RED = Color.rgb(255, 25, 45);
    final int WHITE = Color.WHITE;
    final int BLACK = Color.rgb(8, 8, 10);
    final int PANEL = Color.rgb(22, 22, 25);
    final int GREY = Color.rgb(145, 145, 150);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN |
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        );

        buildInterface();
    }

    GradientDrawable background(int color, int edge) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(15);
        d.setStroke(2, edge);
        return d;
    }

    TextView text(String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    Button button(String value, int edge) {
        Button b = new Button(this);
        b.setText(value);
        b.setTextColor(WHITE);
        b.setTextSize(12);
        b.setBackground(background(PANEL, edge));
        return b;
    }

    LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout horizontal() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER);
        return l;
    }

    void buildInterface() {

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BLACK);

        LinearLayout root = vertical();
        root.setPadding(10, 8, 10, 15);

        TextView title = text("PRO SYNC", 29, RED);
        root.addView(title);

        root.addView(text(
            "PROFESSIONAL DJ MIXING STUDIO",
            10, GREY));

        // DECK A
        root.addView(createDeck(
            "DECK A  |  RED",
            RED, true
        ));

        // DECK B
        root.addView(createDeck(
            "DECK B  |  WHITE",
            WHITE, false
        ));

        // SPLIT EQ
        root.addView(text(
            "DUAL CHANNEL EQUALIZER",
            18, WHITE
        ));

        LinearLayout equalizers = horizontal();

        equalizers.addView(
            createEQ("DECK A", RED),
            new LinearLayout.LayoutParams(0,
                -2, 1));

        equalizers.addView(
            createEQ("DECK B", WHITE),
            new LinearLayout.LayoutParams(0,
                -2, 1));

        root.addView(equalizers);

        // CROSSFADER
        root.addView(text(
            "MASTER CROSSFADER",
            16, RED
        ));

        crossfader = new SeekBar(this);
        crossfader.setMax(100);
        crossfader.setProgress(50);
        crossfader.setProgressTintList(
            android.content.res.ColorStateList.valueOf(RED));

        crossfader.setOnSeekBarChangeListener(
            new SeekBar.OnSeekBarChangeListener() {

                public void onProgressChanged(
                    SeekBar s, int p, boolean user) {
                    updateMixer(p);
                }

                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
            });

        root.addView(crossfader);

        masterStatus = text(
            "MASTER MIXER | READY",
            13, WHITE
        );
        root.addView(masterStatus);

        // EFFECTS
        root.addView(text("DJ EFFECTS", 17, RED));

        LinearLayout effects = horizontal();

        String[] names = {
            "ECHO", "FILTER", "REVERB",
            "SAMPLER", "REC"
        };

        for (String name : names) {
            Button b = button(name, RED);
            effects.addView(b,
                new LinearLayout.LayoutParams(
                    0, 55, 1));
        }

        root.addView(effects);

        scroll.addView(root);
        setContentView(scroll);
    }

    LinearLayout createDeck(
        String name, int color, boolean first) {

        LinearLayout panel = vertical();
        panel.setPadding(8, 10, 8, 10);
        panel.setBackground(background(PANEL, color));

        panel.addView(text(name, 19, color));

        // HANGSAV
        panel.addView(text(
            "WAVEFORM  |  1 - 8 BEATS",
            11, WHITE
        ));

        BeatView waveform = new BeatView(this, color);

        panel.addView(waveform,
            new LinearLayout.LayoutParams(
                -1, 105));

        TextView status = text(
            "NINCS BETÖLTÖTT ZENE",
            12, WHITE
        );

        if (first) statusA = status;
        else statusB = status;

        panel.addView(status);

        TextView wheel = text(
            "◎",
            65, color
        );

        panel.addView(wheel);

        LinearLayout controls = horizontal();

        Button load = button("LOAD MUSIC", color);
        Button play = button("PLAY / PAUSE", color);

        controls.addView(load,
            new LinearLayout.LayoutParams(
                0, 55, 1));

        controls.addView(play,
            new LinearLayout.LayoutParams(
                0, 55, 1));

        panel.addView(controls);

        load.setOnClickListener(v ->
            chooseMusic(first));

        play.setOnClickListener(v ->
            togglePlayer(first));

        return panel;
    }

    LinearLayout createEQ(String name, int color) {

        LinearLayout panel = vertical();
        panel.setPadding(5, 8, 5, 8);
        panel.setBackground(background(PANEL, color));

        panel.addView(text(name, 15, color));

        String[] labels = {
            "BASS", "MID", "TREBLE"
        };

        for (String label : labels) {

            panel.addView(text(label, 12, WHITE));

            SeekBar seek = new SeekBar(this);
            seek.setMax(100);
            seek.setProgress(50);

            seek.setProgressTintList(
                android.content.res.ColorStateList.valueOf(color));

            panel.addView(seek);
        }

        return panel;
    }

    void chooseMusic(boolean first) {

        Intent intent = new Intent(
            Intent.ACTION_OPEN_DOCUMENT);

        intent.setType("audio/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);

        startActivityForResult(
            intent, first ? 101 : 102);
    }

    @Override
    protected void onActivityResult(
        int requestCode, int resultCode, Intent data) {

        super.onActivityResult(
            requestCode, resultCode, data);

        if (resultCode != RESULT_OK || data == null)
            return;

        Uri uri = data.getData();
        if (uri == null) return;

        boolean first = requestCode == 101;
        if (!first && requestCode != 102) return;

        try {

            MediaPlayer old = first ? playerA : playerB;

            if (old != null) {
                old.release();
                if (first) playerA = null;
                else playerB = null;
            }

            MediaPlayer mp = new MediaPlayer();
            mp.setDataSource(this, uri);

            TextView status = first ? statusA : statusB;
            status.setText("LOADING...");

            mp.setOnPreparedListener(p -> {

                if (first) playerA = p;
                else playerB = p;

                p.start();

                status.setText(first
                    ? "DECK A - PLAYING"
                    : "DECK B - PLAYING");

                updateMixer(crossfader.getProgress());
                masterStatus.setText("MUSIC PLAYING");
            });

            mp.setOnCompletionListener(p -> {
                status.setText("PLAYBACK FINISHED");
            });

            mp.setOnErrorListener((p, what, extra) -> {
                status.setText("PLAYBACK ERROR");
                return true;
            });

            mp.prepareAsync();

        } catch (Exception e) {
            Toast.makeText(this,
                "Nem sikerült betölteni a zenét",
                Toast.LENGTH_LONG).show();
        }
    }

    void togglePlayer(boolean first) {

        MediaPlayer mp = first ? playerA : playerB;

        if (mp == null) {
            Toast.makeText(this,
                "Először tölts be egy zenét!",
                Toast.LENGTH_SHORT).show();
            return;
        }

        if (mp.isPlaying()) {
            mp.pause();
        } else {
            mp.start();
        }

        TextView status = first ? statusA : statusB;

        status.setText(mp.isPlaying()
            ? "PLAYING"
            : "PAUSED");
    }

    void updateMixer(int progress) {

        float a = (100 - progress) / 100f;
        float b = progress / 100f;

        if (playerA != null)
            playerA.setVolume(a, a);

        if (playerB != null)
            playerB.setVolume(b, b);
    }

    // 8 UTMOS HANGSAV
    class BeatView extends View {

        Paint paint = new Paint(3);
        int color;

        BeatView(Activity context, int color) {
            super(context);
            this.color = color;
        }

        @Override
        protected void onDraw(Canvas canvas) {

            super.onDraw(canvas);

            float w = getWidth();
            float h = getHeight();

            paint.setColor(Color.rgb(5, 5, 7));
            canvas.drawRect(0, 0, w, h, paint);

            paint.setColor(color);
            paint.setStrokeWidth(2);

            for (int i = 0; i < 8; i++) {

                float x = w * i / 8f;

                canvas.drawLine(
                    x, 0, x, h, paint);

                paint.setTextSize(15);
                canvas.drawText(
                    String.valueOf(i + 1),
                    x + 5, 17, paint);

                for (int j = 0; j < 5; j++) {

                    float center = h / 2f;
                    float offset = (float)
                        (Math.abs(Math.sin(
                            (i * 5 + j) * 2.1)) * 22);

                    float bx = x + w / 40f * j + 4;

                    canvas.drawLine(
                        bx, center - offset,
                        bx, center + offset,
                        paint);
                }
            }

            paint.setStrokeWidth(3);
            canvas.drawLine(
                w, 0, w, h, paint);
        }
    }

    @Override
    protected void onDestroy() {

        super.onDestroy();

        if (playerA != null) {
            playerA.release();
            playerA = null;
        }

        if (playerB != null) {
            playerB.release();
            playerB = null;
        }
    }
}
