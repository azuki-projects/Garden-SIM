package com.azuki.gardensim;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SoundEngine {
    public static final String CUSTOM_MUSIC_FILENAME = "custom_bgm.audio";
    public static final String CUSTOM_MUSIC_DIR = "custom_music";

    public interface TrackChangeListener {
        void onTrackChanged(int newTrackIndex);
    }

    private static final class TrackEntry {
        final boolean isAsset;
        final boolean isUploaded;
        final String path;        // asset path ("music/...") or absolute file path
        final String fileName;    // stored fileName in CustomTrack (empty for asset)
        final String label;

        TrackEntry(boolean isAsset, boolean isUploaded, String path, String fileName, String label) {
            this.isAsset = isAsset;
            this.isUploaded = isUploaded;
            this.path = path;
            this.fileName = fileName;
            this.label = label;
        }
    }

    private final ExecutorService sfxExecutor = Executors.newSingleThreadExecutor();
    private final List<TrackEntry> playlist = new ArrayList<>();

    private Context appContext;
    private TrackChangeListener trackChangeListener;

    private volatile boolean sfxEnabled = true;
    private volatile float sfxVolume = 0.85f;
    private volatile boolean vibrationEnabled = true;
    private Vibrator cachedVibrator = null;

    private volatile boolean musicEnabled = true;
    private volatile boolean musicAutoReplay = true;
    private volatile float musicVolume = 0.75f;
    private volatile boolean musicPlaying = false;
    private volatile int currentTrackIndex = 0;

    private MediaPlayer mediaPlayer = null;
    private Thread synthMusicThread = null;
    private volatile boolean synthShouldRun = false;

    public void init(Context context, GardenPersistence.GameData data, TrackChangeListener listener) {
        this.appContext = context.getApplicationContext();
        this.trackChangeListener = listener;
        migrateLegacyCustomMusicIfNeeded(data);
        rebuildPlaylist(data);
        this.currentTrackIndex = clampTrackIndex(data.selectedTrackIndex);
        data.selectedTrackIndex = this.currentTrackIndex;
    }

    private void migrateLegacyCustomMusicIfNeeded(GardenPersistence.GameData data) {
        if (appContext == null) return;
        File legacy = new File(appContext.getFilesDir(), CUSTOM_MUSIC_FILENAME);
        if (legacy.exists() && legacy.length() > 0 && data.customTracks.isEmpty()) {
            File dir = new File(appContext.getFilesDir(), CUSTOM_MUSIC_DIR);
            if (!dir.exists()) {
                //noinspection ResultOfMethodCallIgnored
                dir.mkdirs();
            }
            String migratedName = "track_legacy.audio";
            File dest = new File(dir, migratedName);
            if (legacy.renameTo(dest)) {
                String label = (data.customMusicName == null || data.customMusicName.trim().isEmpty())
                        ? "Uploaded Music" : data.customMusicName.trim();
                data.customTracks.add(new GardenPersistence.CustomTrack(migratedName, label));
            }
        }
    }

    public synchronized void rebuildPlaylist(GardenPersistence.GameData data) {
        playlist.clear();
        if (appContext == null) return;

        // 1. Scan ALL bundled songs in assets/music/ sorted alphabetically
        try {
            String[] files = appContext.getAssets().list("music");
            if (files != null) {
                Arrays.sort(files);
                for (String f : files) {
                    String lower = f.toLowerCase(Locale.US);
                    if (lower.endsWith(".mp3") || lower.endsWith(".ogg")
                            || lower.endsWith(".wav") || lower.endsWith(".m4a")
                            || lower.endsWith(".aac")) {
                        playlist.add(new TrackEntry(true, false, "music/" + f, "", prettyAssetTitle(f)));
                    }
                }
            }
        } catch (Exception ignored) {}

        // 2. Append all uploaded custom songs from custom_music/
        File dir = new File(appContext.getFilesDir(), CUSTOM_MUSIC_DIR);
        for (int i = data.customTracks.size() - 1; i >= 0; i--) {
            GardenPersistence.CustomTrack ct = data.customTracks.get(i);
            String safeName = new File(ct.fileName).getName();
            File f = new File(dir, safeName);
            if (!f.exists() || f.length() <= 0) {
                data.customTracks.remove(i);
            }
        }
        for (GardenPersistence.CustomTrack ct : data.customTracks) {
            String safeName = new File(ct.fileName).getName();
            File f = new File(dir, safeName);
            if (f.exists() && f.length() > 0) {
                playlist.add(new TrackEntry(false, true, f.getAbsolutePath(), safeName, ct.displayName));
            }
        }

        // Legacy fallback check if still present
        File legacy = new File(appContext.getFilesDir(), CUSTOM_MUSIC_FILENAME);
        if (legacy.exists() && legacy.length() > 0) {
            String label = (data.customMusicName != null && !data.customMusicName.isEmpty())
                    ? data.customMusicName : "Uploaded Music";
            playlist.add(new TrackEntry(false, true, legacy.getAbsolutePath(), CUSTOM_MUSIC_FILENAME, label));
        }

        currentTrackIndex = clampTrackIndex(currentTrackIndex);
    }

    private String prettyAssetTitle(String fileName) {
        String s = fileName;
        int dot = s.lastIndexOf('.');
        if (dot > 0) s = s.substring(0, dot);
        s = s.replace('_', ' ').replace('-', ' ').trim();
        if (s.equalsIgnoreCase("music")) return "Cozy Garden Theme";
        if (s.isEmpty()) return "Farm Song";
        return s;
    }

    private int clampTrackIndex(int idx) {
        if (playlist.isEmpty()) return 0;
        if (idx < 0) return playlist.size() - 1;
        if (idx >= playlist.size()) return 0;
        return idx;
    }

    public void setEnabled(boolean enabled) {
        this.sfxEnabled = enabled;
    }

    public boolean isEnabled() {
        return sfxEnabled;
    }

    public void setSfxVolume(float vol) {
        this.sfxVolume = Math.max(0f, Math.min(1f, vol));
    }

    public float getSfxVolume() {
        return sfxVolume;
    }

    public void setMusicConfig(boolean enabled, boolean autoReplay, float volume) {
        this.musicEnabled = enabled;
        this.musicAutoReplay = autoReplay;
        this.musicVolume = Math.max(0f, Math.min(1f, volume));
        applyCurrentVolume();
        if (!enabled) {
            pauseMusic();
        }
    }

    public boolean isMusicPlaying() {
        return musicPlaying;
    }

    public synchronized int getTrackCount() {
        return Math.max(1, playlist.size());
    }

    public synchronized int getCurrentTrackIndex() {
        return playlist.isEmpty() ? 0 : clampTrackIndex(currentTrackIndex);
    }

    public synchronized String getCurrentTrackLabel() {
        if (playlist.isEmpty()) {
            return "Cozy Farm Theme (Built-in)";
        }
        TrackEntry tr = playlist.get(clampTrackIndex(currentTrackIndex));
        return tr.label;
    }

    public synchronized boolean isCurrentTrackUploaded() {
        if (playlist.isEmpty()) return false;
        return playlist.get(clampTrackIndex(currentTrackIndex)).isUploaded;
    }

    public synchronized boolean hasUploadedMusic() {
        for (TrackEntry t : playlist) {
            if (t.isUploaded) return true;
        }
        return false;
    }

    public synchronized void addCustomTrack(GardenPersistence.GameData data, String storedFileName, String displayName) {
        String safeFile = new File(storedFileName).getName();
        String label = (displayName == null || displayName.trim().isEmpty()) ? "Custom Song" : displayName.trim();
        data.customTracks.add(new GardenPersistence.CustomTrack(safeFile, label));
        rebuildPlaylist(data);
        currentTrackIndex = Math.max(0, playlist.size() - 1);
        data.selectedTrackIndex = currentTrackIndex;
        stopMusicInternal();
        if (musicEnabled) {
            startMusic();
        }
    }

    public synchronized boolean deleteCurrentCustomTrack(GardenPersistence.GameData data) {
        if (playlist.isEmpty()) return false;
        int idx = clampTrackIndex(currentTrackIndex);
        TrackEntry tr = playlist.get(idx);
        if (!tr.isUploaded) return false;

        stopMusicInternal();
        if (appContext != null) {
            if (CUSTOM_MUSIC_FILENAME.equals(tr.fileName)) {
                File legacy = new File(appContext.getFilesDir(), CUSTOM_MUSIC_FILENAME);
                if (legacy.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    legacy.delete();
                }
            } else {
                File dir = new File(appContext.getFilesDir(), CUSTOM_MUSIC_DIR);
                File target = new File(dir, new File(tr.fileName).getName());
                if (target.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    target.delete();
                }
            }
        }
        for (int i = data.customTracks.size() - 1; i >= 0; i--) {
            if (data.customTracks.get(i).fileName.equals(tr.fileName)) {
                data.customTracks.remove(i);
            }
        }
        rebuildPlaylist(data);
        currentTrackIndex = clampTrackIndex(idx);
        data.selectedTrackIndex = currentTrackIndex;
        if (musicEnabled) {
            startMusic();
        }
        return true;
    }

    public synchronized int nextTrack(GardenPersistence.GameData data) {
        if (playlist.size() <= 1) {
            if (musicEnabled) restartMusic();
            return 0;
        }
        currentTrackIndex = (currentTrackIndex + 1) % playlist.size();
        data.selectedTrackIndex = currentTrackIndex;
        stopMusicInternal();
        if (musicEnabled) {
            startMusic();
        }
        return currentTrackIndex;
    }

    public synchronized int prevTrack(GardenPersistence.GameData data) {
        if (playlist.size() <= 1) {
            if (musicEnabled) restartMusic();
            return 0;
        }
        currentTrackIndex = (currentTrackIndex - 1 + playlist.size()) % playlist.size();
        data.selectedTrackIndex = currentTrackIndex;
        stopMusicInternal();
        if (musicEnabled) {
            startMusic();
        }
        return currentTrackIndex;
    }

    public synchronized void startMusic() {
        if (!musicEnabled || musicPlaying) return;
        if (tryStartMediaPlayer()) {
            musicPlaying = true;
            return;
        }
        startSynthFarmMusic();
        musicPlaying = true;
    }

    public synchronized void restartMusic() {
        stopMusicInternal();
        if (musicEnabled) {
            startMusic();
        }
    }

    public synchronized void pauseMusic() {
        musicPlaying = false;
        stopSynthMusic();
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) {
                    mediaPlayer.pause();
                }
            } catch (Exception ignored) {}
        }
    }

    public synchronized void toggleMusicPlay() {
        if (musicPlaying) {
            pauseMusic();
        } else {
            musicEnabled = true;
            if (mediaPlayer != null) {
                try {
                    applyCurrentVolume();
                    mediaPlayer.start();
                    musicPlaying = true;
                    return;
                } catch (Exception ignored) {
                    releaseMediaPlayer();
                }
            }
            startMusic();
        }
    }

    public void onAppPause() {
        pauseMusic();
    }

    public void onAppResume() {
        if (musicEnabled) {
            startMusic();
        }
    }

    private void applyCurrentVolume() {
        float v = Math.max(0f, Math.min(1f, musicVolume));
        if (mediaPlayer != null) {
            try {
                mediaPlayer.setVolume(v, v);
            } catch (Exception ignored) {}
        }
    }

    private boolean tryStartMediaPlayer() {
        if (appContext == null || playlist.isEmpty()) return false;
        releaseMediaPlayer();
        int idx = clampTrackIndex(currentTrackIndex);
        TrackEntry tr = playlist.get(idx);
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());

            if (tr.isAsset) {
                try (AssetFileDescriptor afd = appContext.getAssets().openFd(tr.path)) {
                    mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
                }
            } else {
                mp.setDataSource(tr.path);
            }

            mp.setLooping(false); // Managed in OnCompletionListener so multi-song auto-advance works cleanly!
            mp.setOnCompletionListener(player -> onTrackFinished(player));
            mp.prepare();
            float v = Math.max(0f, Math.min(1f, musicVolume));
            mp.setVolume(v, v);
            mp.start();
            mediaPlayer = mp;
            return true;
        } catch (Exception e) {
            releaseMediaPlayer();
            return false;
        }
    }

    private synchronized void onTrackFinished(MediaPlayer finishedPlayer) {
        if (!musicEnabled || !musicAutoReplay) {
            musicPlaying = false;
            return;
        }
        if (playlist.size() > 1) {
            currentTrackIndex = (currentTrackIndex + 1) % playlist.size();
            TrackChangeListener l = trackChangeListener;
            if (l != null) {
                l.onTrackChanged(currentTrackIndex);
            }
            stopMusicInternal();
            startMusic();
        } else {
            try {
                finishedPlayer.seekTo(0);
                float v = Math.max(0f, Math.min(1f, musicVolume));
                finishedPlayer.setVolume(v, v);
                finishedPlayer.start();
                musicPlaying = true;
            } catch (Exception e) {
                musicPlaying = false;
            }
        }
    }

    private synchronized void stopMusicInternal() {
        musicPlaying = false;
        stopSynthMusic();
        releaseMediaPlayer();
    }

    private void releaseMediaPlayer() {
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) mediaPlayer.stop();
            } catch (Exception ignored) {}
            try {
                mediaPlayer.release();
            } catch (Exception ignored) {}
            mediaPlayer = null;
        }
    }

    private void startSynthFarmMusic() {
        stopSynthMusic();
        synthShouldRun = true;
        synthMusicThread = new Thread(() -> {
            final int sampleRate = 22050;
            final int[] melody = {
                    523, 659, 784, 659, 880, 784, 659, 587,
                    523, 587, 659, 523, 587, 659, 523, 392,
                    523, 659, 784, 880, 1046, 880, 784, 659,
                    587, 659, 784, 659, 587, 523, 523, 0
            };
            final int[] bass = {
                    262, 0, 196, 0, 220, 0, 196, 0,
                    262, 0, 196, 0, 196, 0, 131, 0,
                    262, 0, 196, 0, 220, 0, 196, 0,
                    196, 0, 196, 0, 262, 0, 262, 0
            };

            int minBuf = AudioTrack.getMinBufferSize(
                    sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            int bufSamples = Math.max(2048, minBuf / 2);

            AudioTrack track = null;
            try {
                track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build())
                        .setAudioFormat(new AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sampleRate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build())
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .setBufferSizeInBytes(bufSamples * 2)
                        .build();
                track.play();

                int noteSamples = (sampleRate * 380) / 1000;
                short[] chunk = new short[1024];

                while (synthShouldRun && musicEnabled) {
                    for (int n = 0; n < melody.length && synthShouldRun && musicEnabled; n++) {
                        double mf = melody[n];
                        double bf = bass[n];
                        int pos = 0;
                        while (pos < noteSamples && synthShouldRun && musicEnabled) {
                            int count = Math.min(chunk.length, noteSamples - pos);
                            for (int i = 0; i < count; i++) {
                                int idx = pos + i;
                                double t = idx / (double) sampleRate;
                                double env = Math.min(1.0, idx / 400.0) * (1.0 - (idx / (double) noteSamples) * 0.72);
                                double mWave = mf > 0 ? (Math.sin(2.0 * Math.PI * mf * t) * 0.65
                                        + Math.sin(4.0 * Math.PI * mf * t) * 0.12) : 0.0;
                                double bWave = bf > 0 ? Math.sin(2.0 * Math.PI * bf * t) * 0.35 : 0.0;
                                double mix = (mWave + bWave) * env * musicVolume * 0.22;
                                chunk[i] = (short) Math.max(-32767, Math.min(32767, mix * 32767.0));
                            }
                            track.write(chunk, 0, count);
                            pos += count;
                        }
                    }
                    if (!musicAutoReplay) {
                        musicPlaying = false;
                        synthShouldRun = false;
                        break;
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (track != null) {
                    try {
                        track.stop();
                        track.release();
                    } catch (Exception ignored) {}
                }
            }
        }, "garden-bgm-thread");
        synthMusicThread.start();
    }

    private void stopSynthMusic() {
        synthShouldRun = false;
        if (synthMusicThread != null) {
            synthMusicThread.interrupt();
            synthMusicThread = null;
        }
    }

    public void playClick() {
        playTone(520, 40, 0.14f);
    }

    public void playPlant() {
        playSequence(new int[]{330, 440}, new int[]{45, 55}, 0.18f);
    }

    public void playWater() {
        playSequence(new int[]{680, 520, 760}, new int[]{35, 35, 50}, 0.14f);
    }

    public void playHarvest() {
        playSequence(new int[]{523, 659, 784}, new int[]{45, 45, 70}, 0.18f);
    }

    public void playGiant() {
        playSequence(new int[]{523, 659, 784, 1046}, new int[]{55, 55, 65, 130}, 0.22f);
    }

    public void playSell() {
        // Silenced so selling crops and gaining/sending coins never spams audio.
    }

    public void playLevelUp() {
        playSequence(new int[]{440, 554, 659, 880}, new int[]{60, 60, 60, 140}, 0.22f);
    }

    public void playError() {
        playSequence(new int[]{240, 180}, new int[]{60, 80}, 0.16f);
    }

    public void setVibrationEnabled(boolean enabled) {
        this.vibrationEnabled = enabled;
    }

    public boolean isVibrationEnabled() {
        return vibrationEnabled;
    }

    public void playChatNotify() {
        playSequence(new int[]{784, 1046}, new int[]{42, 72}, 0.22f);
    }

    public void playGiftNotify() {
        playSequence(new int[]{659, 880, 1175}, new int[]{45, 45, 85}, 0.22f);
    }

    public void playFriendRequestNotify() {
        playSequence(new int[]{523, 659, 988}, new int[]{45, 50, 80}, 0.20f);
    }

    public void vibrateChat() {
        vibratePattern(new long[]{0L, 45L, 55L, 65L});
    }

    public void vibrateSocialAlert() {
        vibratePattern(new long[]{0L, 75L, 65L, 110L});
    }

    @SuppressWarnings("deprecation")
    private Vibrator getVibrator() {
        if (appContext == null) return null;
        if (cachedVibrator != null) return cachedVibrator;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager vm = (VibratorManager) appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                if (vm != null) {
                    cachedVibrator = vm.getDefaultVibrator();
                }
            } else {
                cachedVibrator = (Vibrator) appContext.getSystemService(Context.VIBRATOR_SERVICE);
            }
        } catch (Exception ignored) {}
        return cachedVibrator;
    }

    @SuppressWarnings("deprecation")
    private void vibratePattern(long[] timingsMs) {
        if (!vibrationEnabled || timingsMs == null || timingsMs.length == 0) return;
        try {
            Vibrator v = getVibrator();
            if (v == null || !v.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createWaveform(timingsMs, -1));
            } else {
                v.vibrate(timingsMs, -1);
            }
        } catch (SecurityException ignored) {
        } catch (Exception ignored) {}
    }

    public void shutdown() {
        stopMusicInternal();
        sfxExecutor.shutdownNow();
    }

    private void playTone(int freq, int ms, float vol) {
        playSequence(new int[]{freq}, new int[]{ms}, vol);
    }

    private void playSequence(final int[] freqs, final int[] durationsMs, final float baseVolume) {
        if (!sfxEnabled || sfxVolume <= 0.01f) return;
        final float volume = baseVolume * sfxVolume;
        try {
            sfxExecutor.execute(() -> {
                final int sampleRate = 22050;
                int totalSamples = 0;
                for (int d : durationsMs) {
                    totalSamples += (sampleRate * d) / 1000;
                }
                if (totalSamples <= 0) return;

                short[] pcm = new short[totalSamples];
                int offset = 0;
                for (int n = 0; n < freqs.length; n++) {
                    int count = (sampleRate * durationsMs[n]) / 1000;
                    double freq = freqs[n];
                    for (int i = 0; i < count && offset < totalSamples; i++) {
                        double env = 1.0 - (i / (double) count);
                        double t = i / (double) sampleRate;
                        double wave = Math.sin(2.0 * Math.PI * freq * t);
                        double sample = (wave >= 0 ? 0.65 : -0.65) * 0.5 + wave * 0.5;
                        pcm[offset++] = (short) (sample * env * volume * 32767.0);
                    }
                }

                AudioTrack track = null;
                try {
                    track = new AudioTrack.Builder()
                            .setAudioAttributes(new AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_GAME)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                    .build())
                            .setAudioFormat(new AudioFormat.Builder()
                                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                    .setSampleRate(sampleRate)
                                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                    .build())
                            .setTransferMode(AudioTrack.MODE_STATIC)
                            .setBufferSizeInBytes(pcm.length * 2)
                            .build();
                    track.write(pcm, 0, pcm.length);
                    track.play();
                    Thread.sleep(Math.max(40, (totalSamples * 1000L) / sampleRate + 20));
                } catch (Exception ignored) {
                } finally {
                    if (track != null) {
                        try {
                            track.stop();
                            track.release();
                        } catch (Exception ignored) {}
                    }
                }
            });
        } catch (Exception ignored) {}
    }
}
