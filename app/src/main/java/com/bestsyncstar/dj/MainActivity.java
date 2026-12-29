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
        LinearLayout.LayoutParams vcLp = new LinearLayout.
