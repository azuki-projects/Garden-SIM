package com.azuki.gardensim;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.MediaPlayer;

import java.io.File;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SoundEngine {
    public static final String CUSTOM_MUSIC_FILENAME = "custom_bgm.audio";

    private final ExecutorService sfxExecutor = Executors.newSingleThreadExecutor();

    private Context appContext;
    private volatile boolean sfxEnabled = true;
    private volatile float sfxVolume = 0.85f;

    private volatile boolean musicEnabled = true;
    private volatile boolean musicAutoReplay = true;
    private volatile float musicVolume = 0.75f;
    private volatile boolean musicPlaying = false;
    private volatile String customTrackLabel = "";
    private volatile String bundledAssetName = "";

    private MediaPlayer mediaPlayer = null;
    private Thread synthMusicThread = null;
    private volatile boolean synthShouldRun = false;

    public void init(Context context, String customMusicName) {
        this.appContext = context.getApplicationContext();
        this.customTrackLabel = customMusicName != null ? customMusicName : "";
        detectBundledAsset();
    }

    private void detectBundledAsset() {
        bundledAssetName = "";
        if (appContext == null) return;
        try {
            String[] files = appContext.getAssets().list("music");
            if (files != null) {
                for (String f : files) {
                    String lower = f.toLowerCase(Locale.US);
                    if (lower.endsWith(".mp3") || lower.endsWith(".ogg")
                            || lower.endsWith(".wav") || lower.endsWith(".m4a")
                            || lower.endsWith(".aac")) {
                        bundledAssetName = "music/" + f;
                        break;
                    }
                }
            }
        } catch (Exception ignored) {}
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

    public String getCurrentTrackLabel() {
        if (appContext != null) {
            File custom = new File(appContext.getFilesDir(), CUSTOM_MUSIC_FILENAME);
            if (custom.exists() && custom.length() > 0) {
                return customTrackLabel.isEmpty() ? "Uploaded Music" : customTrackLabel;
            }
        }
        if (!bundledAssetName.isEmpty()) {
            int slash = bundledAssetName.lastIndexOf('/');
            return slash >= 0 ? bundledAssetName.substring(slash + 1) : bundledAssetName;
        }
        return "Cozy Farm Theme (Built-in)";
    }

    public boolean hasUploadedMusic() {
        if (appContext == null) return false;
        File custom = new File(appContext.getFilesDir(), CUSTOM_MUSIC_FILENAME);
        return custom.exists() && custom.length() > 0;
    }

    public void reloadCustomMusic(String displayName) {
        this.customTrackLabel = displayName != null ? displayName : "";
        stopMusicInternal();
        if (musicEnabled) {
            startMusic();
        }
    }

    public void clearCustomMusic() {
        this.customTrackLabel = "";
        stopMusicInternal();
        if (appContext != null) {
            File custom = new File(appContext.getFilesDir(), CUSTOM_MUSIC_FILENAME);
            if (custom.exists()) {
                //noinspection ResultOfMethodCallIgnored
                custom.delete();
            }
        }
        if (musicEnabled) {
            startMusic();
        }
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
        if (appContext == null) return false;
        releaseMediaPlayer();
        File custom = new File(appContext.getFilesDir(), CUSTOM_MUSIC_FILENAME);
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());

            if (custom.exists() && custom.length() > 0) {
                mp.setDataSource(custom.getAbsolutePath());
            } else if (!bundledAssetName.isEmpty()) {
                try (AssetFileDescriptor afd = appContext.getAssets().openFd(bundledAssetName)) {
                    mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
                }
            } else {
                mp.release();
                return false;
            }

            mp.setLooping(false); // Managed in OnCompletionListener so auto-replay toggle works cleanly!
            mp.setOnCompletionListener(player -> {
                if (musicEnabled && musicAutoReplay) {
                    try {
                        player.seekTo(0);
                        float v = Math.max(0f, Math.min(1f, musicVolume));
                        player.setVolume(v, v);
                        player.start();
                        musicPlaying = true;
                    } catch (Exception e) {
                        musicPlaying = false;
                    }
                } else {
                    musicPlaying = false;
                }
            });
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
            // Gentle 16-beat cozy farm pentatonic melody (Hz)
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
                    // If auto-replay is off, stop once the track finishes playing!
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
        playSequence(new int[]{880, 1175}, new int[]{50, 100}, 0.20f);
    }

    public void playLevelUp() {
        playSequence(new int[]{440, 554, 659, 880}, new int[]{60, 60, 60, 140}, 0.22f);
    }

    public void playError() {
        playSequence(new int[]{240, 180}, new int[]{60, 80}, 0.16f);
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
