package com.azuki.gardensim;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.InputFilter;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

public class MainActivity extends Activity {
    private static final int REQ_PICK_MUSIC = 4091;
    private static final int REQ_POST_NOTIFICATIONS = 4092;
    private static final String PREFS_PERM = "garden_perm_v1";
    private static final String KEY_ASKED_NOTIF = "asked_post_notifications";

    private FrameLayout rootContainer;
    private GardenGameView gameView;
    private View inlineInputBackdrop;
    private EditText inlineInputField;
    private GardenGameView.TextResultCallback pendingInlineCallback;
    private float activeInlineBottomPx = -1f;
    private boolean inlineInputActive = false;
    private GardenGameView.MusicPickCallback pendingMusicCallback;

    private final ViewTreeObserver.OnGlobalLayoutListener keyboardLayoutListener = this::updateKeyboardAvoidance;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
        getWindow().setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
                        | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
        );

        rootContainer = new FrameLayout(this);
        gameView = new GardenGameView(this);
        gameView.setCloudInputDelegate(this::showInlineTextInput);
        gameView.setPasswordInputDelegate(this::showInlinePasswordInput);
        gameView.setMusicPickerDelegate(this::launchMusicPicker);
        gameView.setOpenUrlDelegate(this::openExternalUrl);
        gameView.setNotificationPermissionDelegate(this::requestNotificationPermissionIfNeeded);
        rootContainer.addView(gameView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        inlineInputBackdrop = new View(this);
        inlineInputBackdrop.setBackgroundColor(0x00000000);
        inlineInputBackdrop.setVisibility(View.GONE);
        inlineInputBackdrop.setOnClickListener(v -> finishInlineInput(true));
        rootContainer.addView(inlineInputBackdrop, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        inlineInputField = new EditText(this);
        inlineInputField.setVisibility(View.GONE);
        inlineInputField.setSingleLine(true);
        inlineInputField.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        inlineInputField.setTextColor(0xff000000);
        inlineInputField.setHintTextColor(0xff5a6656);
        inlineInputField.setTypeface(android.graphics.Typeface.SANS_SERIF);
        inlineInputField.setIncludeFontPadding(false);
        inlineInputField.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE
                    || actionId == EditorInfo.IME_ACTION_SEND
                    || actionId == EditorInfo.IME_ACTION_GO
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN)) {
                finishInlineInput(true);
                return true;
            }
            return false;
        });
        inlineInputField.setOnKeyListener((v, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_BACK && event != null && event.getAction() == KeyEvent.ACTION_UP) {
                finishInlineInput(false);
                return true;
            }
            return false;
        });
        rootContainer.addView(inlineInputField, new FrameLayout.LayoutParams(200, 48));
        rootContainer.getViewTreeObserver().addOnGlobalLayoutListener(keyboardLayoutListener);

        setContentView(rootContainer);
        applyImmersiveFullscreen();
        FarmNotificationHelper.ensureChannel(this);
        handleNotificationIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleNotificationIntent(intent);
    }

    private void handleNotificationIntent(Intent intent) {
        if (intent == null || gameView == null) return;
        String target = intent.getStringExtra(FarmNotificationHelper.EXTRA_OPEN_PANEL);
        if (target != null && !target.isEmpty()) {
            intent.removeExtra(FarmNotificationHelper.EXTRA_OPEN_PANEL);
            gameView.openPanelFromNotification(target);
        }
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < 33) return;
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            return;
        }
        SharedPreferences prefs = getSharedPreferences(PREFS_PERM, Context.MODE_PRIVATE);
        if (prefs.getBoolean(KEY_ASKED_NOTIF, false)) {
            return;
        }
        prefs.edit().putBoolean(KEY_ASKED_NOTIF, true).apply();
        try {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_POST_NOTIFICATIONS);
        } catch (Exception ignored) {}
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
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

    private void showInlinePasswordInput(String hint, float screenL, float screenT,
                                         float screenR, float screenB,
                                         GardenGameView.TextResultCallback callback) {
        showInlineTextInputInternal(hint, "", false, false, 64, false, true,
                screenL, screenT, screenR, screenB, true, callback);
    }

    private void showInlineTextInput(String hint, String initialValue,
                                     boolean uppercase, boolean numericOnly,
                                     int maxLength, boolean imeSend, boolean normalFont,
                                     float screenL, float screenT, float screenR, float screenB,
                                     GardenGameView.TextResultCallback callback) {
        showInlineTextInputInternal(hint, initialValue, uppercase, numericOnly, maxLength,
                imeSend, normalFont, screenL, screenT, screenR, screenB, false, callback);
    }

    private void showInlineTextInputInternal(String hint, String initialValue,
                                             boolean uppercase, boolean numericOnly,
                                             int maxLength, boolean imeSend, boolean normalFont,
                                             float screenL, float screenT, float screenR, float screenB,
                                             boolean isPassword,
                                             GardenGameView.TextResultCallback callback) {
        if (rootContainer == null || inlineInputField == null) return;
        if (inlineInputActive) {
            finishInlineInput(false);
        }

        int rootW = Math.max(320, rootContainer.getWidth());
        int rootH = Math.max(200, rootContainer.getHeight());
        float density = getResources().getDisplayMetrics().density;

        int boxW = Math.max((int) (92 * density), Math.round(screenR - screenL));
        int boxH = Math.max((int) (34 * density), Math.round(screenB - screenT));
        boxW = Math.min(boxW, rootW - 8);
        boxH = Math.min(boxH, rootH - 8);

        int left = Math.max(4, Math.min(rootW - boxW - 4, Math.round(screenL)));
        int top = Math.max(4, Math.min(rootH - boxH - 4, Math.round(screenT)));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xfff4efd6);
        bg.setStroke(Math.max(2, Math.round(2f * density)), 0xff5a8a4b);
        bg.setCornerRadius(0f);
        inlineInputField.setBackground(bg);

        int hPad = Math.max(8, Math.round(8f * density));
        inlineInputField.setPadding(hPad, 0, hPad, 0);
        float textPx = Math.max(14f * density * 0.9f, Math.min(24f * density, boxH * 0.48f));
        inlineInputField.setTextSize(TypedValue.COMPLEX_UNIT_PX, textPx);
        inlineInputField.setTypeface(android.graphics.Typeface.SANS_SERIF);

        int limit = Math.max(1, maxLength);
        if (isPassword) {
            inlineInputField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            inlineInputField.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
        } else if (numericOnly) {
            inlineInputField.setInputType(InputType.TYPE_CLASS_NUMBER);
            inlineInputField.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
        } else if (uppercase) {
            inlineInputField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
            inlineInputField.setFilters(new InputFilter[]{new InputFilter.AllCaps(), new InputFilter.LengthFilter(limit)});
        } else {
            inlineInputField.setInputType(InputType.TYPE_CLASS_TEXT);
            inlineInputField.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
        }

        int imeBase = imeSend ? EditorInfo.IME_ACTION_SEND : EditorInfo.IME_ACTION_DONE;
        inlineInputField.setImeOptions(imeBase | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN);

        inlineInputField.setHint(hint != null ? hint : "");
        String init = initialValue != null ? initialValue : "";
        inlineInputField.setText(init);
        inlineInputField.setSelection(init.length());

        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) inlineInputField.getLayoutParams();
        lp.width = boxW;
        lp.height = boxH;
        lp.leftMargin = left;
        lp.topMargin = top;
        inlineInputField.setLayoutParams(lp);

        pendingInlineCallback = callback;
        activeInlineBottomPx = top + boxH;
        inlineInputActive = true;

        inlineInputBackdrop.setVisibility(View.VISIBLE);
        inlineInputField.setVisibility(View.VISIBLE);
        inlineInputField.requestFocus();
        inlineInputField.post(() -> {
            if (!inlineInputActive) return;
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(inlineInputField, InputMethodManager.SHOW_IMPLICIT);
            }
            updateKeyboardAvoidance();
        });
    }

    private void updateKeyboardAvoidance() {
        if (rootContainer == null) return;
        if (!inlineInputActive || activeInlineBottomPx <= 0f) {
            if (rootContainer.getTranslationY() != 0f) {
                rootContainer.setTranslationY(0f);
            }
            return;
        }
        int rootH = rootContainer.getHeight();
        if (rootH <= 0) return;

        int visBottom = rootH;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsets wi = rootContainer.getRootWindowInsets();
            if (wi != null) {
                int imeBottom = wi.getInsets(WindowInsets.Type.ime()).bottom;
                if (imeBottom > 0) {
                    visBottom = rootH - imeBottom;
                }
            }
        }
        if (visBottom == rootH) {
            Rect vis = new Rect();
            rootContainer.getWindowVisibleDisplayFrame(vis);
            if (vis.bottom > 0 && vis.bottom < rootH) {
                visBottom = vis.bottom;
            }
        }

        float pad = 10f * getResources().getDisplayMetrics().density;
        float overflow = activeInlineBottomPx - (visBottom - pad);
        rootContainer.setTranslationY(overflow > 0f ? -overflow : 0f);
    }

    private void finishInlineInput(boolean commit) {
        if (!inlineInputActive) return;
        inlineInputActive = false;
        activeInlineBottomPx = -1f;
        GardenGameView.TextResultCallback cb = pendingInlineCallback;
        pendingInlineCallback = null;
        String text = inlineInputField != null ? inlineInputField.getText().toString() : "";

        if (inlineInputField != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(inlineInputField.getWindowToken(), 0);
            }
            inlineInputField.clearFocus();
            inlineInputField.setVisibility(View.GONE);
        }
        if (inlineInputBackdrop != null) {
            inlineInputBackdrop.setVisibility(View.GONE);
        }
        if (rootContainer != null) {
            rootContainer.setTranslationY(0f);
        }
        if (gameView != null) {
            gameView.requestFocus();
        }
        applyImmersiveFullscreen();

        if (commit && cb != null) {
            cb.onResult(text);
        }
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
        if (inlineInputActive) {
            finishInlineInput(false);
            return;
        }
        if (gameView != null && gameView.handleBackPressed()) {
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onPause() {
        if (inlineInputActive) {
            finishInlineInput(false);
        }
        if (gameView != null) gameView.pauseGame();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (gameView != null) gameView.resumeGame();
    }

    @Override
    protected void onDestroy() {
        if (rootContainer != null) {
            rootContainer.getViewTreeObserver().removeOnGlobalLayoutListener(keyboardLayoutListener);
        }
        super.onDestroy();
    }
}
