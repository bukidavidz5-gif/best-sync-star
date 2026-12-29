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

    DjEngineController(MainActivity activity) {
        this.act = activity;
    }

    String formatBpm(float bpm) {
        return String.format(Locale.US, "%.1f BPM", bpm);
    }

    String formatTime(int ms) {
        int s = Math.max(0, ms / 1000);
        return String.format(Locale.US, "%02d:%02d", s / 60, s % 60);
    }

    void setDeckBpmValue(boolean first, float newBpm, boolean updateSlider) {
        float c = Math.max(60f, Math.min(180f, newBpm));
        if (first) {
            bpmA = c;
            if (act.bpmTextA != null) act.bpmTextA.setText(formatBpm(bpmA));
            if (updateSlider && act.bpmSeekA != null) {
                act.bpmSeekA.setProgress(Math.max(0, Math.min(120, Math.round(bpmA) - 60)));
            }
        } else {
            bpmB = c;
            if (act.bpmTextB != null) act.bpmTextB.setText(formatBpm(bpmB));
            if (updateSlider && act.bpmSeekB != null) {
                act.bpmSeekB.setProgress(Math.max(0, Math.min(120, Math.round(bpmB) - 60)));
            }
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
            try {
                if (r != null) r.release();
            } catch (Exception ignored) {}
        }
        String a = (artist != null && !artist.trim().isEmpty()) ? artist.trim() : "";
        String t = (title != null && !title.trim().isEmpty()) ? title.trim() : "";
        if (!a.isEmpty() && !t.isEmpty()) return a + " - " + t;
        if (!t.isEmpty()) return t;

        String raw = uri.getLastPathSegment();
        if (raw == null || raw.trim().isEmpty()) raw = uri.toString();
        int sl = Math.max(raw.lastIndexOf('/'), raw.lastIndexOf(':'));
        if (sl >= 0 && sl + 1 < raw.length()) raw = raw.substring(sl + 1);
        int dot = raw.lastIndexOf('.');
        if (dot > 0) raw = raw.substring(0, dot);
        raw = Uri.decode(raw).replace('_', ' ').trim();
        return raw.isEmpty() ? "LOADED TRACK" : raw;
    }

    void seekDeck(boolean first, int posMs) {
        try {
            MediaPlayer mp = first ? playerA : playerB;
            MainActivity.WaveformView wf = first ? act.waveformA : act.waveformB;
            if (mp != null) {
                mp.seekTo(posMs);
                int dur = mp.getDuration();
                if (dur > 0 && wf != null) wf.setProgress((float) posMs / dur);
            }
        } catch (Exception ignored) {}
    }

    void startStudioRecording() {
        final int sr = 44100;
        int minBuf = AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        int bufSize = Math.max(minBuf * 2, 8192);
        try {
            audioRecord = new AudioRecord(
                MediaRecorder.AudioSource.MIC, sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufSize
            );
            if (audioRecord.getState() != AudioRecord.STATE_INITIALIZED) {
                Toast.makeText(act, "Hangrögzítő nem indítható", Toast.LENGTH_SHORT).show();
                return;
            }
            String fileName = "BestSyncStar_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".mp3";
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.Audio.Media.DISPLAY_NAME, fileName);
                v.put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg");
                v.put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/BestSyncStar");
                currentRecordUri = act.getContentResolver().insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, v);
                if (currentRecordUri == null) throw new Exception("URI");
                recordOutStream = act.getContentResolver().openOutputStream(currentRecordUri);
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "BestSyncStar");
                if (!dir.exists()) dir.mkdirs();
                currentRecordFile = new File(dir, fileName);
                recordOutStream = new FileOutputStream(currentRecordFile);
            }
            audioRecord.startRecording();
            isRecording = true;
            recordStartMs = System.currentTimeMillis();
            act.styleButtonState(act.recBtn, act.REC_RED, true);
            if (act.recBtn != null) act.recBtn.setText("STOP 00:00");
            if (act.recStatusText != null) {
                act.recStatusText.setText("REC ● 00:00");
                act.recStatusText.setTextColor(act.REC_RED);
            }

            recordingThread = new Thread(() -> {
                byte[] buf = new byte[bufSize];
                try {
                    while (isRecording && audioRecord != null && recordOutStream != null) {
                        int n = audioRecord.read(buf, 0, buf.length);
                        if (n > 0) recordOutStream.write(buf, 0, n);
                    }
                } catch (Exception ignored) {}
            });
            recordingThread.start();
        } catch (Exception e) {
            isRecording = false;
            Toast.makeText(act, "Hiba a felvétel indításakor", Toast.LENGTH_SHORT).show();
        }
    }

    void stopStudioRecording() {
        isRecording = false;
        try { if (recordingThread != null) { recordingThread.join(600); recordingThread = null; } } catch (Exception ignored) {}
        try { if (audioRecord != null) { audioRecord.stop(); audioRecord.release(); audioRecord = null; } } catch (Exception ignored) {}
        try { if (recordOutStream != null) { recordOutStream.flush(); recordOutStream.close(); recordOutStream = null; } } catch (Exception ignored) {}
        act.styleButtonState(act.recBtn, act.REC_RED, false);
        if (act.recBtn != null) act.recBtn.setText("REC MP3");
        if (act.recStatusText != null) {
            act.recStatusText.setText("SAVED TO STORAGE");
            act.recStatusText.setTextColor(act.ACCENT_GOLD);
        }
        Toast.makeText(act, "Felvétel mentve: Music/BestSyncStar", Toast.LENGTH_LONG).show();
    }

    void loadTrackIntoDeck(Uri uri, boolean first, String trackName) {
        final android.widget.TextView status = first ? act.statusA : act.statusB;
        final android.widget.TextView metaView = first ? act.trackInfoA : act.trackInfoB;
        try {
            releaseDeck(first);
            if (metaView != null) {
                metaView.setText(trackName);
                metaView.setTextColor(first ? act.DECK_A_COLOR : act.DECK_B_COLOR);
            }
            MediaPlayer mp = new MediaPlayer();
            mp.setDataSource(act, uri);
            if (status != null) status.setText("ANALYZING...");
            mp.setOnPreparedListener(p -> {
                if (first) { playerA = p; if (act.statusA != null) act.statusA.setText("READY A"); }
                else { playerB = p; if (act.statusB != null) act.statusB.setText("READY B"); }
                try {
                    Equalizer eq = new Equalizer(0, p.getAudioSessionId());
                    eq.setEnabled(true);
                    if (first) equalizerA = eq; else equalizerB = eq;
                    applyEQ(first);
                } catch (Exception ignored) {}
                try {
                    LoudnessEnhancer le = new LoudnessEnhancer(p.getAudioSessionId());
                    le.setTargetGain(220);
                    le.setEnabled(true);
                    if (first) enhancerA = le; else enhancerB = le;
                } catch (Exception ignored) {}
                MainActivity.VinylTurntableView vView = first ? act.vinylA : act.vinylB;
                if (vView != null) vView.setTonearmEngaged(true);
                if (act.crossfader != null) updateMixer(act.crossfader.getProgress());
                if (syncActive) syncFollowerBpm();
                if (act.masterStatus != null) act.masterStatus.setText("TRACKS READY");
            });
            mp.setOnCompletionListener(p -> { if (status != null) status.setText("FINISHED"); });
            mp.setOnErrorListener((p, w, e) -> { if (status != null) status.setText("PB ERROR"); return true; });
            if (first) playerA = mp; else playerB = mp;
            mp.prepareAsync();
            analyzeAndDecodeTrack(uri, first, trackName);
        } catch (Exception e) {
            if (status != null) status.setText("LOAD ERROR");
            Toast.makeText(act, "Nem sikerült betölteni a zenét", Toast.LENGTH_LONG).show();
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
            if (mp == null) return;
            MainActivity.VinylTurntableView vView = first ? act.vinylA : act.vinylB;
            if (vView != null) vView.setTonearmEngaged(true);
            if (!mp.isPlaying()) {
                mp.start();
                android.widget.TextView st = first ? act.statusA : act.statusB;
                if (st != null) st.setText("PLAYING");
                if (syncActive) syncFollowerBpm();
            }
        } catch (Exception ignored) {}
    }

    void pauseDeck(boolean first) {
        try {
            MediaPlayer mp = first ? playerA : playerB;
            if (mp != null && mp.isPlaying()) {
                mp.pause();
                android.widget.TextView st = first ? act.statusA : act.statusB;
                if (st != null) st.setText("PAUSED");
            }
            turnOffSync();
        } catch (Exception ignored) {}
    }

    void stopDeck(boolean first) {
        try {
            MediaPlayer mp = first ? playerA : playerB;
            if (mp != null) { if (mp.isPlaying()) mp.pause(); mp.seekTo(0); }
            if (first) {
                loopActiveA = false;
                if (act.waveformA != null) act.waveformA.setProgress(0f);
                if (act.vinylA != null) act.vinylA.setRotationAngle(0f);
                if (act.timeTextA != null) act.timeTextA.setText("00:00 / " + (mp != null && mp.getDuration() > 0 ? formatTime(mp.getDuration()) : "--:--"));
            } else {
                loopActiveB = false;
                if (act.waveformB != null) act.waveformB.setProgress(0f);
                if (act.vinylB != null) act.vinylB.setRotationAngle(0f);
                if (act.timeTextB != null) act.timeTextB.setText("00:00 / " + (mp != null && mp.getDuration() > 0 ? formatTime(mp.getDuration()) : "--:--"));
            }
            android.widget.TextView st = first ? act.statusA : act.statusB;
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
                cues[index] = snapToNearestBeat(pos, first ? beatGridMsA : beatGridMsB, first ? bpmA : bpmB);
                Toast.makeText(act, "CUE " + (index + 1) + " SET", Toast.LENGTH_SHORT).show();
            } else {
                mp.seekTo(cues[index]);
            }
        } catch (Exception ignored) {}
    }

    int snapToNearestBeat(int posMs, ArrayList<Integer> grid, float bpm) {
        if (grid != null && !grid.isEmpty()) {
            int best = posMs, bestDist = Integer.MAX_VALUE;
            for (int beat : grid) {
                int d = Math.abs(beat - posMs);
                if (d < bestDist) { bestDist = d; best = beat; }
                if (beat > posMs + 1500) break;
            }
            if (bestDist <= 180) return best;
        }
        float beatMs = 60000f / Math.max(60f, bpm);
        return Math.max(0, Math.round(Math.round(posMs / beatMs) * beatMs));
    }

    void setDeckLoop(boolean first, int beats) {
        try {
            MediaPlayer mp = first ? playerA : playerB;
            float bpm = Math.max(60f, first ? bpmA : bpmB);
            ArrayList<Integer> grid = first ? beatGridMsA : beatGridMsB;
            if (first) {
                if (loopActiveA && loopBeatsA == beats) loopActiveA = false;
                else {
                    loopBeatsA = beats;
                    loopActiveA = true;
                    if (mp != null) {
                        loopStartA = snapToNearestBeat(mp.getCurrentPosition(), grid, bpm);
                        loopLengthA = Math.max(250, Math.round((60000f / bpm) * beats));
                    }
                }
            } else {
                if (loopActiveB && loopBeatsB == beats) loopActiveB = false;
                else {
                    loopBeatsB = beats;
                    loopActiveB = true;
                    if (mp != null) {
                        loopStartB = snapToNearestBeat(mp.getCurrentPosition(), grid, bpm);
                        loopLengthB = Math.max(250, Math.round((60000f / bpm) * beats));
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    void applyEQ(boolean first) {
        try {
            Equalizer eq = first ? equalizerA : equalizerB;
            android.widget.SeekBar[] bars = first ? act.eqA : act.eqB;
            if (eq == null) return;
            short bands = eq.getNumberOfBands(), minL = eq.getBandLevelRange()[0], maxL = eq.getBandLevelRange()[1];
            for (int i = 0; i < Math.min(3, bands); i++) {
                float norm = (bars[i] != null ? bars[i].getProgress() : 50) / 100f;
                eq.setBandLevel((short) i, (short) (minL + norm * (maxL - minL)));
            }
        } catch (Exception ignored) {}
    }

    void applyDeckFx(boolean first, int fxIdx, int progress) {
        if (first) {
            if (fxIdx == 0) echoMixA = progress; else if (fxIdx == 1) reverbMixA = progress; else filterMixA = progress;
        } else {
            if (fxIdx == 0) echoMixB = progress; else if (fxIdx == 1) reverbMixB = progress; else filterMixB = progress;
        }
        try {
            MediaPlayer mp = first ? playerA : playerB;
            if (mp == null) return;
            if (fxIdx == 1) {
                EnvironmentalReverb rev = first ? reverbA : reverbB;
                if (rev == null) { rev = new EnvironmentalReverb(1, mp.getAudioSessionId()); if (first) reverbA = rev; else reverbB = rev; }
                rev.setEnabled(progress > 0);
                rev.setReverbLevel((short) (-3000 + (progress / 100f) * 3000));
                rev.setRoomLevel((short) (-1500 + (progress / 100f) * 1500));
            } else if (fxIdx == 2) {
                Equalizer eq = first ? equalizerA : equalizerB;
                if (eq != null) {
                    short minL = eq.getBandLevelRange()[0], maxL = eq.getBandLevelRange()[1];
                    short midL = (short) ((minL + maxL) / 2);
                    float delta = (progress - 50) / 50f;
                    eq.setBandLevel((short) Math.max(0, eq.getNumberOfBands() - 1), (short) Math.max(minL, Math.min(maxL, midL + delta * (maxL - midL) * 0.7f)));
                }
            }
        } catch (Exception ignored) {}
    }

    void toggleFxMode(boolean first) {
        if (first) {
            fxModeA = !fxModeA;
            act.styleButtonState(act.fxABtn, act.ACCENT_GOLD, fxModeA);
            if (act.fxEqPanelA != null) act.fxEqPanelA.flipTo(fxModeA);
        } else {
            fxModeB = !fxModeB;
            act.styleButtonState(act.fxBBtn, act.ACCENT_GOLD, fxModeB);
            if (act.fxEqPanelB != null) act.fxEqPanelB.flipTo(fxModeB);
        }
    }

    void updateMixer(int faderPos) {
        try {
            float t = faderPos / 100f;
            float gainA = (float) Math.cos(t * Math.PI / 2.0), gainB = (float) Math.sin(t * Math.PI / 2.0);
            float volA = (act.volumeA != null ? act.volumeA.getProgress() : 100) / 100f;
            float volB = (act.volumeB != null ? act.volumeB.getProgress() : 100) / 100f;
            if (playerA != null) { float fa = Math.min(1f, gainA * volA * 1.15f); playerA.setVolume(fa, fa); }
            if (playerB != null) { float fb = Math.min(1f, gainB * volB * 1.15f); playerB.setVolume(fb, fb); }
        } catch (Exception ignored) {}
    }

    void toggleSyncA() {
        if (syncActive && syncTargetIsA) { turnOffSync(); return; }
        syncActive = true; syncTargetIsA = true; syncBlinkOn = true; lastBlinkToggleMs = System.currentTimeMillis(); currentNudgeFactor = 1.0f;
        syncFollowerBpm(); updateSyncBlinkVisuals();
    }

    void toggleSyncB() {
        if (syncActive && !syncTarge