package com.bestsyncstar.dj;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.media.audiofx.Equalizer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {

    MediaPlayer playerA, playerB;
    Equalizer equalizerA, equalizerB;
    TextView statusA, statusB, masterStatus, bpmTextA, bpmTextB, timeTextA, timeTextB;
    SeekBar crossfader, volumeA, volumeB, bpmSeekA, bpmSeekB;
    SeekBar[] eqA = new SeekBar[3];
    SeekBar[] eqB = new SeekBar[3];
    WaveformView waveformA, waveformB;

    Button syncABtn, syncBBtn;

    int bpmA = 120, bpmB = 120;
    boolean syncActive = false;
    // true = A igazodik B-hez (B a master); false = B igazodik A-hoz (A a master)
    boolean syncTargetIsA = true;
    boolean syncBlinkOn = true;
    long lastBlinkToggleMs = 0L;
    float currentNudgeFactor = 1.0f;

    ArrayList<Integer> beatTimesMsA = new ArrayList<>();
    ArrayList<Integer> beatTimesMsB = new ArrayList<>();

    int[] cueA = {-1, -1, -1}, cueB = {-1, -1, -1};
    boolean loopActiveA = false, loopActiveB = false;
    int loopBeatsA = 4, loopBeatsB = 4;
    int loopStartA = 0, loopStartB = 0, loopLengthA = 0, loopLengthB = 0;

    final Handler handler = new Handler();
    Runnable updateRunnable;

    final int BG_DARK = Color.rgb(6, 8, 12);
    final int DECK_BG = Color.rgb(13, 17, 24);
    final int CARD_BG = Color.rgb(20, 26, 36);
    final int MIXER_BG = Color.rgb(10, 13, 19);
    final int BORDER_DIM = Color.rgb(36, 44, 58);
    final int DECK_A_COLOR = Color.rgb(255, 72, 48);
    final int DECK_B_COLOR = Color.rgb(0, 198, 255);
    final int ACCENT_GOLD = Color.rgb(255, 196, 0);
    final int TEXT_WHITE = Color.rgb(242, 246, 252);
    final int TEXT_MUTED = Color.rgb(142, 154, 173);

    interface OnJogSeekListener {
        int getCurrentPosition();
        int getDuration();
        void onSeek(int position);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        );
        buildInterface();
        startDisplayUpdates();
    }

    GradientDrawable cardDrawable(int fill, int stroke, float radius, int strokeWidth) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radius);
        d.setStroke(strokeWidth, stroke);
        return d;
    }

    TextView labelView(String value, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL);
        t.setSingleLine(true);
        return t;
    }

    Button deckButton(String value, int accentColor, boolean filled) {
        Button b = new Button(this);
        b.setText(value);
        b.setTextColor(filled ? BG_DARK : TEXT_WHITE);
        b.setTextSize(10f);
        b.setAllCaps(true);
        b.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        b.setPadding(4, 2, 4, 2);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setSingleLine(true);
        b.setBackground(cardDrawable(filled ? accentColor : CARD_BG, accentColor, 8f, 2));
        return b;
    }

    void styleButtonState(Button b, int accentColor, boolean active) {
        if (b == null) return;
        b.setBackground(cardDrawable(active ? accentColor : CARD_BG, accentColor, 8f, 2));
        b.setTextColor(active ? BG_DARK : TEXT_WHITE);
    }

    LinearLayout vBox(int pad) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(pad, pad, pad, pad);
        return l;
    }

    LinearLayout hBox(int pad) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(pad, pad, pad, pad);
        return l;
    }

    void styleSeekBar(SeekBar bar, int color) {
        bar.setProgressTintList(ColorStateList.valueOf(color));
        bar.setThumbTintList(ColorStateList.valueOf(TEXT_WHITE));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(BORDER_DIM));
    }

    void buildInterface() {
        LinearLayout root = vBox(6);
        root.setBackgroundColor(BG_DARK);

        LinearLayout topBar = hBox(6);
        topBar.setBackground(cardDrawable(DECK_BG, BORDER_DIM, 10f, 1));
        timeTextA = labelView("00:00 / --:--", 11, DECK_A_COLOR, true);
        TextView brand = labelView("BEST SYNC STAR  //  PRO DECK ENGINE", 12, TEXT_WHITE, true);
        timeTextB = labelView("00:00 / --:--", 11, DECK_B_COLOR, true);
        topBar.addView(timeTextA, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        topBar.addView(brand, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.5f));
        topBar.addView(timeTextB, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(topBar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout waveSection = vBox(4);
        waveSection.setBackground(cardDrawable(MIXER_BG, BORDER_DIM, 10f, 1));
        waveformA = new WaveformView(this, DECK_A_COLOR);
        waveformB = new WaveformView(this, DECK_B_COLOR);
        LinearLayout.LayoutParams waveParamsA = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        waveParamsA.setMargins(0, 0, 0, 3);
        LinearLayout.LayoutParams waveParamsB = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        waveSection.addView(waveformA, waveParamsA);
        waveSection.addView(waveformB, waveParamsB);
        LinearLayout.LayoutParams waveSectionParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.24f);
        waveSectionParams.setMargins(0, 5, 0, 5);
        root.addView(waveSection, waveSectionParams);

        LinearLayout stage = hBox(0);
        stage.setBaselineAligned(false);
        LinearLayout deckA = createDeck("DECK A", DECK_A_COLOR, true);
        LinearLayout mixer = createMixer();
        LinearLayout deckB = createDeck("DECK B", DECK_B_COLOR, false);

        LinearLayout.LayoutParams lpA = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.35f);
        lpA.setMargins(0, 0, 4, 0);
        LinearLayout.LayoutParams lpM = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.95f);
        lpM.setMargins(2, 0, 2, 0);
        LinearLayout.LayoutParams lpB = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.35f);
        lpB.setMargins(4, 0, 0, 0);

        stage.addView(deckA, lpA);
        stage.addView(mixer, lpM);
        stage.addView(deckB, lpB);
        root.addView(stage, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.76f));

        setContentView(root);
    }

    LinearLayout createDeck(String title, int color, boolean first) {
        LinearLayout panel = vBox(6);
        panel.setBackground(cardDrawable(DECK_BG, color, 12f, 2));

        LinearLayout headerRow = hBox(2);
        TextView deckTitle = labelView(title, 13, color, true);
        TextView st = labelView("NO TRACK", 9, TEXT_MUTED, true);
        if (first) statusA = st; else statusB = st;
        headerRow.addView(deckTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.8f));
        headerRow.addView(st, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.2f));
        panel.addView(headerRow, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout middleRow = hBox(2);
        middleRow.setBaselineAligned(false);

        JogWheelView wheel = new JogWheelView(this, color);
        wheel.setOnJogSeekListener(new OnJogSeekListener() {
            public int getCurrentPosition() {
                try { MediaPlayer mp = first ? playerA : playerB; if (mp != null) return mp.getCurrentPosition(); } catch (Exception ignored) {}
                return 0;
            }
            public int getDuration() {
                try { MediaPlayer mp = first ? playerA : playerB; if (mp != null) return mp.getDuration(); } catch (Exception ignored) {}
                return 0;
            }
            public void onSeek(int position) {
                try { MediaPlayer mp = first ? playerA : playerB; if (mp != null) mp.seekTo(position); } catch (Exception ignored) {}
            }
        });
        LinearLayout.LayoutParams wheelLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.9f);
        wheelLp.setMargins(0, 0, 6, 0);
        middleRow.addView(wheel, wheelLp);

        LinearLayout rightCol = vBox(0);
        LinearLayout btnRow = hBox(0);
        Button loadBtn = deckButton("LOAD", color, false);
        Button playBtn = deckButton("PLAY / PAUSE", color, true);
        loadBtn.setOnClickListener(v -> chooseMusic(first));
        playBtn.setOnClickListener(v -> togglePlayer(first));
        LinearLayout.LayoutParams loadLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.85f);
        loadLp.setMargins(0, 0, 4, 0);
        LinearLayout.LayoutParams playLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.15f);
        btnRow.addView(loadBtn, loadLp);
        btnRow.addView(playBtn, playLp);
        rightCol.addView(btnRow, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.1f));

        TextView bpmLbl = labelView("120.0 BPM", 13, color, true);
        if (first) bpmTextA = bpmLbl; else bpmTextB = bpmLbl;
        rightCol.addView(bpmLbl, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        SeekBar bpmBar = new SeekBar(this);
        bpmBar.setMax(120);
        bpmBar.setProgress(60);
        styleSeekBar(bpmBar, color);
        if (first) bpmSeekA = bpmBar; else bpmSeekB = bpmBar;
        bpmBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                int val = 60 + p;
                if (first) {
                    bpmA = val;
                    bpmTextA.setText(val + ".0 BPM");
                    if (syncActive && syncTargetIsA && !user) return;
                } else {
                    bpmB = val;
                    bpmTextB.setText(val + ".0 BPM");
                    if (syncActive && !syncTargetIsA && !user) return;
                }
                if (syncActive) syncFollowerBpm();
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        rightCol.addView(bpmBar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.9f));
        middleRow.addView(rightCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.25f));
        panel.addView(middleRow, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.35f));

        // Hot Cue gombok + 4 BEAT és 8 BEAT loop gombok
        LinearLayout padRow = hBox(0);
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            Button cueBtn = deckButton("CUE " + (i + 1), ACCENT_GOLD, false);
            cueBtn.setOnClickListener(v -> handleCue(first, idx));
            LinearLayout.LayoutParams cueLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.72f);
            cueLp.setMargins(0, 0, 2, 0);
            padRow.addView(cueBtn, cueLp);
        }

        final Button loop4Btn = deckButton("4 BEAT", color, false);
        final Button loop8Btn = deckButton("8 BEAT", color, false);

        loop4Btn.setOnClickListener(v -> {
            setDeckLoop(first, 4);
            updateLoopButtons(first, loop4Btn, loop8Btn, color);
        });
        loop8Btn.setOnClickListener(v -> {
            setDeckLoop(first, 8);
            updateLoopButtons(first, loop4Btn, loop8Btn, color);
        });

        LinearLayout.LayoutParams loop4Lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.92f);
        loop4Lp.setMargins(0, 0, 2, 0);
        LinearLayout.LayoutParams loop8Lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.92f);

        padRow.addView(loop4Btn, loop4Lp);
        padRow.addView(loop8Btn, loop8Lp);

        LinearLayout.LayoutParams padRowLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.65f);
        padRowLp.setMargins(0, 4, 0, 4);
        panel.addView(padRow, padRowLp);

        LinearLayout eqBox = vBox(4);
        eqBox.setBackground(cardDrawable(CARD_BG, BORDER_DIM, 8f, 1));
        eqBox.addView(labelView("3-BAND ISOLATOR EQ", 8, TEXT_MUTED, true));
        String[] bands = {"HI", "MID", "LOW"};
        for (int i = 0; i < 3; i++) {
            LinearLayout row = hBox(0);
            row.addView(labelView(bands[i], 9, color, true), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.22f));
            SeekBar eqBar = new SeekBar(this);
            eqBar.setMax(100);
            eqBar.setProgress(50);
            styleSeekBar(eqBar, color);
            if (first) eqA[i] = eqBar; else eqB[i] = eqBar;
            eqBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar s, int p, boolean user) { applyEQ(first); }
                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
            });
            row.addView(eqBar, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.78f));
            eqBox.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        }
        panel.addView(eqBox, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.25f));

        return panel;
    }

    void updateLoopButtons(boolean first, Button b4, Button b8, int color) {
        boolean active = first ? loopActiveA : loopActiveB;
        int beats = first ? loopBeatsA : loopBeatsB;
        styleButtonState(b4, color, active && beats == 4);
        styleButtonState(b8, color, active && beats == 8);
    }

    LinearLayout createMixer() {
        LinearLayout mixer = vBox(6);
        mixer.setBackground(cardDrawable(MIXER_BG, BORDER_DIM, 12f, 2));
        mixer.addView(labelView("MIXER", 13, TEXT_WHITE, true));
        masterStatus = labelView("SYNC READY", 9, ACCENT_GOLD, true);
        mixer.addView(masterStatus);

        LinearLayout volRow = hBox(0);
        LinearLayout colA = vBox(2);
        colA.addView(labelView("VOL A", 8, DECK_A_COLOR, true));
        volumeA = new SeekBar(this);
        volumeA.setMax(100);
        volumeA.setProgress(100);
        styleSeekBar(volumeA, DECK_A_COLOR);
        volumeA.setOnSeekBarChangeListener(volumeListener());
        colA.addView(volumeA);

        LinearLayout colB = vBox(2);
        colB.addView(labelView("VOL B", 8, DECK_B_COLOR, true));
        volumeB = new SeekBar(this);
        volumeB.setMax(100);
        volumeB.setProgress(100);
        styleSeekBar(volumeB, DECK_B_COLOR);
        volumeB.setOnSeekBarChangeListener(volumeListener());
        colB.addView(volumeB);

        volRow.addView(colA, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        volRow.addView(colB, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        mixer.addView(volRow);

        LinearLayout syncRow = hBox(0);
        syncABtn = deckButton("SYNC A", DECK_A_COLOR, false);
        syncBBtn = deckButton("SYNC B", DECK_B_COLOR, false);
        syncABtn.setOnClickListener(v -> activateSyncForA());
        syncBBtn.setOnClickListener(v -> activateSyncForB());

        LinearLayout.LayoutParams syncALp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        syncALp.setMargins(0, 0, 3, 0);
        LinearLayout.LayoutParams syncBLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        syncBLp.setMargins(3, 0, 0, 0);

        syncRow.addView(syncABtn, syncALp);
        syncRow.addView(syncBBtn, syncBLp);

        LinearLayout.LayoutParams syncRowLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.7f);
        syncRowLp.setMargins(0, 2, 0, 2);
        mixer.addView(syncRow, syncRowLp);

        Button resetBtn = deckButton("SYNC OFF", TEXT_MUTED, false);
        resetBtn.setOnClickListener(v -> resetSync());
        LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.65f);
        resetLp.setMargins(0, 2, 0, 2);
        mixer.addView(resetBtn, resetLp);

        LinearLayout xfBox = vBox(4);
        xfBox.setBackground(cardDrawable(CARD_BG, BORDER_DIM, 8f, 1));
        xfBox.addView(labelView("A  ◀  CROSSFADER  ▶  B", 8, TEXT_WHITE, true));
        crossfader = new SeekBar(this);
        crossfader.setMax(100);
        crossfader.setProgress(50);
        styleSeekBar(crossfader, TEXT_WHITE);
        crossfader.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) { updateMixer(p); }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        xfBox.addView(crossfader);
        LinearLayout.LayoutParams xfLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.85f);
        xfLp.setMargins(0, 4, 0, 0);
        mixer.addView(xfBox, xfLp);

        return mixer;
    }

    SeekBar.OnSeekBarChangeListener volumeListener() {
        return new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                if (crossfader != null) updateMixer(crossfader.getProgress());
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        };
    }

    void chooseMusic(boolean first) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("audio/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(intent, first ? 101 : 102);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        boolean first = requestCode == 101;
        if (!first && requestCode != 102) return;
        final TextView status = first ? statusA : statusB;

        try {
            releaseDeck(first);
            MediaPlayer mp = new MediaPlayer();
            mp.setDataSource(this, uri);
            status.setText("LOADING...");

            mp.setOnPreparedListener(p -> {
                if (first) { playerA = p; statusA.setText("READY A"); }
                else { playerB = p; statusB.setText("READY B"); }
                try {
                    Equalizer eq = new Equalizer(0, p.getAudioSessionId());
                    eq.setEnabled(true);
                    if (first) equalizerA = eq; else equalizerB = eq;
                    applyEQ(first);
                } catch (Exception e) {
                    Toast.makeText(this, "EQ nem támogatott", Toast.LENGTH_SHORT).show();
                }
                updateMixer(crossfader.getProgress());
                if (syncActive) syncFollowerBpm();
                masterStatus.setText("TRACKS READY");
            });

            mp.setOnCompletionListener(p -> status.setText("FINISHED"));
            mp.setOnErrorListener((p, what, extra) -> { status.setText("PB ERROR"); return true; });

            if (first) playerA = mp; else playerB = mp;
            mp.prepareAsync();
            decodeWaveform(uri, first);
        } catch (Exception e) {
            status.setText("LOAD ERROR");
            Toast.makeText(this, "Nem sikerült betölteni a zenét", Toast.LENGTH_LONG).show();
        }
    }

    void releaseDeck(boolean first) {
        try {
            if (first) {
                if (equalizerA != null) { equalizerA.release(); equalizerA = null; }
                if (playerA != null) { playerA.release(); playerA = null; }
                beatTimesMsA.clear();
            } else {
                if (equalizerB != null) { equalizerB.release(); equalizerB = null; }
                if (playerB != null) { playerB.release(); playerB = null; }
                beatTimesMsB.clear();
            }
        } catch (Exception ignored) {}
    }

    void togglePlayer(boolean first) {
        try {
            MediaPlayer mp = first ? playerA : playerB;
            TextView st = first ? statusA : statusB;
            if (mp == null) return;
            if (mp.isPlaying()) { mp.pause(); st.setText("PAUSED"); }
            else {
                mp.start();
                st.setText("PLAYING");
                if (syncActive) syncFollowerBpm();
            }
        } catch (Exception ignored) {}
    }

    void handleCue(boolean first, int index) {
        try {
            MediaPlayer mp = first ? playerA : playerB;
            if (mp == null) return;
            int[] cues = first ? cueA : cueB;
            int pos = mp.getCurrentPosition();
            if (cues[index] < 0) {
                cues[index] = pos;
                Toast.makeText(this, "CUE " + (index + 1) + " SET", Toast.LENGTH_SHORT).show();
            } else {
                mp.seekTo(cues[index]);
            }
        } catch (Exception ignored) {}
    }

    void setDeckLoop(boolean first, int beats) {
        try {
            MediaPlayer mp = first ? playerA : playerB;
            int bpm = Math.max(60, first ? bpmA : bpmB);
            int singleBeatMs = 60000 / bpm;
            int totalLoopMs = Math.max(250, singleBeatMs * beats);

            if (first) {
                if (loopActiveA && loopBeatsA == beats) {
                    loopActiveA = false;
                } else {
                    loopBeatsA = beats;
                    loopActiveA = true;
                    if (mp != null) {
                        loopStartA = mp.getCurrentPosition();
                        loopLengthA = totalLoopMs;
                    }
                }
            } else {
                if (loopActiveB && loopBeatsB == beats) {
                    loopActiveB = false;
                } else {
                    loopBeatsB = beats;
                    loopActiveB = true;
                    if (mp != null) {
                        loopStartB = mp.getCurrentPosition();
                        loopLengthB = totalLoopMs;
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    void applyEQ(boolean first) {
        try {
            Equalizer eq = first ? equalizerA : equalizerB;
            SeekBar[] bars = first ? eqA : eqB;
            if (eq == null) return;
            short bands = eq.getNumberOfBands();
            short minLevel = eq.getBandLevelRange()[0];
            short maxLevel = eq.getBandLevelRange()[1];
            for (int i = 0; i < Math.min(3, bands); i++) {
                float norm = (bars[i] != null ? bars[i].getProgress() : 50) / 100f;
                short level = (short) (minLevel + norm * (maxLevel - minLevel));
                eq.setBandLevel((short) i, level);
            }
        } catch (Exception ignored) {}
    }

    void updateMixer(int faderPos) {
        try {
            float t = faderPos / 100f;
            float gainA = (float) Math.cos(t * Math.PI / 2.0);
            float gainB = (float) Math.sin(t * Math.PI / 2.0);
            float volA = (volumeA != null ? volumeA.getProgress() : 100) / 100f;
            float volB = (volumeB != null ? volumeB.getProgress() : 100) / 100f;
            if (playerA != null) { float finalA = Math.min(1f, gainA * volA); playerA.setVolume(finalA, finalA); }
            if (playerB != null) { float finalB = Math.min(1f, gainB * volB); playerB.setVolume(finalB, finalB); }
        } catch (Exception ignored) {}
    }

    // SYNC A: A sebessége és basszus/ütemfázisa igazodik B-hez
    void activateSyncForA() {
        syncActive = true;
        syncTargetIsA = true;
        syncBlinkOn = true;
        lastBlinkToggleMs = System.currentTimeMillis();
        currentNudgeFactor = 1.0f;
        syncFollowerBpm();
        updateSyncBlinkVisuals();
    }

    // SYNC B: B sebessége és basszus/ütemfázisa igazodik A-hoz
    void activateSyncForB() {
        syncActive = true;
        syncTargetIsA = false;
        syncBlinkOn = true;
        lastBlinkToggleMs = System.currentTimeMillis();
        currentNudgeFactor = 1.0f;
        syncFollowerBpm();
        updateSyncBlinkVisuals();
    }

    void resetSync() {
        syncActive = false;
        currentNudgeFactor = 1.0f;
        setPlaybackTempo(playerA, 1.0f);
        setPlaybackTempo(playerB, 1.0f);
        styleButtonState(syncABtn, DECK_A_COLOR, false);
        styleButtonState(syncBBtn, DECK_B_COLOR, false);
        if (masterStatus != null) masterStatus.setText("SYNC OFF");
    }

    void syncFollowerBpm() {
        if (!syncActive) return;
        if (syncTargetIsA) {
            bpmA = bpmB;
            if (bpmTextA != null) bpmTextA.setText(bpmA + ".0 BPM");
            if (bpmSeekA != null) bpmSeekA.setProgress(Math.max(0, Math.min(120, bpmA - 60)));
        } else {
            bpmB = bpmA;
            if (bpmTextB != null) bpmTextB.setText(bpmB + ".0 BPM");
            if (bpmSeekB != null) bpmSeekB.setProgress(Math.max(0, Math.min(120, bpmB - 60)));
        }
        applySoftBassPhaseNudge();
    }

    // Lágy sebesség-korrekció (nudge) seekTo nélkül, csak addig amíg a basszus/ütem összeér
    void applySoftBassPhaseNudge() {
        if (!syncActive) return;

        int masterBpm = Math.max(60, syncTargetIsA ? bpmB : bpmA);
        int followerBpm = Math.max(60, syncTargetIsA ? bpmA : bpmB);
        float baseFollowerSpeed = followerBpm / 120f;
        float baseMasterSpeed = masterBpm / 120f;

        MediaPlayer follower = syncTargetIsA ? playerA : playerB;
        MediaPlayer master = syncTargetIsA ? playerB : playerA;

        float nudge = 1.0f;

        if (follower != null && master != null) {
            try {
                boolean bothPlaying = follower.isPlaying() && master.isPlaying();
                if (bothPlaying) {
                    int beatMs = Math.max(220, 60000 / masterBpm);
                    int masterPos = master.getCurrentPosition();
                    int followerPos = follower.getCurrentPosition();

                    ArrayList<Integer> masterBeats = syncTargetIsA ? beatTimesMsB : beatTimesMsA;
                    ArrayList<Integer> followerBeats = syncTargetIsA ? beatTimesMsA : beatTimesMsB;

                    int masterPhase = findNearestBeatPhase(masterPos, masterBeats, beatMs);
                    int followerPhase = findNearestBeatPhase(followerPos, followerBeats, beatMs);

                    // Fáziseltérés [-beatMs/2, +beatMs/2] tartományban (pl. fél ütemnél ~ +/- beatMs/2)
                    int diff = masterPhase - followerPhase;
                    while (diff > beatMs / 2) diff -= beatMs;
                    while (diff < -beatMs / 2) diff += beatMs;

                    // Csak akkor finomítunk sebességgel, ha észrevehető az elcsúszás (> 22 ms)
                    if (Math.abs(diff) > 22) {
                        // Ha diff > 0, a követett basszus le van maradva -> kicsit gyorsítjuk (+3.5% max)
                        // Ha diff < 0, a követett basszus siet -> kicsit lassítjuk (-3.5% max)
                        float strength = Math.min(1.0f, Math.abs(diff) / (beatMs * 0.5f));
                        float maxDelta = 0.035f;
                        nudge = 1.0f + (diff > 0 ? 1.0f : -1.0f) * (0.012f + strength * maxDelta);
                    }
                }
            } catch (Exception ignored) {}
        }

        currentNudgeFactor = nudge;
        setPlaybackTempo(master, baseMasterSpeed);
        setPlaybackTempo(follower, baseFollowerSpeed * currentNudgeFactor);

        if (masterStatus != null) {
            String targetName = syncTargetIsA ? "A" : "B";
            String nudgeTag = Math.abs(currentNudgeFactor - 1.0f) > 0.002f
                ? (currentNudgeFactor > 1.0f ? " ▲" : " ▼")
                : " ✓";
            masterStatus.setText("SYNC " + targetName + " " + masterBpm + nudgeTag);
        }
    }

    int findNearestBeatPhase(int currentPosMs, ArrayList<Integer> detectedBeats, int fallbackBeatMs) {
        if (detectedBeats != null && !detectedBeats.isEmpty()) {
            int bestBeat = detectedBeats.get(0);
            int bestDist = Math.abs(currentPosMs - bestBeat);
            for (int i = 1; i < detectedBeats.size(); i++) {
                int b = detectedBeats.get(i);
                int dist = Math.abs(currentPosMs - b);
                if (dist < bestDist) {
                    bestDist = dist;
                    bestBeat = b;
                }
                if (b > currentPosMs + fallbackBeatMs) break;
            }
            if (bestDist <= fallbackBeatMs) {
                return bestBeat % fallbackBeatMs;
            }
        }
        return currentPosMs % fallbackBeatMs;
    }

    void updateSyncBlinkVisuals() {
        if (!syncActive) {
            styleButtonState(syncABtn, DECK_A_COLOR, false);
            styleButtonState(syncBBtn, DECK_B_COLOR, false);
            return;
        }
        long now = System.currentTimeMillis();
        // Másodpercenként 1 villanás (500 ms aktív / 500 ms alap)
        if (now - lastBlinkToggleMs >= 500L) {
            syncBlinkOn = !syncBlinkOn;
            lastBlinkToggleMs = now;
        }
        styleButtonState(syncABtn, DECK_A_COLOR, syncTargetIsA && syncBlinkOn);
        styleButtonState(syncBBtn, DECK_B_COLOR, !syncTargetIsA && syncBlinkOn);
    }

    void setPlaybackTempo(MediaPlayer mp, float speed) {
        try {
            if (mp != null) {
                PlaybackParams params = mp.getPlaybackParams();
                float clamped = Math.max(0.5f, Math.min(2.0f, speed));
                if (Math.abs(params.getSpeed() - clamped) > 0.001f) {
                    params.setSpeed(clamped);
                    mp.setPlaybackParams(params);
                }
            }
        } catch (Exception ignored) {}
    }

    String formatTime(int ms) {
        int totalSec = Math.max(0, ms / 1000);
        return String.format(Locale.US, "%02d:%02d", totalSec / 60, totalSec % 60);
    }

    void startDisplayUpdates() {
        updateRunnable = new Runnable() {
            @Override
            public void run() {
                try {
                    if (playerA != null) {
                        int curA = playerA.getCurrentPosition();
                        int durA = playerA.getDuration();
                        if (loopActiveA && loopLengthA > 0 && curA >= loopStartA + loopLengthA) playerA.seekTo(loopStartA);
                        if (waveformA != null && durA > 0) waveformA.setProgress((float) curA / durA);
                        if (timeTextA != null) timeTextA.setText(formatTime(curA) + " / " + (durA > 0 ? formatTime(durA) : "--:--"));
                    }
                    if (playerB != null) {
                        int curB = playerB.getCurrentPosition();
                        int durB = playerB.getDuration();
                        if (loopActiveB && loopLengthB > 0 && curB >= loopStartB + loopLengthB) playerB.seekTo(loopStartB);
                        if (waveformB != null && durB > 0) waveformB.setProgress((float) curB / durB);
                        if (timeTextB != null) timeTextB.setText(formatTime(curB) + " / " + (durB > 0 ? formatTime(durB) : "--:--"));
                    }
                    if (syncActive) {
                        applySoftBassPhaseNudge();
                        updateSyncBlinkVisuals();
                    }
                } catch (Exception ignored) {}
                handler.postDelayed(this, 50);
            }
        };
        handler.post(updateRunnable);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (updateRunnable != null) handler.removeCallbacks(updateRunnable);
        releaseDeck(true);
        releaseDeck(false);
    }

    void decodeWaveform(Uri uri, boolean first) {
        new Thread(() -> {
            MediaExtractor extractor = null;
            MediaCodec codec = null;
            ArrayList<Float> peaks = new ArrayList<>();
            ArrayList<Integer> beatTimes = new ArrayList<>();
            try {
                extractor = new MediaExtractor();
                extractor.setDataSource(this, uri, null);
                int audioTrack = -1;
                MediaFormat format = null;
                for (int i = 0; i < extractor.getTrackCount(); i++) {
                    MediaFormat f = extractor.getTrackFormat(i);
                    String mime = f.getString(MediaFormat.KEY_MIME);
                    if (mime != null && mime.startsWith("audio/")) { audioTrack = i; format = f; break; }
                }
                if (audioTrack < 0 || format == null) throw new Exception("Nincs audio track");
                extractor.selectTrack(audioTrack);
                String mime = format.getString(MediaFormat.KEY_MIME);
                codec = MediaCodec.createDecoderByType(mime);
                codec.configure(format, null, null, 0);
                codec.start();

                MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
                boolean inputDone = false, outputDone = false;
                float peak = 0;
                float bassAccum = 0;
                float prevLowSample = 0;
                float prevBassLevel = 0;
                int sampleCount = 0;
                long lastBeatMs = -250L;

                while (!outputDone) {
                    if (!inputDone) {
                        int inputIndex = codec.dequeueInputBuffer(10000);
                        if (inputIndex >= 0) {
                            ByteBuffer input = codec.getInputBuffer(inputIndex);
                            if (input != null) {
                                input.clear();
                                int size = extractor.readSampleData(input, 0);
                                if (size < 0) {
                                    codec.queueInputBuffer(inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                                    inputDone = true;
                                } else {
                                    codec.queueInputBuffer(inputIndex, 0, size, extractor.getSampleTime(), 0);
                                    extractor.advance();
                                }
                            }
                        }
                    }
                    int outIndex = codec.dequeueOutputBuffer(info, 10000);
                    if (outIndex >= 0) {
                        ByteBuffer output = codec.getOutputBuffer(outIndex);
                        long ptsMs = Math.max(0L, info.presentationTimeUs / 1000L);
                        if (output != null && info.size > 0) {
                            output.position(info.offset);
                            output.limit(info.offset + info.size);
                            output.order(ByteOrder.LITTLE_ENDIAN);
                            while (output.remaining() >= 2) {
                                short sample = output.getShort();
                                float normSample = sample / 32768f;
                                float amp = Math.abs(normSample);
                                if (amp > peak) peak = amp;

                                float lowSample = prevLowSample + 0.14f * (normSample - prevLowSample);
                                prevLowSample = lowSample;
                                float bassAmp = Math.abs(lowSample);
                                if (bassAmp > bassAccum) bassAccum = bassAmp;

                                sampleCount++;
                                if (sampleCount >= 2048) {
                                    peaks.add(peak);
                                    if (bassAccum > 0.20f && bassAccum > prevBassLevel * 1.22f && (ptsMs - lastBeatMs) >= 240L) {
                                        beatTimes.add((int) ptsMs);
                                        lastBeatMs = ptsMs;
                                    }
                                    prevBassLevel = bassAccum;
                                    peak = 0;
                                    bassAccum = 0;
                                    sampleCount = 0;
                                }
                            }
                        }
                        codec.releaseOutputBuffer(outIndex, false);
                        if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true;
                    }
                }
                if (sampleCount > 0) peaks.add(peak);

                runOnUiThread(() -> {
                    if (first) {
                        beatTimesMsA = beatTimes;
                        if (waveformA != null) waveformA.setPeaks(peaks);
                    } else {
                        beatTimesMsB = beatTimes;
                        if (waveformB != null) waveformB.setPeaks(peaks);
                    }
                });
            } catch (Exception ignored) {
            } finally {
                try { if (codec != null) { codec.stop(); codec.release(); } } catch (Exception ignored) {}
                try { if (extractor != null) extractor.release(); } catch (Exception ignored) {}
            }
        }).start();
    }

    static class WaveformView extends View {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint playedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint cursorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private ArrayList<Float> peaks = new ArrayList<>();
        private float progress = 0f;

        WaveformView(android.content.Context context, int color) {
            super(context);
            bgPaint.setColor(Color.rgb(12, 16, 22));
            barPaint.setColor(Color.argb(145, Color.red(color), Color.green(color), Color.blue(color)));
            barPaint.setStrokeWidth(2f);
            playedPaint.setColor(color);
            playedPaint.setStrokeWidth(2.5f);
            cursorPaint.setColor(Color.WHITE);
            cursorPaint.setStrokeWidth(3f);
        }

        void setPeaks(ArrayList<Float> newPeaks) {
            this.peaks = newPeaks != null ? newPeaks : new ArrayList<>();
            invalidate();
        }

        void setProgress(float progress) {
            this.progress = Math.max(0f, Math.min(1f, progress));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            canvas.drawRect(0, 0, w, h, bgPaint);
            float midY = h / 2f, cx = progress * w;
            if (!peaks.isEmpty()) {
                int count = peaks.size();
                for (int x = 0; x < w; x += 3) {
                    int idx = Math.min(count - 1, (int) ((x / (float) w) * count));
                    float barH = Math.max(2f, peaks.get(idx) * (h - 6));
                    canvas.drawLine(x, midY - barH / 2f, x, midY + barH / 2f, x <= cx ? playedPaint : barPaint);
                }
            }
            canvas.drawLine(cx, 0, cx, h, cursorPaint);
        }
    }

    static class JogWheelView extends View {
        private final Paint outerRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint innerGroovePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint platterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private OnJogSeekListener listener;
        private float lastX = 0f, lastY = 0f, angle = 0f;

        JogWheelView(android.content.Context context, int color) {
            super(context);
            outerRingPaint.setStyle(Paint.Style.STROKE);
            outerRingPaint.setStrokeWidth(4f);
            outerRingPaint.setColor(color);
            innerGroovePaint.setStyle(Paint.Style.STROKE);
            innerGroovePaint.setStrokeWidth(1.5f);
            innerGroovePaint.setColor(Color.rgb(52, 62, 78));
            platterPaint.setStyle(Paint.Style.FILL);
            platterPaint.setColor(Color.rgb(18, 22, 30));
            tickPaint.setStyle(Paint.Style.STROKE);
            tickPaint.setStrokeWidth(3.5f);
            tickPaint.setColor(Color.WHITE);
        }

        void setOnJogSeekListener(OnJogSeekListener listener) { this.listener = listener; }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float cx = w / 2f, cy = h / 2f, r = Math.min(cx, cy) - 5f;
            if (r <= 4f) return;
            canvas.drawCircle(cx, cy, r, platterPaint);
            canvas.drawCircle(cx, cy, r, outerRingPaint);
            canvas.drawCircle(cx, cy, r * 0.72f, innerGroovePaint);
            canvas.drawCircle(cx, cy, r * 0.42f, innerGroovePaint);
            double rad = Math.toRadians(angle);
            canvas.drawLine(cx, cy, cx + (float) (Math.cos(rad) * (r - 4f)), cy + (float) (Math.sin(rad) * (r - 4f)), tickPaint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX(), y = event.getY();
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                lastX = x; lastY = y;
                return true;
            } else if (event.getAction() == MotionEvent.ACTION_MOVE) {
                float delta = (x - lastX) - (y - lastY);
                angle += delta * 2f;
                lastX = x; lastY = y;
                invalidate();
                if (listener != null) {
                    int dur = listener.getDuration(), cur = listener.getCurrentPosition();
                    if (dur > 0) listener.onSeek(Math.max(0, Math.min(dur, cur + (int) (delta * 25))));
                }
                return true;
            }
            return super.onTouchEvent(event);
        }
    }
}
