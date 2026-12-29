package com.bestsyncstar.dj;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.media.audiofx.Equalizer;
import android.media.MediaExtractor;
import android.media.MediaCodec;
import android.media.MediaFormat;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {

    MediaPlayer playerA, playerB;
    Equalizer equalizerA, equalizerB;

    TextView statusA, statusB, masterStatus;
    TextView bpmTextA, bpmTextB;
    TextView timeTextA, timeTextB;

    SeekBar crossfader, volumeA, volumeB;
    SeekBar bpmSeekA, bpmSeekB;

    SeekBar[] eqA = new SeekBar[3];
    SeekBar[] eqB = new SeekBar[3];

    WaveformView waveformA, waveformB;

    int bpmA = 120;
    int bpmB = 120;

    boolean syncActive = false;
    boolean masterIsA = true;

    int[] cueA = {-1, -1, -1};
    int[] cueB = {-1, -1, -1};

    boolean loopA = false;
    boolean loopB = false;

    int loopStartA = 0;
    int loopStartB = 0;

    int loopLengthA = 0;
    int loopLengthB = 0;

    final Handler handler = new Handler();

    // Profi sötét DJ pult paletta (Traktor / CDJ / djay inspirált)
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

    Runnable updateRunnable;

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
            View.SYSTEM_UI_FLAG_FULLSCREEN |
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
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
        b.setPadding(6, 2, 6, 2);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setSingleLine(true);
        b.setBackground(cardDrawable(
            filled ? accentColor : CARD_BG,
            accentColor,
            8f,
            2
        ));
        return b;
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

        // 1. Felső kompakt sáv: Deck A idő/állapot | Brand & Sync jelző | Deck B idő/állapot
        LinearLayout topBar = hBox(6);
        topBar.setBackground(cardDrawable(DECK_BG, BORDER_DIM, 10f, 1));

        timeTextA = labelView("00:00 / --:--", 11, DECK_A_COLOR, true);
        TextView brand = labelView("BEST SYNC STAR  //  PRO DECK ENGINE", 12, TEXT_WHITE, true);
        timeTextB = labelView("00:00 / --:--", 11, DECK_B_COLOR, true);

        topBar.addView(timeTextA, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        topBar.addView(brand, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.5f));
        topBar.addView(timeTextB, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        root.addView(topBar, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ));

        // 2. Párhuzamos hullámforma kijelzők
        LinearLayout waveSection = vBox(4);
        waveSection.setBackground(cardDrawable(MIXER_BG, BORDER_DIM, 10f, 1));

        waveformA = new WaveformView(this, DECK_A_COLOR);
        waveformB = new WaveformView(this, DECK_B_COLOR);

        LinearLayout.LayoutParams waveParamsA = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        );
        waveParamsA.setMargins(0, 0, 0, 3);

        LinearLayout.LayoutParams waveParamsB = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        );

        waveSection.addView(waveformA, waveParamsA);
        waveSection.addView(waveformB, waveParamsB);

        LinearLayout.LayoutParams waveSectionParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.24f
        );
        waveSectionParams.setMargins(0, 5, 0, 5);
        root.addView(waveSection, waveSectionParams);

        // 3. Alsó fő DJ pult: Deck A (1.35f) | Mixer (0.95f) | Deck B (1.35f)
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

        root.addView(stage, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.76f
        ));

        setContentView(root);
    }

    LinearLayout createDeck(String title, int color, boolean first) {
        LinearLayout panel = vBox(6);
        panel.setBackground(cardDrawable(DECK_BG, color, 12f, 2));

        // Deck fejléc + státusz
        LinearLayout headerRow = hBox(2);
        TextView deckTitle = labelView(title, 13, color, true);
        TextView st = labelView("NO TRACK", 9, TEXT_MUTED, true);
        if (first) statusA = st;
        else statusB = st;

        headerRow.addView(deckTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.8f));
        headerRow.addView(st, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.2f));
        panel.addView(headerRow, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ));

        // Jog Wheel + Transport & BPM szekció egymás mellett
        LinearLayout middleRow = hBox(2);
        middleRow.setBaselineAligned(false);

        JogWheelView wheel = new JogWheelView(this, color);
        wheel.setOnJogSeekListener(new OnJogSeekListener() {
            public int getCurrentPosition() {
                try {
                    MediaPlayer mp = first ? playerA : playerB;
                    if (mp != null) return mp.getCurrentPosition();
                } catch (Exception ignored) {}
                return 0;
            }

            public int getDuration() {
                try {
                    MediaPlayer mp = first ? playerA : playerB;
                    if (mp != null) return mp.getDuration();
                } catch (Exception ignored) {}
                return 0;
            }

            public void onSeek(int position) {
                try {
                    MediaPlayer mp = first ? playerA : playerB;
                    if (mp != null) mp.seekTo(position);
                } catch (Exception ignored) {}
            }
        });

        LinearLayout.LayoutParams wheelLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0
