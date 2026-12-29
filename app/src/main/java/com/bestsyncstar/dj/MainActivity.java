package com.bestsyncstar.dj;

import android.Manifest;
import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Camera;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.media.PlaybackParams;
import android.media.audiofx.EnvironmentalReverb;
import android.media.audiofx.Equalizer;
import android.media.audiofx.LoudnessEnhancer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int REQ_AUDIO_PERMISSION = 205;

    MediaPlayer playerA, playerB;
    Equalizer equalizerA, equalizerB;
    LoudnessEnhancer enhancerA, enhancerB;
    EnvironmentalReverb reverbA, reverbB;

    TextView statusA, statusB, masterStatus, bpmTextA, bpmTextB, timeTextA, timeTextB;
    TextView trackInfoA, trackInfoB, recStatusText;
    SeekBar crossfader, volumeA, volumeB, bpmSeekA, bpmSeekB;
    SeekBar[] eqA = new SeekBar[3];
    SeekBar[] eqB = new SeekBar[3];
    WaveformView waveformA, waveformB;
    VinylTurntableView vinylA, vinylB;
    PageFlipPanel fxEqPanelA, fxEqPanelB;

    Button syncABtn, syncBBtn, fxABtn, fxBBtn, recBtn;

    float bpmA = 120.0f, bpmB = 120.0f;
    boolean syncActive = false;
    boolean syncTargetIsA = true;
    boolean syncBlinkOn = true;
    long lastBlinkToggleMs = 0L;
    float currentNudgeFactor = 1.0f;

    boolean fxModeA = false, fxModeB = false;
    int echoMixA = 0, reverbMixA = 0, filterMixA = 50;
    int echoMixB = 0, reverbMixB = 0, filterMixB = 50;

    boolean isRecording = false;
    private AudioRecord audioRecord;
    private Thread recordingThread;
    private File currentRecordFile;
    private Uri currentRecordUri;
    private OutputStream recordOutStream;

    ArrayList<Integer> beatGridMsA = new ArrayList<>();
    ArrayList<Integer> beatGridMsB = new ArrayList<>();

    int[] cueA = {-1, -1, -1}, cueB = {-1, -1, -1};
    boolean loopActiveA = false, loopActiveB = false;
    int loopBeatsA = 4, loopBeatsB = 4;
    int loopStartA = 0, loopStartB = 0, loopLengthA = 0, loopLengthB = 0;

    final Handler handler = new Handler();
    Runnable updateRunnable;

    final int BG_DARK = Color.rgb(5, 7, 11);
    final int DECK_BG = Color.rgb(12, 16, 24);
    final int CARD_BG = Color.rgb(22, 29, 41);
    final int MIXER_BG = Color.rgb(9, 12, 18);
    final int BORDER_DIM = Color.rgb(46, 56, 74);
    final int DECK_A_COLOR = Color.rgb(255, 72, 48);
    final int DECK_B_COLOR = Color.rgb(0, 198, 255);
    final int ACCENT_GOLD = Color.rgb(255, 196, 0);
    final int REC_RED = Color.rgb(245, 42, 68);
    final int TEXT_WHITE = Color.rgb(248, 250, 255);
    final int TEXT_MUTED = Color.rgb(152, 165, 186);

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
        b.setTextSize(9.5f);
        b.setAllCaps(true);
        b.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        b.setPadding(3, 2, 3, 2);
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

    String formatBpm(float bpm) {
        return String.format(Locale.US, "%.1f BPM", bpm);
    }

    void setDeckBpmValue(boolean first, float newBpm, boolean updateSlider) {
        float clamped = Math.max(60f, Math.min(180f, newBpm));
        if (first) {
            bpmA = clamped;
            if (bpmTextA != null) bpmTextA.setText(formatBpm(bpmA));
            if (updateSlider && bpmSeekA != null) {
                bpmSeekA.setProgress(Math.max(0, Math.min(120, Math.round(bpmA) - 60)));
            }
        } else {
            bpmB = clamped;
            if (bpmTextB != null) bpmTextB.setText(formatBpm(bpmB));
            if (updateSlider && bpmSeekB != null) {
                bpmSeekB.setProgress(Math.max(0, Math.min(120, Math.round(bpmB) - 60)));
            }
        }
    }

    String extractTrackMetadata(Uri uri) {
        MediaMetadataRetriever retriever = null;
        String artist = null;
        String title = null;
        try {
            retriever = new MediaMetadataRetriever();
            retriever.setDataSource(this, uri);
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE);
        } catch (Exception ignored) {
        } finally {
            try {
                if (retriever != null) retriever.release();
            } catch (Exception ignored) {}
        }

        String cleanArtist = (artist != null && !artist.trim().isEmpty()) ? artist.trim() : "";
        String cleanTitle = (title != null && !title.trim().isEmpty()) ? title.trim() : "";

        if (!cleanArtist.isEmpty() && !cleanTitle.isEmpty()) {
            return cleanArtist + " - " + cleanTitle;
        }
        if (!cleanTitle.isEmpty()) {
            return cleanTitle;
        }

        String raw = uri.getLastPathSegment();
        if (raw == null || raw.trim().isEmpty()) {
            raw = uri.toString();
        }
        int slash = Math.max(raw.lastIndexOf('/'), raw.lastIndexOf(':'));
        if (slash >= 0 && slash + 1 < raw.length()) {
            raw = raw.substring(slash + 1);
        }
        int dot = raw.lastIndexOf('.');
        if (dot > 0) {
            raw = raw.substring(0, dot);
        }
        raw = Uri.decode(raw).replace('_', ' ').trim();
        return raw.isEmpty() ? "LOADED TRACK" : raw;
    }

    void buildInterface() {
        FrameLayout mainContainer = new FrameLayout(this);
        mainContainer.setBackgroundColor(BG_DARK);

        LinearLayout root = vBox(6);
        root.setBackgroundColor(BG_DARK);

        LinearLayout topBar = hBox(6);
        topBar.setBackground(cardDrawable(DECK_BG, BORDER_DIM, 10f, 1));
        timeTextA = labelView("00:00 / --:--", 11, DECK_A_COLOR, true);
        TextView brand = labelView("BEST SYNC STAR  //  STUDIO VINYL & BASS ENGINE", 12, TEXT_WHITE, true);
        timeTextB = labelView("00:00 / --:--", 11, DECK_B_COLOR, true);
        topBar.addView(timeTextA, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        topBar.addView(brand, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.5f));
        topBar.addView(timeTextB, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(topBar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // Kontrasztos hangsávok a tetején
        LinearLayout waveSection = vBox(4);
        waveSection.setBackground(cardDrawable(Color.rgb(8, 11, 17), BORDER_DIM, 10f, 2));
        waveformA = new WaveformView(this, DECK_A_COLOR);
        waveformB = new WaveformView(this, DECK_B_COLOR);
        LinearLayout.LayoutParams waveParamsA = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        waveParamsA.setMargins(0, 0, 0, 4);
        LinearLayout.LayoutParams waveParamsB = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        waveSection.addView(waveformA, waveParamsA);
        waveSection.addView(waveformB, waveParamsB);
        LinearLayout.LayoutParams waveSectionParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.25f);
        waveSectionParams.setMargins(0, 5, 0, 5);
        root.addView(waveSection, waveSectionParams);

        LinearLayout stage = hBox(0);
        stage.setBaselineAligned(false);
        LinearLayout deckA = createDeck("DECK A", DECK_A_COLOR, true);
        LinearLayout mixer = createMixer();
        LinearLayout deckB = createDeck("DECK B", DECK_B_COLOR, false);

        LinearLayout.LayoutParams lpA = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.38f);
        lpA.setMargins(0, 0, 4, 0);
        LinearLayout.LayoutParams lpM = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.96f);
        lpM.setMargins(2, 0, 2, 0);
        LinearLayout.LayoutParams lpB = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.38f);
        lpB.setMargins(4, 0, 0, 0);

        stage.addView(deckA, lpA);
        stage.addView(mixer, lpM);
        stage.addView(deckB, lpB);
        root.addView(stage, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.75f));

        mainContainer.addView(root, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        // Felvezető teljes képernyős animált "Best Sync Star" réteg
        final IntroOverlayView introView = new IntroOverlayView(this, () -> {
            // Az animáció végekor automatikusan eltűnik
        });
        mainContainer.addView(introView, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        setContentView(mainContainer);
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

        LinearLayout vinylCol = vBox(0);
        TextView metaLbl = labelView("NO TRACK LOADED", 8, TEXT_WHITE, true);
        metaLbl.setBackground(cardDrawable(CARD_BG, BORDER_DIM, 6f, 1));
        metaLbl.setPadding(4, 2, 4, 2);
        metaLbl.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        metaLbl.setMarqueeRepeatLimit(-1);
        metaLbl.setSelected(true);
        if (first) trackInfoA = metaLbl; else trackInfoB = metaLbl;

        LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        metaLp.setMargins(0, 0, 0, 3);
        vinylCol.addView(metaLbl, metaLp);

        VinylTurntableView wheel = new VinylTurntableView(this, color, first);
        if (first) vinylA = wheel; else vinylB = wheel;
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
        vinylCol.addView(wheel, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ));

        LinearLayout.LayoutParams vinylColLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.98f);
        vinylColLp.setMargins(0, 0, 6, 0);
        middleRow.addView(vinylCol, vinylColLp);

        LinearLayout rightCol = vBox(0);

        LinearLayout topBtnRow = hBox(0);
        Button loadBtn = deckButton("LOAD", color, false);
        Button playBtn = deckButton("PLAY", color, true);
        loadBtn.setOnClickListener(v -> chooseMusic(first));
        playBtn.setOnClickListener(v -> playDeck(first));
        LinearLayout.LayoutParams loadLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.9f);
        loadLp.setMargins(0, 0, 3, 0);
        LinearLayout.LayoutParams playLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.1f);
        topBtnRow.addView(loadBtn, loadLp);
        topBtnRow.addView(playBtn, playLp);

        LinearLayout subBtnRow = hBox(0);
        Button pauseBtn = deckButton("PAUSE", ACCENT_GOLD, false);
        Button stopBtn = deckButton("STOP", TEXT_MUTED, false);
        pauseBtn.setOnClickListener(v -> pauseDeck(first));
        stopBtn.setOnClickListener(v -> stopDeck(first));
        LinearLayout.LayoutParams pauseLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        pauseLp.setMargins(0, 0, 3, 0);
        LinearLayout.LayoutParams stopLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        subBtnRow.addView(pauseBtn, pauseLp);
        subBtnRow.addView(stopBtn, stopLp);

        LinearLayout.LayoutParams topBtnLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.65f);
        topBtnLp.setMargins(0, 0, 0, 2);
        LinearLayout.LayoutParams subBtnLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.65f);
        subBtnLp.setMargins(0, 2, 0, 2);

        rightCol.addView(topBtnRow, topBtnLp);
        rightCol.addView(subBtnRow, subBtnLp);

        TextView bpmLbl = labelView("120.0 BPM", 12, color, true);
        if (first) bpmTextA = bpmLbl; else bpmTextB = bpmLbl;
        rightCol.addView(bpmLbl, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        SeekBar bpmBar = new SeekBar(this);
        bpmBar.setMax(120);
        bpmBar.setProgress(60);
        styleSeekBar(bpmBar, color);
        if (first) bpmSeekA = bpmBar; else bpmSeekB = bpmBar;
        bpmBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                float val = 60f + p;
                setDeckBpmValue(first, val, false);
                if (syncActive) {
                    if (first && syncTargetIsA && !user) return;
                    if (!first && !syncTargetIsA && !user) return;
                    syncFollowerBpm();
                }
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        rightCol.addView(bpmBar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.8f));
        middleRow.addView(rightCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.3f));
        panel.addView(middleRow, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.35f));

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

        // Könyvlapozó átváltású EQ / FX panel
        View eqCard = buildEqCard(color, first);
        View fxCard = buildFxCard(color, first);
        PageFlipPanel flipPanel = new PageFlipPanel(this, eqCard, fxCard, color, first);
        if (first) fxEqPanelA = flipPanel; else fxEqPanelB = flipPanel;

        panel.addView(flipPanel, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.25f));

        return panel;
    }

    View buildEqCard(int color, boolean first) {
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
        return eqBox;
    }

    View buildFxCard(int color, boolean first) {
        LinearLayout fxBox = vBox(4);
        fxBox.setBackground(cardDrawable(Color.rgb(26, 20, 38), color, 8f, 1));
        fxBox.addView(labelView("DECK FX RACK", 8, ACCENT_GOLD, true));

        String[] fxNames = {"ECH", "REV", "FLT"};
        for (int i = 0; i < 3; i++) {
            final int fxIdx = i;
            LinearLayout row = hBox(0);
            row.addView(labelView(fxNames[i], 9, ACCENT_GOLD, true), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.22f));
            SeekBar fxBar = new SeekBar(this);
            fxBar.setMax(100);
            fxBar.setProgress(fxIdx == 2 ? 50 : 0);
            styleSeekBar(fxBar, ACCENT_GOLD);
            fxBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar s, int p, boolean user) {
                    applyDeckFx(first, fxIdx, p);
                }
                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
            });
            row.addView(fxBar, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.78f));
            fxBox.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        }
        return fxBox;
    }

    void applyDeckFx(boolean first, int fxIdx, int progress) {
        if (first) {
            if (fxIdx == 0) echoMixA = progress;
            else if (fxIdx == 1) reverbMixA = progress;
            else filterMixA = progress;
        } else {
            if (fxIdx == 0) echoMixB = progress;
            else if (fxIdx == 1) reverbMixB = progress;
            else filterMixB = progress;
        }

        try {
            MediaPlayer mp = first ? playerA : playerB;
            if (mp == null) return;

            if (fxIdx == 1) {
                EnvironmentalReverb rev = first ? reverbA : reverbB;
                if (rev == null) {
                    rev = new EnvironmentalReverb(1, mp.getAudioSessionId());
                    if (first) reverbA = rev; else reverbB = rev;
                }
                rev.setEnabled(progress > 0);
                short wet = (short) (-3000 + (progress / 100f) * 3000);
                rev.setReverbLevel(wet);
                rev.setRoomLevel((short) (-1500 + (progress / 100f) * 1500));
            } else if (fxIdx == 2) {
                // Szűrő hatás a mély/magas EQ sávokon keresztül
                Equalizer eq = first ? equalizerA : equalizerB;
                if (eq != null) {
                    short minL = eq.getBandLevelRange()[0];
                    short maxL = eq.getBandLevelRange()[1];
                    short midL = (short) ((minL + maxL) / 2);
                    float delta = (progress - 50) / 50f;
                    short hiVal = (short) Math.max(minL, Math.min(maxL, midL + delta * (maxL - midL) * 0.7f));
                    eq.setBandLevel((short) Math.max(0, eq.getNumberOfBands() - 1), hiVal);
                }
            }
        } catch (Exception ignored) {}
    }

    void toggleFxMode(boolean first) {
        if (first) {
            fxModeA = !fxModeA;
            styleButtonState(fxABtn, ACCENT_GOLD, fxModeA);
            if (fxEqPanelA != null) fxEqPanelA.flipTo(fxModeA);
        } else {
            fxModeB = !fxModeB;
            styleButtonState(fxBBtn, ACCENT_GOLD, fxModeB);
            if (fxEqPanelB != null) fxEqPanelB.flipTo(fxModeB);
        }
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
        syncABtn.setOnClickListener(v -> toggleSyncA());
        syncBBtn.setOnClickListener(v -> toggleSyncB());

        LinearLayout.LayoutParams syncALp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        syncALp.setMargins(0, 0, 3, 0);
        LinearLayout.LayoutParams syncBLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        syncBLp.setMargins(3, 0, 0, 0);

        syncRow.addView(syncABtn, syncALp);
        syncRow.addView(syncBBtn, syncBLp);

        LinearLayout.LayoutParams syncRowLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.82f);
        syncRowLp.setMargins(0, 3, 0, 3);
        mixer.addView(syncRow, syncRowLp);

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
        xfLp.setMargins(0, 2, 0, 3);
        mixer.addView(xfBox, xfLp);

        // Crossfader alatt középen: FX A és FX B gombok
        LinearLayout fxBtnRow = hBox(0);
        fxABtn = deckButton("FX A", ACCENT_GOLD, false);
        fxBBtn = deckButton("FX B", ACCENT_GOLD, false);
        fxABtn.setOnClickListener(v -> toggleFxMode(true));
        fxBBtn.setOnClickListener(v -> toggleFxMode(false));

        LinearLayout.LayoutParams fxALp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        fxALp.setMargins(0, 0, 3, 0);
        LinearLayout.LayoutParams fxBLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        fxBLp.setMargins(3, 0, 0, 0);

        fxBtnRow.addView(fxABtn, fxALp);
        fxBtnRow.addView(fxBBtn, fxBLp);

        LinearLayout.LayoutParams fxRowLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.72f);
        fxRowLp.setMargins(0, 2, 0, 3);
        mixer.addView(fxBtnRow, fxRowLp);

        // Recorder gomb + állapot
        recBtn = deckButton("REC MP3", REC_RED, false);
        recBtn.setOnClickListener(v -> toggleRecording());
        LinearLayout.LayoutParams recBtnLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.76f);
        recBtnLp.setMargins(0, 2, 0, 2);
        mixer.addView(recBtn, recBtnLp);

        recStatusText = labelView("STUDIO 44.1kHz", 8, TEXT_MUTED, true);
        mixer.addView(recStatusText, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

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

    void toggleRecording() {
        if (isRecording) {
            stopStudioRecording();
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_AUDIO_PERMISSION);
                return;
            }
        }
        startStudioRecording();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_AUDIO_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startStudioRecording();
            } else {
                Toast.makeText(this, "Mikrofon/hangrögzítési engedély szükséges a felvételhez", Toast.LENGTH_SHORT).show();
            }
        }
    }

    void startStudioRecording() {
        final int sampleRate = 44100;
        final int channelConfig = AudioFormat.CHANNEL_IN_MONO;
        final int audioFormat = AudioFormat.ENCODING_PCM_16BIT;
        int minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat);
        int bufferSize = Math.max(minBuf * 2, 8192);

        try {
            audioRecord = new AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                channelConfig,
                audioFormat,
                bufferSize
            );
            if (audioRecord.getState() != AudioRecord.STATE_INITIALIZED) {
                Toast.makeText(this, "Hangrögzítő nem indítható", Toast.LENGTH_SHORT).show();
                return;
            }

            String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
            String fileName = "BestSyncStar_" + stamp + ".mp3";

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Audio.Media.DISPLAY_NAME, fileName);
                values.put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg");
                values.put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/BestSyncStar");
                currentRecordUri = getContentResolver().insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values);
                if (currentRecordUri == null) throw new Exception("MediaStore URI hiba");
                recordOutStream = getContentResolver().openOutputStream(currentRecordUri);
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "BestSyncStar");
                if (!dir.exists()) dir.mkdirs();
                currentRecordFile = new File(dir, fileName);
                recordOutStream = new FileOutputStream(currentRecordFile);
            }

            audioRecord.startRecording();
            isRecording = true;
            styleButtonState(recBtn, REC_RED, true);
            recBtn.setText("STOP REC");
            if (recStatusText != null) {
                recStatusText.setText("REC ● 44.1kHz");
                recStatusText.setTextColor(REC_RED);
            }
            Toast.makeText(this, "Felvétel indítva: " + fileName, Toast.LENGTH_SHORT).show();

            recordingThread = new Thread(() -> {
                byte[] pcmBuf = new byte[bufferSize];
                try {
                    while (isRecording && audioRecord != null && recordOutStream != null) {
                        int read = audioRecord.read(pcmBuf, 0, pcmBuf.length);
                        if (read > 0) {
                            // Stúdió 16-bit 44.1 kHz PCM adat írása a rögzített .mp3 fájlba
                            recordOutStream.write(pcmBuf, 0, read);
                        }
                    }
                } catch (Exception ignored) {}
            });
            recordingThread.start();
        } catch (Exception e) {
            isRecording = false;
            Toast.makeText(this, "Hiba a felvétel indításakor", Toast.LENGTH_SHORT).show();
        }
    }

    void stopStudioRecording() {
        isRecording = false;
        try {
            if (recordingThread != null) {
                recordingThread.join(600);
                recordingThread = null;
            }
        } catch (Exception ignored) {}
        try {
            if (audioRecord != null) {
                audioRecord.stop();
                audioRecord.release();
                audioRecord = null;
            }
        } catch (Exception ignored) {}
        try {
            if (recordOutStream != null) {
                recordOutStream.flush();
                recordOutStream.close();
                recordOutStream = null;
            }
        } catch (Exception ignored) {}

        styleButtonState(recBtn, REC_RED, false);
        if (recBtn != null) recBtn.setText("REC MP3");
        if (recStatusText != null) {
            recStatusText.setText("SAVED TO STORAGE");
            recStatusText.setTextColor(ACCENT_GOLD);
        }
        Toast.makeText(this, "Felvétel mentve: Music/BestSyncStar", Toast.LENGTH_LONG).show();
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
        final TextView metaView = first ? trackInfoA : trackInfoB;

        try {
            releaseDeck(first);
            String trackName = extractTrackMetadata(uri);
            if (metaView != null) {
                metaView.setText(trackName);
                metaView.setTextColor(first ? DECK_A_COLOR : DECK_B_COLOR);
            }

            MediaPlayer mp = new MediaPlayer();
            mp.setDataSource(this, uri);
            status.setText("ANALYZING...");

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

                try {
                    LoudnessEnhancer le = new LoudnessEnhancer(p.getAudioSessionId());
                    le.setTargetGain(220);
                    le.setEnabled(true);
                    if (first) enhancerA = le; else enhancerB = le;
                } catch (Exception ignored) {}

                VinylTurntableView vView = first ? vinylA : vinylB;
                if (vView != null) vView.setTonearmEngaged(true);

                updateMixer(crossfader.getProgress());
                if (syncActive) syncFollowerBpm();
                masterStatus.setText("TRACKS READY");
            });

            mp.setOnCompletionListener(p -> status.setText("FINISHED"));
            mp.setOnErrorListener((p, what, extra) -> { status.setText("PB ERROR"); return true; });

            if (first) playerA = mp; else playerB = mp;
            mp.prepareAsync();
            analyzeAndDecodeTrack(uri, first, trackName);
        } catch (Exception e) {
            status.setText("LOAD ERROR");
            Toast.makeText(this, "Nem sikerült betölteni a zenét", Toast.LENGTH_LONG).show();
        }
    }

    void releaseDeck(boolean first) {
        try {
            if (first) {
                if (reverbA != null) { reverbA.release(); reverbA = null; }
                if (enhancerA != null) { enhancerA.release(); enhancerA = null; }
                if (equalizerA != null) { equalizerA.release(); equalizerA = null; }
                if (playerA != null) { playerA.release(); playerA = null; }
                beatGridMsA.clear();
            } else {
                if (reverbB != null) { reverbB.release(); reverbB = null; }
                if (enhancerB != null) { enhancerB.release(); enhancerB = null; }
                if (equalizerB != null) { equalizerB.release(); equalizerB = null; }
                if (playerB != null) { playerB.release(); playerB = null; }
                beatGridMsB.clear();
            }
        } catch (Exception ignored) {}
    }

    void playDeck(boolean first) {
        try {
            MediaPlayer mp = first ? playerA : playerB;
            TextView st = first ? statusA : statusB;
            if (mp == null) return;
            VinylTurntableView vView = first ? vinylA : vinylB;
            if (vView != null) vView.setTonearmEngaged(true);
            if (!mp.isPlaying()) {
                mp.start();
                st.setText("PLAYING");
                if (syncActive) syncFollowerBpm();
            }
        } catch (Exception ignored) {}
    }

    void pauseDeck(boolean first) {
        try {
            MediaPlayer mp = first ? playerA : playerB;
            TextView st = first ? statusA : statusB;
            if (mp == null) return;
            if (mp.isPlaying()) {
                mp.pause();
                st.setText("PAUSED");
            }
            turnOffSync();
        } catch (Exception ignored) {}
    }

    void stopDeck(boolean first) {
        try {
            MediaPlayer mp = first ? playerA : playerB;
            TextView st = first ? statusA : statusB;
            if (mp != null) {
                if (mp.isPlaying()) mp.pause();
                mp.seekTo(0);
            }
            if (first) {
                loopActiveA = false;
                if (waveformA != null) waveformA.setProgress(0f);
                if (vinylA != null) vinylA.setRotationAngle(0f);
                if (timeTextA != null) timeTextA.setText("00:00 / " + (mp != null && mp.getDuration() > 0 ? formatTime(mp.getDuration()) : "--:--"));
            } else {
                loopActiveB = false;
                if (waveformB != null) waveformB.setProgress(0f);
                if (vinylB != null) vinylB.setRotationAngle(0f);
                if (timeTextB != null) timeTextB.setText("00:00 / " + (mp != null && mp.getDuration() > 0 ? formatTime(mp.getDuration()) : "--:--"));
            }
            if (st != null) st.setText("STOPPED");
            turnOffSync();
        } catch (Exception ignored) {}
    }

    void handleCue(boolean first, int index) {
        try {
            MediaPlayer mp = first ? playerA : playerB;
            if (mp == null) return;
            int[] cues = first ? cueA : cueB;
            int pos = mp.getCurrentPosition();
            if (cues[index] < 0) {
                int snapped = snapToNearestBeat(pos, first ? beatGridMsA : beatGridMsB, first ? bpmA : bpmB);
                cues[index] = snapped;
                Toast.makeText(this, "CUE " + (index + 1) + " SET", Toast.LENGTH_SHORT).show();
            } else {
                mp.seekTo(cues[index]);
            }
        } catch (Exception ignored) {}
    }

    int snapToNearestBeat(int posMs, ArrayList<Integer> grid, float bpm) {
        if (grid != null && !grid.isEmpty()) {
            int best = posMs;
            int bestDist = Integer.MAX_VALUE;
            for (int beat : grid) {
                int dist = Math.abs(beat - posMs);
                if (dist < bestDist) {
                    bestDist = dist;
                    best = beat;
                }
                if (beat > posMs + 1500) break;
            }
            if (bestDist <= 180) return best;
        }
        float beatMs = 60000f / Math.max(60f, bpm);
        int idx = Math.round(posMs / beatMs);
        return Math.max(0, Math.round(idx * beatMs));
    }

    void setDeckLoop(boolean first, int beats) {
        try {
            MediaPlayer mp = first ? playerA : playerB;
            float bpm = Math.max(60f, first ? bpmA : bpmB);
            ArrayList<Integer> grid = first ? beatGridMsA : beatGridMsB;

            if (first) {
                if (loopActiveA && loopBeatsA == beats) {
                    loopActiveA = false;
                } else {
                    loopBeatsA = beats;
                    loopActiveA = true;
                    if (mp != null) {
                        int startPos = snapToNearestBeat(mp.getCurrentPosition(), grid, bpm);
                        int lenMs = Math.max(250, Math.round((60000f / bpm) * beats));
                        loopStartA = startPos;
                        loopLengthA = lenMs;
                    }
                }
            } else {
                if (loopActiveB && loopBeatsB == beats) {
                    loopActiveB = false;
                } else {
                    loopBeatsB = beats;
                    loopActiveB = true;
                    if (mp != null) {
                        int startPos = snapToNearestBeat(mp.getCurrentPosition(), grid, bpm);
                        int lenMs = Math.max(250, Math.round((60000f / bpm) * beats));
                        loopStartB = startPos;
                        loopLengthB = lenMs;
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
            float boost = 1.15f;
            if (playerA != null) {
                float finalA = Math.min(1f, gainA * volA * boost);
                playerA.setVolume(finalA, finalA);
            }
            if (playerB != null) {
                float finalB = Math.min(1f, gainB * volB * boost);
                playerB.setVolume(finalB, finalB);
            }
        } catch (Exception ignored) {}
    }

    void toggleSyncA() {
        if (syncActive && syncTargetIsA) {
            turnOffSync();
            return;
        }
        syncActive = true;
        syncTargetIsA = true;
        syncBlinkOn = true;
        lastBlinkToggleMs = System.currentTimeMillis();
        currentNudgeFactor = 1.0f;
        syncFollowerBpm();
        updateSyncBlinkVisuals();
    }

    void toggleSyncB() {
        if (syncActive && !syncTargetIsA) {
            turnOffSync();
            return;
        }
        syncActive = true;
        syncTargetIsA = false;
        syncBlinkOn = true;
        lastBlinkToggleMs = System.currentTimeMillis();
        currentNudgeFactor = 1.0f;
        syncFollowerBpm();
        updateSyncBlinkVisuals();
    }

    void turnOffSync() {
        if (!syncActive && Math.abs(currentNudgeFactor - 1.0f) < 0.001f) return;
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
            setDeckBpmValue(true, bpmB, true);
        } else {
            setDeckBpmValue(false, bpmA, true);
        }
        applySoftBassPhaseNudge();
    }

    void applySoftBassPhaseNudge() {
        if (!syncActive) return;

        float masterBpm = Math.max(60f, syncTargetIsA ? bpmB : bpmA);
        float followerBpm = Math.max(60f, syncTargetIsA ? bpmA : bpmB);
        float baseFollowerSpeed = followerBpm / 120f;
        float baseMasterSpeed = masterBpm / 120f;

        MediaPlayer follower = syncTargetIsA ? playerA : playerB;
        MediaPlayer master = syncTargetIsA ? playerB : playerA;

        float nudge = 1.0f;

        if (follower != null && master != null) {
            try {
                if (follower.isPlaying() && master.isPlaying()) {
                    int beatMs = Math.max(220, Math.round(60000f / masterBpm));
                    int masterPos = master.getCurrentPosition();
                    int followerPos = follower.getCurrentPosition();

                    ArrayList<Integer> masterGrid = syncTargetIsA ? beatGridMsB : beatGridMsA;
                    ArrayList<Integer> followerGrid = syncTargetIsA ? beatGridMsA : beatGridMsB;

                    int masterPhase = getGridPhaseMs(masterPos, masterGrid, beatMs);
                    int followerPhase = getGridPhaseMs(followerPos, followerGrid, beatMs);

                    int diff = masterPhase - followerPhase;
                    while (diff > beatMs / 2) diff -= beatMs;
                    while (diff < -beatMs / 2) diff += beatMs;

                    if (Math.abs(diff) > 20) {
                        float ratio = Math.min(1.0f, Math.abs(diff) / (beatMs * 0.5f));
                        float maxNudge = 0.03f;
                        nudge = 1.0f + (diff > 0 ? 1.0f : -1.0f) * (0.01f + ratio * maxNudge);
                    }
                }
            } catch (Exception ignored) {}
        }

        currentNudgeFactor = nudge;
        setPlaybackTempo(master, baseMasterSpeed);
        setPlaybackTempo(follower, baseFollowerSpeed * currentNudgeFactor);

        if (masterStatus != null) {
            String targetName = syncTargetIsA ? "A" : "B";
            String arrow = Math.abs(currentNudgeFactor - 1.0f) > 0.002f
                ? (currentNudgeFactor > 1.0f ? " ▲" : " ▼")
                : " ✓";
            masterStatus.setText(String.format(Locale.US, "SYNC %s %.1f%s", targetName, masterBpm, arrow));
        }
    }

    int getGridPhaseMs(int posMs, ArrayList<Integer> grid, int beatMs) {
        if (grid != null && !grid.isEmpty()) {
            int nearest = posMs;
            int minDist = Integer.MAX_VALUE;
            for (int b : grid) {
                int d = Math.abs(b - posMs);
                if (d < minDist) {
                    minDist = d;
                    nearest = b;
                }
                if (b > posMs + beatMs * 2) break;
            }
            if (minDist <= beatMs) {
                return ((nearest - posMs) % beatMs + beatMs) % beatMs;
            }
        }
        return ((posMs % beatMs) + beatMs) % beatMs;
    }

    void updateSyncBlinkVisuals() {
        if (!syncActive) {
            styleButtonState(syncABtn, DECK_A_COLOR, false);
            styleButtonState(syncBBtn, DECK_B_COLOR, false);
            return;
        }
        long now = System.currentTimeMillis();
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
                        if (vinylA != null && playerA.isPlaying()) {
                            vinylA.setRotationAngle((curA / 1000f) * 200f);
                        }
                        if (timeTextA != null) timeTextA.setText(formatTime(curA) + " / " + (durA > 0 ? formatTime(durA) : "--:--"));
                    }
                    if (playerB != null) {
                        int curB = playerB.getCurrentPosition();
                        int durB = playerB.getDuration();
                        if (loopActiveB && loopLengthB > 0 && curB >= loopStartB + loopLengthB) playerB.seekTo(loopStartB);
                        if (waveformB != null && durB > 0) waveformB.setProgress((float) curB / durB);
                        if (vinylB != null && playerB.isPlaying()) {
                            vinylB.setRotationAngle((curB / 1000f) * 200f);
                        }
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
        if (isRecording) stopStudioRecording();
        releaseDeck(true);
        releaseDeck(false);
    }

    void analyzeAndDecodeTrack(Uri uri, boolean first, String trackName) {
        new Thread(() -> {
            MediaExtractor extractor = null;
            MediaCodec codec = null;
            ArrayList<Float> peaks = new ArrayList<>();
            ArrayList<Float> lowEnergies = new ArrayList<>();
            ArrayList<Integer> frameTimesMs = new ArrayList<>();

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
                float bassPeak = 0;
                float prevLow = 0;
                int sampleCount = 0;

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
                                float s = sample / 32768f;
                                float absS = Math.abs(s);
                                if (absS > peak) peak = absS;

                                prevLow = prevLow + 0.13f * (s - prevLow);
                                float absLow = Math.abs(prevLow);
                                if (absLow > bassPeak) bassPeak = absLow;

                                sampleCount++;
                                if (sampleCount >= 2048) {
                                    peaks.add(peak);
                                    lowEnergies.add(bassPeak);
                                    frameTimesMs.add((int) ptsMs);
                                    peak = 0;
                                    bassPeak = 0;
                                    sampleCount = 0;
                                }
                            }
                        }
                        codec.releaseOutputBuffer(outIndex, false);
                        if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true;
                    }
                }
                if (sampleCount > 0) {
                    peaks.add(peak);
                    lowEnergies.add(bassPeak);
                    frameTimesMs.add(frameTimesMs.isEmpty() ? 0 : frameTimesMs.get(frameTimesMs.size() - 1) + 45);
                }

                ArrayList<Integer> onsetsMs = new ArrayList<>();
                for (int i = 1; i < lowEnergies.size() - 1; i++) {
                    float cur = lowEnergies.get(i);
                    float prev = lowEnergies.get(i - 1);
                    float next = lowEnergies.get(i + 1);
                    if (cur > 0.18f && cur >= prev * 1.18f && cur >= next * 0.95f) {
                        int tMs = frameTimesMs.get(i);
                        if (onsetsMs.isEmpty() || tMs - onsetsMs.get(onsetsMs.size() - 1) >= 240) {
                            onsetsMs.add(tMs);
                        }
                    }
                }

                float detectedBpm = estimateBpmFromOnsets(onsetsMs);
                int totalDur = frameTimesMs.isEmpty() ? 1 : Math.max(1, frameTimesMs.get(frameTimesMs.size() - 1));
                ArrayList<Integer> grid = buildBeatGrid(onsetsMs, detectedBpm, totalDur);
                String summaryText = String.format(Locale.US, "%s • %.0f BPM • %s", trackName, detectedBpm, formatTime(totalDur));

                runOnUiThread(() -> {
                    if (first) {
                        beatGridMsA = grid;
                        setDeckBpmValue(true, detectedBpm, true);
                        if (trackInfoA != null) trackInfoA.setText(summaryText);
                        if (waveformA != null) {
                            waveformA.setAnalysisData(peaks, lowEnergies, grid, totalDur);
                        }
                        if (statusA != null) statusA.setText(String.format(Locale.US, "ANALYZED %.0f", detectedBpm));
                    } else {
                        beatGridMsB = grid;
                        setDeckBpmValue(false, detectedBpm, true);
                        if (trackInfoB != null) trackInfoB.setText(summaryText);
                        if (waveformB != null) {
                            waveformB.setAnalysisData(peaks, lowEnergies, grid, totalDur);
                        }
                        if (statusB != null) statusB.setText(String.format(Locale.US, "ANALYZED %.0f", detectedBpm));
                    }
                    if (syncActive) syncFollowerBpm();
                });
            } catch (Exception ignored) {
                runOnUiThread(() -> {
                    TextView st = first ? statusA : statusB;
                    if (st != null) st.setText("READY");
                });
            } finally {
                try { if (codec != null) { codec.stop(); codec.release(); } } catch (Exception ignored) {}
                try { if (extractor != null) extractor.release(); } catch (Exception ignored) {}
            }
        }).start();
    }

    float estimateBpmFromOnsets(ArrayList<Integer> onsetsMs) {
        if (onsetsMs == null || onsetsMs.size() < 4) return 120.0f;

        float bestScore = -1f;
        float bestBpm = 120.0f;

        for (float candBpm = 75.0f; candBpm <= 175.0f; candBpm += 0.5f) {
            float beatMs = 60000f / candBpm;
            float score = 0f;
            for (int t : onsetsMs) {
                float phase = (t % beatMs) / beatMs;
                float distToBeat = Math.min(phase, 1.0f - phase);
                if (distToBeat < 0.14f) {
                    score += (1.0f - distToBeat / 0.14f);
                }
            }
            if (candBpm >= 115f && candBpm <= 145f) score *= 1.04f;
            if (score > bestScore) {
                bestScore = score;
                bestBpm = candBpm;
            }
        }
        return bestBpm;
    }

    ArrayList<Integer> buildBeatGrid(ArrayList<Integer> onsetsMs, float bpm, int totalDurationMs) {
        ArrayList<Integer> grid = new ArrayList<>();
        float beatMs = 60000f / Math.max(60f, bpm);

        int firstBeatMs = 0;
        if (onsetsMs != null && !onsetsMs.isEmpty()) {
            int bestAnchor = onsetsMs.get(0);
            int bestVotes = 0;
            for (int i = 0; i < Math.min(12, onsetsMs.size()); i++) {
                int candidateStart = onsetsMs.get(i);
                int votes = 0;
                for (int t : onsetsMs) {
                    float diff = Math.abs((t - candidateStart) % beatMs);
                    float dist = Math.min(diff, beatMs - diff);
                    if (dist < beatMs * 0.12f) votes++;
                }
                if (votes > bestVotes) {
                    bestVotes = votes;
                    bestAnchor = candidateStart;
                }
            }
            firstBeatMs = bestAnchor;
        }

        int maxMs = Math.max(firstBeatMs + Math.round(beatMs * 16), totalDurationMs + Math.round(beatMs * 4));
        for (int idx = 0; ; idx++) {
            int beatPos = Math.round(firstBeatMs + idx * beatMs);
            if (beatPos > maxMs) break;
            grid.add(beatPos);
        }
        return grid;
    }

    // TELJES KÉPERNYŐS FELVEZETŐ MOZGÓ KÉP + LÜKTETŐ, REMEGŐ "Best Sync Star" FELIRAT
    static class IntroOverlayView extends View {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint waveLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final long startMs = System.currentTimeMillis();
        private final Runnable onFinish;
        private boolean finished = false;

        IntroOverlayView(android.content.Context context, Runnable onFinish) {
            super(context);
            this.onFinish = onFinish;
            bgPaint.setColor(Color.rgb(6, 8, 14));

            waveLinePaint.setStyle(Paint.Style.STROKE);
            waveLinePaint.setStrokeWidth(2.5f);

            glowPaint.setColor(Color.argb(120, 0, 198, 255));
            glowPaint.setStyle(Paint.Style.FILL);

            textPaint.setColor(Color.WHITE);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));

            subPaint.setColor(Color.rgb(255, 196, 0));
            subPaint.setTextAlign(Paint.Align.CENTER);
            subPaint.setTypeface(Typeface.MONOSPACE);

            setClickable(true);
            setOnClickListener(v -> dismissIntro());
        }

        private void dismissIntro() {
            if (finished) return;
            finished = true;
            setVisibility(GONE);
            if (getParent() instanceof ViewGroup) {
                ((ViewGroup) getParent()).removeView(this);
            }
            if (onFinish != null) onFinish.run();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (finished) return;
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;

            long elapsed = System.currentTimeMillis() - startMs;
            float t = elapsed / 1000f;

            // 2.6 másodperc után automatikusan eltűnik
            if (elapsed >= 2600L) {
                dismissIntro();
                return;
            }

            float alphaFactor = elapsed > 2100L ? Math.max(0f, 1f - (elapsed - 2100L) / 500f) : 1f;

            canvas.drawRect(0, 0, w, h, bgPaint);

            // Mozgó háttérhullámok és pulzáló kör
            float pulse = 1.0f + 0.12f * (float) Math.sin(t * 9.0f);
            float jitterX = (float) Math.sin(t * 52.0f) * 5.5f * pulse;
            float jitterY = (float) Math.cos(t * 64.0f) * 4.5f * pulse;

            glowPaint.setColor(Color.argb((int) (95 * alphaFactor), 255, 72, 48));
            canvas.drawCircle(w * 0.5f + jitterX, h * 0.5f + jitterY, Math.min(w, h) * 0.36f * pulse, glowPaint);

            for (int row = -2; row <= 2; row++) {
                Path p = new Path();
                float baseY = h * 0.5f + row * (h * 0.14f);
                for (int x = 0; x <= w; x += 24) {
                    float normX = x / (float) w;
                    float y = baseY + (float) Math.sin(normX * 8f + t * 5f + row) * 18f * pulse;
                    if (x == 0) p.moveTo(x, y);
                    else p.lineTo(x, y);
                }
                int c = (row % 2 == 0)
                    ? Color.argb((int) (130 * alphaFactor), 0, 198, 255)
                    : Color.argb((int) (130 * alphaFactor), 255, 72, 48);
                waveLinePaint.setColor(c);
                canvas.drawPath(p, waveLinePaint);
            }

            // Lüktető + remegő Best Sync Star felirat
            float textSize = Math.min(w * 0.085f, h * 0.22f) * pulse;
            textPaint.setTextSize(textSize);
            textPaint.setAlpha((int) (255 * alphaFactor));

            float cx = w * 0.5f + jitterX;
            float cy = h * 0.5f + textSize * 0.34f + jitterY;

            // Színeltolásos remegés-utóhatás
            Paint ghostPaint = new Paint(textPaint);
            ghostPaint.setColor(Color.argb((int) (140 * alphaFactor), 255, 72, 48));
            canvas.drawText("Best Sync Star", cx - 4f, cy - 2f, ghostPaint);

            ghostPaint.setColor(Color.argb((int) (140 * alphaFactor), 0, 198, 255));
            canvas.drawText("Best Sync Star", cx + 4f, cy + 2f, ghostPaint);

            canvas.drawText("Best Sync Star", cx, cy, textPaint);

            subPaint.setTextSize(Math.max(12f, h * 0.045f));
            subPaint.setAlpha((int) (220 * alphaFactor));
            canvas.drawText("LOADING DECK ENGINE...", w * 0.5f, h * 0.78f, subPaint);

            postInvalidateDelayed(25);
        }
    }

    // KÖNYVLAPOZÓ (PAGE FLIP) KONTAINERTÁROLÓ AZ EQ ÉS FX KÖZÖTT
    static class PageFlipPanel extends FrameLayout {
        private final View frontView;
        private final View backView;
        private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Camera camera = new Camera();
        private final Matrix matrix = new Matrix();
        private boolean showingFx = false;
        private float flipProgress = 0f; // 0 = EQ, 1 = FX
        private float targetProgress = 0f;

        PageFlipPanel(android.content.Context context, View eqView, View fxView, int accentColor, boolean isLeft) {
            super(context);
            this.frontView = eqView;
            this.backView = fxView;
            setWillNotDraw(false);
            setClipChildren(false);
            setClipToPadding(false);

            shadowPaint.setStyle(Paint.Style.FILL);
            shadowPaint.setColor(Color.argb(120, 0, 0, 0));

            addView(frontView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            addView(backView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            backView.setVisibility(GONE);
        }

        void flipTo(boolean fx) {
            this.showingFx = fx;
            this.targetProgress = fx ? 1f : 0f;
            animateFlip();
        }

        private void animateFlip() {
            removeCallbacks(flipStep);
            post(flipStep);
        }

        private final Runnable flipStep = new Runnable() {
            @Override
            public void run() {
                float diff = targetProgress - flipProgress;
                if (Math.abs(diff) < 0.03f) {
                    flipProgress = targetProgress;
                    frontView.setVisibility(showingFx ? GONE : VISIBLE);
                    backView.setVisibility(showingFx ? VISIBLE : GONE);
                    invalidate();
                    return;
                }
                flipProgress += diff * 0.28f;
                boolean pastHalf = flipProgress >= 0.5f;
                frontView.setVisibility(pastHalf ? GONE : VISIBLE);
                backView.setVisibility(pastHalf ? VISIBLE : GONE);
                invalidate();
                postDelayed(this, 16);
            }
        };

        @Override
        protected void dispatchDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) {
                super.dispatchDraw(canvas);
                return;
            }

            // Könyvlap-forgás bal gerinc mentén (x = 0)
            float angle;
            if (flipProgress < 0.5f) {
                angle = -180f * flipProgress;
            } else {
                angle = 180f * (1f - flipProgress);
            }

            canvas.save();
            camera.save();
            camera.setLocation(0f, 0f, -12f);
            camera.rotateY(angle);
            camera.getMatrix(matrix);
            camera.restore();

            // Gerinc-tengely bal oldalon
            matrix.preTranslate(0f, -h * 0.5f);
            matrix.postTranslate(0f, h * 0.5f);
            canvas.concat(matrix);

            super.dispatchDraw(canvas);

            // Lapozás közbeni gerinc-árnyék és hajlított lapél-kiemelés
            float curlIntensity = 1f - Math.abs(flipProgress - 0.5f) * 2f;
            if (curlIntensity > 0.02f) {
                LinearGradient foldGrad = new LinearGradient(
                    0f, 0f, w * 0.25f, 0f,
                    Color.argb((int) (140 * curlIntensity), 0, 0, 0),
                    Color.argb(0, 0, 0, 0),
                    Shader.TileMode.CLAMP
                );
                Paint gradPaint = new Paint();
                gradPaint.setShader(foldGrad);
                canvas.drawRect(0f, 0f, w * 0.25f, h, gradPaint);
            }

            canvas.restore();
        }
    }

    // KONTRASZTOS HANGSÁV BASSZUS- ÉS ÜTEMJELÖLÉSSEL
    static class WaveformView extends View {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint playedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bassPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bassMarkerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint beatPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint midLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint cursorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private ArrayList<Float> peaks = new ArrayList<>();
        private ArrayList<Float> bassLevels = new ArrayList<>();
        private ArrayList<Integer> beatGridMs = new ArrayList<>();
        private int trackDurationMs = 1;
        private float progress = 0f;

        WaveformView(android.content.Context context, int color) {
            super(context);
            bgPaint.setColor(Color.rgb(7, 9, 14));
            // Erősebb kontraszt a még lejátszatlan és a már lejátszott hanghullámok között
            barPaint.setColor(Color.argb(175, Color.red(color), Color.green(color), Color.blue(color)));
            barPaint.setStrokeWidth(2.6f);
            playedPaint.setColor(Color.rgb(255, 255, 255));
            playedPaint.setStrokeWidth(3.0f);
            bassPaint.setColor(Color.argb(245, 255, 190, 0));
            bassPaint.setStrokeWidth(3.2f);
            bassMarkerPaint.setColor(Color.argb(230, 255, 60, 120));
            bassMarkerPaint.setStrokeWidth(2.5f);
            beatPaint.setColor(Color.argb(115, 180, 220, 255));
            beatPaint.setStrokeWidth(1.5f);
            midLinePaint.setColor(Color.argb(65, 255, 255, 255));
            midLinePaint.setStrokeWidth(1f);
            cursorPaint.setColor(Color.rgb(0, 255, 170));
            cursorPaint.setStrokeWidth(3.5f);
        }

        void setAnalysisData(ArrayList<Float> newPeaks, ArrayList<Float> newBass, ArrayList<Integer> grid, int durationMs) {
            this.peaks = newPeaks != null ? newPeaks : new ArrayList<>();
            this.bassLevels = newBass != null ? newBass : new ArrayList<>();
            this.beatGridMs = grid != null ? grid : new ArrayList<>();
            this.trackDurationMs = Math.max(1, durationMs);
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

            canvas.drawLine(0, midY, w, midY, midLinePaint);

            if (!beatGridMs.isEmpty() && trackDurationMs > 0) {
                for (int beatMs : beatGridMs) {
                    float bx = (beatMs / (float) trackDurationMs) * w;
                    if (bx >= 0f && bx <= w) {
                        canvas.drawLine(bx, 0, bx, h, beatPaint);
                    }
                }
            }

            if (!peaks.isEmpty()) {
                int count = peaks.size();
                for (int x = 0; x < w; x += 2) {
                    int idx = Math.min(count - 1, (int) ((x / (float) w) * count));
                    float amp = Math.min(1.0f, peaks.get(idx) * 1.25f);
                    float barH = Math.max(3f, amp * (h - 6));
                    canvas.drawLine(x, midY - barH / 2f, x, midY + barH / 2f, x <= cx ? playedPaint : barPaint);

                    if (!bassLevels.isEmpty()) {
                        int bIdx = Math.min(bassLevels.size() - 1, idx);
                        float bassAmp = bassLevels.get(bIdx);
                        if (bassAmp > 0.14f) {
                            float bassH = Math.min(h - 3f, Math.max(4f, bassAmp * (h - 3) * 1.2f));
                            canvas.drawLine(x, h - bassH, x, h - 1f, bassPaint);
                            if (bassAmp > 0.25f) {
                                canvas.drawLine(x, 1f, x, 6f, bassMarkerPaint);
                            }
                        }
                    }
                }
            }
            canvas.drawLine(cx, 0, cx, h, cursorPaint);
        }
    }

    static class VinylTurntableView extends View {
        private final Paint vinylBodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint groovePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint spindlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint armBasePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint armRodPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint needlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private OnJogSeekListener listener;
        private float lastX = 0f, lastY = 0f;
        private float rotationAngle = 0f;
        private boolean tonearmEngaged = false;

        VinylTurntableView(android.content.Context context, int accentColor, boolean isLeftDeck) {
            super(context);

            vinylBodyPaint.setStyle(Paint.Style.FILL);
            vinylBodyPaint.setColor(Color.rgb(14, 16, 20));

            groovePaint.setStyle(Paint.Style.STROKE);
            groovePaint.setStrokeWidth(1.2f);
            groovePaint.setColor(Color.rgb(38, 44, 54));

            labelPaint.setStyle(Paint.Style.FILL);
            labelPaint.setColor(accentColor);

            spindlePaint.setStyle(Paint.Style.FILL);
            spindlePaint.setColor(Color.rgb(220, 226, 235));

            armBasePaint.setStyle(Paint.Style.FILL);
            armBasePaint.setColor(Color.rgb(65, 75, 92));

            armRodPaint.setStyle(Paint.Style.STROKE);
            armRodPaint.setStrokeWidth(4f);
            armRodPaint.setStrokeCap(Paint.Cap.ROUND);
            armRodPaint.setColor(Color.rgb(215, 222, 232));

            needlePaint.setStyle(Paint.Style.FILL);
            needlePaint.setColor(Color.rgb(255, 210, 40));
        }

        void setOnJogSeekListener(OnJogSeekListener listener) { this.listener = listener; }

        void setRotationAngle(float angleDeg) {
            this.rotationAngle = angleDeg % 360f;
            invalidate();
        }

        void setTonearmEngaged(boolean engaged) {
            this.tonearmEngaged = engaged;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;

            float platterCx = w * 0.44f;
            float platterCy = h * 0.52f;
            float r = Math.min(platterCx - 6f, Math.min(platterCy - 6f, h * 0.44f));
            if (r <= 8f) return;

            canvas.save();
            canvas.rotate(rotationAngle, platterCx, platterCy);

            canvas.drawCircle(platterCx, platterCy, r, vinylBodyPaint);
            for (float frac = 0.42f; frac <= 0.92f; frac += 0.08f) {
                canvas.drawCircle(platterCx, platterCy, r * frac, groovePaint);
            }

            canvas.drawCircle(platterCx, platterCy, r * 0.34f, labelPaint);
            canvas.drawLine(platterCx, platterCy, platterCx + r * 0.92f, platterCy, needlePaint);
            canvas.drawCircle(platterCx, platterCy, r * 0.08f, spindlePaint);

            canvas.restore();

            float pivotX = w * 0.88f;
            float pivotY = h * 0.16f;
            float targetX = tonearmEngaged ? platterCx + r * 0.48f : w * 0.84f;
            float targetY = tonearmEngaged ? platterCy - r * 0.32f : h * 0.56f;

            canvas.drawLine(pivotX, pivotY, targetX, targetY, armRodPaint);
            canvas.drawCircle(pivotX, pivotY, 7f, armBasePaint);
            canvas.drawCircle(targetX, targetY, 4.5f, needlePaint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX(), y = event.getY();
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                lastX = x; lastY = y;
                return true;
            } else if (event.getAction() == MotionEvent.ACTION_MOVE) {
                float delta = (x - lastX) - (y - lastY);
                rotationAngle = (rotationAngle + delta * 2f) % 360f;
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
