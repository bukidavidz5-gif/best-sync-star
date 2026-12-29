package com.bestsyncstar.dj;

import android.Manifest;
import android.app.Activity;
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
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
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
import java.util.ArrayList;

public class MainActivity extends Activity {

    private static final int REQ_AUDIO_PERMISSION = 205;
    private static final int REQ_PLAYLIST_PICK = 301;

    final DjEngineController engine = new DjEngineController(this);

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

    static class PlaylistItem {
        final Uri uri;
        final String title;

        PlaylistItem(Uri u, String t) {
            uri = u;
            title = t;
        }
    }

    final ArrayList<PlaylistItem> playlist = new ArrayList<>();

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
            View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        );
        buildInterface();
        updateRunnable = new Runnable() {
            @Override
            public void run() {
                engine.tickFrame();
                handler.postDelayed(this, 50);
            }
        };
        handler.post(updateRunnable);
    }

    GradientDrawable cardDrawable(int fill, int stroke, float r, int sw) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(r);
        d.setStroke(sw, stroke);
        return d;
    }

    TextView labelView(String v, int sp, int c, boolean bold) {
        TextView t = new TextView(this);
        t.setText(v);
        t.setTextSize(sp);
        t.setTextColor(c);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL);
        t.setSingleLine(true);
        return t;
    }

    Button deckButton(String v, int accent, boolean filled) {
        Button b = new Button(this);
        b.setText(v);
        b.setTextColor(filled ? BG_DARK : TEXT_WHITE);
        b.setTextSize(9.5f);
        b.setAllCaps(true);
        b.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        b.setPadding(3, 2, 3, 2);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setSingleLine(true);
        b.setBackground(cardDrawable(filled ? accent : CARD_BG, accent, 8f, 2));
        return b;
    }

    void styleButtonState(Button b, int accent, boolean active) {
        if (b == null) return;
        b.setBackground(cardDrawable(active ? accent : CARD_BG, accent, 8f, 2));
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

    void styleSeekBar(SeekBar bar, int c) {
        bar.setProgressTintList(ColorStateList.valueOf(c));
        bar.setThumbTintList(ColorStateList.valueOf(TEXT_WHITE));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(BORDER_DIM));
    }

    void buildInterface() {
        FrameLayout main = new FrameLayout(this);
        main.setBackgroundColor(BG_DARK);
        rootOverlayHost = main;

        LinearLayout root = vBox(6);
        root.setBackgroundColor(BG_DARK);

        LinearLayout top = hBox(4);
        top.setBackground(cardDrawable(DECK_BG, BORDER_DIM, 10f, 1));
        timeTextA = labelView("00:00 / --:--", 11, DECK_A_COLOR, true);

        LinearLayout center = hBox(2);
        center.setGravity(Gravity.CENTER);
        center.addView(labelView("BEST SYNC STAR", 11, TEXT_WHITE, true));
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
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        glp.setMargins(8, 0, 0, 0);
        center.addView(gearBtn, glp);

        timeTextB = labelView("00:00 / --:--", 11, DECK_B_COLOR, true);
        top.addView(timeTextA, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(center, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.5f));
        top.addView(timeTextB, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(top, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout waveSec = vBox(4);
        waveSec.setBackground(cardDrawable(Color.rgb(8, 11, 17), BORDER_DIM, 10f, 2));
        waveformA = new WaveformView(this, DECK_A_COLOR);
        waveformB = new WaveformView(this, DECK_B_COLOR);
        waveformA.setOnSeekListener(pos -> engine.seekDeck(true, pos));
        waveformB.setOnSeekListener(pos -> engine.seekDeck(false, pos));
        LinearLayout.LayoutParams waLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        waLp.setMargins(0, 0, 0, 4);
        waveSec.addView(waveformA, waLp);
        waveSec.addView(waveformB, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout.LayoutParams wsLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.25f);
        wsLp.setMargins(0, 5, 0, 5);
        root.addView(waveSec, wsLp);

        LinearLayout stage = hBox(0);
        stage.setBaselineAligned(false);
        LinearLayout dA = createDeck("DECK A", DECK_A_COLOR, true);
        LinearLayout mx = createMixer();
        LinearLayout dB = createDeck("DECK B", DECK_B_COLOR, false);
        LinearLayout.LayoutParams lpA = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.38f);
        lpA.setMargins(0, 0, 4, 0);
        LinearLayout.LayoutParams lpM = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.96f);
        lpM.setMargins(2, 0, 2, 0);
        LinearLayout.LayoutParams lpB = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.38f);
        lpB.setMargins(4, 0, 0, 0);
        stage.addView(dA, lpA);
        stage.addView(mx, lpM);
        stage.addView(dB, lpB);
        root.addView(stage, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.75f));

        main.addView(root, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        main.addView(
            new TornadoStopIntroView(this),
            new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        );
        setContentView(main);
    }

    void openMenuOverlay() {
        closeMenuOverlay();
        FrameLayout host = new FrameLayout(this);
        host.setClickable(true);
        host.addView(
            new StopSignBackgroundView(this),
            new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        );
        LinearLayout card = vBox(10);
        card.setBackground(cardDrawable(Color.argb(215, 11, 15, 23), ACCENT_GOLD, 14f, 2));

        LinearLayout top = hBox(2);
        Button addBtn = deckButton("+ ADD PLAYLIST", ACCENT_GOLD, true);
        addBtn.setOnClickListener(v -> choosePlaylistTracks());
        Button clsBtn = deckButton("CLOSE", REC_RED, false);
        clsBtn.setOnClickListener(v -> closeMenuOverlay());
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        aLp.setMargins(6, 0, 6, 0);
        top.addView(labelView("MENU & PLAYLIST", 13, ACCENT_GOLD, true), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(addBtn, aLp);
        top.addView(clsBtn, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        card.addView(top);

        ScrollView sv = new ScrollView(this);
        LinearLayout list = vBox(4);
        if (playlist.isEmpty()) {
            list.addView(labelView("PLAYLIST IS EMPTY — TAP '+ ADD PLAYLIST'", 10, TEXT_MUTED, true));
        } else {
            for (int i = 0; i < playlist.size(); i++) {
                final PlaylistItem it = playlist.get(i);
                LinearLayout row = hBox(4);
                row.setBackground(cardDrawable(Color.argb(225, 22, 29, 41), BORDER_DIM, 8f, 1));
                TextView nv = labelView((i + 1) + ". " + it.title, 10, TEXT_WHITE, true);
                nv.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                nv.setEllipsize(TextUtils.TruncateAt.END);
                Button lA = deckButton("TO A", DECK_A_COLOR, false);
                lA.setOnClickListener(v -> {
                    closeMenuOverlay();
                    engine.loadTrackIntoDeck(it.uri, true, it.title);
                });
                Button lB = deckButton("TO B", DECK_B_COLOR, false);
                lB.setOnClickListener(v -> {
                    closeMenuOverlay();
                    engine.loadTrackIntoDeck(it.uri, false, it.title);
                });
                LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                );
                bLp.setMargins(4, 0, 4, 0);
                row.addView(nv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(lA, bLp);
                row.addView(lB, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                );
                rLp.setMargins(0, 0, 0, 4);
                list.addView(row, rLp);
            }
        }
        sv.addView(list);
        card.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        FrameLayout.LayoutParams cLp = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        );
        cLp.setMargins(36, 22, 36, 22);
        host.addView(card, cLp);
        menuOverlayView = host;
        rootOverlayHost.addView(
            menuOverlayView,
            new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        );
    }

    void closeMenuOverlay() {
        if (menuOverlayView != null) {
            rootOverlayHost.removeView(menuOverlayView);
            menuOverlayView = null;
        }
    }

    void choosePlaylistTracks() {
        Intent in = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        in.setType("audio/*");
        in.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        in.addCategory(Intent.CATEGORY_OPENABLE);
        in.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(in, REQ_PLAYLIST_PICK);
    }

    LinearLayout createDeck(String title, int color, boolean first) {
        LinearLayout panel = vBox(6);
        panel.setBackground(cardDrawable(DECK_BG, color, 12f, 2));
        LinearLayout hdr = hBox(2);
        TextView st = labelView("NO TRACK", 9, TEXT_MUTED, true);
        if (first) statusA = st; else statusB = st;
        hdr.addView(labelView(title, 13, color, true), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.8f));
        hdr.addView(st, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.2f));
        panel.addView(hdr, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout mid = hBox(2);
        mid.setBaselineAligned(false);
        LinearLayout vCol = vBox(0);
        TextView meta = labelView("NO TRACK LOADED", 8, TEXT_WHITE, true);
        meta.setBackground(cardDrawable(CARD_BG, BORDER_DIM, 6f, 1));
        meta.setPadding(4, 2, 4, 2);
        meta.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        meta.setMarqueeRepeatLimit(-1);
        meta.setSelected(true);
        if (first) trackInfoA = meta; else trackInfoB = meta;
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        mLp.setMargins(0, 0, 0, 3);
        vCol.addView(meta, mLp);

        VinylTurntableView wheel = new VinylTurntableView(this, color);
        if (first) vinylA = wheel; else vinylB = wheel;
        wheel.setOnJogSeekListener(new OnJogSeekListener() {
            public int getCurrentPosition() {
                try {
                    MediaPlayer mp = first ? engine.playerA : engine.playerB;
                    return mp != null ? mp.getCurrentPosition() : 0;
                } catch (Exception ignored) {
                    return 0;
                }
            }

            public int getDuration() {
                try {
                    MediaPlayer mp = first ? engine.playerA : engine.playerB;
                    return mp != null ? mp.getDuration() : 0;
                } catch (Exception ignored) {
                    return 0;
                }
            }

            public void onSeek(int p) {
                try {
                    MediaPlayer mp = first ? engine.playerA : engine.playerB;
                    if (mp != null) mp.seekTo(p);
                } catch (Exception ignored) {}
            }
        });
                vCol.addView(wheel, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout.LayoutParams vcLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.98f);
        vcLp.setMargins(0, 0, 6, 0);
        mid.addView(vCol, vcLp);

        LinearLayout rCol = vBox(0);
        LinearLayout r1 = hBox(0);
        Button load = deckButton("LOAD", color, false);
        load.setOnClickListener(v -> chooseMusic(first));
        Button play = deckButton("PLAY", color, true);
        play.setOnClickListener(v -> engine.playDeck(first));
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.9f);
        lLp.setMargins(0, 0, 3, 0);
        r1.addView(load, lLp);
        r1.addView(play, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.1f));

        LinearLayout r2 = hBox(0);
        Button pause = deckButton("PAUSE", ACCENT_GOLD, false);
        pause.setOnClickListener(v -> engine.pauseDeck(first));
        Button stop = deckButton("STOP", TEXT_MUTED, false);
        stop.setOnClickListener(v -> engine.stopDeck(first));
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        pLp.setMargins(0, 0, 3, 0);
        r2.addView(pause, pLp);
        r2.addView(stop, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        LinearLayout.LayoutParams r1Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.65f);
        r1Lp.setMargins(0, 0, 0, 2);
        LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.65f);
        r2Lp.setMargins(0, 2, 0, 2);
        rCol.addView(r1, r1Lp);
        rCol.addView(r2, r2Lp);

        TextView bl = labelView("120.0 BPM", 12, color, true);
        if (first) bpmTextA = bl; else bpmTextB = bl;
        rCol.addView(bl, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        SeekBar bb = new SeekBar(this);
        bb.setMax(120);
        bb.setProgress(60);
        styleSeekBar(bb, color);
        if (first) bpmSeekA = bb; else bpmSeekB = bb;
        bb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                engine.setDeckBpmValue(first, 60f + p, false);
                if (engine.syncActive && ((first && engine.syncTargetIsA && !user) || (!first && !engine.syncTargetIsA && !user))) return;
                if (engine.syncActive) engine.syncFollowerBpm();
            }

            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        rCol.addView(bb, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.8f));
        mid.addView(rCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.3f));
        panel.addView(mid, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.35f));

        LinearLayout pads = hBox(0);
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            Button cb = deckButton("CUE " + (i + 1), ACCENT_GOLD, false);
            cb.setOnClickListener(v -> engine.handleCue(first, idx));
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.72f);
            cLp.setMargins(0, 0, 2, 0);
            pads.addView(cb, cLp);
        }
        final Button b4 = deckButton("4 BEAT", color, false);
        final Button b8 = deckButton("8 BEAT", color, false);
        b4.setOnClickListener(v -> {
            engine.setDeckLoop(first, 4);
            updateLoopButtons(first, b4, b8, color);
        });
        b8.setOnClickListener(v -> {
            engine.setDeckLoop(first, 8);
            updateLoopButtons(first, b4, b8, color);
        });
        LinearLayout.LayoutParams b4Lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.92f);
        b4Lp.setMargins(0, 0, 2, 0);
        pads.addView(b4, b4Lp);
        pads.addView(b8, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.92f));
        LinearLayout.LayoutParams padLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.65f);
        padLp.setMargins(0, 4, 0, 4);
        panel.addView(pads, padLp);

        PageFlipPanel flip = new PageFlipPanel(this, buildEqCard(color, first), buildFxCard(color, first));
        if (first) fxEqPanelA = flip; else fxEqPanelB = flip;
        panel.addView(flip, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.25f));
        return panel;
    }

    View buildEqCard(int color, boolean first) {
        LinearLayout box = vBox(4);
        box.setBackground(cardDrawable(CARD_BG, BORDER_DIM, 8f, 1));
        box.addView(labelView("3-BAND ISOLATOR EQ", 8, TEXT_MUTED, true));
        String[] bands = {"HI", "MID", "LOW"};
        for (int i = 0; i < 3; i++) {
            LinearLayout row = hBox(0);
            row.addView(labelView(bands[i], 9, color, true), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.22f));
            SeekBar sb = new SeekBar(this);
            sb.setMax(100);
            sb.setProgress(50);
            styleSeekBar(sb, color);
            if (first) eqA[i] = sb; else eqB[i] = sb;
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar s, int p, boolean user) {
                    engine.applyEQ(first);
                }

                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
            });
            row.addView(sb, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.78f));
            box.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        }
        return box;
    }

    View buildFxCard(int color, boolean first) {
        LinearLayout box = vBox(4);
        box.setBackground(cardDrawable(Color.rgb(26, 20, 38), color, 8f, 1));
        box.addView(labelView("DECK FX RACK", 8, ACCENT_GOLD, true));
        String[] names = {"ECH", "REV", "FLT"};
        for (int i = 0; i < 3; i++) {
            final int fxIdx = i;
            LinearLayout row = hBox(0);
            row.addView(labelView(names[i], 9, ACCENT_GOLD, true), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.22f));
            SeekBar sb = new SeekBar(this);
            sb.setMax(100);
            sb.setProgress(fxIdx == 2 ? 50 : 0);
            styleSeekBar(sb, ACCENT_GOLD);
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar s, int p, boolean user) {
                    engine.applyDeckFx(first, fxIdx, p);
                }

                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
            });
            row.addView(sb, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.78f));
            box.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        }
        return box;
    }

    void updateLoopButtons(boolean first, Button b4, Button b8, int color) {
        boolean actv = first ? engine.loopActiveA : engine.loopActiveB;
        int beats = first ? engine.loopBeatsA : engine.loopBeatsB;
        styleButtonState(b4, color, actv && beats == 4);
        styleButtonState(b8, color, actv && beats == 8);
    }

    LinearLayout createMixer() {
        LinearLayout mx = vBox(6);
        mx.setBackground(cardDrawable(MIXER_BG, BORDER_DIM, 12f, 2));
        mx.addView(labelView("MIXER", 13, TEXT_WHITE, true));
        masterStatus = labelView("SYNC READY", 9, ACCENT_GOLD, true);
        mx.addView(masterStatus);

        LinearLayout vr = hBox(0);
        LinearLayout cA = vBox(2);
        cA.addView(labelView("VOL A", 8, DECK_A_COLOR, true));
        volumeA = new SeekBar(this);
        volumeA.setMax(100);
        volumeA.setProgress(100);
        styleSeekBar(volumeA, DECK_A_COLOR);
        volumeA.setOnSeekBarChangeListener(volListener());
        cA.addView(volumeA);

        LinearLayout cB = vBox(2);
        cB.addView(labelView("VOL B", 8, DECK_B_COLOR, true));
        volumeB = new SeekBar(this);
        volumeB.setMax(100);
        volumeB.setProgress(100);
        styleSeekBar(volumeB, DECK_B_COLOR);
        volumeB.setOnSeekBarChangeListener(volListener());
        cB.addView(volumeB);

        vr.addView(cA, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        vr.addView(cB, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        mx.addView(vr);

        LinearLayout sr = hBox(0);
        syncABtn = deckButton("SYNC A", DECK_A_COLOR, false);
        syncABtn.setOnClickListener(v -> engine.toggleSyncA());
        syncBBtn = deckButton("SYNC B", DECK_B_COLOR, false);
        syncBBtn.setOnClickListener(v -> engine.toggleSyncB());
        LinearLayout.LayoutParams sALp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        sALp.setMargins(0, 0, 3, 0);
        LinearLayout.LayoutParams sBLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        sBLp.setMargins(3, 0, 0, 0);
        sr.addView(syncABtn, sALp);
        sr.addView(syncBBtn, sBLp);
        LinearLayout.LayoutParams srLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.82f);
        srLp.setMargins(0, 3, 0, 3);
        mx.addView(sr, srLp);

        LinearLayout xb = vBox(4);
        xb.setBackground(cardDrawable(CARD_BG, BORDER_DIM, 8f, 1));
        xb.addView(labelView("A  ◀  CROSSFADER  ▶  B", 8, TEXT_WHITE, true));
        crossfader = new SeekBar(this);
        crossfader.setMax(100);
        crossfader.setProgress(50);
        styleSeekBar(crossfader, TEXT_WHITE);
        crossfader.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                engine.updateMixer(p);
            }

            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        xb.addView(crossfader);
        LinearLayout.LayoutParams xbLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.85f);
        xbLp.setMargins(0, 2, 0, 3);
        mx.addView(xb, xbLp);

        LinearLayout fr = hBox(0);
        fxABtn = deckButton("FX A", ACCENT_GOLD, false);
        fxABtn.setOnClickListener(v -> engine.toggleFxMode(true));
        fxBBtn = deckButton("FX B", ACCENT_GOLD, false);
        fxBBtn.setOnClickListener(v -> engine.toggleFxMode(false));
        LinearLayout.LayoutParams fALp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        fALp.setMargins(0, 0, 3, 0);
        LinearLayout.LayoutParams fBLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        fBLp.setMargins(3, 0, 0, 0);
        fr.addView(fxABtn, fALp);
        fr.addView(fxBBtn, fBLp);
        LinearLayout.LayoutParams frLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.72f);
        frLp.setMargins(0, 2, 0, 3);
        mx.addView(fr, frLp);

        recBtn = deckButton("REC MP3", REC_RED, false);
        recBtn.setOnClickListener(v -> toggleRecording());
        LinearLayout.LayoutParams recLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.76f);
        recLp.setMargins(0, 2, 0, 2);
        mx.addView(recBtn, recLp);

        recStatusText = labelView("STUDIO 44.1kHz", 8, TEXT_MUTED, true);
        mx.addView(recStatusText, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return mx;
    }

    SeekBar.OnSeekBarChangeListener volListener() {
        return new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                if (crossfader != null) engine.updateMixer(crossfader.getProgress());
            }

            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        };
    }

    void toggleRecording() {
        if (engine.isRecording) {
            engine.stopStudioRecording();
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
            && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_AUDIO_PERMISSION);
            return;
        }
        engine.startStudioRecording();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_AUDIO_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                engine.startStudioRecording();
            } else {
                Toast.makeText(this, "Hangrögzítési engedély szükséges", Toast.LENGTH_SHORT).show();
            }
        }
    }

    void chooseMusic(boolean first) {
        Intent in = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        in.setType("audio/*");
        in.addCategory(Intent.CATEGORY_OPENABLE);
        in.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(in, first ? 101 : 102);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;
        if (requestCode == REQ_PLAYLIST_PICK) {
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                    Uri u = data.getClipData().getItemAt(i).getUri();
                    if (u != null) playlist.add(new PlaylistItem(u, engine.extractTrackMetadata(u)));
                }
            } else if (data.getData() != null) {
                Uri u = data.getData();
                playlist.add(new PlaylistItem(u, engine.extractTrackMetadata(u)));
            }
            Toast.makeText(this, "Playlist frissítve (" + playlist.size() + " szám)", Toast.LENGTH_SHORT).show();
            openMenuOverlay();
            return;
        }
        Uri uri = data.getData();
        if (uri == null || (requestCode != 101 && requestCode != 102)) return;
        engine.loadTrackIntoDeck(uri, requestCode == 101, engine.extractTrackMetadata(uri));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (updateRunnable != null) handler.removeCallbacks(updateRunnable);
        if (engine.isRecording) engine.stopStudioRecording();
        engine.releaseDeck(true);
        engine.releaseDeck(false);
    }

    static class PageFlipPanel extends FrameLayout {
        private final View frontView;
        private final View backView;
        private final Camera camera = new Camera();
        private final Matrix matrix = new Matrix();
        private boolean showingFx = false;
        private float flipProgress = 0f;
        private float targetProgress = 0f;

        PageFlipPanel(android.content.Context ctx, View eq, View fx) {
            super(ctx);
            frontView = eq;
            backView = fx;
            setWillNotDraw(false);
            setClipChildren(false);
            setClipToPadding(false);
            addView(frontView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            addView(backView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            backView.setVisibility(GONE);
        }

        void flipTo(boolean fx) {
            showingFx = fx;
            targetProgress = fx ? 1f : 0f;
            removeCallbacks(flipStep);
            post(flipStep);
        }

        private final Runnable flipStep = new Runnable() {
            @Override
            public void run() {
                float d = targetProgress - flipProgress;
                if (Math.abs(d) < 0.03f) {
                    flipProgress = targetProgress;
                    frontView.setVisibility(showingFx ? GONE : VISIBLE);
                    backView.setVisibility(showingFx ? VISIBLE : GONE);
                    invalidate();
                    return;
                }
                flipProgress += d * 0.28f;
                boolean ph = flipProgress >= 0.5f;
                frontView.setVisibility(ph ? GONE : VISIBLE);
                backView.setVisibility(ph ? VISIBLE : GONE);
                invalidate();
                postDelayed(this, 16);
            }
        };

        @Override
        protected void dispatchDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) {
                super.dispatchDraw(canvas);
                return;
            }
            float ang = flipProgress < 0.5f ? -180f * flipProgress : 180f * (1f - flipProgress);
            canvas.save();
            camera.save();
            camera.setLocation(0f, 0f, -12f);
            camera.rotateY(ang);
            camera.getMatrix(matrix);
            camera.restore();
            matrix.preTranslate(0f, -h * 0.5f);
            matrix.postTranslate(0f, h * 0.5f);
            canvas.concat(matrix);
            super.dispatchDraw(canvas);
            float curl = 1f - Math.abs(flipProgress - 0.5f) * 2f;
            if (curl > 0.02f) {
                Paint gp = new Paint();
                gp.setShader(new LinearGradient(
                    0f, 0f, w * 0.25f, 0f,
                    Color.argb((int) (140 * curl), 0, 0, 0),
                    Color.argb(0, 0, 0, 0),
                    Shader.TileMode.CLAMP
                ));
                canvas.drawRect(0f, 0f, w * 0.25f, h, gp);
            }
            canvas.restore();
        }
    }

    static class WaveformView extends View {
        interface OnWaveformSeekListener {
            void onSeekToMs(int positionMs);
        }

        private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint played = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bass = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bassM = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint beat = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mid = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint cur = new Paint(Paint.ANTI_ALIAS_FLAG);
        private ArrayList<Float> peaks = new ArrayList<>();
        private ArrayList<Float> bassLevels = new ArrayList<>();
        private ArrayList<Integer> beatGridMs = new ArrayList<>();
        private int trackDurationMs = 1;
        private float progress = 0f;
        private OnWaveformSeekListener seekListener;

                WaveformView(android.content.Context ctx, int color) {
            super(ctx);
            bg.setColor(Color.rgb(7, 9, 14));
            bar.setColor(Color.argb(175, Color.red(color), Color.green(color), Color.blue(color)));
            bar.setStrokeWidth(2.6f);
            played.setColor(Color.WHITE);
            played.setStrokeWidth(3.0f);
            bass.setColor(Color.argb(245, 255, 190, 0));
            bass.setStrokeWidth(3.2f);
            bassM.setColor(Color.argb(230, 255, 60, 120));
            bassM.setStrokeWidth(2.5f);
            beat.setColor(Color.argb(115, 180, 220, 255));
            beat.setStrokeWidth(1.5f);
            mid.setColor(Color.argb(65, 255, 255, 255));
            mid.setStrokeWidth(1f);
            cur.setColor(Color.rgb(0, 255, 170));
            cur.setStrokeWidth(3.5f);
        }

        void setOnSeekListener(OnWaveformSeekListener l) {
            seekListener = l;
        }

        void setAnalysisData(ArrayList<Float> p, ArrayList<Float> b, ArrayList<Integer> g, int durMs) {
            peaks = p != null ? p : new ArrayList<>();
            bassLevels = b != null ? b : new ArrayList<>();
            beatGridMs = g != null ? g : new ArrayList<>();
            trackDurationMs = Math.max(1, durMs);
            invalidate();
        }

        void setProgress(float p) {
            progress = Math.max(0f, Math.min(1f, p));
            invalidate();
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int act = e.getActionMasked();
            if ((act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_MOVE) && getWidth() > 0) {
                float r = Math.max(0f, Math.min(1f, e.getX() / (float) getWidth()));
                progress = r;
                invalidate();
                if (seekListener != null && trackDurationMs > 1) {
                    seekListener.onSeekToMs(Math.round(r * trackDurationMs));
                }
                return true;
            }
            return super.onTouchEvent(e);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            canvas.drawRect(0, 0, w, h, bg);
            float midY = h / 2f;
            float cx = progress * w;
            canvas.drawLine(0, midY, w, midY, mid);
            for (int bm : beatGridMs) {
                float bx = (bm / (float) trackDurationMs) * w;
                if (bx >= 0f && bx <= w) canvas.drawLine(bx, 0, bx, h, beat);
            }
            if (!peaks.isEmpty()) {
                int cnt = peaks.size();
                for (int x = 0; x < w; x += 2) {
                    int idx = Math.min(cnt - 1, (int) ((x / (float) w) * cnt));
                    float bh = Math.max(3f, Math.min(1.0f, peaks.get(idx) * 1.25f) * (h - 6));
                    canvas.drawLine(x, midY - bh / 2f, x, midY + bh / 2f, x <= cx ? played : bar);
                    if (!bassLevels.isEmpty()) {
                        float ba = bassLevels.get(Math.min(bassLevels.size() - 1, idx));
                        if (ba > 0.14f) {
                            float bsh = Math.min(h - 3f, Math.max(4f, ba * (h - 3) * 1.2f));
                            canvas.drawLine(x, h - bsh, x, h - 1f, bass);
                            if (ba > 0.25f) canvas.drawLine(x, 1f, x, 6f, bassM);
                        }
                    }
                }
            }
            canvas.drawLine(cx, 0, cx, h, cur);
        }
    }

    static class VinylTurntableView extends View {
        private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint groove = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint spindle = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint armBase = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint armRod = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint needle = new Paint(Paint.ANTI_ALIAS_FLAG);
        private OnJogSeekListener listener;
        private float lastX = 0f;
        private float lastY = 0f;
        private float rotationAngle = 0f;
        private boolean tonearmEngaged = false;

        VinylTurntableView(android.content.Context ctx, int accent) {
            super(ctx);
            body.setStyle(Paint.Style.FILL);
            body.setColor(Color.rgb(14, 16, 20));
            groove.setStyle(Paint.Style.STROKE);
            groove.setStrokeWidth(1.2f);
            groove.setColor(Color.rgb(38, 44, 54));
            label.setStyle(Paint.Style.FILL);
            label.setColor(accent);
            spindle.setStyle(Paint.Style.FILL);
            spindle.setColor(Color.rgb(220, 226, 235));
            armBase.setStyle(Paint.Style.FILL);
            armBase.setColor(Color.rgb(65, 75, 92));
            armRod.setStyle(Paint.Style.STROKE);
            armRod.setStrokeWidth(4f);
            armRod.setStrokeCap(Paint.Cap.ROUND);
            armRod.setColor(Color.rgb(215, 222, 232));
            needle.setStyle(Paint.Style.FILL);
            needle.setColor(Color.rgb(255, 210, 40));
        }

        void setOnJogSeekListener(OnJogSeekListener l) {
            listener = l;
        }

        void setRotationAngle(float deg) {
            rotationAngle = deg % 360f;
            invalidate();
        }

        void setTonearmEngaged(boolean en) {
            tonearmEngaged = en;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            float pcx = w * 0.44f;
            float pcy = h * 0.52f;
            float r = Math.min(pcx - 6f, Math.min(pcy - 6f, h * 0.44f));
            if (r <= 8f) return;

            canvas.save();
            canvas.rotate(rotationAngle, pcx, pcy);
            canvas.drawCircle(pcx, pcy, r, body);
            for (float fr = 0.42f; fr <= 0.92f; fr += 0.08f) {
                canvas.drawCircle(pcx, pcy, r * fr, groove);
            }
            canvas.drawCircle(pcx, pcy, r * 0.34f, label);
            canvas.drawLine(pcx, pcy, pcx + r * 0.92f, pcy, needle);
            canvas.drawCircle(pcx, pcy, r * 0.08f, spindle);
            canvas.restore();

            float px = w * 0.88f;
            float py = h * 0.16f;
            float tx = tonearmEngaged ? pcx + r * 0.48f : w * 0.84f;
            float ty = tonearmEngaged ? pcy - r * 0.32f : h * 0.56f;
            canvas.drawLine(px, py, tx, ty, armRod);
            canvas.drawCircle(px, py, 7f, armBase);
            canvas.drawCircle(tx, ty, 4.5f, needle);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            float x = e.getX();
            float y = e.getY();
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                lastX = x;
                lastY = y;
                return true;
            }
            if (e.getAction() == MotionEvent.ACTION_MOVE) {
                float d = (x - lastX) - (y - lastY);
                rotationAngle = (rotationAngle + d * 2f) % 360f;
                lastX = x;
                lastY = y;
                invalidate();
                if (listener != null && listener.getDuration() > 0) {
                    listener.onSeek(Math.max(
                        0,
                        Math.min(listener.getDuration(), listener.getCurrentPosition() + (int) (d * 25))
                    ));
                }
                return true;
            }
            return super.onTouchEvent(e);
        }
    }
}

