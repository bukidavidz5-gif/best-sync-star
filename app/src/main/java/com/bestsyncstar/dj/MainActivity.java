package com.bestsyncstar.dj;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.media.MediaPlayer;
import android.media.audiofx.Equalizer;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import android.content.res.ColorStateList;

public class MainActivity extends Activity {

    MediaPlayer playerA, playerB;
    Equalizer equalizerA, equalizerB;

    TextView statusA, statusB, masterStatus;

    SeekBar crossfader;
    SeekBar volumeA, volumeB;

    SeekBar[] eqA = new SeekBar[3];
    SeekBar[] eqB = new SeekBar[3];
int bpmA = 120;
int bpmB = 120;

TextView bpmTextA;
TextView bpmTextB;

SeekBar bpmSeekA;
SeekBar bpmSeekB;

float syncSpeed = 1.0f;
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

        root.addView(text("BEST SYNC STAR", 27, RED));
        root.addView(text(
            "PROFESSIONAL DJ MIXING STUDIO", 10, GREY));

        root.addView(createDeck("DECK A | RED", RED, true));
        root.addView(createDeck("DECK B | WHITE", WHITE, false));

        root.addView(text("DUAL CHANNEL EQUALIZER", 18, WHITE));

        LinearLayout equalizers = horizontal();

        equalizers.addView(createEQ("DECK A", RED, true),
            new LinearLayout.LayoutParams(0, -2, 1));

        equalizers.addView(createEQ("DECK B", WHITE, false),
            new LinearLayout.LayoutParams(0, -2, 1));

        root.addView(equalizers);

        // MASTER CROSSFADER
        root.addView(text("MASTER CROSSFADER", 17, RED));

        LinearLayout labels = horizontal();
        labels.addView(text("A", 18, RED),
            new LinearLayout.LayoutParams(0, -2, 1));
        labels.addView(text("B", 18, WHITE),
            new LinearLayout.LayoutParams(0, -2, 1));

        root.addView(labels);

        crossfader = new SeekBar(this);
        crossfader.setMax(100);
        crossfader.setProgress(50);
        crossfader.setProgressTintList(
            ColorStateList.valueOf(RED));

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

        // DECK VOLUME
        root.addView(text("CHANNEL VOLUME", 16, WHITE));

        LinearLayout volumes = horizontal();

        LinearLayout va = vertical();
        va.addView(text("DECK A", 13, RED));

        volumeA = new SeekBar(this);
        volumeA.setMax(100);
        volumeA.setProgress(100);
        volumeA.setProgressTintList(
            ColorStateList.valueOf(RED));
        va.addView(volumeA);

        LinearLayout vb = vertical();
        vb.addView(text("DECK B", 13, WHITE));

        volumeB = new SeekBar(this);
        volumeB.setMax(100);
        volumeB.setProgress(100);
        volumeB.setProgressTintList(
            ColorStateList.valueOf(WHITE));
        vb.addView(volumeB);

        volumes.addView(va,
            new LinearLayout.LayoutParams(0, -2, 1));
        volumes.addView(vb,
            new LinearLayout.LayoutParams(0, -2, 1));

        root.addView(volumes);

        volumeA.setOnSeekBarChangeListener(volumeListener());
        volumeB.setOnSeekBarChangeListener(volumeListener());

        masterStatus = text("MASTER MIXER | READY", 14, WHITE);
        root.addView(masterStatus);

        scroll.addView(root);
        setContentView(scroll);
    }

    SeekBar.OnSeekBarChangeListener volumeListener() {
        return new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(
                SeekBar s, int p, boolean user) {
                updateMixer(crossfader.getProgress());
            }

            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        };
    }

    LinearLayout createDeck(
        String name, int color, boolean first) {

        LinearLayout panel = vertical();
        panel.setPadding(8, 10, 8, 10);
        panel.setBackground(background(PANEL, color));

        panel.addView(text(name, 19, color));

        panel.addView(text(
            "WAVEFORM | 1 - 8 BEATS", 11, WHITE));

        BeatView waveform = new BeatView(this, color);
        panel.addView(waveform,
            new LinearLayout.LayoutParams(-1, 105));

        TextView status = text(
            "NINCS BETÖLTÖTT ZENE", 12, WHITE);

        if (first) statusA = status;
        else statusB = status;

        panel.addView(status);

        panel.addView(text("◎", 60, color));

        LinearLayout controls = horizontal();

        Button load = button("LOAD MUSIC", color);
        Button play = button("PLAY / PAUSE", color);

        controls.addView(load,
            new LinearLayout.LayoutParams(0, 55, 1));

        controls.addView(play,
            new LinearLayout.LayoutParams(0, 55, 1));

        panel.addView(controls);

        load.setOnClickListener(v -> chooseMusic(first));
        play.setOnClickListener(v -> togglePlayer(first));

        return panel;
    }

    LinearLayout createEQ(
        String name, int color, boolean first) {

        LinearLayout panel = vertical();
        panel.setPadding(5, 8, 5, 8);
        panel.setBackground(background(PANEL, color));

        panel.addView(text(name, 15, color));

        String[] labels = {"BASS", "MID", "TREBLE"};

        for (int i = 0; i < 3; i++) {

            final int band = i;

            panel.addView(text(labels[i], 12, WHITE));

            SeekBar seek = new SeekBar(this);
            seek.setMax(100);
            seek.setProgress(50);
            seek.setProgressTintList(
                ColorStateList.valueOf(color));

            panel.addView(seek);

            if (first) eqA[i] = seek;
            else eqB[i] = seek;

            seek.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

                    public void onProgressChanged(
                        SeekBar s, int p, boolean user) {

                        applyEQ(first);
                    }

                    public void onStartTrackingTouch(SeekBar s) {}
                    public void onStopTrackingTouch(SeekBar s) {}
                });
        }

        return panel;
    }

    void chooseMusic(boolean first) {

        Intent intent = new Intent(
            Intent.ACTION_OPEN_DOCUMENT);

        intent.setType("audio/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);

        startActivityForResult(intent, first ? 101 : 102);
    }

    @Override
    protected void onActivityResult(
        int requestCode, int resultCode, Intent data) {

        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode != RESULT_OK || data == null) return;

        Uri uri = data.getData();
        if (uri == null) return;

        boolean first = requestCode == 101;
        if (!first && requestCode != 102) return;

        try {

            releaseDeck(first);

            MediaPlayer mp = new MediaPlayer();

            mp.setDataSource(this, uri);

            TextView status = first ? statusA : statusB;
            status.setText("LOADING...");

            mp.setOnPreparedListener(p -> {

                if (first) playerA = p;
                else playerB = p;

                try {
                    Equalizer eq = new Equalizer(
                        0, p.getAudioSessionId());

                    eq.setEnabled(true);

                    if (first) equalizerA = eq;
                    else equalizerB = eq;

                    applyEQ(first);

                } catch (Exception e) {
                    Toast.makeText(this,
                        "Az EQ nem támogatott ezen a készüléken",
                        Toast.LENGTH_LONG).show();
                }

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

            if (first) playerA = mp;
            else playerB = mp;

            mp.prepareAsync();

        } catch (Exception e) {
            Toast.makeText(this,
                "Nem sikerült betölteni a zenét",
                Toast.LENGTH_LONG).show();
        }
    }

    void applyEQ(boolean first) {

        Equalizer eq = first ? equalizerA : equalizerB;
        SeekBar[] controls = first ? eqA : eqB;

        if (eq == null) return;

        try {

            short bands = eq.getNumberOfBands();
            short[] range = eq.getBandLevelRange();

            int min = range[0];
            int max = range[1];

            for (short i = 0; i < bands; i++) {

                int frequency = eq.getCenterFreq(i);
                int type;

                if (frequency <= 250000) {
                    type = 0;
                } else if (frequency <= 4000000) {
                    type = 1;
                } else {
                    type = 2;
                }

                int progress = controls[type].getProgress();

                int level = (int)(
                    min + (max - min) * progress / 100f);

                eq.setBandLevel(i, (short) level);
            }

        } catch (Exception e) {
            Toast.makeText(this,
                "EQ beállítási hiba",
                Toast.LENGTH_SHORT).show();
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

        try {

            if (mp.isPlaying()) {
                mp.pause();
            } else {
                mp.start();
            }

            TextView status = first ? statusA : statusB;

            status.setText(mp.isPlaying()
                ? "PLAYING"
                : "PAUSED");

            updateMixer(crossfader.getProgress());

        } catch (Exception e) {
            Toast.makeText(this,
                "Lejátszási hiba",
                Toast.LENGTH_SHORT).show();
        }
    }

    void updateMixer(int progress) {

        float a = (100 - progress) / 100f;
        float b = progress / 100f;

        float va = volumeA.getProgress() / 100f;
        float vb = volumeB.getProgress() / 100f;

        if (playerA != null)
            playerA.setVolume(a * va, a * va);

        if (playerB != null)
            playerB.setVolume(b * vb, b * vb);
    }

    void releaseDeck(boolean first) {

        try {
            if (first) {
                if (equalizerA != null) {
                    equalizerA.release();
                    equalizerA = null;
                }
                if (playerA != null) {
                    playerA.release();
                    playerA = null;
                }
            } else {
                if (equalizerB != null) {
                    equalizerB.release();
                    equalizerB = null;
                }
                if (playerB != null) {
                    playerB.release();
                    playerB = null;
                }
            }
        } catch (Exception ignored) {}
    }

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

                canvas.drawLine(x, 0, x, h, paint);

                paint.setTextSize(15);
                canvas.drawText(
                    String.valueOf(i + 1),
                    x + 5, 17, paint);

                for (int j = 0; j < 5; j++) {

                    float center = h / 2f;

                    float offset = (float)(
                        Math.abs(Math.sin(
                            (i * 5 + j) * 2.1)) * 22);

                    float bx = x + w / 40f * j + 4;

                    canvas.drawLine(
                        bx, center - offset,
                        bx, center + offset, paint);
                }
            }

            paint.setStrokeWidth(3);
            canvas.drawLine(w, 0, w, h, paint);
        }
    }

    @Override
    protected void onDestroy() {

        releaseDeck(true);
        releaseDeck(false);

        super.onDestroy();
    }
}