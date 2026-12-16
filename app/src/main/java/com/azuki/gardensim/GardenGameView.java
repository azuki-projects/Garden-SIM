package com.azuki.gardensim;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class GardenGameView extends View {
    public interface CloudInputDelegate {
        void promptText(String title, String hint, String initialValue, boolean uppercase, TextResultCallback callback);
    }

    public interface TextResultCallback {
        void onResult(String value);
    }

    public interface MusicPickerDelegate {
        void pickMusicFile(MusicPickCallback callback);
    }

    public interface MusicPickCallback {
        void onPicked(boolean ok, String nameOrError);
    }

    private final Paint paint = new Paint();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random rng = new Random();

    private final GardenPersistence persistence;
    private final GardenPersistence.GameData data;
    private final SoundEngine sound = new SoundEngine();
    private final CloudGiftClient cloudClient = new CloudGiftClient();

    private final LoadingSceneRenderer loadingRenderer = new LoadingSceneRenderer();
    private final GardenWorldRenderer worldRenderer = new GardenWorldRenderer();
    private final GardenPanelRenderer panelRenderer = new GardenPanelRenderer();
    private final CloudSocialPanelRenderer socialRenderer = new CloudSocialPanelRenderer();

    private CloudInputDelegate inputDelegate;
    private MusicPickerDelegate musicPickerDelegate;

    private Bitmap kenneyAtlas;
    private Bitmap extrasAtlas;
    private Bitmap loadingBackdrop;

    private final List<GardenModels.AnimalEntity> animals = new ArrayList<>();
    private final List<GardenModels.Particle> particles = new ArrayList<>();
    private final List<GardenModels.FloatingText> popups = new ArrayList<>();
    private final List<CloudGiftClient.InboxGift> inboxGifts = new ArrayList<>();
    private final List<CloudGiftClient.LeaderboardEntry> leaderboardEntries = new ArrayList<>();

    private boolean inLoading = true;
    private float loadProgress = 0f;
    private float elapsedSec = 0f;
    private float autoSaveAccumSec = 0f;
    private long lastFrameMs = System.currentTimeMillis();
    private int offlineGrownOnLoad = 0;

    private int activePanel = GardenPanelRenderer.TAB_GARDEN;
    private int shopSubTab = GardenPanelRenderer.SHOP_SUB_SEEDS;
    private int panelScroll = 0;
    private int selectedPlot = -1;
    private GardenModels.Tool activeTool = GardenModels.Tool.PLANT_HARVEST;
    private GardenModels.InvSlot activeSlot = null;

    // Dynamic inventory, hotbar, prop, and settings slider drag state
    private int draggingInvIdx = -1;
    private boolean bagDragged = false;
    private GardenModels.InvSlot hotbarCandidateSlot = null;
    private GardenModels.InvSlot hotbarDraggingSlot = null;
    private int draggingPropIdx = -1;
    private boolean propDragged = false;
    private int draggingSlider = -1; // 0=musicVol, 1=sfxVol, 2=mainScale, 3=popupScale
    private float dragX = 0f, dragY = 0f;

    private int socialSubTab = CloudSocialPanelRenderer.SUB_INBOX;
    private int socialScroll = 0;
    private String recipientCloudId = "";
    private String recipientPreview = "";
    private int selectedGiftOpt = CloudSocialPanelRenderer.GIFT_OPT_COINS;
    private String giftNote = "Happy farming!";
    private String cloudStatus = "";
    private boolean cloudBusy = false;

    private float camX = 0f, camY = 0f;
    private float downX = 0f, downY = 0f, startX = 0f, startY = 0f;
    private boolean moved = false;
    private boolean paused = false;

    private final Runnable loop = new Runnable() {
        @Override
        public void run() {
            if (!paused) {
                stepSimulation();
                invalidate();
                handler.postDelayed(this, 33);
            }
        }
    };

    public GardenGameView(Context context) {
        super(context);
        PixelFontHelper.init(context);

        paint.setAntiAlias(false);
        paint.setFilterBitmap(false);
        paint.setDither(false);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);

        persistence = new GardenPersistence(context);
        long beforeLoadSaved = context.getSharedPreferences("garden_sim_save_v3", Context.MODE_PRIVATE)
                .getLong("last_saved", System.currentTimeMillis());
        data = persistence.load();
        if (System.currentTimeMillis() - beforeLoadSaved > 5000L) {
            for (GardenModels.PlotState p : data.plots) {
                if (p.isRipe()) offlineGrownOnLoad++;
            }
        }
        syncDefaultActiveSlot();

        sound.init(context, data.customMusicName);
        sound.setEnabled(data.soundEnabled);
        sound.setSfxVolume(data.sfxVolume);
        sound.setMusicConfig(data.musicEnabled, data.musicAutoReplay, data.musicVolume);

        loadBitmaps(context);
        initAnimals();

        lastFrameMs = System.currentTimeMillis();
        handler.post(loop);
    }

    private void syncDefaultActiveSlot() {
        if (!data.dynamicInv.isEmpty()) {
            if (activeSlot != null && GardenPersistence.getCountForSlot(data, activeSlot) > 0) {
                if (activeSlot.kind == GardenModels.InvKind.SEED) {
                    data.selectedSeed = activeSlot.itemIndex;
                }
                return;
            }
            activeSlot = data.dynamicInv.get(0);
            if (activeSlot.kind == GardenModels.InvKind.SEED) {
                data.selectedSeed = activeSlot.itemIndex;
            }
        } else {
            activeSlot = null;
        }
    }

    private void loadBitmaps(Context context) {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inScaled = false;
        try {
            kenneyAtlas = BitmapFactory.decodeStream(context.getAssets().open("sprites/kenney_tiny_farm.png"), null, opts);
        } catch (Exception ignored) {}
        try {
            extrasAtlas = BitmapFactory.decodeStream(context.getAssets().open("sprites/garden_extras.png"), null, opts);
        } catch (Exception ignored) {}
        try {
            loadingBackdrop = BitmapFactory.decodeResource(context.getResources(), R.drawable.img_loading_backdrop, opts);
        } catch (Exception ignored) {}
    }

    private void initAnimals() {
        animals.add(new GardenModels.AnimalEntity(120, "BAA!", -0.18f, 0.92f, 0.018f, 0.004f, 0.0f));
        animals.add(new GardenModels.AnimalEntity(121, "MOO!", 1.15f, 0.85f, -0.015f, 0.005f, 1.5f));
        animals.add(new GardenModels.AnimalEntity(122, "CLUCK!", 1.05f, 0.12f, -0.020f, -0.006f, 3.0f));
    }

    public void pauseGame() {
        paused = true;
        handler.removeCallbacks(loop);
        sound.onAppPause();
        persistence.save(data);
    }

    public void resumeGame() {
        paused = false;
        int newlyRipe = GardenPersistence.applyOfflineGrowth(data, System.currentTimeMillis());
        if (newlyRipe > 0 && !inLoading && getWidth() > 0) {
            spawnPopup(getWidth() * 0.5f, 108f, newlyRipe + " CROP(S) GREW OFFLINE!", 0xffa6f77b);
        }
        if (!inLoading) {
            sound.onAppResume();
        }
        lastFrameMs = System.currentTimeMillis();
        handler.removeCallbacks(loop);
        handler.post(loop);
    }

    public boolean handleBackPressed() {
        if (inLoading) {
            if (loadingRenderer.isShowingCredits()) {
                loadingRenderer.setShowCreditsModal(false);
                invalidate();
                return true;
            }
            return false;
        }
        if (activePanel != GardenPanelRenderer.TAB_GARDEN) {
            activePanel = GardenPanelRenderer.TAB_GARDEN;
            panelScroll = 0;
            socialScroll = 0;
            draggingInvIdx = -1;
            draggingSlider = -1;
            invalidate();
            return true;
        }
        return false;
    }

    public void setCloudInputDelegate(CloudInputDelegate delegate) {
        this.inputDelegate = delegate;
    }

    public void setMusicPickerDelegate(MusicPickerDelegate delegate) {
        this.musicPickerDelegate = delegate;
    }

    @Override
    protected void onDetachedFromWindow() {
        handler.removeCallbacks(loop);
        persistence.save(data);
        sound.shutdown();
        cloudClient.shutdown();
        super.onDetachedFromWindow();
    }

    private float mainScale() {
        return Math.max(0.75f, Math.min(1.30f, data.mainUiScale));
    }

    private float popupScale() {
        return Math.max(0.75f, Math.min(1.30f, data.popupUiScale));
    }

    private float toPopupX(float screenX, int w) {
        float ps = popupScale();
        return w * 0.5f + (screenX - w * 0.5f) / ps;
    }

    private float toPopupY(float screenY, int h) {
        float ps = popupScale();
        return h * 0.5f + (screenY - h * 0.5f) / ps;
    }

    private void stepSimulation() {
        long now = System.currentTimeMillis();
        float dt = Math.min(0.25f, Math.max(0.005f, (now - lastFrameMs) / 1000f));
        lastFrameMs = now;
        elapsedSec += dt;

        if (inLoading) {
            if (loadProgress < 1.0f) {
                loadProgress = Math.min(1.0f, loadProgress + dt / 3.1f);
            }
            return;
        }

        autoSaveAccumSec += dt;
        if (autoSaveAccumSec >= 5.0f) {
            autoSaveAccumSec = 0f;
            persistence.save(data);
        }

        if (now - data.weatherChangedAt > 75_000L) {
            data.weatherIndex = (data.weatherIndex + 1 + rng.nextInt(GardenModels.WeatherType.values().length - 1))
                    % GardenModels.WeatherType.values().length;
            data.weatherChangedAt = now;
            GardenModels.WeatherType newW = GardenModels.WeatherType.values()[data.weatherIndex];
            spawnPopup(getWidth() * 0.5f, 92f, "WEATHER: " + newW.label, 0xffbdeeff);
            if (newW == GardenModels.WeatherType.RAINY) {
                for (GardenModels.PlotState p : data.plots) {
                    if (!p.isEmpty()) p.watered = true;
                }
            }
        }

        if (now - data.surgeChangedAt > 120_000L) {
            data.surgeCropIndex = rng.nextInt(GardenModels.CropType.values().length);
            data.surgeChangedAt = now;
        }

        GardenModels.WeatherType weather = GardenModels.WeatherType.values()[data.weatherIndex];
        long dtMs = (long) (dt * 1000f);
        for (GardenModels.PlotState p : data.plots) {
            if (p.cropIndex >= 0 && p.progress < 1f) {
                GardenModels.CropType ct = GardenModels.CropType.values()[p.cropIndex];
                float speed = weather.growMultiplier * (p.watered ? 1.50f : 1.0f) * (p.fertilized ? 1.15f : 1.0f);
                p.progress = Math.min(1f, p.progress + (dtMs * speed) / (float) ct.growMs);
            }
        }

        for (GardenModels.AnimalEntity a : animals) {
            a.xNorm += a.vx * dt;
            a.yNorm += a.vy * dt;
            if (a.xNorm < -0.35f || a.xNorm > 1.35f) a.vx = -a.vx;
            if (a.yNorm < -0.05f || a.yNorm > 1.15f) a.vy = -a.vy;
            a.xNorm = Math.max(-0.35f, Math.min(1.35f, a.xNorm));
            a.yNorm = Math.max(-0.05f, Math.min(1.15f, a.yNorm));
        }

        Iterator<GardenModels.Particle> pIt = particles.iterator();
        while (pIt.hasNext()) {
            GardenModels.Particle pt = pIt.next();
            pt.life -= dt;
            if (pt.life <= 0f) {
                pIt.remove();
            } else {
                pt.x += pt.vx * dt;
                pt.y += pt.vy * dt;
                pt.vy += 85f * dt;
            }
        }

        Iterator<GardenModels.FloatingText> fIt = popups.iterator();
        while (fIt.hasNext()) {
            GardenModels.FloatingText ft = fIt.next();
            ft.life -= dt;
            if (ft.life <= 0f) {
                fIt.remove();
            } else {
                ft.y += ft.vy * dt;
            }
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        if (inLoading) {
            loadingRenderer.draw(c, paint, loadingBackdrop, kenneyAtlas, extrasAtlas,
                    w, h, elapsedSec, loadProgress);
            return;
        }

        float basketKg = currentBasketKg();
        float maxKg = maxBasketKg();

        worldRenderer.draw(c, paint, kenneyAtlas, extrasAtlas, data, w, h,
                camX, camY, elapsedSec, selectedPlot, activeTool, activeSlot,
                draggingPropIdx, animals, particles, popups);

        panelRenderer.drawHudAndNav(c, paint, kenneyAtlas, extrasAtlas, data, w, h,
                activePanel, activeTool, activeSlot, basketKg, maxKg, inboxGifts.size());

        if (activePanel == GardenPanelRenderer.TAB_GARDEN && hotbarDraggingSlot != null) {
            PixelArtDraw.drawPixelFrame(c, paint, dragX - 28, dragY - 28, dragX + 28, dragY + 28,
                    0xdd4a733f, 0xff142116, 0xffb3f27c, 0xff213623, 3f);
            GardenPanelRenderer.drawInvSlotIcon(c, paint, kenneyAtlas, extrasAtlas,
                    hotbarDraggingSlot, dragX - 20, dragY - 20, 40f);
        }

        if (activePanel == GardenPanelRenderer.PANEL_SOCIAL) {
            socialRenderer.draw(c, paint, kenneyAtlas, extrasAtlas, data, w, h,
                    socialSubTab, socialScroll, inboxGifts, leaderboardEntries,
                    recipientCloudId, recipientPreview, selectedGiftOpt, giftNote,
                    cloudStatus, cloudBusy);
        } else {
            panelRenderer.drawActivePanel(c, paint, kenneyAtlas, extrasAtlas, data, sound, w, h,
                    activePanel, shopSubTab, panelScroll, draggingInvIdx, dragX, dragY,
                    basketKg, maxKg, loadingRenderer);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        int action = e.getActionMasked();
        int w = getWidth(), h = getHeight();
        float ms = mainScale();
        float topLimitY = 78f * ms;
        float navScreenTopY = h - 60f * ms;
        float dockScreenTopY = h - 122f * ms;

        if (inLoading) {
            if (action == MotionEvent.ACTION_UP) {
                int res = loadingRenderer.handleTap(x, y, loadProgress);
                if (res == 1) {
                    inLoading = false;
                    sound.playLevelUp();
                    if (data.musicEnabled) {
                        sound.startMusic();
                    }
                    if (offlineGrownOnLoad > 0) {
                        spawnPopup(w * 0.5f, h * 0.42f,
                                "WELCOME BACK! " + offlineGrownOnLoad + " RIPE CROP(S) GREW OFFLINE!", 0xffa6f77b);
                    } else {
                        spawnPopup(w * 0.5f, h * 0.45f, "WELCOME TO YOUR FARM!", 0xffffe582);
                    }
                    refreshInboxSilently();
                    refreshLeaderboardSilently();
                    invalidate();
                } else if (res == 2) {
                    sound.playClick();
                    invalidate();
                }
            }
            return true;
        }

        if (action == MotionEvent.ACTION_DOWN) {
            downX = x;
            downY = y;
            startX = x;
            startY = y;
            moved = false;
            draggingInvIdx = -1;
            bagDragged = false;
            hotbarCandidateSlot = null;
            hotbarDraggingSlot = null;
            draggingPropIdx = -1;
            propDragged = false;
            draggingSlider = -1;

            if (activePanel == GardenPanelRenderer.TAB_BAG) {
                float pxT = toPopupX(x, w);
                float pyT = toPopupY(y, h);
                int cellIdx = hitTestBagCell(pxT, pyT, w, h);
                if (cellIdx >= 0 && cellIdx < data.dynamicInv.size()) {
                    draggingInvIdx = cellIdx;
                    dragX = pxT;
                    dragY = pyT;
                    invalidate();
                }
                return true;
            }

            if (activePanel == GardenPanelRenderer.PANEL_SETTINGS) {
                float pxT = toPopupX(x, w);
                float pyT = toPopupY(y, h);
                int hitSlider = hitTestSettingsSlider(pxT, pyT, w, h);
                if (hitSlider >= 0) {
                    draggingSlider = hitSlider;
                    applySettingsSlider(hitSlider, pxT, w);
                    invalidate();
                }
                return true;
            }

            if (activePanel == GardenPanelRenderer.TAB_GARDEN) {
                if (y >= dockScreenTopY && y < navScreenTopY) {
                    float vx = x / ms;
                    int hIdx = hitTestHotbarSlot(vx, w / ms);
                    if (hIdx >= 0 && hIdx < data.dynamicInv.size()) {
                        hotbarCandidateSlot = data.dynamicInv.get(hIdx);
                        dragX = x;
                        dragY = y;
                    }
                } else if (y > topLimitY && y < dockScreenTopY) {
                    int pHit = worldRenderer.hitTestPropIndex(data.placedProps, x, y);
                    if (pHit >= 0 && activeTool != GardenModels.Tool.CLEAR) {
                        draggingPropIdx = pHit;
                    }
                }
            }
            return true;
        }

        if (action == MotionEvent.ACTION_MOVE) {
            if (activePanel == GardenPanelRenderer.TAB_BAG && draggingInvIdx >= 0) {
                dragX = toPopupX(x, w);
                dragY = toPopupY(y, h);
                if (Math.abs(x - startX) > 10f || Math.abs(y - startY) > 10f) {
                    bagDragged = true;
                }
                invalidate();
                return true;
            }

            if (activePanel == GardenPanelRenderer.PANEL_SETTINGS && draggingSlider >= 0) {
                applySettingsSlider(draggingSlider, toPopupX(x, w), w);
                invalidate();
                return true;
            }

            if (activePanel == GardenPanelRenderer.TAB_GARDEN) {
                if (hotbarCandidateSlot != null) {
                    if (y < dockScreenTopY - 4f || Math.hypot(x - startX, y - startY) > 18f) {
                        hotbarDraggingSlot = hotbarCandidateSlot;
                        dragX = x;
                        dragY = y;
                        invalidate();
                        return true;
                    }
                }

                if (draggingPropIdx >= 0 && draggingPropIdx < data.placedProps.size()) {
                    if (Math.hypot(x - startX, y - startY) > 10f) {
                        propDragged = true;
                    }
                    if (propDragged) {
                        float propSize = Math.min(worldRenderer.plotW, worldRenderer.plotH) * 0.68f;
                        GardenModels.DecorProp pr = data.placedProps.get(draggingPropIdx);
                        pr.gridX = Math.max(-4.5f, Math.min(8.5f,
                                (x - propSize * 0.5f - worldRenderer.originX) / worldRenderer.plotW));
                        pr.gridY = Math.max(-1.5f, Math.min(5.5f,
                                (y - propSize * 0.5f - worldRenderer.originY) / worldRenderer.plotH));
                        invalidate();
                        return true;
                    }
                }

                if (startY > topLimitY && startY < dockScreenTopY) {
                    float dx = x - downX, dy = y - downY;
                    if (Math.abs(x - startX) > 8f || Math.abs(y - startY) > 8f) moved = true;
                    if (moved) {
                        camX = Math.max(-280f, Math.min(280f, camX + dx));
                        camY = Math.max(-180f, Math.min(180f, camY + dy));
                        invalidate();
                    }
                    downX = x;
                    downY = y;
                }
            }
            return true;
        }

        if (action == MotionEvent.ACTION_UP) {
            if (activePanel == GardenPanelRenderer.TAB_BAG && draggingInvIdx >= 0) {
                float pxT = toPopupX(x, w);
                float pyT = toPopupY(y, h);
                if (bagDragged) {
                    int targetIdx = hitTestBagCell(pxT, pyT, w, h);
                    if (targetIdx >= 0 && !data.dynamicInv.isEmpty()) {
                        targetIdx = Math.min(data.dynamicInv.size() - 1, targetIdx);
                        if (targetIdx != draggingInvIdx) {
                            GardenModels.InvSlot movedSlot = data.dynamicInv.remove(draggingInvIdx);
                            data.dynamicInv.add(targetIdx, movedSlot);
                            sound.playClick();
                            persistence.save(data);
                        }
                    }
                } else {
                    GardenModels.InvSlot tappedSlot = data.dynamicInv.get(draggingInvIdx);
                    equipInventorySlot(tappedSlot);
                    activePanel = GardenPanelRenderer.TAB_GARDEN;
                    sound.playClick();
                    persistence.save(data);
                }
                draggingInvIdx = -1;
                bagDragged = false;
                invalidate();
                return true;
            }

            if (activePanel == GardenPanelRenderer.PANEL_SETTINGS && draggingSlider >= 0) {
                draggingSlider = -1;
                persistence.save(data);
                invalidate();
                return true;
            }

            if (activePanel == GardenPanelRenderer.TAB_GARDEN && hotbarDraggingSlot != null) {
                applyDraggedHotbarSlot(hotbarDraggingSlot, x, y);
                hotbarCandidateSlot = null;
                hotbarDraggingSlot = null;
                persistence.save(data);
                invalidate();
                return true;
            }

            if (activePanel == GardenPanelRenderer.TAB_GARDEN && draggingPropIdx >= 0 && propDragged) {
                draggingPropIdx = -1;
                propDragged = false;
                sound.playClick();
                persistence.save(data);
                invalidate();
                return true;
            }
            draggingPropIdx = -1;
            propDragged = false;
            hotbarCandidateSlot = null;

            if (moved) {
                persistence.save(data);
                return true;
            }

            handleTap(x, y);
            persistence.save(data);
            invalidate();
            return true;
        }
        return true;
    }

    private int hitTestSettingsSlider(float pxT, float pyT, int w, int h) {
        float px = panelRenderer.panelX(w);
        float py = panelRenderer.panelY(h);
        float pw = panelRenderer.panelW(w);
        float barL = px + 180f;
        float barR = px + pw - 160f;
        if (pxT < barL || pxT > barR) return -1;

        float vT = py + 134f;
        if (pyT >= vT + 6f && pyT <= vT + 40f) return 0; // Music Vol
        if (pyT >= vT + 46f && pyT <= vT + 80f) return 1; // SFX Vol

        float sT = py + 224f;
        if (pyT >= sT + 6f && pyT <= sT + 40f) return 2; // Main Scale
        if (pyT >= sT + 46f && pyT <= sT + 80f) return 3; // Popup Scale
        return -1;
    }

    private void applySettingsSlider(int sliderIdx, float pxT, int w) {
        float px = panelRenderer.panelX(w);
        float pw = panelRenderer.panelW(w);
        float barL = px + 184f;
        float barR = px + pw - 164f;
        float frac = Math.max(0f, Math.min(1f, (pxT - barL) / Math.max(10f, barR - barL)));
        if (sliderIdx == 0) {
            data.musicVolume = frac;
            if (frac > 0.01f && !data.musicEnabled) {
                data.musicEnabled = true;
                sound.setMusicConfig(true, data.musicAutoReplay, data.musicVolume);
                sound.startMusic();
            } else {
                sound.setMusicConfig(data.musicEnabled, data.musicAutoReplay, data.musicVolume);
            }
        } else if (sliderIdx == 1) {
            data.sfxVolume = frac;
            data.soundEnabled = frac > 0.01f;
            sound.setEnabled(data.soundEnabled);
            sound.setSfxVolume(data.sfxVolume);
        } else if (sliderIdx == 2) {
            data.mainUiScale = Math.round((0.75f + frac * 0.55f) * 20f) / 20f;
        } else if (sliderIdx == 3) {
            data.popupUiScale = Math.round((0.75f + frac * 0.55f) * 20f) / 20f;
        }
    }

    private void equipInventorySlot(GardenModels.InvSlot slot) {
        if (slot == null) return;
        activeSlot = slot;
        activeTool = GardenModels.Tool.PLANT_HARVEST;
        if (slot.kind == GardenModels.InvKind.SEED) {
            data.selectedSeed = slot.itemIndex;
        }
    }

    private void applyDraggedHotbarSlot(GardenModels.InvSlot slot, float x, float y) {
        float ms = mainScale();
        if (y <= 78f * ms || y >= getHeight() - 122f * ms) return;
        if (slot.kind == GardenModels.InvKind.SEED) {
            int plotIdx = worldRenderer.hitTestPlotIndex(data.plots, x, y);
            if (plotIdx >= 0) {
                GardenModels.PlotState p = data.plots.get(plotIdx);
                float px = worldRenderer.originX + p.col * worldRenderer.plotW + worldRenderer.plotW * 0.5f;
                float py = worldRenderer.originY + p.row * worldRenderer.plotH + worldRenderer.plotH * 0.4f;
                if (p.hasWeed) {
                    spawnPopup(px, py - 10f, "CLEAR WEED FIRST!", 0xffffb38a);
                    sound.playError();
                } else if (!p.isEmpty()) {
                    spawnPopup(px, py - 10f, "PLOT ALREADY PLANTED", 0xffffe582);
                    sound.playError();
                } else if (data.seeds[slot.itemIndex] > 0) {
                    data.seeds[slot.itemIndex]--;
                    data.selectedSeed = slot.itemIndex;
                    p.cropIndex = slot.itemIndex;
                    p.progress = 0f;
                    if (GardenModels.WeatherType.values()[data.weatherIndex] == GardenModels.WeatherType.RAINY) {
                        p.watered = true;
                    }
                    GardenPersistence.rebuildDynamicInv(data);
                    syncDefaultActiveSlot();
                    spawnBurst(px, py, 0xff9b6940, 10);
                    spawnPopup(px, py - 8f, "PLANTED!", 0xffc6f59e);
                    sound.playPlant();
                }
            } else {
                spawnPopup(x, y - 12f, "DROP SEED ON A SOIL PLOT", 0xffffe599);
                sound.playError();
            }
        } else if (slot.kind == GardenModels.InvKind.COMPOST) {
            int plotIdx = worldRenderer.hitTestPlotIndex(data.plots, x, y);
            if (plotIdx >= 0) {
                GardenModels.PlotState p = data.plots.get(plotIdx);
                float px = worldRenderer.originX + p.col * worldRenderer.plotW + worldRenderer.plotW * 0.5f;
                float py = worldRenderer.originY + p.row * worldRenderer.plotH + worldRenderer.plotH * 0.4f;
                if (p.fertilized) {
                    spawnPopup(px, py - 10f, "ALREADY BOOSTED", 0xffffe582);
                    sound.playClick();
                } else if (data.fertilizerCount > 0) {
                    data.fertilizerCount--;
                    p.fertilized = true;
                    GardenPersistence.rebuildDynamicInv(data);
                    syncDefaultActiveSlot();
                    spawnBurst(px, py, 0xffffdd55, 12);
                    spawnPopup(px, py - 10f, "GIANT BOOST!", 0xffffe366);
                    sound.playPlant();
                }
            }
        } else if (slot.kind == GardenModels.InvKind.DECOR) {
            placeDecorAt(slot.itemIndex, x, y);
        }
    }

    private void placeDecorAt(int decorIdx, float x, float y) {
        if (decorIdx < 0 || decorIdx >= data.decorBag.length || data.decorBag[decorIdx] <= 0) return;
        if (worldRenderer.hitTestBarn(x, y) || worldRenderer.hitTestMarket(x, y)
                || worldRenderer.hitTestPlotIndex(data.plots, x, y) >= 0) {
            spawnPopup(x, y - 10f, "PLACE DECOR ON GRASS", 0xffffb38a);
            sound.playError();
            return;
        }
        float propSize = Math.min(worldRenderer.plotW, worldRenderer.plotH) * 0.68f;
        float gx = Math.max(-4.5f, Math.min(8.5f, (x - propSize * 0.5f - worldRenderer.originX) / worldRenderer.plotW));
        float gy = Math.max(-1.5f, Math.min(5.5f, (y - propSize * 0.5f - worldRenderer.originY) / worldRenderer.plotH));
        GardenModels.DecorType dt = GardenModels.DecorType.values()[decorIdx];
        data.decorBag[decorIdx]--;
        data.placedProps.add(new GardenModels.DecorProp(dt, gx, gy));
        GardenPersistence.rebuildDynamicInv(data);
        syncDefaultActiveSlot();
        spawnBurst(x, y, 0xffffea85, 10);
        spawnPopup(x, y - 14f, "PLACED " + dt.displayName.toUpperCase(Locale.US) + "!", 0xffd7ff99);
        sound.playPlant();
    }

    private int hitTestBagCell(float pxT, float pyT, int w, int h) {
        float px = panelRenderer.panelX(w);
        float py = panelRenderer.panelY(h);
        float pw = panelRenderer.panelW(w);
        float ph = panelRenderer.panelH(h);
        int cols = 5, rows = 3;
        float gridT = py + 86f;
        float cellW = (pw - 44f - (cols - 1) * 6f) / cols;
        float cellH = (ph - 104f - (rows - 1) * 6f) / rows;
        if (pxT < px + 22f || pxT > px + pw - 22f || pyT < gridT || pyT > gridT + rows * (cellH + 6f)) {
            return -1;
        }
        int col = Math.max(0, Math.min(cols - 1, (int) ((pxT - (px + 22f)) / (cellW + 6f))));
        int row = Math.max(0, Math.min(rows - 1, (int) ((pyT - gridT) / (cellH + 6f))));
        return row * cols + col;
    }

    private int hitTestHotbarSlot(float vx, float vw) {
        float dockW = Math.min(620f, vw - 20f);
        float sx = (vw - dockW) * 0.5f;
        float availHotbar = (sx + dockW - 8f) - panelRenderer.hotbarStartX;
        int maxSlots = Math.max(3, Math.min(5, (int) (availHotbar / 54f)));
        if (vx < panelRenderer.hotbarStartX) return -1;
        int idx = (int) ((vx - panelRenderer.hotbarStartX) / (panelRenderer.hotbarSlotW + 4f));
        if (idx >= 0 && idx < maxSlots) return idx;
        return -1;
    }

    private boolean handlePopupHeaderButtons(float pxT, float pyT, float rightX, float topY) {
        if (pyT < topY + 6f || pyT > topY + 52f) return false;
        if (pxT >= rightX - 180f && pxT <= rightX - 142f) {
            data.popupUiScale = Math.max(0.75f, Math.round((data.popupUiScale - 0.05f) * 20f) / 20f);
            sound.playClick();
            return true;
        }
        if (pxT >= rightX - 140f && pxT <= rightX - 95f) {
            data.popupUiScale = 1.0f;
            sound.playClick();
            return true;
        }
        if (pxT >= rightX - 94f && pxT <= rightX - 56f) {
            data.popupUiScale = Math.min(1.30f, Math.round((data.popupUiScale + 0.05f) * 20f) / 20f);
            sound.playClick();
            return true;
        }
        if (pxT >= rightX - 56f && pxT <= rightX) {
            if (activePanel == GardenPanelRenderer.PANEL_CREDITS) {
                loadingRenderer.setShowCreditsModal(false);
            }
            activePanel = GardenPanelRenderer.TAB_GARDEN;
            panelScroll = 0;
            socialScroll = 0;
            sound.playClick();
            return true;
        }
        return false;
    }

    private void handleTap(float x, float y) {
        int w = getWidth(), h = getHeight();
        float ms = mainScale();
        float vw = w / ms;

        // 1. Credits modal (in popup coordinate space)
        if (activePanel == GardenPanelRenderer.PANEL_CREDITS) {
            float pxT = toPopupX(x, w);
            float pyT = toPopupY(y, h);
            float mw = Math.min(500f, w - 36f);
            float mh = Math.min(320f, h - 36f);
            float mx = (w - mw) * 0.5f;
            float my = (h - mh) * 0.5f;
            if (handlePopupHeaderButtons(pxT, pyT, mx + mw, my)) {
                return;
            }
            if (pxT < mx || pxT > mx + mw || pyT < my || pyT > my + mh) {
                loadingRenderer.setShowCreditsModal(false);
                activePanel = GardenPanelRenderer.TAB_GARDEN;
                sound.playClick();
            }
            return;
        }

        // 2. Top bar buttons (virtual top-bar coordinates)
        if (y <= 78f * ms) {
            float vx = x / ms;
            if (vx >= panelRenderer.settingsBtnL && vx <= panelRenderer.settingsBtnR) {
                activePanel = (activePanel == GardenPanelRenderer.PANEL_SETTINGS)
                        ? GardenPanelRenderer.TAB_GARDEN : GardenPanelRenderer.PANEL_SETTINGS;
                sound.playClick();
                return;
            }
            if (vx >= panelRenderer.scaleBtnL && vx <= panelRenderer.scaleBtnR) {
                float[] presets = {0.85f, 1.00f, 1.15f, 1.25f};
                float next = presets[0];
                for (int i = 0; i < presets.length; i++) {
                    if (data.mainUiScale < presets[i] - 0.02f) {
                        next = presets[i];
                        break;
                    }
                    if (i == presets.length - 1) next = presets[0];
                }
                data.mainUiScale = next;
                spawnPopup(w * 0.5f, 96f * ms, String.format(Locale.US, "MAIN SCALE: %.2fx", next), 0xffa8f278);
                sound.playClick();
                return;
            }
            if (vx >= panelRenderer.almanacBtnL && vx <= panelRenderer.almanacBtnR) {
                activePanel = (activePanel == GardenPanelRenderer.PANEL_ALMANAC)
                        ? GardenPanelRenderer.TAB_GARDEN : GardenPanelRenderer.PANEL_ALMANAC;
                sound.playClick();
                return;
            }
            if (vx >= panelRenderer.questBtnL && vx <= panelRenderer.questBtnR) {
                activePanel = (activePanel == GardenPanelRenderer.PANEL_QUESTS)
                        ? GardenPanelRenderer.TAB_GARDEN : GardenPanelRenderer.PANEL_QUESTS;
                sound.playClick();
                return;
            }
            if (vx >= panelRenderer.inboxBtnL && vx <= panelRenderer.inboxBtnR) {
                if (activePanel == GardenPanelRenderer.PANEL_SOCIAL) {
                    activePanel = GardenPanelRenderer.TAB_GARDEN;
                } else {
                    activePanel = GardenPanelRenderer.PANEL_SOCIAL;
                    if (socialSubTab == CloudSocialPanelRenderer.SUB_INBOX) {
                        refreshInbox(false);
                    } else if (socialSubTab == CloudSocialPanelRenderer.SUB_LEADERBOARD) {
                        refreshLeaderboard(false);
                    }
                }
                sound.playClick();
                return;
            }
            if (vx >= panelRenderer.weatherBtnL && vx <= panelRenderer.weatherBtnR) {
                GardenModels.WeatherType wt = GardenModels.WeatherType.values()[data.weatherIndex];
                spawnPopup(x, 96f * ms, wt.effectText, 0xffc6f2ff);
                sound.playClick();
                return;
            }
        }

        // 3. Bottom Navigation Bar (scaled from bottom-left)
        float navScreenTopY = h - 60f * ms;
        if (y >= navScreenTopY) {
            float vx = x / ms;
            float bw = (vw - 28f) / 5f;
            int tab = Math.max(0, Math.min(4, (int) ((vx - 14f) / bw)));
            activePanel = tab;
            panelScroll = 0;
            sound.playClick();
            return;
        }

        // 4. Open Popup Panel Taps (converted to popup virtual coordinates)
        if (activePanel == GardenPanelRenderer.PANEL_SOCIAL) {
            handleSocialTap(toPopupX(x, w), toPopupY(y, h), w, h);
            return;
        }
        if (activePanel != GardenPanelRenderer.TAB_GARDEN) {
            handlePanelTap(toPopupX(x, w), toPopupY(y, h), w, h);
            return;
        }

        // 5. Bottom Dock: 4 Tools + Dynamic Inventory Hotbar
        float dockScreenTopY = h - 122f * ms;
        if (y >= dockScreenTopY && y < navScreenTopY) {
            float vx = x / ms;
            float dockW = Math.min(620f, vw - 20f);
            float sx = (vw - dockW) * 0.5f;
            GardenModels.Tool[] tools = GardenModels.Tool.values();
            float toolW = 60f;
            float toolsEnd = sx + 7f + tools.length * (toolW + 3f);
            if (vx >= sx + 7f && vx <= toolsEnd) {
                int tIdx = Math.max(0, Math.min(tools.length - 1, (int) ((vx - (sx + 7f)) / (toolW + 3f))));
                activeTool = tools[tIdx];
                if (activeTool != GardenModels.Tool.PLANT_HARVEST
                        && activeSlot != null && activeSlot.kind != GardenModels.InvKind.SEED) {
                    activeSlot = null;
                }
                sound.playClick();
                return;
            }
            int hIdx = hitTestHotbarSlot(vx, vw);
            if (hIdx >= 0 && hIdx < data.dynamicInv.size()) {
                equipInventorySlot(data.dynamicInv.get(hIdx));
                sound.playClick();
                return;
            }
            return;
        }

        // 6. World Taps (Plots -> Barn -> Market -> Props -> Build Plot / Place Decor -> Animals)
        int plotIdx = worldRenderer.hitTestPlotIndex(data.plots, x, y);
        if (plotIdx >= 0) {
            interactWithPlot(plotIdx);
            return;
        }
        if (worldRenderer.hitTestBarn(x, y)) {
            activePanel = GardenPanelRenderer.PANEL_ALMANAC;
            sound.playClick();
            return;
        }
        if (worldRenderer.hitTestMarket(x, y)) {
            activePanel = GardenPanelRenderer.TAB_MARKET;
            sound.playClick();
            return;
        }

        int propIdx = worldRenderer.hitTestPropIndex(data.placedProps, x, y);
        if (propIdx >= 0 && activeTool == GardenModels.Tool.CLEAR) {
            GardenModels.DecorProp removed = data.placedProps.remove(propIdx);
            data.decorBag[removed.type.ordinal()]++;
            GardenPersistence.rebuildDynamicInv(data);
            syncDefaultActiveSlot();
            spawnBurst(x, y, 0xffffe27a, 8);
            spawnPopup(x, y - 12f, "STORED " + removed.type.displayName.toUpperCase(Locale.US), 0xffffe599);
            sound.playClick();
            return;
        }

        if (activeTool == GardenModels.Tool.BUILD_PLOT) {
            tryBuildPlotAt(x, y);
            return;
        }

        if (activeSlot != null && activeSlot.kind == GardenModels.InvKind.DECOR) {
            placeDecorAt(activeSlot.itemIndex, x, y);
            return;
        }

        long now = System.currentTimeMillis();
        for (GardenModels.AnimalEntity a : animals) {
            float ax = worldRenderer.originX + a.xNorm * (4f * worldRenderer.plotW);
            float ay = worldRenderer.originY + a.yNorm * (3f * worldRenderer.plotH);
            if (Math.abs(x - ax) <= 28f && Math.abs(y - ay) <= 28f) {
                a.bubbleUntil = now + 1800L;
                spawnBurst(ax, ay - 12f, 0xffff8899, 6);
                sound.playClick();
                return;
            }
        }
    }

    private void tryBuildPlotAt(float x, float y) {
        if (data.plots.size() >= GardenModels.MAX_PLOTS) {
            spawnPopup(x, y - 12f, "MAX " + GardenModels.MAX_PLOTS + " PLOTS REACHED!", 0xffffa688);
            sound.playError();
            return;
        }
        int col = worldRenderer.hitTestGridCol(x);
        int row = worldRenderer.hitTestGridRow(y);
        if (col < GardenModels.GRID_MIN_COL || col > GardenModels.GRID_MAX_COL
                || row < GardenModels.GRID_MIN_ROW || row > GardenModels.GRID_MAX_ROW) {
            spawnPopup(x, y - 12f, "TAP CLOSER TO FARM GRID", 0xffffc988);
            sound.playError();
            return;
        }
        if (worldRenderer.hitTestBarn(x, y) || worldRenderer.hitTestMarket(x, y)) {
            spawnPopup(x, y - 12f, "CANNOT BUILD ON BUILDINGS", 0xffffb38a);
            sound.playError();
            return;
        }
        if (GardenWorldRenderer.findPlotAt(data.plots, col, row) != null) {
            spawnPopup(x, y - 12f, "PLOT ALREADY EXISTS HERE", 0xffffd888);
            sound.playClick();
            return;
        }

        boolean usedPermit = data.unlockedPlotPermits > 0;
        int cost = usedPermit ? 0 : GardenModels.nextPlotBuildCost(data.plots.size());
        if (!usedPermit && data.coins < cost) {
            spawnPopup(x, y - 12f, "NEED " + cost + "G TO BUILD PLOT", 0xffff9e82);
            sound.playError();
            return;
        }

        if (usedPermit) {
            data.unlockedPlotPermits--;
        } else {
            data.coins -= cost;
        }
        GardenModels.PlotState newPlot = new GardenModels.PlotState(col, row);
        data.plots.add(newPlot);
        selectedPlot = data.plots.size() - 1;
        addXp(15);

        float cx = worldRenderer.originX + col * worldRenderer.plotW + worldRenderer.plotW * 0.5f;
        float cy = worldRenderer.originY + row * worldRenderer.plotH + worldRenderer.plotH * 0.5f;
        spawnBurst(cx, cy, 0xff9ef06b, 14);
        spawnPopup(cx, cy - 12f, usedPermit ? "PLOT BUILT! (PERMIT)" : ("PLOT BUILT! -" + cost + "G"), 0xffa6f57d);
        sound.playPlant();
    }

    private void interactWithPlot(int idx) {
        selectedPlot = idx;
        GardenModels.PlotState p = data.plots.get(idx);
        float px = worldRenderer.originX + p.col * worldRenderer.plotW + worldRenderer.plotW * 0.5f;
        float py = worldRenderer.originY + p.row * worldRenderer.plotH + worldRenderer.plotH * 0.4f;

        if (activeTool == GardenModels.Tool.WATER) {
            if (!p.watered) {
                p.watered = true;
                spawnBurst(px, py, 0xff6bd4ff, 10);
                spawnPopup(px, py - 10f, "WATERED!", 0xff9be6ff);
                advanceQuest(3, -1, 1f);
                sound.playWater();
            } else {
                spawnPopup(px, py - 10f, "ALREADY WET", 0xffbfe8ff);
                sound.playClick();
            }
            return;
        }

        if (activeTool == GardenModels.Tool.BUILD_PLOT) {
            spawnPopup(px, py - 10f, "TAP EMPTY '+' GRASS TO BUILD", 0xffd7ff99);
            sound.playClick();
            return;
        }

        if (activeTool == GardenModels.Tool.CLEAR) {
            if (p.hasWeed) {
                p.hasWeed = false;
                data.coins += 4;
                addXp(5);
                spawnBurst(px, py, 0xff8ce05a, 8);
                spawnPopup(px, py - 10f, "+4G WEED CLEARED", 0xffb3ff88);
                sound.playHarvest();
            } else if (!p.isEmpty()) {
                p.cropIndex = -1;
                p.progress = 0f;
                p.fertilized = false;
                spawnBurst(px, py, 0xffa87349, 8);
                spawnPopup(px, py - 10f, "CLEARED", 0xffffd2a6);
                sound.playClick();
            }
            return;
        }

        if (activeSlot != null && activeSlot.kind == GardenModels.InvKind.COMPOST) {
            if (p.fertilized) {
                spawnPopup(px, py - 10f, "ALREADY BOOSTED", 0xffffe582);
                sound.playClick();
            } else if (data.fertilizerCount > 0) {
                data.fertilizerCount--;
                p.fertilized = true;
                GardenPersistence.rebuildDynamicInv(data);
                syncDefaultActiveSlot();
                spawnBurst(px, py, 0xffffdd55, 12);
                spawnPopup(px, py - 10f, "GIANT BOOST!", 0xffffe366);
                sound.playPlant();
            } else {
                spawnPopup(px, py - 10f, "NO COMPOST! BUY IN SHOP", 0xffff9e82);
                sound.playError();
            }
            return;
        }

        if (p.hasWeed) {
            p.hasWeed = false;
            data.coins += 4;
            addXp(5);
            spawnBurst(px, py, 0xff8ce05a, 8);
            spawnPopup(px, py - 10f, "+4G WEED CLEARED", 0xffb3ff88);
            sound.playHarvest();
            return;
        }

        if (p.isEmpty()) {
            int seedToPlant = (activeSlot != null && activeSlot.kind == GardenModels.InvKind.SEED)
                    ? activeSlot.itemIndex : data.selectedSeed;
            if (data.seeds[seedToPlant] > 0) {
                data.seeds[seedToPlant]--;
                data.selectedSeed = seedToPlant;
                p.cropIndex = seedToPlant;
                p.progress = 0f;
                if (GardenModels.WeatherType.values()[data.weatherIndex] == GardenModels.WeatherType.RAINY) {
                    p.watered = true;
                }
                GardenPersistence.rebuildDynamicInv(data);
                syncDefaultActiveSlot();
                spawnBurst(px, py, 0xff9b6940, 8);
                spawnPopup(px, py - 8f, "PLANTED!", 0xffc6f59e);
                sound.playPlant();
            } else {
                spawnPopup(px, py - 8f, "NO SEEDS! OPEN SHOP", 0xffffad8a);
                sound.playError();
            }
            return;
        }

        if (p.isRipe()) {
            float curKg = currentBasketKg();
            float maxKg = maxBasketKg();
            if (curKg >= maxKg) {
                spawnPopup(px, py - 12f, "BASKET FULL! SELL AT MARKET", 0xffff7e6b);
                sound.playError();
                return;
            }

            GardenModels.CropType ct = GardenModels.CropType.values()[p.cropIndex];
            GardenModels.WeatherType weather = GardenModels.WeatherType.values()[data.weatherIndex];
            GardenModels.HarvestItem item = GardenModels.rollHarvest(ct, p.watered, p.fertilized, weather, rng);
            data.basket.add(item);

            data.totalKgHarvested += item.weightKg;
            data.harvestCounts[ct.ordinal()]++;
            boolean newRecord = item.weightKg > data.bestWeightKg[ct.ordinal()];
            if (newRecord) {
                data.bestWeightKg[ct.ordinal()] = item.weightKg;
            }

            p.cropIndex = -1;
            p.progress = 0f;
            p.watered = (weather == GardenModels.WeatherType.RAINY);
            p.fertilized = false;

            addXp(item.quality == GardenModels.QualityTier.GIANT ? 24 : 10);
            advanceQuest(0, ct.ordinal(), 1f);
            if (item.quality == GardenModels.QualityTier.PLUMP || item.quality == GardenModels.QualityTier.GIANT) {
                advanceQuest(2, -1, 1f);
            }

            String label = String.format(Locale.US, "%s %.2f KG", item.quality.tag, item.weightKg);
            if (newRecord) label = "RECORD! " + String.format(Locale.US, "%.2f KG", item.weightKg);
            spawnPopup(px, py - 10f, label, item.quality.color);
            spawnBurst(px, py, item.quality == GardenModels.QualityTier.GIANT ? 0xffffde59 : 0xff9ef06b,
                    item.quality == GardenModels.QualityTier.GIANT ? 18 : 10);

            if (item.quality == GardenModels.QualityTier.GIANT) sound.playGiant();
            else sound.playHarvest();
        } else {
            int pct = (int) (p.progress * 100f);
            spawnPopup(px, py - 10f, pct + "% GROWN", 0xffeef7df);
            sound.playClick();
        }
    }

    private void handlePanelTap(float x, float y, int w, int h) {
        float px = panelRenderer.panelX(w);
        float py = panelRenderer.panelY(h);
        float pw = panelRenderer.panelW(w);
        float ph = panelRenderer.panelH(h);

        // Popup header controls: [ - ] [ 1.0x ] [ + ] [ X ]
        if (handlePopupHeaderButtons(x, y, px + pw, py)) {
            return;
        }

        if (activePanel == GardenPanelRenderer.PANEL_SETTINGS) {
            handleSettingsTap(x, y, px, py, pw, ph);
            return;
        }

        if (activePanel == GardenPanelRenderer.TAB_SHOP) {
            float tabY = py + 58f;
            float tabH = 38f;
            if (y >= tabY && y <= tabY + tabH) {
                float tabW = (pw - 36f) / 3f;
                int sub = Math.max(0, Math.min(2, (int) ((x - (px + 14f)) / (tabW + 4f))));
                shopSubTab = sub;
                panelScroll = 0;
                sound.playClick();
                return;
            }

            float listT = tabY + tabH + 8f;
            if (shopSubTab == GardenPanelRenderer.SHOP_SUB_SUPPLIES) {
                float rowH = 68f;
                if (y >= listT && y <= listT + rowH && x >= px + pw - 156 && x <= px + pw - 20) {
                    if (data.coins >= 18) {
                        data.coins -= 18;
                        data.fertilizerCount++;
                        GardenPersistence.rebuildDynamicInv(data);
                        syncDefaultActiveSlot();
                        sound.playPlant();
                    } else {
                        sound.playError();
                    }
                    return;
                }
                float r2 = listT + rowH + 10f;
                if (y >= r2 && y <= r2 + rowH && x >= px + pw - 156 && x <= px + pw - 20) {
                    int cost = GardenModels.nextPlotBuildCost(data.plots.size());
                    if (data.plots.size() + data.unlockedPlotPermits >= GardenModels.MAX_PLOTS) {
                        spawnPopup(w * 0.5f, py + 54f, "MAX PLOTS REACHED!", 0xffffa688);
                        sound.playError();
                    } else if (data.coins >= cost) {
                        data.coins -= cost;
                        data.unlockedPlotPermits++;
                        sound.playPlant();
                    } else {
                        sound.playError();
                    }
                }
                return;
            }

            int totalRows = (shopSubTab == GardenPanelRenderer.SHOP_SUB_SEEDS)
                    ? GardenModels.CropType.values().length
                    : GardenModels.DecorType.values().length;
            int maxVis = 4;

            if (x >= px + pw - 56 && y >= listT && y <= listT + 60) {
                panelScroll = Math.max(0, panelScroll - 1);
                sound.playClick();
                return;
            }
            if (x >= px + pw - 56 && y >= py + ph - 74 && y <= py + ph - 12) {
                panelScroll = Math.min(Math.max(0, totalRows - maxVis), panelScroll + 1);
                sound.playClick();
                return;
            }

            float rowH = (py + ph - 14f - listT) / maxVis - 5f;
            int idx = (int) ((y - listT) / (rowH + 5f));
            if (idx < 0 || idx >= maxVis) return;
            int r = panelScroll + idx;
            if (r >= totalRows) return;

            if (shopSubTab == GardenPanelRenderer.SHOP_SUB_SEEDS) {
                GardenModels.CropType ct = GardenModels.CropType.values()[r];
                if (data.level < ct.unlockLevel) {
                    spawnPopup(w * 0.5f, py + 54f, "REQUIRES FARM LV." + ct.unlockLevel, 0xffffa688);
                    sound.playError();
                    return;
                }
                if (x >= px + pw - 218 && x <= px + pw - 138) {
                    if (data.coins >= ct.seedCost) {
                        data.coins -= ct.seedCost;
                        data.seeds[r]++;
                        data.selectedSeed = r;
                        GardenPersistence.rebuildDynamicInv(data);
                        activeSlot = new GardenModels.InvSlot(GardenModels.InvKind.SEED, r);
                        sound.playClick();
                    } else {
                        sound.playError();
                    }
                } else if (x >= px + pw - 136 && x <= px + pw - 62) {
                    int cost5 = ct.seedCost * 5;
                    if (data.coins >= cost5) {
                        data.coins -= cost5;
                        data.seeds[r] += 5;
                        data.selectedSeed = r;
                        GardenPersistence.rebuildDynamicInv(data);
                        activeSlot = new GardenModels.InvSlot(GardenModels.InvKind.SEED, r);
                        sound.playPlant();
                    } else {
                        sound.playError();
                    }
                }
            } else {
                GardenModels.DecorType dt = GardenModels.DecorType.values()[r];
                if (x >= px + pw - 164 && x <= px + pw - 60) {
                    if (data.coins >= dt.cost) {
                        data.coins -= dt.cost;
                        data.decorBag[r]++;
                        GardenPersistence.rebuildDynamicInv(data);
                        activeSlot = new GardenModels.InvSlot(GardenModels.InvKind.DECOR, r);
                        sound.playPlant();
                    } else {
                        sound.playError();
                    }
                }
            }
            return;
        }

        if (activePanel == GardenPanelRenderer.TAB_MARKET) {
            if (!data.basket.isEmpty() && y >= py + ph - 68f && y <= py + ph - 10f) {
                sellAllBasket(w * 0.5f, h * 0.5f);
            }
            return;
        }

        if (activePanel == GardenPanelRenderer.TAB_FARM) {
            float halfW = (pw - 36f) * 0.5f;
            float cardB = py + ph - 62f;
            if (y >= py + ph - 54f && y <= py + ph - 8f) {
                float thirdW = (pw - 40f) / 3f;
                if (x < px + 17 + thirdW) {
                    activePanel = GardenPanelRenderer.PANEL_ALMANAC;
                } else if (x < px + 23 + thirdW * 2f) {
                    activePanel = GardenPanelRenderer.PANEL_SOCIAL;
                    socialSubTab = CloudSocialPanelRenderer.SUB_LEADERBOARD;
                    refreshLeaderboard(true);
                } else {
                    loadingRenderer.setShowCreditsModal(true);
                    activePanel = GardenPanelRenderer.PANEL_CREDITS;
                }
                sound.playClick();
                return;
            }
            if (x >= px + 18 && x <= px + 14 + halfW && y >= cardB - 60f && y <= cardB - 6f) {
                if (data.plots.size() + data.unlockedPlotPermits < GardenModels.MAX_PLOTS) {
                    int bundleCost = Math.max(80, GardenModels.nextPlotBuildCost(data.plots.size()) * 3);
                    if (data.coins >= bundleCost) {
                        data.coins -= bundleCost;
                        data.unlockedPlotPermits += 4;
                        addXp(25);
                        sound.playLevelUp();
                        spawnPopup(w * 0.5f, py + 70f, "+4 PLOT PERMITS! USE BUILD TOOL", 0xffa6f57d);
                    } else {
                        sound.playError();
                    }
                }
                return;
            }
            if (x >= px + 22 + halfW && x <= px + pw - 14 && y >= cardB - 60f && y <= cardB - 6f) {
                if (data.basketTier < GardenModels.BasketTier.values().length - 1) {
                    GardenModels.BasketTier next = GardenModels.BasketTier.values()[data.basketTier + 1];
                    if (data.coins >= next.upgradeCost) {
                        data.coins -= next.upgradeCost;
                        data.basketTier++;
                        addXp(35);
                        sound.playLevelUp();
                        spawnPopup(w * 0.5f, py + 70f, next.title.toUpperCase(Locale.US) + " (" + (int) next.maxKg + " KG)!", 0xffffe36e);
                    } else {
                        sound.playError();
                    }
                }
            }
            return;
        }

        if (activePanel == GardenPanelRenderer.PANEL_QUESTS) {
            GardenModels.FarmQuest q = GardenModels.QUEST_POOL[data.questIndex];
            if (data.questProgress >= q.targetAmount && y >= py + ph - 70f && y <= py + ph - 12f) {
                data.coins += q.rewardCoins;
                addXp(q.rewardXp);
                data.questsCompleted++;
                data.questIndex = (data.questIndex + 1) % GardenModels.QUEST_POOL.length;
                data.questProgress = 0f;
                sound.playLevelUp();
                spawnPopup(w * 0.5f, py + 80f, "ORDER COMPLETE! +" + q.rewardCoins + "G", 0xffffdf66);
            }
            return;
        }

        if (activePanel == GardenPanelRenderer.PANEL_ALMANAC) {
            if (y >= py + ph - 54f && y <= py + ph - 8f) {
                if (x < px + pw * 0.5f) {
                    activePanel = GardenPanelRenderer.PANEL_SOCIAL;
                    socialSubTab = CloudSocialPanelRenderer.SUB_LEADERBOARD;
                    refreshLeaderboard(true);
                } else {
                    loadingRenderer.setShowCreditsModal(true);
                    activePanel = GardenPanelRenderer.PANEL_CREDITS;
                }
                sound.playClick();
            }
        }
    }

    private void handleSettingsTap(float x, float y, float px, float py, float pw, float ph) {
        // 1. Music Player & Upload Row
        float mT = py + 58f;
        float mbY = mT + 34f;
        float mbB = py + 121f;
        if (y >= mbY && y <= mbB) {
            if (x >= px + 20 && x <= px + 114) {
                if (!data.musicEnabled) {
                    data.musicEnabled = true;
                    sound.setMusicConfig(true, data.musicAutoReplay, data.musicVolume);
                    sound.startMusic();
                } else {
                    sound.toggleMusicPlay();
                }
                sound.playClick();
                return;
            }
            if (x >= px + 120 && x <= px + 204) {
                data.musicEnabled = true;
                sound.setMusicConfig(true, data.musicAutoReplay, data.musicVolume);
                sound.restartMusic();
                sound.playClick();
                return;
            }
            if (x >= px + 210 && x <= px + 332) {
                data.musicAutoReplay = !data.musicAutoReplay;
                sound.setMusicConfig(data.musicEnabled, data.musicAutoReplay, data.musicVolume);
                sound.playClick();
                return;
            }
            if (x >= px + 338 && x <= px + pw - 68) {
                sound.playClick();
                if (musicPickerDelegate != null) {
                    musicPickerDelegate.pickMusicFile((ok, nameOrError) -> {
                        if (ok) {
                            data.customMusicName = nameOrError;
                            data.musicEnabled = true;
                            sound.setMusicConfig(true, data.musicAutoReplay, data.musicVolume);
                            sound.reloadCustomMusic(nameOrError);
                            persistence.save(data);
                            spawnPopup(getWidth() * 0.5f, 100f, "MUSIC LOADED: " + nameOrError, 0xffa8f57b);
                            sound.playLevelUp();
                        } else if (!"Cancelled".equals(nameOrError)) {
                            spawnPopup(getWidth() * 0.5f, 100f, nameOrError, 0xffff9e82);
                            sound.playError();
                        }
                        invalidate();
                    });
                }
                return;
            }
            if (x >= px + pw - 62 && x <= px + pw - 20 && sound.hasUploadedMusic()) {
                data.customMusicName = "";
                sound.clearCustomMusic();
                sound.playClick();
                return;
            }
        }

        // 2. Volume Sliders & Steppers
        float vT = py + 134f;
        // Music Vol Row
        if (y >= vT + 6f && y <= vT + 40f) {
            if (x >= px + 138f && x <= px + 174f) {
                data.musicVolume = Math.max(0f, Math.round((data.musicVolume - 0.10f) * 10f) / 10f);
                sound.setMusicConfig(data.musicEnabled, data.musicAutoReplay, data.musicVolume);
                sound.playClick();
            } else if (x >= px + pw - 154f && x <= px + pw - 118f) {
                data.musicVolume = Math.min(1f, Math.round((data.musicVolume + 0.10f) * 10f) / 10f);
                data.musicEnabled = true;
                sound.setMusicConfig(true, data.musicAutoReplay, data.musicVolume);
                sound.startMusic();
                sound.playClick();
            } else if (x >= px + pw - 112f && x <= px + pw - 20f) {
                data.musicEnabled = !data.musicEnabled;
                sound.setMusicConfig(data.musicEnabled, data.musicAutoReplay, data.musicVolume);
                if (data.musicEnabled) sound.startMusic();
                sound.playClick();
            }
            return;
        }
        // SFX Vol Row
        if (y >= vT + 46f && y <= vT + 80f) {
            if (x >= px + 138f && x <= px + 174f) {
                data.sfxVolume = Math.max(0f, Math.round((data.sfxVolume - 0.10f) * 10f) / 10f);
                sound.setSfxVolume(data.sfxVolume);
                sound.playClick();
            } else if (x >= px + pw - 154f && x <= px + pw - 118f) {
                data.sfxVolume = Math.min(1f, Math.round((data.sfxVolume + 0.10f) * 10f) / 10f);
                data.soundEnabled = true;
                sound.setEnabled(true);
                sound.setSfxVolume(data.sfxVolume);
                sound.playClick();
            } else if (x >= px + pw - 112f && x <= px + pw - 20f) {
                data.soundEnabled = !data.soundEnabled;
                sound.setEnabled(data.soundEnabled);
                if (data.soundEnabled) sound.playClick();
            }
            return;
        }

        // 3. Scale Sliders & Steppers
        float sT = py + 224f;
        // Main HUD Scale Row
        if (y >= sT + 6f && y <= sT + 40f) {
            if (x >= px + 138f && x <= px + 174f) {
                data.mainUiScale = Math.max(0.75f, Math.round((data.mainUiScale - 0.05f) * 20f) / 20f);
                sound.playClick();
            } else if (x >= px + pw - 154f && x <= px + pw - 118f) {
                data.mainUiScale = Math.min(1.30f, Math.round((data.mainUiScale + 0.05f) * 20f) / 20f);
                sound.playClick();
            } else if (x >= px + pw - 112f && x <= px + pw - 20f) {
                data.mainUiScale = 1.0f;
                sound.playClick();
            }
            return;
        }
        // Popups Scale Row
        if (y >= sT + 46f && y <= sT + 80f) {
            if (x >= px + 138f && x <= px + 174f) {
                data.popupUiScale = Math.max(0.75f, Math.round((data.popupUiScale - 0.05f) * 20f) / 20f);
                sound.playClick();
            } else if (x >= px + pw - 154f && x <= px + pw - 118f) {
                data.popupUiScale = Math.min(1.30f, Math.round((data.popupUiScale + 0.05f) * 20f) / 20f);
                sound.playClick();
            } else if (x >= px + pw - 112f && x <= px + pw - 20f) {
                data.popupUiScale = 1.0f;
                sound.playClick();
            }
            return;
        }

        // 4. Bottom Row: Reset Defaults | View Credits
        float bT = py + 316f;
        float bB = py + ph - 12f;
        if (y >= bT && y <= bB) {
            if (x < px + pw * 0.5f) {
                data.soundEnabled = true;
                data.musicEnabled = true;
                data.musicAutoReplay = true;
                data.musicVolume = 0.75f;
                data.sfxVolume = 0.85f;
                data.mainUiScale = 1.0f;
                data.popupUiScale = 1.0f;
                sound.setEnabled(true);
                sound.setSfxVolume(data.sfxVolume);
                sound.setMusicConfig(true, true, data.musicVolume);
                sound.startMusic();
                sound.playLevelUp();
                spawnPopup(getWidth() * 0.5f, 100f, "SETTINGS RESET TO DEFAULT", 0xffffe582);
            } else {
                loadingRenderer.setShowCreditsModal(true);
                activePanel = GardenPanelRenderer.PANEL_CREDITS;
                sound.playClick();
            }
        }
    }

    private void sellAllBasket(float popX, float popY) {
        GardenModels.WeatherType weather = GardenModels.WeatherType.values()[data.weatherIndex];
        int totalEarned = 0;
        float totalKg = 0f;
        for (GardenModels.HarvestItem item : data.basket) {
            totalEarned += item.computePrice(weather, data.surgeCropIndex);
            totalKg += item.weightKg;
        }
        data.coins += totalEarned;
        data.totalSoldCoins += totalEarned;
        data.basket.clear();
        addXp(Math.max(8, totalEarned / 8));
        advanceQuest(1, -1, totalKg);
        sound.playSell();
        spawnBurst(popX, popY, 0xffffdc54, 18);
        spawnPopup(popX, popY - 20f, String.format(Locale.US, "SOLD %.2f KG  +%dG", totalKg, totalEarned), 0xffffe573);
        activePanel = GardenPanelRenderer.TAB_GARDEN;
    }

    private void advanceQuest(int kind, int cropOrdinal, float amount) {
        GardenModels.FarmQuest q = GardenModels.QUEST_POOL[data.questIndex];
        if (q.kind == kind && (q.targetCrop < 0 || q.targetCrop == cropOrdinal)) {
            data.questProgress = Math.min(q.targetAmount, data.questProgress + amount);
        }
    }

    private void addXp(int amount) {
        data.xp += amount;
        while (data.xp >= GardenModels.xpForNextLevel(data.level)) {
            data.xp -= GardenModels.xpForNextLevel(data.level);
            data.level++;
            int bonus = 25 * data.level;
            data.coins += bonus;
            sound.playLevelUp();
            spawnPopup(getWidth() * 0.5f, 110f, "LEVEL UP! LV." + data.level + " (+" + bonus + "G)", 0xffffe566);
        }
    }

    private float currentBasketKg() {
        float sum = 0f;
        for (GardenModels.HarvestItem item : data.basket) sum += item.weightKg;
        return sum;
    }

    private float maxBasketKg() {
        return GardenModels.BasketTier.values()[data.basketTier].maxKg;
    }

    private void spawnBurst(float x, float y, int color, int count) {
        for (int i = 0; i < count; i++) {
            float vx = (rng.nextFloat() - 0.5f) * 140f;
            float vy = -40f - rng.nextFloat() * 90f;
            float sz = 4f + rng.nextInt(4);
            particles.add(new GardenModels.Particle(x, y, vx, vy, sz, 0.55f + rng.nextFloat() * 0.35f, color));
        }
    }

    private void spawnPopup(float x, float y, String text, int color) {
        popups.add(new GardenModels.FloatingText(x, y, text, color));
    }

    private void handleSocialTap(float x, float y, int w, int h) {
        float pw = Math.min(600f, w - 28f);
        float ph = Math.min(380f, h - 134f);
        float px = (w - pw) * 0.5f;
        float py = (h - ph) * 0.5f - 8f;

        // Popup header controls: [ - ] [ 1.0x ] [ + ] [ X ]
        if (handlePopupHeaderButtons(x, y, px + pw, py)) {
            return;
        }

        float tabY = py + 58f;
        float tabH = 40f;
        if (y >= tabY && y <= tabY + tabH) {
            float tabW = (pw - 40f) / 4f;
            int idx = Math.max(0, Math.min(3, (int) ((x - (px + 14f)) / (tabW + 4f))));
            socialSubTab = idx;
            socialScroll = 0;
            sound.playClick();
            if (idx == CloudSocialPanelRenderer.SUB_INBOX) {
                refreshInbox(false);
            } else if (idx == CloudSocialPanelRenderer.SUB_LEADERBOARD) {
                refreshLeaderboard(false);
            }
            return;
        }

        float bodyT = tabY + tabH + 8f;
        float bodyB = py + ph - 36f;

        if (socialSubTab == CloudSocialPanelRenderer.SUB_INBOX) {
            if (x >= px + pw - 136 && x <= px + pw - 12 && y >= bodyT && y <= bodyT + 38f) {
                if (!cloudBusy) refreshInbox(true);
                sound.playClick();
                return;
            }
            float listT = bodyT + 42f;
            if (!inboxGifts.isEmpty()) {
                int maxVis = 3;
                if (x >= px + pw - 52 && y >= listT && y <= listT + 52) {
                    socialScroll = Math.max(0, socialScroll - 1);
                    sound.playClick();
                    return;
                }
                if (x >= px + pw - 52 && y >= bodyB - 54 && y <= bodyB) {
                    socialScroll = Math.min(Math.max(0, inboxGifts.size() - maxVis), socialScroll + 1);
                    sound.playClick();
                    return;
                }
                float rowH = (bodyB - listT - 8f) / maxVis - 4f;
                int idx = (int) ((y - listT) / (rowH + 4f));
                if (idx >= 0 && idx < maxVis) {
                    int r = socialScroll + idx;
                    if (r < inboxGifts.size() && x >= px + pw - 154 && x <= px + pw - 60 && !cloudBusy) {
                        claimInboxGift(inboxGifts.get(r), w * 0.5f, h * 0.5f);
                    }
                }
            }
            return;
        }

        if (socialSubTab == CloudSocialPanelRenderer.SUB_LEADERBOARD) {
            if (x >= px + pw - 136 && x <= px + pw - 12 && y >= bodyT && y <= bodyT + 36f) {
                if (!cloudBusy) refreshLeaderboard(true);
                sound.playClick();
                return;
            }
            float listT = bodyT + 40f;
            if (!leaderboardEntries.isEmpty()) {
                int maxVis = 4;
                if (x >= px + pw - 52 && y >= listT && y <= listT + 50) {
                    socialScroll = Math.max(0, socialScroll - 1);
                    sound.playClick();
                    return;
                }
                if (x >= px + pw - 52 && y >= bodyB - 52 && y <= bodyB) {
                    socialScroll = Math.min(Math.max(0, leaderboardEntries.size() - maxVis), socialScroll + 1);
                    sound.playClick();
                }
            }
            return;
        }

        if (socialSubTab == CloudSocialPanelRenderer.SUB_SEND) {
            if (y >= bodyT && y <= bodyT + 50f && x >= px + pw - 154 && !cloudBusy) {
                if (inputDelegate != null) {
                    inputDelegate.promptText("Recipient Cloud ID", "e.g. GDN-A7B9C2", recipientCloudId, true, val -> {
                        String cleaned = val == null ? "" : val.trim().toUpperCase(Locale.US);
                        if (!cleaned.isEmpty()) {
                            recipientCloudId = cleaned;
                            recipientPreview = "Checking player...";
                            invalidate();
                            cloudClient.lookupRecipient(cleaned, (ok, exists, name, level, msg) -> {
                                if (ok) {
                                    recipientPreview = exists
                                            ? ("Found: " + name + " (Lv." + level + ")")
                                            : "Offline/new ID - gift will wait in inbox";
                                } else {
                                    recipientPreview = msg;
                                }
                                invalidate();
                            });
                        }
                    });
                }
                sound.playClick();
                return;
            }

            float optY = bodyT + 58f;
            float optH = 66f;
            if (y >= optY && y <= optY + optH) {
                float optW = (pw - 40f) / 4f;
                int opt = Math.max(0, Math.min(3, (int) ((x - (px + 14f)) / (optW + 4f))));
                selectedGiftOpt = opt;
                sound.playClick();
                return;
            }

            float noteY = optY + optH + 8f;
            if (y >= noteY && y <= noteY + 38f && x >= px + pw - 134 && !cloudBusy) {
                if (inputDelegate != null) {
                    inputDelegate.promptText("Gift Note", "Short message for recipient", giftNote, false, val -> {
                        if (val != null && !val.trim().isEmpty()) {
                            giftNote = val.trim();
                            invalidate();
                        }
                    });
                }
                sound.playClick();
                return;
            }

            float sendY = bodyB - 50f;
            if (y >= sendY && y <= bodyB && !cloudBusy) {
                sendGiftAction(w * 0.5f, h * 0.5f);
            }
            return;
        }

        if (socialSubTab == CloudSocialPanelRenderer.SUB_PROFILE) {
            if (y >= bodyT && y <= bodyT + 60f && x >= px + pw - 144) {
                copyCloudIdToClipboard();
                sound.playClick();
                return;
            }
            float nameY = bodyT + 68f;
            if (y >= nameY && y <= nameY + 60f && x >= px + pw - 144 && !cloudBusy) {
                if (inputDelegate != null) {
                    inputDelegate.promptText("Display Username (Display Only)", "Enter display name", data.displayName, false, val -> {
                        String cleaned = val == null ? "" : val.trim();
                        if (!cleaned.isEmpty()) {
                            data.displayName = cleaned.length() > 20 ? cleaned.substring(0, 20) : cleaned;
                            persistence.save(data);
                            cloudStatus = "Display name updated!";
                            syncCloudSave(false);
                            invalidate();
                        }
                    });
                }
                sound.playClick();
                return;
            }
            float btnY = bodyB - 50f;
            if (y >= btnY && y <= bodyB && !cloudBusy) {
                if (x < px + pw * 0.5f) {
                    syncCloudSave(true);
                } else {
                    loadCloudSave();
                }
            }
        }
    }

    private void copyCloudIdToClipboard() {
        try {
            ClipboardManager cm = (ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("Garden Sim Cloud ID", data.cloudId));
                cloudStatus = "Copied " + data.cloudId + " to clipboard!";
            }
        } catch (Exception ignored) {}
    }

    private void refreshInboxSilently() {
        if (!cloudClient.isConfigured()) return;
        cloudClient.fetchInbox(data, (ok, gifts, msg) -> {
            if (ok) {
                inboxGifts.clear();
                inboxGifts.addAll(gifts);
                if (!gifts.isEmpty()) {
                    spawnPopup(getWidth() * 0.5f, 92f * mainScale(), gifts.size() + " GIFT(S) IN INBOX!", 0xffffe57a);
                }
                invalidate();
            }
        });
    }

    private void refreshLeaderboardSilently() {
        if (!cloudClient.isConfigured()) return;
        cloudClient.fetchLeaderboard((ok, entries, msg) -> {
            if (ok) {
                leaderboardEntries.clear();
                leaderboardEntries.addAll(entries);
                invalidate();
            }
        });
    }

    private void refreshLeaderboard(boolean playTone) {
        if (!cloudClient.isConfigured()) {
            cloudStatus = "Set GARDEN_API_URL in Secrets for global leaderboard";
            return;
        }
        cloudBusy = true;
        cloudClient.fetchLeaderboard((ok, entries, msg) -> {
            cloudBusy = false;
            if (ok) {
                leaderboardEntries.clear();
                leaderboardEntries.addAll(entries);
                socialScroll = 0;
                if (playTone) sound.playClick();
            } else if (playTone) {
                sound.playError();
            }
            cloudStatus = msg;
            invalidate();
        });
    }

    private void refreshInbox(boolean playTone) {
        if (!cloudClient.isConfigured()) {
            cloudStatus = "Set GARDEN_API_URL in Secrets to enable cloud";
            return;
        }
        cloudBusy = true;
        cloudClient.fetchInbox(data, (ok, gifts, msg) -> {
            cloudBusy = false;
            if (ok) {
                inboxGifts.clear();
                inboxGifts.addAll(gifts);
                socialScroll = 0;
                if (playTone) sound.playClick();
            } else if (playTone) {
                sound.playError();
            }
            cloudStatus = msg;
            invalidate();
        });
    }

    private void claimInboxGift(CloudGiftClient.InboxGift g, float popX, float popY) {
        if ("CROP".equals(g.giftType) && currentBasketKg() >= maxBasketKg()) {
            cloudStatus = "Basket full! Sell crops before claiming crop gift";
            sound.playError();
            return;
        }
        cloudBusy = true;
        cloudClient.claimGift(data, g.giftId, (ok, claimed, msg) -> {
            cloudBusy = false;
            if (!ok || claimed == null) {
                cloudStatus = msg;
                sound.playError();
                invalidate();
                return;
            }
            inboxGifts.remove(g);
            if ("COINS".equals(claimed.giftType)) {
                data.coins += claimed.amount;
            } else if ("COMPOST".equals(claimed.giftType)) {
                data.fertilizerCount += claimed.amount;
            } else if ("SEEDS".equals(claimed.giftType)) {
                int cIdx = Math.max(0, Math.min(GardenModels.CropType.values().length - 1, claimed.cropIndex));
                data.seeds[cIdx] += claimed.amount;
            } else {
                int cIdx = Math.max(0, Math.min(GardenModels.CropType.values().length - 1, claimed.cropIndex));
                GardenModels.QualityTier qt;
                try {
                    qt = GardenModels.QualityTier.valueOf(claimed.quality);
                } catch (Exception ex) {
                    qt = GardenModels.QualityTier.NORMAL;
                }
                data.basket.add(new GardenModels.HarvestItem(GardenModels.CropType.values()[cIdx], claimed.weightKg, qt));
            }
            GardenPersistence.rebuildDynamicInv(data);
            syncDefaultActiveSlot();
            persistence.save(data);
            cloudStatus = "Claimed gift from " + claimed.senderDisplayName + "!";
            sound.playGiant();
            spawnBurst(popX, popY, 0xffffde59, 14);
            syncCloudSave(false);
            invalidate();
        });
    }

    private void sendGiftAction(float popX, float popY) {
        if (recipientCloudId.isEmpty()) {
            cloudStatus = "Enter a recipient Cloud ID first";
            sound.playError();
            return;
        }
        if (recipientCloudId.equalsIgnoreCase(data.cloudId)) {
            cloudStatus = "You cannot gift your own Cloud ID";
            sound.playError();
            return;
        }

        final String giftType;
        final int cropIdx;
        final int amount;
        final float weightKg;
        final String quality;

        if (selectedGiftOpt == CloudSocialPanelRenderer.GIFT_OPT_COINS) {
            if (data.coins < 25) {
                cloudStatus = "Need 25 Coins to send this gift";
                sound.playError();
                return;
            }
            giftType = "COINS";
            cropIdx = 0;
            amount = 25;
            weightKg = 0.5f;
            quality = "NORMAL";
        } else if (selectedGiftOpt == CloudSocialPanelRenderer.GIFT_OPT_SEEDS) {
            if (data.seeds[data.selectedSeed] < 2) {
                cloudStatus = "Need at least 2 of your equipped seeds";
                sound.playError();
                return;
            }
            giftType = "SEEDS";
            cropIdx = data.selectedSeed;
            amount = 2;
            weightKg = 0.2f;
            quality = "NORMAL";
        } else if (selectedGiftOpt == CloudSocialPanelRenderer.GIFT_OPT_COMPOST) {
            if (data.fertilizerCount < 1) {
                cloudStatus = "No Rich Compost in bag";
                sound.playError();
                return;
            }
            giftType = "COMPOST";
            cropIdx = 0;
            amount = 1;
            weightKg = 0.5f;
            quality = "NORMAL";
        } else {
            if (data.basket.isEmpty()) {
                cloudStatus = "Harvest a crop first to gift it!";
                sound.playError();
                return;
            }
            GardenModels.HarvestItem item = data.basket.get(0);
            giftType = "CROP";
            cropIdx = item.type.ordinal();
            amount = 1;
            weightKg = item.weightKg;
            quality = item.quality.name();
        }

        cloudBusy = true;
        cloudClient.sendGift(data, recipientCloudId, giftType, cropIdx, amount, weightKg, quality, giftNote, (ok, msg) -> {
            cloudBusy = false;
            if (!ok) {
                cloudStatus = msg;
                sound.playError();
                invalidate();
                return;
            }
            if ("COINS".equals(giftType)) data.coins -= 25;
            else if ("SEEDS".equals(giftType)) data.seeds[cropIdx] = Math.max(0, data.seeds[cropIdx] - 2);
            else if ("COMPOST".equals(giftType)) data.fertilizerCount = Math.max(0, data.fertilizerCount - 1);
            else if ("CROP".equals(giftType) && !data.basket.isEmpty()) data.basket.remove(0);

            GardenPersistence.rebuildDynamicInv(data);
            syncDefaultActiveSlot();
            data.lastCloudSync = nowClock();
            persistence.save(data);
            cloudStatus = msg;
            sound.playSell();
            spawnBurst(popX, popY, 0xff9ef06b, 12);
            invalidate();
        });
    }

    private void syncCloudSave(boolean playTone) {
        if (!cloudClient.isConfigured()) {
            cloudStatus = "Set GARDEN_API_URL in Secrets to enable cloud";
            return;
        }
        cloudBusy = true;
        cloudClient.syncSave(data, (ok, msg) -> {
            cloudBusy = false;
            if (ok) {
                data.lastCloudSync = nowClock();
                persistence.save(data);
                if (playTone) sound.playPlant();
                refreshLeaderboardSilently();
            } else if (playTone) {
                sound.playError();
            }
            cloudStatus = msg;
            invalidate();
        });
    }

    private void loadCloudSave() {
        if (!cloudClient.isConfigured()) {
            cloudStatus = "Set GARDEN_API_URL in Secrets to enable cloud";
            return;
        }
        cloudBusy = true;
        cloudClient.loadSave(data, (ok, msg) -> {
            cloudBusy = false;
            if (ok) {
                syncDefaultActiveSlot();
                data.lastCloudSync = nowClock();
                persistence.save(data);
                sound.playLevelUp();
                refreshInboxSilently();
            } else {
                sound.playError();
            }
            cloudStatus = msg;
            invalidate();
        });
    }

    private String nowClock() {
        return new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
    }
}
