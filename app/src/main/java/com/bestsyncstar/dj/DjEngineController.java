package com.bestsyncstar.dj;

import android.content.ContentValues;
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
import android.os.Environment;
import android.provider.MediaStore;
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

public class DjEngineController {
    private final MainActivity act;

    MediaPlayer playerA, playerB;
    Equalizer equalizerA, equalizerB;
    LoudnessEnhancer enhancerA, enhancerB;
    EnvironmentalReverb reverbA, reverbB;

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

    ArrayList<Integer> beatGridMsA = new ArrayList<>();
    ArrayList<Integer> beatGridMsB = new ArrayList<>();
    int[] cueA = {-1, -1, -1}, cueB = {-1, -1, -1};
    boolean loopActiveA = false, loopActiveB = false;
    int loopBeatsA = 4, loopBeatsB = 4;
    int loopStartA = 0, loopStartB = 0, loopLengthA = 0, loopLengthB = 0;

    DjEngineController(MainActivity activity) { this.act = activity; }

    String formatBpm(float bpm) { return String.format(Locale.US, "%.1f BPM", bpm); }
    String formatTime(int ms) {
        int s = Math.max(0, ms / 1000);
        return String.format(Locale.US, "%02d:%02d", s / 60, s % 60);
    }

    void setDeckBpmValue(boolean first, float newBpm, boolean updateSlider) {
        float c = Math.max(60f, Math.min(180f, newBpm));
        if (first) {
            bpmA = c;
            if (act.bpmTextA != null) act.bpmTextA.setText(formatBpm(bpmA));
            if (updateSlider && act.bpmSeekA != null) act.bpmSeekA.setProgress(Math.max(0, Math.min(120, Math.round(bpmA) - 60)));
        } else {
            bpmB = c;
            if (act.bpmTextB != null) act.bpmTextB.setText(formatBpm(bpmB));
            if (updateSlider && act.bpmSeekB != null) act.bpmSeekB.setProgress(Math.max(0, Math.min(120, Math.round(bpmB) - 60)));
        }
    }

    String extractTrackMetadata(Uri uri) {
        MediaMetadataRetriever r = null;
        String artist = null, title = null;
        try {
            r = new MediaMetadataRetriever();
            r.setDataSource(act, uri);
            artist = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);
            title = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE);
        } catch (Exception ignored) {
        } finally {
            try { if (r != null) r.release(); } catch (Exception ignored) {}
        }
        String a = (artist != null && !artist.trim().isEmpty()) ? artist.trim() : "";
        String t = (title != null && !title.trim().isEmpty()) ? title.trim() : "";
        if (!a.isEmpty() && !t.isEmpty())
