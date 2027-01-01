package com.bestsyncstar.dj;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int[] COLORS = {0xFF22D3EE, 0xFFF472B6};
    private static final int GOLD = 0xFFFBBF24, RED = 0xFFFF3B5C, IDLE = 0xFF1D2230;
    private static final String[] NAMES = {"A", "B"};

    private final Engine engine = new Engine();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private final DeckUi[] deckUi = {new DeckUi(), new DeckUi()};
    private Recorder recorder;
    private long recordStart;
    private Uri lastMix;
    private Button recButton, shareButton;

    private static final class DeckUi {
        TextView info;
        WaveView wave;
        PlatterView platter;
        Fader tempo;
        Button play;
        final Button[] cues = new Button[3], loops = new Button[3];
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            for (int i = 0; i < 2; i++) refresh(i);
            if (recorder != null) {
                recButton.setText("■ " + time((System.currentTimeMillis() - recordStart) / 1000));
            }
            ui.postDelayed(this, 33);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        LinearLayout root = column();
        root.setBackgroundColor(0xFF0A0C11);
        root.setFitsSystemWindows(true);

        for (int i = 0; i < 2; i++) {
            deckUi[i].wave = new WaveView(this, engine.decks[i], COLORS[i]);
            root.addView(deckUi[i].wave, new LinearLayout.LayoutParams(-1, 0, 1));
        }

        LinearLayout body = row();
        body.addView(deck(0), new LinearLayout.LayoutParams(0, -1, 3));
        body.addView(mixer(), new LinearLayout.LayoutParams(0, -1, 3));
        body.addView(deck(1), new LinearLayout.LayoutParams(0, -1, 3));
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 7));
        setContentView(root);
    }

    private View deck(final int i) {
        final Deck d = engine.decks[i];
        final DeckUi u = deckUi[i];
        LinearLayout col = column();

        u.info = new TextView(this);
        u.info.setTextColor(COLORS[i]);
        u.info.setTextSize(12);
        u.info.setSingleLine(true);
        u.info.setPadding(dp(8), dp(2), dp(8), dp(2));
        u.info.setText("Deck " + NAMES[i] + " – nincs zene");
        col.addView(u.info);

        LinearLayout middle = row();
        u.platter = new PlatterView(this, d, COLORS[i]);
        u.tempo = new Fader(this, "TEMPÓ", true, COLORS[i], 0.5f, v -> {
            synchronized (d) {
                d.rate = 0.84 + v * 0.32;
            }
        });
        LinearLayout.LayoutParams platter = new LinearLayout.LayoutParams(0, -1, 1);
        LinearLayout.LayoutParams tempo = new LinearLayout.LayoutParams(dp(44), -1);
        if (i == 0) {
            middle.addView(u.tempo, tempo);
            middle.addView(u.platter, platter);
        } else {
            middle.addView(u.platter, platter);
            middle.addView(u.tempo, tempo);
        }
        col.addView(middle, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout cues = row();
        for (int c = 0; c < 3; c++) {
            final int n = c;
            u.cues[c] = button("CUE " + (c + 1), v -> d.cue(n));
            u.cues[c].setOnLongClickListener(v -> {
                d.clearCue(n);
                return true;
            });
            add(cues, u.cues[c]);
        }
        col.addView(cues);

        LinearLayout loops = row();
        for (int c = 0; c < 3; c++) {
            final int beats = 2 << c;
            u.loops[c] = button("↻ " + beats, v -> d.loop(beats));
            add(loops, u.loops[c]);
        }
        col.addView(loops);

        LinearLayout transport = row();
        add(transport, button("BETÖLT", v -> pick(i)));
        u.play = button("▶", v -> d.togglePlay());
        add(transport, u.play);
        add(transport, button("SYNC", v -> {
            if (!engine.sync(i)) toast("Tölts be zenét mindkét deckre");
        }));
        col.addView(transport);
        return col;
    }

    private View mixer() {
        LinearLayout col = column();
        LinearLayout top = row();
        recButton = button("● REC", v -> toggleRecording());
        recButton.setTextColor(RED);
        shareButton = button("MEGOSZT", v -> share());
        shareButton.setEnabled(false);
        shareButton.setAlpha(0.4f);
        add(top, recButton);
        add(top, shareButton);
        col.addView(top);

        LinearLayout channels = row();
        channels.addView(channel(0), new LinearLayout.LayoutParams(0, -1, 1));
        channels.addView(channel(1), new LinearLayout.LayoutParams(0, -1, 1));
        col.addView(channels, new LinearLayout.LayoutParams(-1, 0, 1));

        col.addView(new Fader(this, "A  ↔  B", false, 0xFFFFFFFF, 0.5f, v -> engine.crossfader = v),
                new LinearLayout.LayoutParams(-1, dp(44)));
        return col;
    }

    /** Egy csatorna: EQ, szűrő, visszhang, hangerő. */
    private View channel(int i) {
        final Deck d = engine.decks[i];
        int color = COLORS[i];
        LinearLayout col = column();
        col.setPadding(dp(4), 0, dp(4), 0);
        LinearLayout eq = row();
        String[] bands = {"LOW", "MID", "HI"};
        for (int b = 0; b < 3; b++) {
            final int band = b;
            weighted(eq, new Fader(this, bands[b], true, color, 0.5f, v -> d.eq(band, v * 2 - 1)));
        }
        col.addView(eq, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout fx = row();
        weighted(fx, new Fader(this, "SZŰRŐ", true, GOLD, 0.5f, v -> d.filter(v * 2 - 1)));
        weighted(fx, new Fader(this, "ECHO", true, GOLD, 0f, v -> {
            synchronized (d) {
                d.echo = v * 0.8f;
            }
        }));
        weighted(fx, new Fader(this, "VOL", true, color, 1f, v -> {
            synchronized (d) {
                d.volume = v;
            }
        }));
        col.addView(fx, new LinearLayout.LayoutParams(-1, 0, 1));
        return col;
    }

    private void refresh(int i) {
        Deck d = engine.decks[i];
        DeckUi u = deckUi[i];
        Track t = d.track;
        u.wave.invalidate();
        u.platter.invalidate();
        u.tempo.show((float) ((d.rate - 0.84) / 0.32));
        paint(u.play, d.playing, COLORS[i]);
        u.play.setText(d.playing ? "❚❚" : "▶");
        for (int c = 0; c < 3; c++) {
            paint(u.cues[c], d.cues[c] >= 0, GOLD);
            paint(u.loops[c], d.loopBeats == 2 << c, COLORS[i]);
        }
        if (t != null) {
            u.info.setText(String.format(Locale.US, "%s  %.1f BPM  -%s  %s", NAMES[i], t.bpm * d.rate,
                    time((long) ((t.frames - d.pos) / d.rate / Dsp.RATE)), t.title));
        }
    }

    private void pick(int deck) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("audio/*");
        startActivityForResult(intent, deck);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        engine.decks[request].load(null);
        deckUi[request].info.setText("Elemzés… (pár másodperc)");
        loader.execute(() -> {
            try {
                engine.decks[request].load(Track.load(getApplicationContext(), uri));
            } catch (IOException | OutOfMemoryError e) {
                ui.post(() -> {
                    deckUi[request].info.setText("Deck " + NAMES[request] + " – nincs zene");
                    toast("Nem sikerült betölteni: " + e.getMessage());
                });
            }
        });
    }

    private void toggleRecording() {
        if (recorder != null) {
            stopRecording();
            return;
        }
        try {
            recorder = new Recorder(this);
        } catch (IOException | RuntimeException e) {
            toast("A felvétel nem indítható");
            return;
        }
        recordStart = System.currentTimeMillis();
        engine.setRecorder(recorder);
    }

    private void stopRecording() {
        final Recorder r = recorder;
        if (r == null) return;
        recorder = null;
        engine.setRecorder(null);
        recButton.setText("● REC");
        new Thread(() -> {
            try {
                Uri uri = r.finish();
                ui.post(() -> {
                    lastMix = uri;
                    shareButton.setEnabled(uri != null);
                    shareButton.setAlpha(uri != null ? 1f : 0.4f);
                    toast(uri != null ? "Mentve: Music/BestSyncStar" : "Mentve az app Mixek mappájába");
                });
            } catch (IOException | InterruptedException e) {
                ui.post(() -> toast("A mentés nem sikerült"));
            }
        }).start();
    }

    private void share() {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("audio/mp4");
        send.putExtra(Intent.EXTRA_STREAM, lastMix);
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(send, "Mix megosztása"));
    }

    @Override
    protected void onStart() {
        super.onStart();
        engine.start();
        ui.post(tick);
    }

    @Override
    protected void onStop() {
        super.onStop();
        ui.removeCallbacks(tick);
        // a háttérben is szóljon, ha épp játszik vagy felvesz
        if (recorder == null && !engine.decks[0].playing && !engine.decks[1].playing) engine.stop();
    }

    @Override
    protected void onDestroy() {
        stopRecording();
        engine.stop();
        loader.shutdown();
        super.onDestroy();
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private void weighted(LinearLayout row, View v) {
        row.addView(v, new LinearLayout.LayoutParams(0, -1, 1));
    }

    private void add(LinearLayout row, View v) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(34), 1);
        p.setMargins(dp(2), dp(2), dp(2), dp(2));
        row.addView(v, p);
    }

    private Button button(String text, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(12);
        b.setTextColor(0xFFFFFFFF);
        b.setAllCaps(false);
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(8));
        bg.setColor(IDLE);
        b.setBackground(bg);
        b.setOnClickListener(click);
        return b;
    }

    private void paint(Button b, boolean active, int color) {
        ((GradientDrawable) b.getBackground()).setColor(active ? (color & 0x00FFFFFF) | 0x88000000 : IDLE);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private static String time(long s) {
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}
