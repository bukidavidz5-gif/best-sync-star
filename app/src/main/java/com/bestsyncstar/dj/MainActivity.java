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
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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
    private static final int REQ_PLAYLIST_PICK = 301;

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
    FrameLayout rootOverlayHost;
    View menuOverlayView;

    Button syncABtn, syncBBtn, fxABtn, fxBBtn, recBtn, gearBtn;

    float bpmA = 120.0f, bpmB = 120.0f;
    boolean syncActive = false, syncTargetIsA = true, syncBlinkOn = true;
    long lastBlinkToggleMs = 0L;
    float currentNudgeFactor = 1.0f;

    boolean fxModeA = false, fxModeB = false;
    int echoMixA = 0, reverbMixA = 0, filterMixA = 50;
    int echoMixB = 0, reverbMixB = 0, filterMixB = 50;

    boolean isRecording = false;
    long recordStartMs = 0L;
    private AudioRecord audioRecord;
    private Thread recordingThread;
    private File currentRecordFile;
    private Uri currentRecordUri;
    private OutputStream recordOutStream;

    static class PlaylistItem {
        final Uri uri;
        final String title;
        PlaylistItem(Uri uri, String title) { this.uri = uri; this.title = title; }
    }

    final ArrayList<PlaylistItem> playlist = new ArrayList<>();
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

    String formatBpm(float bpm) { return String.format(Locale.US, "%.1f BPM", bpm); }

    void setDeckBpmValue(boolean first, float newBpm, boolean updateSlider) {
        float clamped = Math.max(60f, Math.min(180f, newBpm));
        if (first) {
            bpmA = clamped;
            if (bpmTextA != null) bpmTextA.setText(formatBpm(bpmA));
            if (updateSlider && bpmSeekA != null) bpmSeekA.setProgress(Math.max(0, Math.min(120, Math.round(bpmA) - 60)));
        } else {
            bpmB = clamped;
            if (bpmTextB != null) bpmTextB.setText(formatBpm(bpmB));
            if (updateSlider && bpmSeekB != null) bpmSeekB.setProgress(Math.max(0, Math.min(120, Math.round(bpmB) - 60)));
        }
    }

    String extractTrackMetadata(Uri uri) {
        MediaMetadataRetriever retriever = null;
        String artist = null, title = null;
        try {
            retriever = new MediaMetadataRetriever();
            retriever.setDataSource(this, uri);
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE);
        } catch (Exception ignored) {
        } finally {
            try { if (retriever != null) retriever.release(); } catch (Exception ignored) {}
        }
        String a = (artist != null && !artist.trim().isEmpty()) ? artist.trim() : "";
        String t = (title != null && !title.trim().isEmpty()) ? title.trim() : "";
        if (!a.isEmpty() && !t.isEmpty()) return a + " - " + t;
        if (!t.isEmpty()) return t;

        String raw = uri.getLastPathSegment();
        if (raw == null || raw.trim().isEmpty()) raw = uri.toString();
        int slash = Math.max(raw.lastIndexOf('/'), raw.lastIndexOf(':'));
        if (slash >= 0 && slash + 1 < raw.length()) raw = raw.substring(slash + 1);
        int dot = raw.lastIndexOf('.');
        if (dot > 0) raw = raw.substring(0, dot);
        raw = Uri.decode(raw).replace('_', ' ').trim();
        return raw.isEmpty() ? "LOADED TRACK" : raw;
    }

    void buildInterface() {
        FrameLayout mainContainer = new FrameLayout(this);
        mainContainer.setBackgroundColor(BG_DARK);
        rootOverlayHost = mainContainer;

        LinearLayout root = vBox(6);
        root.setBackgroundColor(BG_DARK);

        LinearLayout topBar = hBox(4);
        topBar.setBackground(cardDrawable(DECK_BG, BORDER_DIM, 10f, 1));
        timeTextA = labelView("00:00 / --:--", 11, DECK_A_COLOR, true);

        LinearLayout centerTop = hBox(2);
        centerTop.setGravity(Gravity.CENTER);
        TextView brand = labelView("BEST SYNC STAR", 11, TEXT_WHITE, true);
        gearBtn = new Button(this);
        gearBtn.setText("⚙");
        gearBtn.setTextSize(13f);
        gearBtn.setTextColor(ACCENT_GOLD);
        gearBtn.setPadding(8, 1, 8, 1);
        gearBtn.setMinWidth(0);
        gearBtn.setMinimumWidth(0);
        gearBtn.setMinHeight(0);
        gearBtn.setMinimumHeight(0);
        gearBtn.setBackground(cardDrawable(CARD_BG, ACCENT_GOLD, 8f, 1));
        gearBtn.setOnClickListener(v -> openMenuOverlay());

        LinearLayout.LayoutParams gearLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        gearLp.setMargins(8, 0, 0, 0);
        centerTop.addView(brand);
        centerTop.addView(gearBtn, gearLp);

        timeTextB = labelView("00:00 / --:--", 11, DECK_B_COLOR, true);
        topBar.addView(timeTextA, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        topBar.addView(centerTop, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.5f));
        topBar.addView(timeTextB, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(topBar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout waveSection = vBox(4);
        waveSection.setBackground(cardDrawable(Color.rgb(8, 11, 17), BORDER_DIM, 10f, 2));
        waveformA = new WaveformView(this, DECK_A_COLOR);
        waveformB = new WaveformView(this, DECK_B_COLOR);
        waveformA.setOnSeekListener(posMs -> seekDeck(true, posMs));
        waveformB.setOnSeekListener(posMs -> seekDeck(false, posMs));

        LinearLayout.LayoutParams waveParamsA = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        waveParamsA.setMargins(0, 0, 0, 4);
        waveSection.addView(waveformA, waveParamsA);
        waveSection.addView(waveformB, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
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

        mainContainer.addView(root, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        mainContainer.addView(new TornadoStopIntroView(this), new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(mainContainer);
    }

    void seekDeck(boolean first, int posMs) {
        try {
            MediaPlayer mp = first ? playerA : playerB;
            WaveformView wf = first ? waveformA : waveformB;
            if (mp != null) {
                mp.seekTo(posMs);
                int dur = mp.getDuration();
                if (dur > 0 && wf != null) wf.setProgress((float) posMs / dur);
            }
        } catch (Exception ignored) {}
    }

    void openMenuOverlay() {
        closeMenuOverlay();
        FrameLayout menuHost = new FrameLayout(this);
        menuHost.setClickable(true);
        menuHost.addView(new StopSignBackgroundView(this), new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout card = vBox(10);
        card.setBackground(cardDrawable(Color.argb(215, 11, 15, 23), ACCENT_GOLD, 14f, 2));

        LinearLayout topRow = hBox(2);
        TextView menuTitle = labelView("MENU & PLAYLIST", 13, ACCENT_GOLD, true);
        Button addTracksBtn = deckButton("+ ADD PLAYLIST", ACCENT_GOLD, true);
        addTracksBtn.setOnClickListener(v -> choosePlaylistTracks());
        Button closeBtn = deckButton("CLOSE", REC_RED, false);
        closeBtn.setOnClickListener(v -> closeMenuOverlay());

        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        addLp.setMargins(6, 0, 6, 0);
        topRow.addView(menuTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        topRow.addView(addTracksBtn, addLp);
        topRow.addView(closeBtn, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        card.addView(topRow);

        ScrollView scroll = new ScrollView(this);
        LinearLayout listContainer = vBox(4);

        if (playlist.isEmpty()) {
            listContainer.addView(labelView("PLAYLIST IS EMPTY — TAP '+ ADD PLAYLIST'", 10, TEXT_MUTED, true));
        } else {
            for (int i = 0; i < playlist.size(); i++) {
                final PlaylistItem item = playlist.get(i);
                LinearLayout row = hBox(4);
                row.setBackground(cardDrawable(Color.argb(225, 22, 29, 41), BORDER_DIM, 8f, 1));

                TextView nameView = labelView((i + 1) + ". " + item.title, 10, TEXT_WHITE, true);
                nameView.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                nameView.setEllipsize(TextUtils.TruncateAt.END);

                Button loadA = deckButton("TO A", DECK_A_COLOR, false);
                loadA.setOnClickListener(v -> { closeMenuOverlay(); loadTrackIntoDeck(item.uri, true, item.title); });
                Button loadB = deckButton("TO B", DECK_B_COLOR, false);
                loadB.setOnClickListener(v -> { closeMenuOverlay(); loadTrackIntoDeck(item.uri, false, item.title); });

                LinearLayout.LayoutParams btnLpA = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                btnLpA.setMargins(4, 0, 4, 0);
                row.addView(nameView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(loadA, btnLpA);
                row.addView(loadB, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rowLp.setMargins(0, 0, 0, 4);
                listContainer.addView(row, rowLp);
            }
        }

        scroll.addView(listContainer);
        card.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        cardLp.setMargins(36, 22, 36, 22);
        menuHost.addView(card, cardLp);

        menuOverlayView = menuHost;
        rootOverlayHost.addView(menuOverlayView, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    }

    void closeMenuOverlay() {
        if (menuOverlayView != null) {
            rootOverlayHost.removeView(menuOverlayView);
            menuOverlayView = null;
        }
    }

    void choosePlaylistTracks() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("audio/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(intent, REQ_PLAYLIST_PICK);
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

        LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        metaLp.setMargins(0, 0, 0, 3);
        vinylCol.addView(metaLbl, metaLp);

        VinylTurntableView wheel = new VinylTurntableView(this, color);
        if (first) vinylA = wheel; else vinylB = wheel;
        wheel