package com.bestsyncstar.dj;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.media.MediaPlayer;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

public class MainActivity extends Activity {

    MediaPlayer playerA, playerB;
    TextView statusA, statusB, masterStatus;
    SeekBar crossfader;

    int cyan = Color.rgb(0, 220, 255);
    int purple = Color.rgb(180, 80, 255);
    int dark = Color.rgb(15, 18, 27);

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

    GradientDrawable background(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(22);
        d.setStroke(2, cyan);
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

    Button button(String value) {
        Button b = new Button(this);
        b.setText(value);
        b.setTextColor(Color.WHITE);
        b.setBackground(background(Color.rgb(35, 40, 55)));
        return b;
    }

    void buildInterface() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(10, 8, 10, 8);
        root.setBackgroundColor(dark);

        TextView title = text("BEST SYNC STAR", 25, cyan);
        root.addView(title);

        TextView subtitle = text(
            "PROFESSIONAL DJ MIXING STUDIO", 10, Color.LTGRAY);
        root.addView(subtitle);

        LinearLayout decks = new LinearLayout(this);
        decks.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout deckA = createDeck("DECK A", cyan, true);
        LinearLayout deckB = createDeck("DECK B", purple, false);

        decks.addView(deckA, new LinearLayout.LayoutParams(
            0, 0, 1));
        decks.addView(deckB, new LinearLayout.LayoutParams(
            0, 0, 1));

        root.addView(decks, new LinearLayout.LayoutParams(
            -1, 0, 1));

        TextView crossTitle = text("CROSSFADER", 14, cyan);
        root.addView(crossTitle);

        crossfader = new SeekBar(this);
        crossfader.setMax(100);
        crossfader.setProgress(50);
        crossfader.setProgressTintList(
            android.content.res.ColorStateList.valueOf(cyan));
        crossfader.setOnSeekBarChangeListener(
            new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(
                    SeekBar seekBar, int progress,
                    boolean fromUser) {
                    updateMixer(progress);
                }
                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
            });

        root.addView(crossfader);

        masterStatus = text("MASTER MIXER  |  READY", 12,
            Color.WHITE);
        root.addView(masterStatus);

        setContentView(root);
    }

    LinearLayout createDeck(String name, int color,
                            boolean first) {

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setPadding(6, 8, 6, 8);
        panel.setBackground(background(
            Color.rgb(25, 29, 42)));

        TextView heading = text(name, 22, color);
        panel.addView(heading);

        TextView wheel = text("◎", 82, color);
        panel.addView(wheel);

        TextView status = text("Nincs betöltött zene",
            11, Color.WHITE);

        if (first) statusA = status;
        else statusB = status;

        panel.addView(status);

        Button load = button("LOAD MUSIC");
        panel.addView(load);

        load.setOnClickListener(v -> chooseMusic(first));

        Button play = button("PLAY / PAUSE");
        panel.addView(play);

        play.setOnClickListener(v -> togglePlayer(first));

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
    protected void onActivityResult(int requestCode,
                                    int resultCode,
                                    Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode != RESULT_OK || data == null) return;

        Uri uri = data.getData();
        if (uri == null) return;

        boolean first = requestCode == 101;
        if (!first && requestCode != 102) return;

        try {
            if (first && playerA != null) {
                playerA.release();
                playerA = null;
            }

            if (!first && playerB != null) {
                playerB.release();
                playerB = null;
            }

            MediaPlayer mp = new MediaPlayer();
            mp.setDataSource(this, uri);

            mp.setOnPreparedListener(p -> {
                p.start();
                if (first) {
                    playerA = p;
                    statusA.setText("DECK A - PLAYING");
                } else {
                    playerB = p;
                    statusB.setText("DECK B - PLAYING");
                }
                updateMixer(crossfader.getProgress());
                masterStatus.setText("MUSIC PLAYING");
            });

            mp.setOnCompletionListener(p -> {
                if (first) statusA.setText("DECK A - FINISHED");
                else statusB.setText("DECK B - FINISHED");
            });

            mp.setOnErrorListener((p, what, extra) -> {
                if (first) statusA.setText("Playback error");
                else statusB.setText("Playback error");
                return true;
            });

            mp.prepareAsync();

            if (first) statusA.setText("Loading...");
            else statusB.setText("Loading...");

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

        if (first) {
            statusA.setText(mp.isPlaying()
                ? "DECK A - PLAYING" : "DECK A - PAUSED");
        } else {
            statusB.setText(mp.isPlaying()
                ? "DECK B - PLAYING" : "DECK B - PAUSED");
        }
    }

    void updateMixer(int progress) {
        float a = (100 - progress) / 100f;
        float b = progress / 100f;

        if (playerA != null) playerA.setVolume(a, a);
        if (playerB != null) playerB.setVolume(b, b);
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