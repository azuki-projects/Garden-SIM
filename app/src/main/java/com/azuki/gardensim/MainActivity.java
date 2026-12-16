package com.azuki.gardensim;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.EditText;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

public class MainActivity extends Activity {
    private static final int REQ_PICK_MUSIC = 4091;

    private GardenGameView gameView;
    private GardenGameView.MusicPickCallback pendingMusicCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
        gameView = new GardenGameView(this);
        gameView.setCloudInputDelegate(this::showTextInputDialog);
        gameView.setMusicPickerDelegate(this::launchMusicPicker);
        gameView.setOpenUrlDelegate(this::openExternalUrl);
        setContentView(gameView);
        applyImmersiveFullscreen();
    }

    private void openExternalUrl(String url) {
        if (url == null) return;
        String trimmed = url.trim();
        if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) return;
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(trimmed));
            startActivity(intent);
        } catch (Exception ignored) {}
    }

    private void launchMusicPicker(GardenGameView.MusicPickCallback callback) {
        this.pendingMusicCallback = callback;
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("audio/*");
            startActivityForResult(intent, REQ_PICK_MUSIC);
        } catch (Exception e) {
            if (pendingMusicCallback != null) {
                pendingMusicCallback.onPicked(false, "", "No file picker found");
                pendingMusicCallback = null;
            }
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_MUSIC) {
            GardenGameView.MusicPickCallback cb = pendingMusicCallback;
            pendingMusicCallback = null;
            if (resultCode != RESULT_OK || data == null || data.getData() == null) {
                if (cb != null) cb.onPicked(false, "", "Cancelled");
                applyImmersiveFullscreen();
                return;
            }
            Uri uri = data.getData();
            new Thread(() -> {
                String name = queryDisplayName(uri);
                File musicDir = new File(getFilesDir(), SoundEngine.CUSTOM_MUSIC_DIR);
                if (!musicDir.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    musicDir.mkdirs();
                }
                String safeExt = extractSafeAudioExt(name);
                String storedName = "track_" + System.currentTimeMillis() + safeExt;
                File dest = new File(musicDir, storedName);
                File tmp = new File(musicDir, storedName + ".tmp");
                boolean ok = false;
                try (InputStream in = getContentResolver().openInputStream(uri);
                     FileOutputStream out = new FileOutputStream(tmp)) {
                    if (in != null) {
                        byte[] buf = new byte[16384];
                        int total = 0;
                        int n;
                        final int maxBytes = 50 * 1024 * 1024;
                        while ((n = in.read(buf)) > 0) {
                            total += n;
                            if (total > maxBytes) {
                                throw new IllegalStateException("File too large (max 50MB)");
                            }
                            out.write(buf, 0, n);
                        }
                        out.flush();
                        ok = total > 0 && (!dest.exists() || dest.delete()) && tmp.renameTo(dest);
                    }
                } catch (Exception ignored) {
                    ok = false;
                } finally {
                    if (tmp.exists()) {
                        //noinspection ResultOfMethodCallIgnored
                        tmp.delete();
                    }
                }
                final boolean finalOk = ok;
                final String finalName = name;
                runOnUiThread(() -> {
                    if (cb != null) {
                        cb.onPicked(finalOk, finalOk ? storedName : "", finalOk ? finalName : "Could not read audio file");
                    }
                    applyImmersiveFullscreen();
                });
            }, "music-import-thread").start();
        }
    }

    private String extractSafeAudioExt(String name) {
        if (name == null) return ".audio";
        String lower = name.toLowerCase(java.util.Locale.US);
        if (lower.endsWith(".mp3")) return ".mp3";
        if (lower.endsWith(".ogg")) return ".ogg";
        if (lower.endsWith(".wav")) return ".wav";
        if (lower.endsWith(".m4a")) return ".m4a";
        if (lower.endsWith(".aac")) return ".aac";
        return ".audio";
    }

    private String queryDisplayName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String s = c.getString(idx);
                    if (s != null && !s.trim().isEmpty()) return s.trim();
                }
            }
        } catch (Exception ignored) {}
        return "Custom Track";
    }

    private void showTextInputDialog(String title, String hint, String initialValue,
                                     boolean uppercase, boolean numericOnly, GardenGameView.TextResultCallback callback) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setText(initialValue != null ? initialValue : "");
        input.setSingleLine(true);
        if (numericOnly) {
            input.setInputType(InputType.TYPE_CLASS_NUMBER);
            input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(10)});
        } else if (uppercase) {
            input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
            input.setFilters(new InputFilter[]{new InputFilter.AllCaps(), new InputFilter.LengthFilter(16)});
        } else {
            input.setInputType(InputType.TYPE_CLASS_TEXT);
            input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(48)});
        }

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(input)
                .setPositiveButton("OK", (d, w) -> {
                    if (callback != null) {
                        callback.onResult(input.getText().toString());
                    }
                    applyImmersiveFullscreen();
                })
                .setNegativeButton("Cancel", (d, w) -> applyImmersiveFullscreen())
                .setOnDismissListener(d -> applyImmersiveFullscreen())
                .show();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            applyImmersiveFullscreen();
        }
    }

    @SuppressWarnings("deprecation")
    private void applyImmersiveFullscreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            );
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (gameView != null && gameView.handleBackPressed()) {
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onPause() {
        if (gameView != null) gameView.pauseGame();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (gameView != null) gameView.resumeGame();
    }
}
