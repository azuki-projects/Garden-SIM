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
        void promptInlineText(String hint, String initialValue, boolean uppercase, boolean numericOnly,
                              int maxLength, boolean imeSend, boolean normalFont,
                              float screenL, float screenT, float screenR, float screenB,
                              TextResultCallback callback);
    }

    public interface PasswordInputDelegate {
        void promptPassword(String hint, float screenL, float screenT, float screenR, float screenB,
                            TextResultCallback callback);
    }

    public interface TextResultCallback {
        void onResult(String value);
    }

    public interface MusicPickerDelegate {
        void pickMusicFile(MusicPickCallback callback);
    }

    public interface MusicPickCallback {
        void onPicked(boolean ok, String storedFileName, String displayNameOrError);
    }

    public interface OpenUrlDelegate {
        void openUrl(String url);
    }

    public interface NotificationPermissionDelegate {
        void requestIfNeeded();
    }

    private static final long UPDATE_CHECK_INTERVAL_MS = 10L * 60L * 1000L; // 10 minutes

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
    private final FriendsPanelRenderer friendsRenderer = new FriendsPanelRenderer();
    private final ChatPanelRenderer chatRenderer = new ChatPanelRenderer();
    private final AdminPanelRenderer adminRenderer = new AdminPanelRenderer();

    private CloudInputDelegate inputDelegate;
    private PasswordInputDelegate passwordInputDelegate;
    private MusicPickerDelegate musicPickerDelegate;
    private OpenUrlDelegate openUrlDelegate;
    private NotificationPermissionDelegate notificationPermissionDelegate;
    private String pendingNotificationRoute = null;

    private Bitmap kenneyAtlas;
    private Bitmap extrasAtlas;
    private Bitmap loadingBackdrop;

    private final GardenModels.FarmerState farmer = new GardenModels.FarmerState();
    private final List<GardenModels.AnimalEntity> animals = new ArrayList<>();
    private final List<GardenModels.Particle> particles = new ArrayList<>();
    private final List<GardenModels.FloatingText> popups = new ArrayList<>();
    private final List<CloudGiftClient.InboxGift> inboxGifts = new ArrayList<>();
    private final List<CloudGiftClient.LeaderboardEntry> leaderboardEntries = new ArrayList<>();
    private final List<CloudGiftClient.GiftDraft> giftBundle = new ArrayList<>();
    private final List<CloudGiftClient.FriendEntry> friendsList = new ArrayList<>();
    private final List<CloudGiftClient.FriendRequestEntry> incomingRequests = new ArrayList<>();
    private final List<CloudGiftClient.FriendRequestEntry> outgoingRequests = new ArrayList<>();
    private final List<CloudGiftClient.DiscoverPlayerEntry> discoverPlayers = new ArrayList<>();
    private final List<CloudGiftClient.ChatMessage> chatMessages = new ArrayList<>();

    private boolean inLoading = true;
    private float loadProgress = 0f;
    private float elapsedSec = 0f;
    private float autoSaveAccumSec = 0f;
    private long lastFrameMs = System.currentTimeMillis();
    private int offlineGrownOnLoad = 0;

    private CloudGiftClient.UpdateInfo pendingUpdateInfo = null;
    private boolean showUpdateModal = false;
    private boolean updateAvailable = false;
    private long lastUpdateCheckMs = 0L;
    private String dismissedUpdateKey = "";

    private int activePanel = GardenPanelRenderer.TAB_GARDEN;
    private int shopSubTab = GardenPanelRenderer.SHOP_SUB_SEEDS;
    private float panelScroll = 0f;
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

    // Smooth touch-drag scrolling & draggable scrollbar line state for all popups
    private boolean scrollingPopup = false;
    private boolean draggingScrollbar = false;
    private float popupDragStartY = 0f;
    private float popupScrollStart = 0f;

    private int socialSubTab = CloudSocialPanelRenderer.SUB_INBOX;
    private int lbSortMode = CloudSocialPanelRenderer.LB_MODE_LEVEL;
    private float socialScroll = 0f;
    private int friendsSubTab = FriendsPanelRenderer.SUB_FRIENDS;
    private float friendsScroll = 0f;
    private String friendSearchQuery = "";
    private String recipientCloudId = "";
    private String recipientPreview = "";
    private int selectedGiftOpt = CloudSocialPanelRenderer.GIFT_OPT_COINS;
    private int giftSeedIndex = 0;
    private int giftCropBasketIndex = 0;
    private double giftCoinAmount = 25.0;
    private int giftItemQty = 2;
    private String giftNote = "Happy farming!";
    private String cloudStatus = "";
    private boolean cloudBusy = false;

    private static final long CHAT_COOLDOWN_MS = 5000L;
    private float chatScroll = 0f;
    private String chatDraft = "";
    private long chatCooldownUntilMs = 0L;
    private float chatPollAccumSec = 0f;
    private float socialAlertPollAccumSec = 0f;
    private boolean chatPolling = false;
    private boolean hasUnreadChat = false;
    private boolean chatInitialSyncDone = false;
    private String lastSeenChatId = "";

    private static final long DM_COOLDOWN_MS = 1500L;
    private final List<CloudGiftClient.ChatMessage> dmMessages = new ArrayList<>();
    private CloudGiftClient.FriendEntry activeDmFriend = null;
    private float dmScroll = 0f;
    private String dmDraft = "";
    private long dmCooldownUntilMs = 0L;
    private float dmPollAccumSec = 0f;
    private boolean dmPolling = false;

    // Server-authenticated Admin Panel state (encrypted bearer token persisted via AndroidKeyStore)
    private AdminSessionStore adminSessionStore;
    private String adminToken = "";
    private int adminSubTab = AdminPanelRenderer.SUB_CUSTOM_CROP;
    private float adminScroll = 0f;
    private String adminRecipientId = "";
    private int adminCropIndex = GardenModels.CropType.GENESIS_PEACH.ordinal();
    private float adminCropWeight = 250.0f;
    private int adminCropQualityIdx = GardenModels.QualityTier.GIANT.ordinal();
    private long adminMutationsMask = GardenModels.MUTATION_MASK_OP | GardenModels.MUTATION_MASK_LIMITED;
    private double adminCoinAmount = 100_000_000_000_000.0;
    private int adminSeedQty = 5;
    private boolean adminShowAllSeeds = false;
    private boolean adminEventsSubMode = false;
    private final List<CloudGiftClient.AdminPlayerSummary> adminPlayers = new ArrayList<>();
    private String adminStatus = "";
    private boolean adminBusy = false;

    // Admin Global On-Screen Chat & Plot-Anchored Limited Admin Abuse Phenomena
    private final List<GardenModels.WorldPhenomenon> worldPhenomena = new ArrayList<>();
    private float liveStatePollAccumSec = 1.0f;
    private boolean liveStatePolling = false;
    private String activeBroadcastSender = "";
    private String activeBroadcastMessage = "";
    private long activeBroadcastExpiresAtMs = 0L;
    private int lastEndAllSeq = -1;
    private final java.util.Set<String> seenAdminAbuseIds = new java.util.HashSet<>();
    private String adminBroadcastSender = "Dan";
    private String adminBroadcastDraft = "";
    private int adminAbuseDurationSec = 90;

    private static final float MIN_ZOOM = 0.65f;
    private static final float MAX_ZOOM = 1.85f;
    private float camX = 0f, camY = 0f;
    private float camZoom = 1.0f;
    private boolean draggingZoomSlider = false;
    private final CropInfoRenderer cropInfoRenderer = new CropInfoRenderer();
    private int infoPlotIdx = -1;
    private float cropInfoScroll = 0f;
    private boolean scrollingCropInfo = false;
    private float cropInfoDragStartY = 0f;
    private float cropInfoScrollStart = 0f;
    private float downX = 0f, downY = 0f, startX = 0f, startY = 0f;
    private boolean moved = false;
    private boolean paused = false;

    private float toWorldX(float sx, int w) {
        float cx = w * 0.5f;
        return cx + (sx - cx) / camZoom;
    }

    private float toWorldY(float sy, int h) {
        float cy = h * 0.5f;
        return cy + (sy - cy) / camZoom;
    }

    private void applyZoomFromTouchY(float ty) {
        float trackT = panelRenderer.zoomTrackT;
        float trackB = panelRenderer.zoomTrackB;
        float frac = 1f - Math.max(0f, Math.min(1f, (ty - trackT) / Math.max(1f, trackB - trackT)));
        camZoom = MIN_ZOOM + frac * (MAX_ZOOM - MIN_ZOOM);
    }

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

    private final Runnable backgroundUpdateRunnable = new Runnable() {
        @Override
        public void run() {
            checkForUpdates(false);
            handler.postDelayed(this, UPDATE_CHECK_INTERVAL_MS);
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

        sound.init(context, data, newIdx -> {
            data.selectedTrackIndex = newIdx;
            persistence.save(data);
            handler.post(this::invalidate);
        });
        sound.setEnabled(data.soundEnabled);
        sound.setVibrationEnabled(data.vibrationEnabled);
        sound.setSfxVolume(data.sfxVolume);
        sound.setMusicConfig(data.musicEnabled, data.musicAutoReplay, data.musicVolume);

        cloudClient.setAutoOutdatedListener(info -> onUpdateInfoReceived(info, false));

        loadBitmaps(context);
        initAnimals();

        lastFrameMs = System.currentTimeMillis();
        handler.post(loop);

        // Restore encrypted server-issued admin session token if unexpired
        adminSessionStore = new AdminSessionStore(context);
        AdminSessionStore.Session savedAdmin = adminSessionStore.loadValid();
        if (savedAdmin != null && !savedAdmin.token.isEmpty()) {
            adminToken = savedAdmin.token;
            adminStatus = "Restored saved admin session";
            if (cloudClient.isConfigured()) {
                cloudClient.verifyAdminSession(savedAdmin.token, (ok, unauthorized, exp, msg) -> {
                    if (unauthorized) {
                        clearAdminSession("Saved admin session expired — please unlock again");
                    } else if (ok && !adminToken.isEmpty()) {
                        adminSessionStore.save(adminToken, exp);
                        adminStatus = "Admin session active";
                    }
                    invalidate();
                });
            }
        }

        // Auto-check update on launch and every 10 minutes in background
        checkForUpdates(false);
        handler.postDelayed(backgroundUpdateRunnable, UPDATE_CHECK_INTERVAL_MS);
    }

    private void clearAdminSession(String statusMessage) {
        adminToken = "";
        adminPlayers.clear();
        if (adminSessionStore != null) {
            adminSessionStore.clear();
        }
        adminStatus = statusMessage != null ? statusMessage : "Admin locked";
    }

    private void handleAdminUnauthorizedIfNeeded(String msg) {
        if (CloudGiftClient.isUnauthorizedMessage(msg)) {
            clearAdminSession("Session expired — please unlock again");
        }
    }

    private void syncDefaultActiveSlot() {
        if (data.hotbarLocked && activeSlot != null) {
            if (activeSlot.kind == GardenModels.InvKind.SEED) {
                data.selectedSeed = activeSlot.itemIndex;
            }
            return;
        }
        if (!data.dynamicInv.isEmpty()) {
            if (activeSlot != null && GardenPersistence.getCountForSlot(data, activeSlot) > 0) {
                if (activeSlot.kind == GardenModels.InvKind.SEED) {
                    data.selectedSeed = activeSlot.itemIndex;
                }
                return;
            }
            if (data.hotbarLocked) return;
            activeSlot = data.dynamicInv.get(0);
            if (activeSlot.kind == GardenModels.InvKind.SEED) {
                data.selectedSeed = activeSlot.itemIndex;
            }
        } else if (!data.hotbarLocked) {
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
            Bitmap exoticAtlas = BitmapFactory.decodeStream(context.getAssets().open("sprites/garden_exotic_crops.png"), null, opts);
            PixelArtDraw.setExoticCropsAtlas(exoticAtlas);
        } catch (Exception ignored) {}
        try {
            Bitmap sprinklersAtlas = BitmapFactory.decodeStream(context.getAssets().open("sprites/garden_sprinklers.png"), null, opts);
            PixelArtDraw.setSprinklersAtlas(sprinklersAtlas);
        } catch (Exception ignored) {}
        try {
            Bitmap storageBmp = BitmapFactory.decodeStream(context.getAssets().open("sprites/garden_storage.png"), null, opts);
            PixelArtDraw.setStorageBuildingBitmap(storageBmp);
        } catch (Exception ignored) {}
        try {
            Bitmap standBmp = BitmapFactory.decodeStream(context.getAssets().open("sprites/garden_harvest_stand.png"), null, opts);
            PixelArtDraw.setHarvestStandBitmap(standBmp);
        } catch (Exception ignored) {}
        try {
            Bitmap mutationsBmp = BitmapFactory.decodeStream(context.getAssets().open("sprites/garden_mutations.png"), null, opts);
            PixelArtDraw.setMutationsAtlas(mutationsBmp);
        } catch (Exception ignored) {}
        try {
            Bitmap emojisBmp = BitmapFactory.decodeStream(context.getAssets().open("sprites/garden_emojis.png"), null, opts);
            PixelArtDraw.setEmojisAtlas(emojisBmp);
        } catch (Exception ignored) {}
        try {
            loadingBackdrop = BitmapFactory.decodeResource(context.getResources(), R.drawable.img_loading_backdrop, opts);
        } catch (Exception ignored) {}
    }

    private void initAnimals() {
        // Coordinates in world grid units, strictly outside the 10x5 fixed plot grid (0..10 x 0..5), Barn & Storage
        animals.add(new GardenModels.AnimalEntity(120, "BAA!", 3.2f, -0.56f, 0.42f, 0.08f, 0.0f));
        animals.add(new GardenModels.AnimalEntity(121, "MOO!", 7.6f, -0.45f, -0.35f, 0.10f, 1.5f));
        animals.add(new GardenModels.AnimalEntity(122, "CLUCK!", 10.22f, 2.25f, 0.24f, -0.30f, 3.0f));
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
            refreshInboxSilently();
            refreshFriendsSilently();
            refreshGlobalChatSilently();
            refreshLiveStateSilently();
        }
        if (System.currentTimeMillis() - lastUpdateCheckMs >= UPDATE_CHECK_INTERVAL_MS) {
            checkForUpdates(false);
        }
        lastFrameMs = System.currentTimeMillis();
        handler.removeCallbacks(loop);
        handler.post(loop);
    }

    public boolean handleBackPressed() {
        if (showUpdateModal) {
            showUpdateModal = false;
            if (pendingUpdateInfo != null) {
                dismissedUpdateKey = pendingUpdateInfo.latestVersionName + "#" + pendingUpdateInfo.latestVersionCode;
            }
            invalidate();
            return true;
        }
        if (inLoading) {
            if (loadingRenderer.isShowingWhatsNew()) {
                loadingRenderer.setShowWhatsNewModal(false);
                invalidate();
                return true;
            }
            if (loadingRenderer.isShowingCredits()) {
                loadingRenderer.setShowCreditsModal(false);
                invalidate();
                return true;
            }
            return false;
        }
        if (activePanel == GardenPanelRenderer.PANEL_FRIENDS && activeDmFriend != null) {
            activeDmFriend = null;
            dmMessages.clear();
            dmScroll = 0f;
            invalidate();
            return true;
        }
        if (activePanel != GardenPanelRenderer.TAB_GARDEN) {
            activePanel = GardenPanelRenderer.TAB_GARDEN;
            panelScroll = 0f;
            socialScroll = 0f;
            activeDmFriend = null;
            draggingInvIdx = -1;
            draggingSlider = -1;
            scrollingPopup = false;
            draggingScrollbar = false;
            invalidate();
            return true;
        }
        return false;
    }

    public void setCloudInputDelegate(CloudInputDelegate delegate) {
        this.inputDelegate = delegate;
    }

    public void setPasswordInputDelegate(PasswordInputDelegate delegate) {
        this.passwordInputDelegate = delegate;
    }

    public void setMusicPickerDelegate(MusicPickerDelegate delegate) {
        this.musicPickerDelegate = delegate;
    }

    public void setOpenUrlDelegate(OpenUrlDelegate delegate) {
        this.openUrlDelegate = delegate;
    }

    public void setNotificationPermissionDelegate(NotificationPermissionDelegate delegate) {
        this.notificationPermissionDelegate = delegate;
    }

    public void openPanelFromNotification(String route) {
        if (route == null || route.isEmpty()) return;
        if (inLoading) {
            pendingNotificationRoute = route;
            return;
        }
        applyNotificationRoute(route);
        invalidate();
    }

    private void applyNotificationRoute(String route) {
        if (FarmNotificationHelper.ROUTE_INBOX.equals(route)) {
            activePanel = GardenPanelRenderer.PANEL_SOCIAL;
            socialSubTab = CloudSocialPanelRenderer.SUB_INBOX;
            socialScroll = 0f;
            refreshInbox(false);
        } else if (FarmNotificationHelper.ROUTE_FRIENDS.equals(route)) {
            friendsSubTab = FriendsPanelRenderer.SUB_REQUESTS;
            openFriendsPopup();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        handler.removeCallbacks(loop);
        handler.removeCallbacks(backgroundUpdateRunnable);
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

    private float toScreenX(float popupX, int w) {
        float ps = popupScale();
        return w * 0.5f + (popupX - w * 0.5f) * ps;
    }

    private float toScreenY(float popupY, int h) {
        float ps = popupScale();
        return h * 0.5f + (popupY - h * 0.5f) * ps;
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

        float chatInterval = (activePanel == GardenPanelRenderer.PANEL_CHAT) ? 4.0f : 12.0f;
        chatPollAccumSec += dt;
        if (chatPollAccumSec >= chatInterval && !chatPolling && !cloudBusy) {
            chatPollAccumSec = 0f;
            refreshGlobalChatSilently();
        }

        if (activePanel == GardenPanelRenderer.PANEL_FRIENDS && activeDmFriend != null) {
            dmPollAccumSec += dt;
            if (dmPollAccumSec >= 3.5f && !dmPolling && !cloudBusy) {
                dmPollAccumSec = 0f;
                refreshFriendDmSilently();
            }
        }

        socialAlertPollAccumSec += dt;
        if (socialAlertPollAccumSec >= 20.0f && !cloudBusy) {
            socialAlertPollAccumSec = 0f;
            refreshInboxSilently();
            refreshFriendsSilently();
        }

        liveStatePollAccumSec += dt;
        if (liveStatePollAccumSec >= 4.0f && !liveStatePolling) {
            liveStatePollAccumSec = 0f;
            refreshLiveStateSilently();
        }

        GardenPersistence.pruneExpired(data, now);

        if (data.nextEventSpawnAt <= 0L) {
            data.nextEventSpawnAt = now + 7_000L;
        }
        if (now >= data.nextEventSpawnAt && data.activeEvents.size() < 5) {
            List<GardenModels.WorldEventType> regEvs = GardenModels.getRegularEvents();
            List<GardenModels.WorldEventType> avail = new ArrayList<>();
            for (GardenModels.WorldEventType wet : regEvs) {
                boolean already = false;
                for (GardenModels.ActiveEvent act : data.activeEvents) {
                    if (act.type == wet) {
                        already = true;
                        break;
                    }
                }
                if (!already) avail.add(wet);
            }
            if (!avail.isEmpty()) {
                GardenModels.WorldEventType chosen = avail.get(rng.nextInt(avail.size()));
                GardenModels.ActiveEvent newEv = new GardenModels.ActiveEvent(chosen, now, now + chosen.durationMs);
                data.activeEvents.add(newEv);
                data.nextEventSpawnAt = now + 20_000L + rng.nextInt(14_000);
                data.weatherChangedAt = now;
                if (chosen.autoWaters) {
                    data.weatherIndex = GardenModels.WeatherType.RAINY.ordinal();
                    for (GardenModels.PlotState p : data.plots) {
                        if (!p.isEmpty()) p.watered = true;
                    }
                } else if (chosen == GardenModels.WorldEventType.GOLDEN_HOUR
                        || chosen == GardenModels.WorldEventType.HONEY_BREEZE
                        || chosen == GardenModels.WorldEventType.DESERT_MIRAGE
                        || chosen == GardenModels.WorldEventType.SOLAR_FLARE) {
                    data.weatherIndex = GardenModels.WeatherType.GOLDEN_HOUR.ordinal();
                } else if (chosen == GardenModels.WorldEventType.STARRY_NIGHT
                        || chosen == GardenModels.WorldEventType.BLOOD_MOON
                        || chosen == GardenModels.WorldEventType.CELESTIAL_ECLIPSE
                        || chosen == GardenModels.WorldEventType.METEOR_SHOWER
                        || chosen == GardenModels.WorldEventType.VOID_RIFT) {
                    data.weatherIndex = GardenModels.WeatherType.STARRY_NIGHT.ordinal();
                }
                spawnPopup(getWidth() * 0.5f, 92f,
                        "EVENT: " + chosen.label + " (" + chosen.mutation.displayName.toUpperCase(Locale.US) + ")",
                        chosen.mutation.primaryColor);
            }
        } else if (now >= data.nextEventSpawnAt) {
            data.nextEventSpawnAt = now + 15_000L;
        }

        // Periodic luck rolls per active regular event to stack multiple mutations on crops still on plots
        for (GardenModels.ActiveEvent ev : data.activeEvents) {
            if (ev.type.isLimited) continue;
            if (now >= ev.lastMutateAtMs + ev.type.mutateIntervalMs) {
                ev.lastMutateAtMs = now;
                long mutBit = ev.type.mutation.bit();
                List<Integer> candidates = new ArrayList<>();
                for (int i = 0; i < data.plots.size(); i++) {
                    GardenModels.PlotState p = data.plots.get(i);
                    if (!p.isEmpty() && !p.hasWeed && (p.mutationsMask & mutBit) == 0) {
                        candidates.add(i);
                    }
                }
                int rolls = candidates.size() >= 4 ? 2 : (candidates.isEmpty() ? 0 : 1);
                for (int r = 0; r < rolls && !candidates.isEmpty(); r++) {
                    int listPos = rng.nextInt(candidates.size());
                    int targetIdx = candidates.remove(listPos);
                    GardenModels.PlotState target = data.plots.get(targetIdx);
                    GardenModels.SprinklerEffect spFx = GardenModels.computePlotSprinklerEffect(
                            data.placedSprinklers, target.col, target.row, now);
                    int existingCount = GardenModels.MutationType.count(target.mutationsMask);
                    float multiSynergy = Math.min(0.16f, existingCount * 0.04f);
                    float luckChance = ev.type.mutationChance
                            + (target.watered ? 0.06f : 0f)
                            + (target.fertilized ? 0.10f : 0f)
                            + spFx.luckBonus * 0.45f
                            + multiSynergy;
                    if (rng.nextFloat() < luckChance) {
                        target.mutationsMask |= mutBit;
                        float px = worldRenderer.gridToScreenX(target.col + 0.5f, target.row + 0.5f);
                        float py = worldRenderer.gridToScreenY(target.row + 0.35f);
                        int totalMut = GardenModels.MutationType.count(target.mutationsMask);
                        String mutTag = ev.type.mutation.displayName.toUpperCase(Locale.US)
                                + (totalMut > 1 ? (" x" + totalMut + " MUTATED!") : " MUTATION!");
                        spawnBurst(px, py, ev.type.mutation.primaryColor, 12);
                        spawnPopup(px, py - 10f - r * 14f, mutTag, ev.type.mutation.primaryColor);
                    }
                }
            }
        }

        // Sync & animate plot-anchored Limited Admin Abuse Phenomena (localized radius strikes & tornadoes)
        ensurePhenomenaForActiveLimitedEvents(now);
        stepWorldPhenomena(dt, now);

        if (now - data.surgeChangedAt > 120_000L) {
            data.surgeCropIndex = rng.nextInt(GardenModels.CropType.values().length);
            data.surgeChangedAt = now;
        }

        GardenModels.WeatherType weather = GardenModels.WeatherType.values()[data.weatherIndex];
        float evGrow = GardenModels.computeEventsGrowMultiplier(data.activeEvents, weather);
        boolean autoWaterEv = GardenModels.hasAutoWaterEvent(data.activeEvents, weather);
        long dtMs = (long) (dt * 1000f);
        for (GardenModels.PlotState p : data.plots) {
            GardenModels.SprinklerEffect spFx = GardenModels.computePlotSprinklerEffect(
                    data.placedSprinklers, p.col, p.row, now);
            if ((spFx.count > 0 || autoWaterEv) && !p.isEmpty() && !p.watered) {
                p.watered = true;
            }
            if (p.cropIndex >= 0 && p.progress < 1f) {
                GardenModels.CropType ct = GardenModels.CropType.values()[p.cropIndex];
                float speed = evGrow * spFx.speedMultiplier
                        * (p.watered ? 1.50f : 1.0f)
                        * (p.fertilized ? 1.15f : 1.0f);
                p.progress = Math.min(1f, p.progress + (dtMs * speed) / (float) ct.growMs);
            }
        }

        // Smoothly walk Farmer toward target with NO collision blocking (instead of teleporting!)
        float dxF = farmer.targetX - farmer.gridX;
        float dyF = farmer.targetY - farmer.gridY;
        float distF = (float) Math.hypot(dxF, dyF);
        if (distF > 0.04f) {
            farmer.walking = true;
            farmer.walkPhase += dt * 2.2f;
            if (Math.abs(dxF) > 0.02f) {
                farmer.facingLeft = dxF < 0f;
            }
            float step = Math.min(distF, 3.8f * dt);
            farmer.gridX = farmer.gridX + (dxF / distF) * step;
            farmer.gridY = farmer.gridY + (dyF / distF) * step;
        } else {
            farmer.gridX = farmer.targetX;
            farmer.gridY = farmer.targetY;
            farmer.walking = false;
        }

        // Barnyard Animals roam meadow ONLY (strictly off garden plots, Barn, Market & Props!)
        float aHalf = 0.28f;
        for (GardenModels.AnimalEntity a : animals) {
            float candX = a.xNorm + a.vx * dt;
            if (candX < -2.6f || candX > 12.6f
                    || worldRenderer.collidesWithWorld(data.placedProps, -1, candX - aHalf, a.yNorm - aHalf, aHalf * 2f, aHalf * 2f, true)) {
                a.vx = -a.vx;
                a.vy += (rng.nextFloat() - 0.5f) * 0.08f;
            } else {
                a.xNorm = candX;
            }

            float candY = a.yNorm + a.vy * dt;
            if (candY < -0.85f || candY > 5.65f
                    || worldRenderer.collidesWithWorld(data.placedProps, -1, a.xNorm - aHalf, candY - aHalf, aHalf * 2f, aHalf * 2f, true)) {
                a.vy = -a.vy;
                a.vx += (rng.nextFloat() - 0.5f) * 0.08f;
            } else {
                a.yNorm = candY;
            }

            // Clamp speed
            a.vx = Math.max(-0.55f, Math.min(0.55f, a.vx));
            a.vy = Math.max(-0.45f, Math.min(0.45f, a.vy));
            if (Math.abs(a.vx) < 0.08f) a.vx = (a.vx >= 0 ? 0.25f : -0.25f);
            a.xNorm = Math.max(-2.6f, Math.min(12.6f, a.xNorm));
            a.yNorm = Math.max(-0.85f, Math.min(5.65f, a.yNorm));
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
            if (showUpdateModal && pendingUpdateInfo != null) {
                panelRenderer.drawUpdateModal(c, paint, extrasAtlas, w, h, data.popupUiScale, pendingUpdateInfo);
            }
            return;
        }

        float basketKg = currentBasketKg();
        float maxKg = maxBasketKg();

        c.save();
        c.scale(camZoom, camZoom, w * 0.5f, h * 0.5f);
        worldRenderer.draw(c, paint, kenneyAtlas, extrasAtlas, data, w, h,
                camX, camY, camZoom, elapsedSec, selectedPlot, activeTool, activeSlot,
                draggingPropIdx, farmer, animals, worldPhenomena, particles, popups);
        c.restore();

        panelRenderer.drawHudAndNav(c, paint, kenneyAtlas, extrasAtlas, data, w, h,
                activePanel, activeTool, activeSlot, basketKg, maxKg,
                inboxGifts.size(), incomingRequests.size(), hasUnreadChat, updateAvailable);

        if (activePanel == GardenPanelRenderer.TAB_GARDEN && infoPlotIdx < 0) {
            panelRenderer.drawZoomSlider(c, paint, data, w, h, camZoom, MIN_ZOOM, MAX_ZOOM);
        }

        panelRenderer.drawAdminBroadcastBanner(c, paint, data, w,
                activeBroadcastSender, activeBroadcastMessage, activeBroadcastExpiresAtMs);

        if (activePanel == GardenPanelRenderer.TAB_GARDEN && hotbarDraggingSlot != null) {
            PixelArtDraw.drawPixelFrame(c, paint, dragX - 28, dragY - 28, dragX + 28, dragY + 28,
                    0xdd4a733f, 0xff142116, 0xffb3f27c, 0xff213623, 3f);
            GardenPanelRenderer.drawInvSlotIcon(c, paint, kenneyAtlas, extrasAtlas,
                    hotbarDraggingSlot, dragX - 20, dragY - 20, 40f);
        }

        if (activePanel == GardenPanelRenderer.PANEL_CHAT) {
            long remCd = Math.max(0L, chatCooldownUntilMs - System.currentTimeMillis());
            chatRenderer.draw(c, paint, data, w, h,
                    chatScroll, chatMessages, chatDraft, remCd, cloudStatus, cloudBusy);
        } else if (activePanel == GardenPanelRenderer.PANEL_FRIENDS) {
            long remDmCd = Math.max(0L, dmCooldownUntilMs - System.currentTimeMillis());
            friendsRenderer.draw(c, paint, extrasAtlas, data, w, h,
                    friendsSubTab, friendsScroll, friendsList, incomingRequests, outgoingRequests,
                    discoverPlayers, friendSearchQuery,
                    activeDmFriend, dmScroll, dmMessages, dmDraft, remDmCd,
                    cloudStatus, cloudBusy);
        } else if (activePanel == GardenPanelRenderer.PANEL_SOCIAL) {
            socialRenderer.draw(c, paint, kenneyAtlas, extrasAtlas, data, w, h,
                    socialSubTab, lbSortMode, socialScroll, inboxGifts, leaderboardEntries,
                    recipientCloudId, recipientPreview, selectedGiftOpt,
                    giftSeedIndex, giftCropBasketIndex, giftCoinAmount, giftItemQty,
                    giftBundle, giftNote, cloudStatus, cloudBusy);
        } else if (activePanel == GardenPanelRenderer.PANEL_ADMIN) {
            adminRenderer.draw(c, paint, kenneyAtlas, extrasAtlas, data, w, h,
                    !adminToken.isEmpty(), adminSubTab, adminScroll,
                    adminRecipientId, adminCropIndex, adminCropWeight, adminCropQualityIdx,
                    adminMutationsMask, adminCoinAmount, adminSeedQty,
                    adminShowAllSeeds, adminEventsSubMode, adminPlayers,
                    adminBroadcastSender, adminBroadcastDraft, adminAbuseDurationSec,
                    adminStatus, adminBusy);
        } else {
            panelRenderer.drawActivePanel(c, paint, kenneyAtlas, extrasAtlas, data, sound, w, h,
                    activePanel, shopSubTab, panelScroll, draggingInvIdx, dragX, dragY,
                    basketKg, maxKg, loadingRenderer);
        }

        if (activePanel == GardenPanelRenderer.TAB_GARDEN
                && infoPlotIdx >= 0 && infoPlotIdx < data.plots.size()
                && !data.plots.get(infoPlotIdx).isEmpty()) {
            cropInfoRenderer.draw(c, paint, kenneyAtlas, extrasAtlas, data,
                    data.plots.get(infoPlotIdx), w, h, cropInfoScroll, elapsedSec);
        }

        if (showUpdateModal && pendingUpdateInfo != null) {
            panelRenderer.drawUpdateModal(c, paint, extrasAtlas, w, h, data.popupUiScale, pendingUpdateInfo);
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

        if (showUpdateModal && pendingUpdateInfo != null) {
            if (action == MotionEvent.ACTION_UP) {
                handleUpdateModalTap(toPopupX(x, w), toPopupY(y, h), w, h);
                invalidate();
            }
            return true;
        }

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
                    if (notificationPermissionDelegate != null) {
                        notificationPermissionDelegate.requestIfNeeded();
                    }
                    if (pendingNotificationRoute != null) {
                        String route = pendingNotificationRoute;
                        pendingNotificationRoute = null;
                        applyNotificationRoute(route);
                    }
                    refreshInboxSilently();
                    refreshFriendsSilently();
                    refreshLeaderboardSilently();
                    refreshGlobalChatSilently();
                    refreshLiveStateSilently();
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
            scrollingPopup = false;
            draggingScrollbar = false;

            if (activePanel == GardenPanelRenderer.TAB_BAG) {
                float pxT = toPopupX(x, w);
                float pyT = toPopupY(y, h);
                int cellIdx = hitTestBagCell(pxT, pyT, w, h);
                if (cellIdx >= 0 && cellIdx < data.dynamicInv.size()) {
                    if (data.hotbarLocked) {
                        spawnPopup(w * 0.5f, 100f * ms, "BAR LOCKED! UNLOCK ON DOCK", 0xffffd86b);
                        sound.playError();
                        invalidate();
                        return true;
                    }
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

            if (activePanel != GardenPanelRenderer.TAB_GARDEN && activePanel != GardenPanelRenderer.PANEL_CREDITS) {
                float pxT = toPopupX(x, w);
                float pyT = toPopupY(y, h);
                float[] sb = new float[7]; // [px, py, pw, ph, listT, listB, maxScroll]
                if (getActivePopupScrollBounds(w, h, sb) && sb[6] > 0.5f) {
                    float pxBox = sb[0], pwBox = sb[2], listT = sb[4], listB = sb[5], maxScroll = sb[6];
                    if (pyT >= listT && pyT <= listB && pxT >= pxBox + 8f && pxT <= pxBox + pwBox - 6f) {
                        if (pxT >= pxBox + pwBox - 34f) {
                            draggingScrollbar = true;
                            moved = true;
                            float frac = Math.max(0f, Math.min(1f, (pyT - listT) / Math.max(1f, listB - listT)));
                            setCurrentPopupScroll(frac * maxScroll);
                            invalidate();
                        } else {
                            scrollingPopup = true;
                            popupDragStartY = pyT;
                            popupScrollStart = getCurrentPopupScroll();
                        }
                        return true;
                    }
                }
            }

            if (activePanel == GardenPanelRenderer.TAB_GARDEN && infoPlotIdx >= 0 && infoPlotIdx < data.plots.size()) {
                if (y >= cropInfoRenderer.mutListT && y <= cropInfoRenderer.mutListB
                        && x >= cropInfoRenderer.panelX(w) + 12f
                        && x <= cropInfoRenderer.panelX(w) + cropInfoRenderer.panelW(w) - 12f) {
                    scrollingCropInfo = true;
                    cropInfoDragStartY = y;
                    cropInfoScrollStart = cropInfoScroll;
                }
                return true;
            }

            if (activePanel == GardenPanelRenderer.TAB_GARDEN) {
                if (y >= dockScreenTopY && y < navScreenTopY) {
                    float vx = x / ms;
                    if (!(vx >= panelRenderer.lockBtnL && vx <= panelRenderer.lockBtnR) && !data.hotbarLocked) {
                        int hIdx = hitTestHotbarSlot(vx, w / ms);
                        if (hIdx >= 0 && hIdx < data.dynamicInv.size()) {
                            hotbarCandidateSlot = data.dynamicInv.get(hIdx);
                            dragX = x;
                            dragY = y;
                        }
                    }
                } else if (x >= panelRenderer.zoomSliderL - 8f && x <= panelRenderer.zoomSliderR + 14f
                        && y >= panelRenderer.zoomSliderT - 6f && y <= panelRenderer.zoomSliderB + 6f) {
                    if (y >= panelRenderer.zoomResetT && y <= panelRenderer.zoomResetB) {
                        camZoom = 1.0f;
                        sound.playClick();
                        invalidate();
                        return true;
                    }
                    draggingZoomSlider = true;
                    applyZoomFromTouchY(y);
                    invalidate();
                    return true;
                } else if (y > topLimitY && y < dockScreenTopY) {
                    float wx = toWorldX(x, w), wy = toWorldY(y, h);
                    int pHit = worldRenderer.hitTestPropIndex(data.placedProps, wx, wy);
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

            if (draggingScrollbar || scrollingPopup) {
                float[] sb = new float[7];
                if (getActivePopupScrollBounds(w, h, sb) && sb[6] > 0.5f) {
                    float pyT = toPopupY(y, h);
                    float listT = sb[4], listB = sb[5], maxScroll = sb[6];
                    if (draggingScrollbar) {
                        moved = true;
                        float frac = Math.max(0f, Math.min(1f, (pyT - listT) / Math.max(1f, listB - listT)));
                        setCurrentPopupScroll(frac * maxScroll);
                        invalidate();
                    } else {
                        if (Math.abs(x - startX) > 8f || Math.abs(y - startY) > 8f) {
                            moved = true;
                        }
                        if (moved) {
                            float delta = popupDragStartY - pyT;
                            setCurrentPopupScroll(Math.max(0f, Math.min(maxScroll, popupScrollStart + delta)));
                            invalidate();
                        }
                    }
                }
                return true;
            }

            if (activePanel == GardenPanelRenderer.TAB_GARDEN && infoPlotIdx >= 0 && infoPlotIdx < data.plots.size()) {
                if (scrollingCropInfo) {
                    if (Math.abs(y - startY) > 8f) moved = true;
                    if (moved) {
                        float maxS = cropInfoRenderer.computeMaxScroll(h, data.plots.get(infoPlotIdx).mutationsMask);
                        float delta = cropInfoDragStartY - y;
                        cropInfoScroll = Math.max(0f, Math.min(maxS, cropInfoScrollStart + delta));
                        invalidate();
                    }
                }
                return true;
            }

            if (draggingZoomSlider) {
                applyZoomFromTouchY(y);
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
                        float wx = toWorldX(x, w), wy = toWorldY(y, h);
                        float pwGrid = worldRenderer.propSizeGridW();
                        float phGrid = worldRenderer.propSizeGridH();
                        GardenModels.DecorProp pr = data.placedProps.get(draggingPropIdx);
                        float candY = Math.max(-1.5f, Math.min(6.5f, worldRenderer.screenToGridY(wy) - phGrid));
                        float candX = Math.max(-4.5f, Math.min(13.5f, worldRenderer.screenToGridX(wx, wy) - pwGrid * 0.5f));
                        if (!worldRenderer.collidesWithWorld(data.placedProps, draggingPropIdx, candX, candY, pwGrid, phGrid, true)) {
                            pr.gridX = candX;
                            pr.gridY = candY;
                        } else if (!worldRenderer.collidesWithWorld(data.placedProps, draggingPropIdx, candX, pr.gridY, pwGrid, phGrid, true)) {
                            pr.gridX = candX;
                        } else if (!worldRenderer.collidesWithWorld(data.placedProps, draggingPropIdx, pr.gridX, candY, pwGrid, phGrid, true)) {
                            pr.gridY = candY;
                        }
                        invalidate();
                        return true;
                    }
                }

                if (startY > topLimitY && startY < dockScreenTopY) {
                    float dx = (x - downX) / camZoom, dy = (y - downY) / camZoom;
                    if (Math.abs(x - startX) > 8f || Math.abs(y - startY) > 8f) moved = true;
                    if (moved) {
                        camX = Math.max(-480f, Math.min(480f, camX + dx));
                        camY = Math.max(-280f, Math.min(280f, camY + dy));
                        invalidate();
                    }
                    downX = x;
                    downY = y;
                }
            }
            return true;
        }

        if (action == MotionEvent.ACTION_UP) {
            scrollingPopup = false;
            draggingScrollbar = false;
            if (draggingZoomSlider) {
                draggingZoomSlider = false;
                sound.playClick();
                invalidate();
                return true;
            }
            if (activePanel == GardenPanelRenderer.TAB_GARDEN && infoPlotIdx >= 0 && infoPlotIdx < data.plots.size()) {
                boolean wasMoved = moved;
                scrollingCropInfo = false;
                if (!wasMoved) {
                    handleCropInfoTap(x, y, w, h);
                    persistence.save(data);
                }
                invalidate();
                return true;
            }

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
                applyDraggedHotbarSlot(hotbarDraggingSlot, toWorldX(x, w), toWorldY(y, h), y);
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

    private boolean getActivePopupScrollBounds(int w, int h, float[] out) {
        if (activePanel == GardenPanelRenderer.PANEL_CHAT) {
            float pw = chatRenderer.computePopupWidth(paint, w, chatMessages, chatDraft);
            float ph = Math.min(380f, h - 134f);
            float px = (w - pw) * 0.5f;
            float py = (h - ph) * 0.5f - 8f;
            float listT = py + 100f;
            float listB = py + ph - 119f;
            float maxS = chatRenderer.computeMaxScroll(paint, w, h, chatMessages, chatDraft);
            out[0] = px; out[1] = py; out[2] = pw; out[3] = ph; out[4] = listT; out[5] = listB; out[6] = maxS;
            return true;
        }
        if (activePanel == GardenPanelRenderer.PANEL_FRIENDS) {
            if (activeDmFriend != null) {
                float pw = friendsRenderer.computeDmPopupWidth(paint, w, dmMessages, dmDraft);
                float ph = Math.min(380f, h - 134f);
                float px = (w - pw) * 0.5f;
                float py = (h - ph) * 0.5f - 8f;
                float listT = py + 100f;
                float listB = py + ph - 119f;
                float maxS = friendsRenderer.computeMaxDmScroll(paint, w, h, dmMessages, dmDraft);
                out[0] = px; out[1] = py; out[2] = pw; out[3] = ph; out[4] = listT; out[5] = listB; out[6] = maxS;
                return true;
            }
            float pw = Math.min(600f, w - 28f);
            float ph = Math.min(380f, h - 134f);
            float px = (w - pw) * 0.5f;
            float py = (h - ph) * 0.5f - 8f;
            float bodyT = py + 106f;
            float bodyB = py + ph - 36f;
            float listT = (friendsSubTab == FriendsPanelRenderer.SUB_ADD_FRIEND) ? (bodyT + 44f) : (bodyT + 42f);
            int itemCount = friendsSubTab == FriendsPanelRenderer.SUB_FRIENDS
                    ? friendsList.size()
                    : (friendsSubTab == FriendsPanelRenderer.SUB_REQUESTS
                    ? (incomingRequests.size() + outgoingRequests.size())
                    : discoverPlayers.size());
            float maxS = friendsRenderer.computeMaxScroll(w, h, friendsSubTab, itemCount);
            out[0] = px; out[1] = py; out[2] = pw; out[3] = ph; out[4] = listT; out[5] = bodyB; out[6] = maxS;
            return true;
        }
        if (activePanel == GardenPanelRenderer.PANEL_SOCIAL) {
            float pw = Math.min(600f, w - 28f);
            float ph = Math.min(380f, h - 134f);
            float px = (w - pw) * 0.5f;
            float py = (h - ph) * 0.5f - 8f;
            float bodyT = py + 106f;
            float bodyB = py + ph - 36f;
            if (socialSubTab == CloudSocialPanelRenderer.SUB_INBOX) {
                float maxS = socialRenderer.getMaxSocialScroll(w, h, socialSubTab, inboxGifts.size());
                out[0] = px; out[1] = py; out[2] = pw; out[3] = ph; out[4] = bodyT + 42f; out[5] = bodyB; out[6] = maxS;
                return true;
            } else if (socialSubTab == CloudSocialPanelRenderer.SUB_LEADERBOARD) {
                float maxS = socialRenderer.getMaxSocialScroll(w, h, socialSubTab, leaderboardEntries.size());
                out[0] = px; out[1] = py; out[2] = pw; out[3] = ph; out[4] = bodyT + 74f; out[5] = bodyB; out[6] = maxS;
                return true;
            }
            return false;
        }
        if (activePanel == GardenPanelRenderer.PANEL_ADMIN) {
            return adminRenderer.getScrollBounds(w, h, adminSubTab, !adminToken.isEmpty(),
                    adminShowAllSeeds, adminEventsSubMode, adminPlayers.size(), out);
        }
        float maxS = panelRenderer.getMaxPanelScroll(data, w, h, activePanel, shopSubTab);
        if (maxS <= 0f) return false;
        float px = panelRenderer.panelX(w);
        float py = panelRenderer.panelY(h);
        float pw = panelRenderer.panelW(w);
        float ph = panelRenderer.panelH(h);
        float listT = py + 104f;
        float listB = py + ph - 14f;
        if (activePanel == GardenPanelRenderer.TAB_MARKET) {
            listT = py + 104f;
            listB = py + ph - 66f;
        } else if (activePanel == GardenPanelRenderer.PANEL_ALMANAC) {
            listT = py + 84f;
            listB = py + ph - 60f;
        } else if (activePanel == GardenPanelRenderer.PANEL_EVENTS) {
            listT = py + 104f;
            listB = py + ph - 16f;
        }
        out[0] = px; out[1] = py; out[2] = pw; out[3] = ph; out[4] = listT; out[5] = listB; out[6] = maxS;
        return true;
    }

    private float getCurrentPopupScroll() {
        if (activePanel == GardenPanelRenderer.PANEL_CHAT) return chatScroll;
        if (activePanel == GardenPanelRenderer.PANEL_FRIENDS) {
            return activeDmFriend != null ? dmScroll : friendsScroll;
        }
        if (activePanel == GardenPanelRenderer.PANEL_SOCIAL) return socialScroll;
        if (activePanel == GardenPanelRenderer.PANEL_ADMIN) return adminScroll;
        return panelScroll;
    }

    private void setCurrentPopupScroll(float v) {
        float val = Math.max(0f, v);
        if (activePanel == GardenPanelRenderer.PANEL_CHAT) {
            chatScroll = val;
        } else if (activePanel == GardenPanelRenderer.PANEL_FRIENDS) {
            if (activeDmFriend != null) dmScroll = val;
            else friendsScroll = val;
        } else if (activePanel == GardenPanelRenderer.PANEL_SOCIAL) {
            socialScroll = val;
        } else if (activePanel == GardenPanelRenderer.PANEL_ADMIN) {
            adminScroll = val;
        } else {
            panelScroll = val;
        }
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

    private void applyDraggedHotbarSlot(GardenModels.InvSlot slot, float x, float y, float rawScreenY) {
        float ms = mainScale();
        if (rawScreenY <= 78f * ms || rawScreenY >= getHeight() - 122f * ms) return;
        if (slot.kind == GardenModels.InvKind.SEED) {
            int plotIdx = worldRenderer.hitTestPlotIndex(data.plots, x, y);
            if (plotIdx >= 0) {
                GardenModels.PlotState p = data.plots.get(plotIdx);
                float px = worldRenderer.gridToScreenX(p.col + 0.5f, p.row + 0.5f);
                float py = worldRenderer.gridToScreenY(p.row + 0.4f);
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
                float px = worldRenderer.gridToScreenX(p.col + 0.5f, p.row + 0.5f);
                float py = worldRenderer.gridToScreenY(p.row + 0.4f);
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
        } else if (slot.kind == GardenModels.InvKind.SPRINKLER) {
            placeSprinklerAt(slot.itemIndex, x, y);
        }
    }

    private void placeSprinklerAt(int sprinklerIdx, float x, float y) {
        if (sprinklerIdx < 0 || sprinklerIdx >= data.sprinklerBag.length || data.sprinklerBag[sprinklerIdx] <= 0) {
            return;
        }
        if (!worldRenderer.hitTestPlotBed(x, y)) {
            spawnPopup(x, y - 10f, "TAP ANYWHERE ON PLOTS TO PLACE SPRINKLER!", 0xffffc988);
            sound.playError();
            return;
        }
        float gx = Math.max(0.15f, Math.min(9.85f, worldRenderer.screenToGridX(x, y)));
        float gy = Math.max(0.15f, Math.min(4.85f, worldRenderer.screenToGridY(y)));
        GardenModels.SprinklerType st = GardenModels.SprinklerType.values()[sprinklerIdx];
        long now = System.currentTimeMillis();
        data.sprinklerBag[sprinklerIdx]--;
        GardenModels.PlacedSprinkler sp = new GardenModels.PlacedSprinkler(st, gx, gy, now + st.durationMs);
        data.placedSprinklers.add(sp);
        for (GardenModels.PlotState pl : data.plots) {
            if (!pl.isEmpty() && sp.coversPlot(pl.col, pl.row)) {
                pl.watered = true;
            }
        }
        farmer.targetX = gx;
        farmer.targetY = Math.min(5.2f, gy + 0.45f);
        GardenPersistence.rebuildDynamicInv(data);
        syncDefaultActiveSlot();
        persistence.save(data);
        spawnBurst(x, y, st.accentColor, 16);
        spawnPopup(x, y - 14f, "PLACED " + st.displayName.toUpperCase(Locale.US) + "!", st.accentColor);
        sound.playWater();
    }

    private void placeDecorAt(int decorIdx, float x, float y) {
        if (decorIdx < 0 || decorIdx >= data.decorBag.length || data.decorBag[decorIdx] <= 0) return;
        float pwg = worldRenderer.propSizeGridW();
        float phg = worldRenderer.propSizeGridH();
        float gy = Math.max(-1.5f, Math.min(6.5f, worldRenderer.screenToGridY(y) - phg));
        float gx = Math.max(-4.5f, Math.min(13.5f, worldRenderer.screenToGridX(x, y) - pwg * 0.5f));
        if (worldRenderer.collidesWithWorld(data.placedProps, -1, gx, gy,
                worldRenderer.propSizeGridW(), worldRenderer.propSizeGridH(), true)) {
            spawnPopup(x, y - 10f, "BLOCKED BY BUILDING, PLOT OR PROP!", 0xffffb38a);
            sound.playError();
            return;
        }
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
        float dockW = Math.min(720f, vw - 16f);
        float sx = (vw - dockW) * 0.5f;
        float lockBtnLeft = sx + dockW - 52f;
        float availHotbar = (lockBtnLeft - 6f) - panelRenderer.hotbarStartX;
        int maxSlots = Math.max(2, Math.min(5, (int) (availHotbar / 44f)));
        if (vx < panelRenderer.hotbarStartX || vx >= lockBtnLeft - 2f) return -1;
        int idx = (int) ((vx - panelRenderer.hotbarStartX) / (panelRenderer.hotbarSlotW + 4f));
        if (idx >= 0 && idx < maxSlots) return idx;
        return -1;
    }

    private void handleCropInfoTap(float x, float y, int w, int h) {
        if (infoPlotIdx < 0 || infoPlotIdx >= data.plots.size()) {
            infoPlotIdx = -1;
            return;
        }
        GardenModels.PlotState pl = data.plots.get(infoPlotIdx);
        float px = cropInfoRenderer.panelX(w), py = cropInfoRenderer.panelY(h);
        float pw = cropInfoRenderer.panelW(w), ph = cropInfoRenderer.panelH(h);
        if (x < px || x > px + pw || y < py || y > py + ph) {
            infoPlotIdx = -1;
            sound.playClick();
            return;
        }
        if (x >= cropInfoRenderer.closeL - 8f && x <= cropInfoRenderer.closeR + 8f
                && y >= cropInfoRenderer.closeT - 8f && y <= cropInfoRenderer.closeB + 8f) {
            infoPlotIdx = -1;
            sound.playClick();
            return;
        }
        if (x >= cropInfoRenderer.lockBtnL && x <= cropInfoRenderer.lockBtnR
                && y >= cropInfoRenderer.lockBtnT && y <= cropInfoRenderer.lockBtnB) {
            pl.locked = !pl.locked;
            float cx = worldRenderer.gridToScreenX(pl.col + 0.5f, pl.row + 0.5f);
            float cy = worldRenderer.gridToScreenY(pl.row + 0.35f);
            spawnPopup(cx, cy - 10f, pl.locked ? "CROP LOCKED!" : "CROP UNLOCKED!",
                    pl.locked ? 0xffffe366 : 0xffa6f77b);
            sound.playClick();
            return;
        }
        if (x >= cropInfoRenderer.harvestBtnL && x <= cropInfoRenderer.harvestBtnR
                && y >= cropInfoRenderer.harvestBtnT && y <= cropInfoRenderer.harvestBtnB) {
            if (pl.locked) {
                sound.playError();
                return;
            }
            if (pl.isRipe()) {
                int target = infoPlotIdx;
                infoPlotIdx = -1;
                harvestSinglePlot(target);
            } else {
                sound.playClick();
            }
        }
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
            panelScroll = 0f;
            socialScroll = 0f;
            activeDmFriend = null;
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
            if (vx >= panelRenderer.updateBtnL && vx <= panelRenderer.updateBtnR) {
                sound.playClick();
                checkForUpdates(true);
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
                panelScroll = 0f;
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
            if (vx >= panelRenderer.friendsBtnL && vx <= panelRenderer.friendsBtnR) {
                if (activePanel == GardenPanelRenderer.PANEL_FRIENDS) {
                    activePanel = GardenPanelRenderer.TAB_GARDEN;
                } else {
                    openFriendsPopup();
                }
                sound.playClick();
                return;
            }
            if (vx >= panelRenderer.chatBtnL && vx <= panelRenderer.chatBtnR) {
                if (activePanel == GardenPanelRenderer.PANEL_CHAT) {
                    activePanel = GardenPanelRenderer.TAB_GARDEN;
                } else {
                    openChatPopup();
                }
                sound.playClick();
                return;
            }
            if (vx >= panelRenderer.weatherBtnL && vx <= panelRenderer.weatherBtnR) {
                activePanel = (activePanel == GardenPanelRenderer.PANEL_EVENTS)
                        ? GardenPanelRenderer.TAB_GARDEN
                        : GardenPanelRenderer.PANEL_EVENTS;
                panelScroll = 0f;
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
            panelScroll = 0f;
            sound.playClick();
            return;
        }

        // 4. Open Popup Panel Taps (converted to popup virtual coordinates)
        if (activePanel == GardenPanelRenderer.PANEL_CHAT) {
            handleChatTap(toPopupX(x, w), toPopupY(y, h), w, h);
            return;
        }
        if (activePanel == GardenPanelRenderer.PANEL_FRIENDS) {
            handleFriendsTap(toPopupX(x, w), toPopupY(y, h), w, h);
            return;
        }
        if (activePanel == GardenPanelRenderer.PANEL_SOCIAL) {
            handleSocialTap(toPopupX(x, w), toPopupY(y, h), w, h);
            return;
        }
        if (activePanel == GardenPanelRenderer.PANEL_ADMIN) {
            handleAdminTap(toPopupX(x, w), toPopupY(y, h), w, h);
            return;
        }
        if (activePanel != GardenPanelRenderer.TAB_GARDEN) {
            handlePanelTap(toPopupX(x, w), toPopupY(y, h), w, h);
            return;
        }

        // 5. Bottom Dock: 6 Tools (HAND, WATER, LOCK, INFO, BUILD, CLEAR) + Dynamic Inventory Hotbar + Bar Lock
        float dockScreenTopY = h - 122f * ms;
        if (y >= dockScreenTopY && y < navScreenTopY) {
            float vx = x / ms;
            float dockW = Math.min(720f, vw - 16f);
            float sx = (vw - dockW) * 0.5f;
            if (vx >= panelRenderer.lockBtnL && vx <= panelRenderer.lockBtnR) {
                data.hotbarLocked = !data.hotbarLocked;
                if (data.hotbarLocked) {
                    activeTool = GardenModels.Tool.PLANT_HARVEST;
                }
                persistence.save(data);
                sound.playClick();
                spawnPopup(w * 0.5f, dockScreenTopY - 12f,
                        data.hotbarLocked ? "HOTBAR LOCKED!" : "HOTBAR UNLOCKED!",
                        data.hotbarLocked ? 0xffffe366 : 0xffa6f77b);
                return;
            }
            GardenModels.Tool[] tools = GardenModels.Tool.values();
            float toolW = dockW < 620f ? 44f : 52f;
            float toolsEnd = sx + 7f + tools.length * (toolW + 3f);
            if (vx >= sx + 7f && vx <= toolsEnd) {
                int tIdx = Math.max(0, Math.min(tools.length - 1, (int) ((vx - (sx + 7f)) / (toolW + 3f))));
                activeTool = tools[tIdx];
                if (activeTool != GardenModels.Tool.PLANT_HARVEST
                        && activeSlot != null && activeSlot.kind != GardenModels.InvKind.SEED
                        && !data.hotbarLocked) {
                    activeSlot = null;
                }
                sound.playClick();
                return;
            }
            int hIdx = hitTestHotbarSlot(vx, vw);
            if (hIdx >= 0 && hIdx < data.dynamicInv.size()) {
                if (data.hotbarLocked) {
                    sound.playError();
                    spawnPopup(w * 0.5f, dockScreenTopY - 12f, "HOTBAR LOCKED! TAP BAR TO CHANGE", 0xffffd86b);
                    return;
                }
                equipInventorySlot(data.dynamicInv.get(hIdx));
                sound.playClick();
                return;
            }
            return;
        }

        // Convert screen coordinates to zoomed 3D world coordinates for ALL world taps!
        float wx = toWorldX(x, w);
        float wy = toWorldY(y, h);

        // 6. World Taps (Sprinkler free-place on plots -> Plots -> Barn -> Market -> Props -> Build Plot / Place Decor -> Animals -> Walk)
        if (activeSlot != null && activeSlot.kind == GardenModels.InvKind.SPRINKLER && worldRenderer.hitTestPlotBed(wx, wy)) {
            placeSprinklerAt(activeSlot.itemIndex, wx, wy);
            return;
        }
        int plotIdx = worldRenderer.hitTestPlotIndex(data.plots, wx, wy);
        if (plotIdx >= 0) {
            interactWithPlot(plotIdx);
            return;
        }
        if (worldRenderer.hitTestBarn(wx, wy)) {
            farmer.targetX = worldRenderer.screenToGridX((worldRenderer.barnL + worldRenderer.barnR) * 0.5f, worldRenderer.barnB);
            farmer.targetY = worldRenderer.screenToGridY(worldRenderer.barnB) + 0.35f;
            activePanel = GardenPanelRenderer.PANEL_ALMANAC;
            panelScroll = 0f;
            sound.playClick();
            return;
        }
        if (worldRenderer.hitTestMarket(wx, wy)) {
            farmer.targetX = worldRenderer.screenToGridX((worldRenderer.marketL + worldRenderer.marketR) * 0.5f, worldRenderer.marketB);
            farmer.targetY = worldRenderer.screenToGridY(worldRenderer.marketB) + 0.35f;
            activePanel = GardenPanelRenderer.TAB_MARKET;
            sound.playClick();
            return;
        }
        if (worldRenderer.hitTestHarvestStand(wx, wy)) {
            farmer.targetX = worldRenderer.screenToGridX((worldRenderer.standL + worldRenderer.standR) * 0.5f, worldRenderer.standB);
            farmer.targetY = worldRenderer.screenToGridY(worldRenderer.standB) + 0.35f;
            triggerHarvestAllStand();
            return;
        }

        int propIdx = worldRenderer.hitTestPropIndex(data.placedProps, wx, wy);
        if (propIdx >= 0 && activeTool == GardenModels.Tool.CLEAR) {
            GardenModels.DecorProp removed = data.placedProps.remove(propIdx);
            data.decorBag[removed.type.ordinal()]++;
            GardenPersistence.rebuildDynamicInv(data);
            syncDefaultActiveSlot();
            spawnBurst(wx, wy, 0xffffe27a, 8);
            spawnPopup(wx, wy - 12f, "STORED " + removed.type.displayName.toUpperCase(Locale.US), 0xffffe599);
            sound.playClick();
            return;
        }

        if (activeTool == GardenModels.Tool.BUILD_PLOT) {
            tryBuildPlotAt(wx, wy);
            return;
        }

        if (activeSlot != null && activeSlot.kind == GardenModels.InvKind.DECOR) {
            placeDecorAt(activeSlot.itemIndex, wx, wy);
            return;
        }
        if (activeSlot != null && activeSlot.kind == GardenModels.InvKind.SPRINKLER) {
            placeSprinklerAt(activeSlot.itemIndex, wx, wy);
            return;
        }

        long now = System.currentTimeMillis();
        for (GardenModels.AnimalEntity a : animals) {
            float ax = worldRenderer.gridToScreenX(a.xNorm, a.yNorm);
            float ay = worldRenderer.gridToScreenY(a.yNorm);
            if (Math.abs(wx - ax) <= 28f && Math.abs(wy - ay) <= 28f) {
                a.bubbleUntil = now + 1800L;
                spawnBurst(ax, ay - 12f, 0xffff8899, 6);
                sound.playClick();
                return;
            }
        }

        // Walk farmer toward tapped 3D ground position (no collision blocking)
        farmer.targetX = worldRenderer.screenToGridX(wx, wy);
        farmer.targetY = worldRenderer.screenToGridY(wy);
    }

    private void tryBuildPlotAt(float x, float y) {
        if (data.plots.size() >= GardenModels.MAX_PLOTS) {
            spawnPopup(x, y - 12f, "MAX " + GardenModels.MAX_PLOTS + " FIXED PLOTS REACHED!", 0xffffa688);
            sound.playError();
            return;
        }
        int col = worldRenderer.hitTestGridCol(x, y);
        int row = worldRenderer.hitTestGridRow(y);
        if (!GardenModels.isValidFixedPlotCell(col, row)) {
            spawnPopup(x, y - 12f, "TAP ONE OF THE 50 FIXED '+' SLOTS", 0xffffc988);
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
            spawnPopup(x, y - 12f, "NEED " + GardenModels.formatCoins(cost) + " COINS TO BUILD PLOT", 0xffff9e82);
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
        farmer.targetX = col + 0.14f;
        farmer.targetY = row + 0.72f;
        addXp(15);

        float cx = worldRenderer.gridToScreenX(col + 0.5f, row + 0.5f);
        float cy = worldRenderer.gridToScreenY(row + 0.5f);
        spawnBurst(cx, cy, 0xff9ef06b, 14);
        spawnPopup(cx, cy - 12f, usedPermit ? "PLOT BUILT! (PERMIT)" : ("PLOT BUILT! -" + GardenModels.formatCoins(cost)), 0xffa6f57d);
        sound.playPlant();
    }

    private void interactWithPlot(int idx) {
        selectedPlot = idx;
        GardenModels.PlotState p = data.plots.get(idx);
        farmer.targetX = p.col + 0.14f;
        farmer.targetY = p.row + 0.72f;
        float px = worldRenderer.gridToScreenX(p.col + 0.5f, p.row + 0.5f);
        float py = worldRenderer.gridToScreenY(p.row + 0.4f);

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

        if (activeTool == GardenModels.Tool.LOCK) {
            if (p.isEmpty()) {
                spawnPopup(px, py - 10f, "NO CROP TO LOCK", 0xffffd888);
                sound.playError();
            } else {
                p.locked = !p.locked;
                spawnBurst(px, py, p.locked ? 0xffffd859 : 0xffa6f77b, 10);
                spawnPopup(px, py - 10f, p.locked ? "CROP LOCKED!" : "CROP UNLOCKED!",
                        p.locked ? 0xffffe366 : 0xffa6f77b);
                sound.playClick();
            }
            return;
        }

        if (activeTool == GardenModels.Tool.INFO) {
            if (p.isEmpty()) {
                spawnPopup(px, py - 10f, "EMPTY PLOT", 0xffd7e8cc);
                sound.playClick();
            } else {
                infoPlotIdx = idx;
                cropInfoScroll = 0f;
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
                if (p.locked) {
                    spawnPopup(px, py - 10f, "LOCKED! UNLOCK FIRST", 0xffffd859);
                    sound.playError();
                    return;
                }
                p.cropIndex = -1;
                p.progress = 0f;
                p.fertilized = false;
                p.mutationsMask = 0;
                p.locked = false;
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

        long nowMs = System.currentTimeMillis();
        GardenModels.WeatherType weather = GardenModels.WeatherType.values()[data.weatherIndex];
        boolean autoWater = GardenModels.hasAutoWaterEvent(data.activeEvents, weather)
                || GardenModels.computePlotSprinklerEffect(data.placedSprinklers, p.col, p.row, nowMs).count > 0;

        if (p.isEmpty()) {
            int seedToPlant = (activeSlot != null && activeSlot.kind == GardenModels.InvKind.SEED)
                    ? activeSlot.itemIndex : data.selectedSeed;
            if (data.seeds[seedToPlant] > 0) {
                data.seeds[seedToPlant]--;
                data.selectedSeed = seedToPlant;
                p.cropIndex = seedToPlant;
                p.progress = 0f;
                p.mutationsMask = 0;
                if (autoWater) {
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
            if (p.locked) {
                infoPlotIdx = idx;
                cropInfoScroll = 0f;
                spawnPopup(px, py - 12f, "CROP LOCKED!", 0xffffe366);
                sound.playError();
                return;
            }
            harvestSinglePlot(idx);
        } else {
            infoPlotIdx = idx;
            cropInfoScroll = 0f;
            sound.playClick();
        }
    }

    private void harvestSinglePlot(int idx) {
        if (idx < 0 || idx >= data.plots.size()) return;
        GardenModels.PlotState p = data.plots.get(idx);
        if (p.isEmpty() || !p.isRipe() || p.locked) return;
        float px = worldRenderer.gridToScreenX(p.col + 0.5f, p.row + 0.5f);
        float py = worldRenderer.gridToScreenY(p.row + 0.4f);
        long nowMs = System.currentTimeMillis();
        GardenModels.WeatherType weather = GardenModels.WeatherType.values()[data.weatherIndex];
        boolean autoWater = GardenModels.hasAutoWaterEvent(data.activeEvents, weather)
                || GardenModels.computePlotSprinklerEffect(data.placedSprinklers, p.col, p.row, nowMs).count > 0;

        if (data.basket.size() >= GardenModels.MAX_STORAGE) {
            spawnPopup(px, py - 12f, "STORAGE FULL! (" + GardenModels.MAX_STORAGE + "/" + GardenModels.MAX_STORAGE + ")", 0xffff7e6b);
            sound.playError();
            return;
        }

        GardenModels.CropType ct = GardenModels.CropType.values()[p.cropIndex];
        GardenModels.SprinklerEffect spFx = GardenModels.computePlotSprinklerEffect(
                data.placedSprinklers, p.col, p.row, nowMs);
        GardenModels.HarvestItem item = GardenModels.rollHarvest(
                ct, p.watered, p.fertilized, p.mutationsMask, spFx, data.activeEvents, weather, rng);
        data.basket.add(item);

        data.totalKgHarvested += item.weightKg;
        data.harvestCounts[ct.ordinal()]++;
        boolean newRecord = item.weightKg > data.bestWeightKg[ct.ordinal()];
        if (newRecord) {
            data.bestWeightKg[ct.ordinal()] = item.weightKg;
        }

        p.cropIndex = -1;
        p.progress = 0f;
        p.watered = autoWater;
        p.fertilized = false;
        p.mutationsMask = 0;
        p.locked = false;

        addXp(item.quality == GardenModels.QualityTier.GIANT ? 24 : 10);
        advanceQuest(0, ct.ordinal(), 1f);
        if (item.quality == GardenModels.QualityTier.PLUMP || item.quality == GardenModels.QualityTier.GIANT) {
            advanceQuest(2, -1, 1f);
        }

        String mutBadge = item.mutationsMask != 0
                ? (" [" + GardenModels.MutationType.count(item.mutationsMask) + "M]")
                : "";
        String label = String.format(Locale.US, "%s %.2f KG%s", item.quality.tag, item.weightKg, mutBadge);
        if (newRecord) {
            label = "RECORD! " + String.format(Locale.US, "%.2f KG%s", item.weightKg, mutBadge);
        }
        spawnPopup(px, py - 10f, label, item.quality.color);
        spawnBurst(px, py, item.quality == GardenModels.QualityTier.GIANT ? 0xffffde59 : 0xff9ef06b,
                item.quality == GardenModels.QualityTier.GIANT ? 18 : 10);

        if (item.quality == GardenModels.QualityTier.GIANT) sound.playGiant();
        else sound.playHarvest();
    }

    private void triggerHarvestAllStand() {
        float popX = (worldRenderer.standL + worldRenderer.standR) * 0.5f;
        float popY = worldRenderer.standT - 8f;

        int ripeCount = 0;
        int lockedSkipped = 0;
        for (GardenModels.PlotState pl : data.plots) {
            if (!pl.isEmpty() && !pl.hasWeed && pl.isRipe()) {
                if (pl.locked) lockedSkipped++;
                else ripeCount++;
            }
        }
        if (ripeCount == 0) {
            spawnPopup(popX, popY,
                    lockedSkipped > 0 ? ("ALL " + lockedSkipped + " RIPE CROPS LOCKED!") : "NO RIPE CROPS TO HARVEST!",
                    0xffffc988);
            sound.playError();
            return;
        }
        if (data.basket.size() >= GardenModels.MAX_STORAGE) {
            spawnPopup(popX, popY, "STORAGE FULL! (" + GardenModels.MAX_STORAGE + "/" + GardenModels.MAX_STORAGE + ")", 0xffff7e6b);
            sound.playError();
            return;
        }
        if (data.coins < GardenModels.HARVEST_ALL_COST) {
            spawnPopup(popX, popY, "NEED " + GardenModels.formatCoins(GardenModels.HARVEST_ALL_COST) + " COINS!", 0xffff8d73);
            sound.playError();
            return;
        }

        data.coins -= GardenModels.HARVEST_ALL_COST;
        long nowMs = System.currentTimeMillis();
        GardenModels.WeatherType weather = GardenModels.WeatherType.values()[data.weatherIndex];
        boolean autoWaterEv = GardenModels.hasAutoWaterEvent(data.activeEvents, weather);

        int harvested = 0;
        boolean storageReachedCap = false;
        for (GardenModels.PlotState pl : data.plots) {
            if (pl.isEmpty() || pl.hasWeed || !pl.isRipe() || pl.locked) continue;
            if (data.basket.size() >= GardenModels.MAX_STORAGE) {
                storageReachedCap = true;
                break;
            }
            GardenModels.CropType ct = GardenModels.CropType.values()[pl.cropIndex];
            GardenModels.SprinklerEffect spFx = GardenModels.computePlotSprinklerEffect(
                    data.placedSprinklers, pl.col, pl.row, nowMs);
            GardenModels.HarvestItem item = GardenModels.rollHarvest(
                    ct, pl.watered, pl.fertilized, pl.mutationsMask, spFx, data.activeEvents, weather, rng);
            data.basket.add(item);

            data.totalKgHarvested += item.weightKg;
            data.harvestCounts[ct.ordinal()]++;
            if (item.weightKg > data.bestWeightKg[ct.ordinal()]) {
                data.bestWeightKg[ct.ordinal()] = item.weightKg;
            }

            boolean autoWater = autoWaterEv || spFx.count > 0;
            pl.cropIndex = -1;
            pl.progress = 0f;
            pl.watered = autoWater;
            pl.fertilized = false;
            pl.mutationsMask = 0;
            pl.locked = false;

            addXp(item.quality == GardenModels.QualityTier.GIANT ? 24 : 10);
            advanceQuest(0, ct.ordinal(), 1f);
            if (item.quality == GardenModels.QualityTier.PLUMP || item.quality == GardenModels.QualityTier.GIANT) {
                advanceQuest(2, -1, 1f);
            }

            float px = worldRenderer.gridToScreenX(pl.col + 0.5f, pl.row + 0.5f);
            float py = worldRenderer.gridToScreenY(pl.row + 0.4f);
            spawnBurst(px, py, item.quality == GardenModels.QualityTier.GIANT ? 0xffffde59 : 0xff9ef06b, 8);
            harvested++;
        }

        if (harvested > 0) {
            spawnBurst(popX, worldRenderer.standT + 28f, 0xffffe57a, 18);
            String msg = "HARVESTED " + harvested + " CROP(S)! -1M";
            if (lockedSkipped > 0) {
                msg += " (" + lockedSkipped + " LOCKED)";
            }
            if (storageReachedCap) {
                msg += " (STORAGE " + GardenModels.MAX_STORAGE + "/" + GardenModels.MAX_STORAGE + "!)";
            }
            spawnPopup(getWidth() * 0.5f, 108f * mainScale(), msg, 0xffa6f77b);
            sound.playGiant();
            persistence.save(data);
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

        if (activePanel == GardenPanelRenderer.PANEL_EVENTS) {
            return;
        }

        if (activePanel == GardenPanelRenderer.TAB_SHOP) {
            float tabY = py + 58f;
            float tabH = 38f;
            if (y >= tabY && y <= tabY + tabH) {
                float tabW = (pw - 40f) / 4f;
                int sub = Math.max(0, Math.min(3, (int) ((x - (px + 14f)) / (tabW + 4f))));
                shopSubTab = sub;
                panelScroll = 0f;
                sound.playClick();
                return;
            }

            float listT = tabY + tabH + 8f;
            if (shopSubTab == GardenPanelRenderer.SHOP_SUB_SUPPLIES) {
                float rowH = 68f;
                if (y >= listT && y <= listT + rowH && x >= px + pw - 154 && x <= px + pw - 20) {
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
                if (y >= r2 && y <= r2 + rowH && x >= px + pw - 154 && x <= px + pw - 20) {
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

            List<GardenModels.CropType> shopCrops = null;
            int totalRows;
            if (shopSubTab == GardenPanelRenderer.SHOP_SUB_SEEDS) {
                shopCrops = GardenModels.getShopSeedCrops();
                totalRows = shopCrops.size();
            } else if (shopSubTab == GardenPanelRenderer.SHOP_SUB_SPRINKLERS) {
                totalRows = GardenModels.SprinklerType.values().length;
            } else {
                totalRows = GardenModels.DecorType.values().length;
            }
            float listB = py + ph - 14f;
            float cardR = px + pw - 32f;
            if (y < listT || y > listB || x < px + 14f || x > cardR) return;

            float rowH = 56f;
            float step = rowH + 5f;
            float maxScroll = panelRenderer.getMaxPanelScroll(data, w, h, activePanel, shopSubTab);
            float scroll = Math.max(0f, Math.min(maxScroll, panelScroll));
            float relY = (y - listT) + scroll;
            int r = (int) (relY / step);
            float inRowY = relY - r * step;
            if (r < 0 || r >= totalRows || inRowY > rowH) return;

            if (shopSubTab == GardenPanelRenderer.SHOP_SUB_SEEDS && shopCrops != null) {
                GardenModels.CropType ct = shopCrops.get(r);
                int ord = ct.ordinal();
                if (data.level < ct.unlockLevel) {
                    spawnPopup(w * 0.5f, py + 54f, "REQUIRES FARM LV." + ct.unlockLevel, 0xffffa688);
                    sound.playError();
                    return;
                }
                if (x >= cardR - 172f && x <= cardR - 80f) {
                    if (data.coins >= ct.seedCost) {
                        data.coins -= ct.seedCost;
                        data.seeds[ord]++;
                        GardenPersistence.rebuildDynamicInv(data);
                        if (!data.hotbarLocked) {
                            data.selectedSeed = ord;
                            activeSlot = new GardenModels.InvSlot(GardenModels.InvKind.SEED, ord);
                        }
                        sound.playClick();
                    } else {
                        sound.playError();
                    }
                } else if (x >= cardR - 74f && x <= cardR - 6f) {
                    double cost5 = ct.seedCost * 5.0;
                    if (data.coins >= cost5) {
                        data.coins -= cost5;
                        data.seeds[ord] += 5;
                        GardenPersistence.rebuildDynamicInv(data);
                        if (!data.hotbarLocked) {
                            data.selectedSeed = ord;
                            activeSlot = new GardenModels.InvSlot(GardenModels.InvKind.SEED, ord);
                        }
                        sound.playPlant();
                    } else {
                        sound.playError();
                    }
                }
            } else if (shopSubTab == GardenPanelRenderer.SHOP_SUB_SPRINKLERS) {
                GardenModels.SprinklerType st = GardenModels.SprinklerType.values()[r];
                if (x >= cardR - 112f && x <= cardR - 6f) {
                    if (data.coins >= st.cost) {
                        data.coins -= st.cost;
                        data.sprinklerBag[r]++;
                        GardenPersistence.rebuildDynamicInv(data);
                        if (!data.hotbarLocked) {
                            activeSlot = new GardenModels.InvSlot(GardenModels.InvKind.SPRINKLER, r);
                            activeTool = GardenModels.Tool.PLANT_HARVEST;
                        }
                        sound.playPlant();
                    } else {
                        sound.playError();
                    }
                }
            } else {
                GardenModels.DecorType dt = GardenModels.DecorType.values()[r];
                if (x >= cardR - 112f && x <= cardR - 6f) {
                    if (data.coins >= dt.cost) {
                        data.coins -= dt.cost;
                        data.decorBag[r]++;
                        GardenPersistence.rebuildDynamicInv(data);
                        if (!data.hotbarLocked) {
                            activeSlot = new GardenModels.InvSlot(GardenModels.InvKind.DECOR, r);
                        }
                        sound.playPlant();
                    } else {
                        sound.playError();
                    }
                }
            }
            return;
        }

        if (activePanel == GardenPanelRenderer.TAB_MARKET) {
            handleStorageTap(x, y, px, py, pw, ph);
            return;
        }

        if (activePanel == GardenPanelRenderer.TAB_FARM) {
            float halfW = (pw - 36f) * 0.5f;
            float cardB = py + ph - 62f;
            if (y >= py + ph - 54f && y <= py + ph - 8f) {
                float quarterW = (pw - 46f) / 4f;
                if (x < px + 17 + quarterW) {
                    activePanel = GardenPanelRenderer.PANEL_ALMANAC;
                    panelScroll = 0f;
                } else if (x < px + 23 + quarterW * 2f) {
                    activePanel = GardenPanelRenderer.PANEL_SOCIAL;
                    socialSubTab = CloudSocialPanelRenderer.SUB_LEADERBOARD;
                    refreshLeaderboard(true);
                } else if (x < px + 29 + quarterW * 3f) {
                    openAdminPanel();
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
                activePanel = GardenPanelRenderer.TAB_MARKET;
                panelScroll = 0f;
                sound.playClick();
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
                spawnPopup(w * 0.5f, py + 80f, "ORDER COMPLETE! +" + GardenModels.formatCoins(q.rewardCoins) + " COINS", 0xffffdf66);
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
        // 1. Multi-Song Music Player & Upload Row: [|<] [PLAY] [>|] [REPLAY] [AUTO] [+ SONG] [DEL]
        float mT = py + 58f;
        float mbY = mT + 34f;
        float mbB = py + 121f;
        if (y >= mbY && y <= mbB) {
            if (x >= px + 20 && x <= px + 60) {
                data.musicEnabled = true;
                sound.setMusicConfig(true, data.musicAutoReplay, data.musicVolume);
                data.selectedTrackIndex = sound.prevTrack(data);
                persistence.save(data);
                sound.playClick();
                return;
            }
            if (x >= px + 64 && x <= px + 148) {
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
            if (x >= px + 152 && x <= px + 192) {
                data.musicEnabled = true;
                sound.setMusicConfig(true, data.musicAutoReplay, data.musicVolume);
                data.selectedTrackIndex = sound.nextTrack(data);
                persistence.save(data);
                sound.playClick();
                return;
            }
            if (x >= px + 198 && x <= px + 278) {
                data.musicEnabled = true;
                sound.setMusicConfig(true, data.musicAutoReplay, data.musicVolume);
                sound.restartMusic();
                sound.playClick();
                return;
            }
            if (x >= px + 284 && x <= px + 394) {
                data.musicAutoReplay = !data.musicAutoReplay;
                sound.setMusicConfig(data.musicEnabled, data.musicAutoReplay, data.musicVolume);
                sound.playClick();
                return;
            }
            if (x >= px + 400 && x <= px + pw - 74) {
                sound.playClick();
                if (musicPickerDelegate != null) {
                    musicPickerDelegate.pickMusicFile((ok, storedFileName, displayNameOrError) -> {
                        if (ok) {
                            data.customMusicName = displayNameOrError;
                            data.musicEnabled = true;
                            sound.setMusicConfig(true, data.musicAutoReplay, data.musicVolume);
                            sound.addCustomTrack(data, storedFileName, displayNameOrError);
                            persistence.save(data);
                            spawnPopup(getWidth() * 0.5f, 100f, "SONG ADDED: " + displayNameOrError, 0xffa8f57b);
                            sound.playLevelUp();
                        } else if (!"Cancelled".equals(displayNameOrError)) {
                            spawnPopup(getWidth() * 0.5f, 100f, displayNameOrError, 0xffff9e82);
                            sound.playError();
                        }
                        invalidate();
                    });
                }
                return;
            }
            if (x >= px + pw - 68 && x <= px + pw - 20 && sound.isCurrentTrackUploaded()) {
                if (sound.deleteCurrentCustomTrack(data)) {
                    persistence.save(data);
                    spawnPopup(getWidth() * 0.5f, 100f, "REMOVED SONG FROM PLAYLIST", 0xffffe582);
                }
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

        // 4. Bottom Row: Reset Defaults | Admin Panel | View Credits
        float bT = py + 316f;
        float bB = py + ph - 12f;
        if (y >= bT && y <= bB) {
            float thirdW = (pw - 40f) / 3f;
            if (x < px + 17f + thirdW) {
                data.soundEnabled = true;
                data.vibrationEnabled = true;
                data.musicEnabled = true;
                data.musicAutoReplay = true;
                data.musicVolume = 0.75f;
                data.sfxVolume = 0.85f;
                data.mainUiScale = 1.0f;
                data.popupUiScale = 1.0f;
                sound.setEnabled(true);
                sound.setVibrationEnabled(true);
                sound.setSfxVolume(data.sfxVolume);
                sound.setMusicConfig(true, true, data.musicVolume);
                sound.startMusic();
                sound.playLevelUp();
                spawnPopup(getWidth() * 0.5f, 100f, "SETTINGS RESET TO DEFAULT", 0xffffe582);
            } else if (x < px + 23f + thirdW * 2f) {
                openAdminPanel();
                sound.playClick();
            } else {
                loadingRenderer.setShowCreditsModal(true);
                activePanel = GardenPanelRenderer.PANEL_CREDITS;
                sound.playClick();
            }
        }
    }

    private void openAdminPanel() {
        if (adminRecipientId == null || adminRecipientId.trim().isEmpty()) {
            adminRecipientId = data.cloudId;
        }
        adminScroll = 0f;
        activePanel = GardenPanelRenderer.PANEL_ADMIN;
        if (!adminToken.isEmpty() && adminPlayers.isEmpty()) {
            loadAdminPlayers();
        }
    }

    private void loadAdminPlayers() {
        if (adminToken.isEmpty() || !cloudClient.isConfigured()) return;
        adminBusy = true;
        cloudClient.fetchAdminPlayers(adminToken, "", (ok, players, msg) -> {
            adminBusy = false;
            if (ok) {
                adminPlayers.clear();
                adminPlayers.addAll(players);
                adminStatus = msg;
            } else {
                adminStatus = msg;
                handleAdminUnauthorizedIfNeeded(msg);
            }
            invalidate();
        });
    }

    private void spawnAdminEvent(GardenModels.WorldEventType et) {
        long nowMs = System.currentTimeMillis();
        data.activeEvents.removeIf(ev -> ev.type == et);
        data.activeEvents.add(new GardenModels.ActiveEvent(et, nowMs, nowMs + et.durationMs));
        adminStatus = "Spawned event: " + et.label + " (" + et.mutation.displayName + ")!";
        spawnPopup(getWidth() * 0.5f, 106f, et.label + " STARTED!", et.mutation.primaryColor);
        sound.playLevelUp();
        persistence.save(data);
    }

    private void triggerAdminAbuseEvent(GardenModels.WorldEventType et, int durationSec) {
        long nowMs = System.currentTimeMillis();
        long durMs = Math.max(5_000L, Math.min(3_600_000L, durationSec * 1000L));
        long endsAt = nowMs + durMs;
        data.activeEvents.removeIf(ev -> ev.type == et);
        data.activeEvents.add(new GardenModels.ActiveEvent(et, nowMs, endsAt));
        worldPhenomena.removeIf(ph -> ph.type == et);
        float gx = 1.2f + rng.nextFloat() * 7.6f;
        float gy = 1.0f + rng.nextFloat() * 3.0f;
        boolean moving = (et == GardenModels.WorldEventType.ADMIN_TORNADO
                || et == GardenModels.WorldEventType.ADMIN_VOID_VORTEX);
        float vx = moving ? ((rng.nextBoolean() ? 1f : -1f) * (0.85f + rng.nextFloat() * 0.55f)) : 0f;
        float vy = moving ? ((rng.nextBoolean() ? 1f : -1f) * (0.55f + rng.nextFloat() * 0.35f)) : 0f;
        worldPhenomena.add(new GardenModels.WorldPhenomenon(
                et, gx, gy, vx, vy, nowMs, endsAt, nowMs + et.mutateIntervalMs, rng.nextInt(1000)));
        if (et.autoWaters) {
            for (GardenModels.PlotState p : data.plots) {
                if (!p.isEmpty()) p.watered = true;
            }
        }
        adminStatus = "Spawned LIMITED " + et.label + " (" + durationSec + "s)!";
        spawnPopup(getWidth() * 0.5f, 106f, "[LIMITED] " + et.label + "!", et.mutation.primaryColor);
        sound.playGiant();
        persistence.save(data);
        if (!adminToken.isEmpty() && cloudClient.isConfigured()) {
            cloudClient.triggerAdminAbuse(adminToken, et.ordinal(), durationSec, (ok, msg) -> {
                adminStatus = msg;
                if (ok) {
                    refreshLiveStateSilently();
                } else {
                    handleAdminUnauthorizedIfNeeded(msg);
                }
                invalidate();
            });
        }
    }

    private void endAllActiveEvents(boolean syncToServer) {
        data.activeEvents.clear();
        worldPhenomena.clear();
        data.weatherIndex = GardenModels.WeatherType.SUNNY.ordinal();
        data.nextEventSpawnAt = System.currentTimeMillis() + 25_000L;
        persistence.save(data);
        if (getWidth() > 0) {
            spawnPopup(getWidth() * 0.5f, 104f, "ALL ACTIVE EVENTS ENDED!", 0xffffa688);
        }
        if (syncToServer) {
            adminStatus = "All active events ended locally";
            if (!adminToken.isEmpty() && cloudClient.isConfigured()) {
                cloudClient.endAllAdminEvents(adminToken, (ok, msg) -> {
                    adminStatus = msg;
                    if (ok) {
                        refreshLiveStateSilently();
                    } else {
                        handleAdminUnauthorizedIfNeeded(msg);
                    }
                    invalidate();
                });
            }
        }
    }

    private void ensurePhenomenaForActiveLimitedEvents(long now) {
        worldPhenomena.removeIf(ph -> now >= ph.expiresAtMs || !hasActiveEventType(ph.type));
        for (GardenModels.ActiveEvent ev : data.activeEvents) {
            boolean exists = false;
            for (GardenModels.WorldPhenomenon ph : worldPhenomena) {
                if (ph.type == ev.type) {
                    ph.expiresAtMs = ev.endsAtMs;
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                float gx = 1.6f + rng.nextFloat() * 6.8f;
                float gy = 1.1f + rng.nextFloat() * 2.8f;
                boolean moving = ev.type.isLimited
                        ? (ev.type == GardenModels.WorldEventType.ADMIN_TORNADO
                        || ev.type == GardenModels.WorldEventType.ADMIN_VOID_VORTEX)
                        : true;
                float speedScale = ev.type.isLimited ? 1.0f : 0.45f;
                float vx = moving ? ((rng.nextBoolean() ? 1f : -1f) * (0.65f + rng.nextFloat() * 0.45f) * speedScale) : 0f;
                float vy = moving ? ((rng.nextBoolean() ? 1f : -1f) * (0.40f + rng.nextFloat() * 0.25f) * speedScale) : 0f;
                worldPhenomena.add(new GardenModels.WorldPhenomenon(
                        ev.type, gx, gy, vx, vy, now, ev.endsAtMs, now + ev.type.mutateIntervalMs, rng.nextInt(1000)));
            }
        }
    }

    private boolean hasActiveEventType(GardenModels.WorldEventType et) {
        for (GardenModels.ActiveEvent ev : data.activeEvents) {
            if (ev.type == et) return true;
        }
        return false;
    }

    private void stepWorldPhenomena(float dt, long now) {
        for (GardenModels.WorldPhenomenon ph : worldPhenomena) {
            if (Math.abs(ph.vx) > 0.001f || Math.abs(ph.vy) > 0.001f) {
                ph.gridX += ph.vx * dt;
                ph.gridY += ph.vy * dt;
                if (ph.gridX < 0.65f) { ph.gridX = 0.65f; ph.vx = Math.abs(ph.vx); }
                if (ph.gridX > 9.35f) { ph.gridX = 9.35f; ph.vx = -Math.abs(ph.vx); }
                if (ph.gridY < 0.65f) { ph.gridY = 0.65f; ph.vy = Math.abs(ph.vy); }
                if (ph.gridY > 4.35f) { ph.gridY = 4.35f; ph.vy = -Math.abs(ph.vy); }
            }

            if (!ph.type.isLimited) continue;

            if (now >= ph.nextTickAtMs) {
                ph.nextTickAtMs = now + ph.type.mutateIntervalMs;
                long mutBit = ph.type.mutation.bit();

                if (ph.type == GardenModels.WorldEventType.ADMIN_SUPER_THUNDER
                        || ph.type == GardenModels.WorldEventType.ADMIN_SOLAR_ERUPTION
                        || ph.type == GardenModels.WorldEventType.ADMIN_METEOR_IMPACT) {
                    List<GardenModels.PlotState> nonEmpty = new ArrayList<>();
                    for (GardenModels.PlotState p : data.plots) {
                        if (!p.isEmpty() && !p.hasWeed) nonEmpty.add(p);
                    }
                    if (!nonEmpty.isEmpty()) {
                        GardenModels.PlotState picked = nonEmpty.get(rng.nextInt(nonEmpty.size()));
                        ph.gridX = picked.col + 0.35f + rng.nextFloat() * 0.30f;
                        ph.gridY = picked.row + 0.35f + rng.nextFloat() * 0.30f;
                    } else if (!data.plots.isEmpty()) {
                        GardenModels.PlotState picked = data.plots.get(rng.nextInt(data.plots.size()));
                        ph.gridX = picked.col + 0.5f;
                        ph.gridY = picked.row + 0.5f;
                    }
                }

                float strikeSx = worldRenderer.gridToScreenX(ph.gridX, ph.gridY);
                float strikeSy = worldRenderer.gridToScreenY(ph.gridY);
                if (worldRenderer.plotW > 1f) {
                    spawnBurst(strikeSx, strikeSy, ph.type.mutation.primaryColor, 14);
                }

                int mutatedCount = 0;
                for (GardenModels.PlotState target : data.plots) {
                    if (target.isEmpty() || target.hasWeed || (target.mutationsMask & mutBit) != 0) continue;
                    double dist = Math.hypot((target.col + 0.5f) - ph.gridX, (target.row + 0.5f) - ph.gridY);
                    if (dist <= ph.type.radiusPlots) {
                        float chance = ph.type.mutationChance
                                + (target.fertilized ? 0.12f : 0f)
                                + (dist < 0.85 ? 0.15f : 0f);
                        if (rng.nextFloat() < chance) {
                            target.mutationsMask |= mutBit;
                            if (worldRenderer.plotW > 1f) {
                                float px = worldRenderer.gridToScreenX(target.col + 0.5f, target.row + 0.5f);
                                float py = worldRenderer.gridToScreenY(target.row + 0.35f);
                                spawnBurst(px, py, ph.type.mutation.primaryColor, 12);
                                spawnPopup(px, py - 10f - (mutatedCount % 3) * 14f,
                                        ph.type.mutation.displayName.toUpperCase(Locale.US) + " STRIKE!",
                                        ph.type.mutation.primaryColor);
                            }
                            mutatedCount++;
                        }
                    }
                }
            }
        }
    }

    private void refreshLiveStateSilently() {
        if (!cloudClient.isConfigured() || liveStatePolling) return;
        liveStatePolling = true;
        cloudClient.fetchLiveState((ok, info) -> {
            liveStatePolling = false;
            if (ok && info != null) {
                applyLiveStateInfo(info, false);
                invalidate();
            }
        });
    }

    private void applyLiveStateInfo(CloudGiftClient.LiveStateInfo info, boolean fromOwnAdminAction) {
        if (info == null) return;
        long now = System.currentTimeMillis();
        if (info.adminBroadcast != null && !info.adminBroadcast.message.isEmpty() && info.adminBroadcast.expiresAtMs > now) {
            boolean isNewMsg = !info.adminBroadcast.id.isEmpty()
                    && !info.adminBroadcast.message.equals(activeBroadcastMessage)
                    && !fromOwnAdminAction;
            activeBroadcastSender = info.adminBroadcast.senderName;
            activeBroadcastMessage = info.adminBroadcast.message;
            activeBroadcastExpiresAtMs = info.adminBroadcast.expiresAtMs;
            if (isNewMsg && !inLoading) {
                sound.playChatNotify();
            }
        } else if (now >= activeBroadcastExpiresAtMs) {
            activeBroadcastMessage = "";
        }

        if (lastEndAllSeq >= 0 && info.endAllSeq > lastEndAllSeq) {
            endAllActiveEvents(false);
        }
        lastEndAllSeq = info.endAllSeq;

        if (info.abuseEvents != null) {
            GardenModels.WorldEventType[] allTypes = GardenModels.WorldEventType.values();
            for (CloudGiftClient.ServerAbuseEvent sa : info.abuseEvents) {
                if (sa == null || sa.endsAtMs <= now) continue;
                if (sa.eventIndex < 0 || sa.eventIndex >= allTypes.length) continue;
                GardenModels.WorldEventType evType = allTypes[sa.eventIndex];
                GardenModels.ActiveEvent existing = null;
                for (GardenModels.ActiveEvent ev : data.activeEvents) {
                    if (ev.type == evType) {
                        existing = ev;
                        break;
                    }
                }
                if (existing == null) {
                    data.activeEvents.add(new GardenModels.ActiveEvent(evType, sa.startedAtMs > 0 ? sa.startedAtMs : now, sa.endsAtMs));
                } else if (sa.endsAtMs > existing.endsAtMs) {
                    existing.endsAtMs = sa.endsAtMs;
                }
                if (evType.autoWaters) {
                    for (GardenModels.PlotState p : data.plots) {
                        if (!p.isEmpty()) p.watered = true;
                    }
                }
                if (!sa.id.isEmpty() && seenAdminAbuseIds.add(sa.id) && !fromOwnAdminAction && !inLoading) {
                    sound.playGiant();
                    if (getWidth() > 0) {
                        spawnPopup(getWidth() * 0.5f, 106f, "[ADMIN EVENT] " + evType.label + "!", evType.mutation.primaryColor);
                    }
                }
            }
            ensurePhenomenaForActiveLimitedEvents(now);
        }
    }

    private void handleAdminTap(float x, float y, int w, int h) {
        float px = adminRenderer.panelX(w), py = adminRenderer.panelY(h);
        float pw = adminRenderer.panelW(w), ph = adminRenderer.panelH(h);

        if (handlePopupHeaderButtons(x, y, px + pw, py)) {
            return;
        }

        if (adminToken.isEmpty()) {
            float btnL = px + 60f, btnR = px + pw - 60f, btnT = py + 182f, btnB = py + 234f;
            if (!adminBusy && x >= btnL && x <= btnR && y >= btnT && y <= btnB) {
                sound.playClick();
                if (passwordInputDelegate != null) {
                    passwordInputDelegate.promptPassword("Admin Password",
                            toScreenX(btnL, w), toScreenY(btnT, h),
                            toScreenX(btnR, w), toScreenY(btnB, h), pwVal -> {
                                String clean = pwVal != null ? pwVal.trim() : "";
                                if (clean.isEmpty()) return;
                                adminBusy = true;
                                adminStatus = "Authenticating with server...";
                                invalidate();
                                cloudClient.adminLoginWithExpiry(clean, (ok, tok, exp, msg) -> {
                                    adminBusy = false;
                                    if (ok && !tok.isEmpty()) {
                                        adminToken = tok;
                                        if (adminSessionStore != null) {
                                            adminSessionStore.save(tok, exp);
                                        }
                                        adminStatus = msg + " (session saved)";
                                        sound.playLevelUp();
                                        loadAdminPlayers();
                                    } else {
                                        adminStatus = msg;
                                        sound.playError();
                                    }
                                    invalidate();
                                });
                            });
                }
            }
            return;
        }

        // Sub-tabs (5 tabs)
        float tabY = py + 56f, tabH = 34f, tabW = (pw - 44f) / 5f;
        if (y >= tabY && y <= tabY + tabH) {
            int idx = Math.max(0, Math.min(4, (int) ((x - (px + 14f)) / (tabW + 4f))));
            adminSubTab = idx;
            adminScroll = 0f;
            sound.playClick();
            if (idx == AdminPanelRenderer.SUB_PLAYERS_EVENTS && !adminEventsSubMode && adminPlayers.isEmpty()) {
                loadAdminPlayers();
            }
            return;
        }

        // Recipient & Lock Bar
        float recY = py + 94f, recB = recY + 34f;
        if (y >= recY && y <= recB) {
            if (x >= px + 14f && x <= px + pw - 196f) {
                if (inputDelegate != null) {
                    inputDelegate.promptInlineText("GDN-XXXXXX", adminRecipientId, true, false,
                            10, false, true,
                            toScreenX(px + 14f, w), toScreenY(recY, h),
                            toScreenX(px + pw - 196f, w), toScreenY(recB, h), val -> {
                                if (val != null && !val.trim().isEmpty()) {
                                    adminRecipientId = val.trim().toUpperCase(Locale.US);
                                    sound.playClick();
                                }
                                invalidate();
                            });
                }
                return;
            }
            if (x >= px + pw - 190f && x <= px + pw - 134f) {
                adminRecipientId = data.cloudId;
                adminStatus = "Target set to self (" + data.cloudId + ")";
                sound.playClick();
                return;
            }
            if (x >= px + pw - 128f && x <= px + pw - 64f) {
                adminSubTab = AdminPanelRenderer.SUB_PLAYERS_EVENTS;
                adminEventsSubMode = false;
                adminScroll = 0f;
                loadAdminPlayers();
                sound.playClick();
                return;
            }
            if (x >= px + pw - 58f && x <= px + pw - 14f) {
                cloudClient.adminLogout(adminToken);
                clearAdminSession("Admin locked");
                sound.playClick();
                return;
            }
        }

        if (adminSubTab == AdminPanelRenderer.SUB_CUSTOM_CROP) {
            float r1T = py + 132f, r1B = r1T + 42f;
            int totalCrops = GardenModels.CropType.values().length;
            if (y >= r1T && y <= r1B) {
                if (x >= px + 14f && x <= px + 50f) {
                    adminCropIndex = (adminCropIndex - 1 + totalCrops) % totalCrops;
                    sound.playClick();
                } else if (x >= px + pw - 50f && x <= px + pw - 14f) {
                    adminCropIndex = (adminCropIndex + 1) % totalCrops;
                    sound.playClick();
                }
                return;
            }

            float r2T = py + 178f, r2B = r2T + 34f;
            float splitX = px + pw * 0.44f;
            if (y >= r2T && y <= r2B) {
                if (x >= px + 14f && x <= splitX - 6f) {
                    if (inputDelegate != null) {
                        inputDelegate.promptInlineText("Weight KG (0.1 - 1000000)",
                                String.format(Locale.US, "%.2f", adminCropWeight), false, false,
                                12, false, true,
                                toScreenX(px + 14f, w), toScreenY(r2T, h),
                                toScreenX(splitX - 6f, w), toScreenY(r2B, h), val -> {
                                    if (val != null) {
                                        try {
                                            float parsed = Float.parseFloat(val.trim().replace(",", ""));
                                            if (Float.isFinite(parsed) && parsed >= 0.1f) {
                                                adminCropWeight = Math.min(1_000_000f, Math.round(parsed * 100f) / 100f);
                                                sound.playClick();
                                            }
                                        } catch (Exception ignored) {
                                            sound.playError();
                                        }
                                    }
                                    invalidate();
                                });
                    }
                    return;
                }
                int qCount = GardenModels.QualityTier.values().length;
                if (x >= splitX && x <= splitX + 34f) {
                    adminCropQualityIdx = (adminCropQualityIdx - 1 + qCount) % qCount;
                    sound.playClick();
                } else if (x >= px + pw - 48f && x <= px + pw - 14f) {
                    adminCropQualityIdx = (adminCropQualityIdx + 1) % qCount;
                    sound.playClick();
                }
                return;
            }

            float r3T = py + 216f, r3B = r3T + 28f;
            if (y >= r3T && y <= r3B) {
                if (x >= px + pw - 196f && x <= px + pw - 134f) {
                    adminMutationsMask = GardenModels.MUTATION_MASK_OP | GardenModels.MUTATION_MASK_LIMITED;
                    sound.playClick();
                } else if (x >= px + pw - 128f && x <= px + pw - 74f) {
                    adminMutationsMask = GardenModels.MUTATION_MASK_ALL;
                    sound.playClick();
                } else if (x >= px + pw - 68f && x <= px + pw - 14f) {
                    adminMutationsMask = 0L;
                    sound.playClick();
                }
                return;
            }

            float gridT = py + 248f, gridB = py + ph - 62f;
            float gridR = px + pw - 30f;
            if (y >= gridT && y <= gridB && x >= px + 14f && x <= gridR) {
                float maxScroll = adminRenderer.computeMaxScroll(w, h, adminSubTab, adminShowAllSeeds, adminEventsSubMode, adminPlayers.size());
                float scroll = Math.max(0f, Math.min(maxScroll, adminScroll));
                int cols = 3;
                float cellW = (gridR - (px + 14f) - (cols - 1) * 6f) / cols;
                float step = 34f;
                int row = (int) ((y - gridT + scroll) / step);
                int col = (int) ((x - (px + 14f)) / (cellW + 6f));
                int mutIdx = row * cols + col;
                if (col >= 0 && col < cols && mutIdx >= 0 && mutIdx < GardenModels.MutationType.values().length) {
                    adminMutationsMask ^= GardenModels.MutationType.values()[mutIdx].bit();
                    sound.playClick();
                }
                return;
            }

            float sendT = py + ph - 58f, sendB = sendT + 34f;
            if (!adminBusy && y >= sendT && y <= sendB && x >= px + pw - 210f && x <= px + pw - 14f) {
                String rec = adminRecipientId == null ? "" : adminRecipientId.trim().toUpperCase(Locale.US);
                if (rec.isEmpty()) {
                    adminStatus = "Enter a valid Cloud ID first";
                    sound.playError();
                    return;
                }
                String qualName = GardenModels.QualityTier.values()[adminCropQualityIdx].name();
                adminBusy = true;
                adminStatus = "Sending custom crop...";
                cloudClient.sendAdminGift(adminToken, rec, "CROP", adminCropIndex, 1.0,
                        adminCropWeight, qualName, adminMutationsMask, "Admin Custom Crop", (ok, msg) -> {
                            adminBusy = false;
                            adminStatus = msg;
                            if (ok) {
                                sound.playLevelUp();
                                if (rec.equals(data.cloudId)) refreshInbox(false);
                            } else {
                                handleAdminUnauthorizedIfNeeded(msg);
                                sound.playError();
                            }
                            invalidate();
                        });
            }
            return;
        }

        if (adminSubTab == AdminPanelRenderer.SUB_SEND_COINS) {
            if (y >= py + 138f && y <= py + 190f && x >= px + 24f && x <= px + pw - 24f) {
                if (inputDelegate != null) {
                    inputDelegate.promptInlineText("Coins (e.g. 100B, 50QA, 10SX)",
                            GardenModels.formatCoins(adminCoinAmount), false, false,
                            20, false, true,
                            toScreenX(px + 24f, w), toScreenY(py + 138f, h),
                            toScreenX(px + pw - 24f, w), toScreenY(py + 190f, h), val -> {
                                double parsed = GardenModels.parseCoinInput(val);
                                if (parsed > 0.0) {
                                    adminCoinAmount = parsed;
                                    sound.playClick();
                                } else {
                                    sound.playError();
                                }
                                invalidate();
                            });
                }
                return;
            }
            float btnY = py + 202f, btnB = btnY + 42f;
            if (y >= btnY && y <= btnB && x >= px + 18f && x <= px + pw - 18f) {
                float qW = (pw - 54f) / 4f;
                int idx = Math.max(0, Math.min(3, (int) ((x - (px + 18f)) / (qW + 6f))));
                double[] presets = {100e9, 50e12, 10e15, 1e21};
                adminCoinAmount = presets[idx];
                sound.playClick();
                return;
            }
            if (!adminBusy && y >= py + 260f && y <= py + 312f && x >= px + 60f && x <= px + pw - 60f) {
                String rec = adminRecipientId == null ? "" : adminRecipientId.trim().toUpperCase(Locale.US);
                if (rec.isEmpty()) {
                    adminStatus = "Enter a valid Cloud ID first";
                    sound.playError();
                    return;
                }
                adminBusy = true;
                adminStatus = "Sending coins...";
                cloudClient.sendAdminGift(adminToken, rec, "COINS", 0, adminCoinAmount,
                        1.0f, "NORMAL", 0L, "Admin Coin Gift", (ok, msg) -> {
                            adminBusy = false;
                            adminStatus = msg;
                            if (ok) {
                                sound.playLevelUp();
                                if (rec.equals(data.cloudId)) refreshInbox(false);
                            } else {
                                handleAdminUnauthorizedIfNeeded(msg);
                                sound.playError();
                            }
                            invalidate();
                        });
            }
            return;
        }

        if (adminSubTab == AdminPanelRenderer.SUB_LIMITED_SEEDS) {
            float topY = py + 134f, topB = topY + 34f;
            if (y >= topY && y <= topB) {
                if (x >= px + 14f && x <= px + 50f) {
                    adminSeedQty = Math.max(1, adminSeedQty - (adminSeedQty > 10 ? 5 : 1));
                    sound.playClick();
                } else if (x >= px + 54f && x <= px + 162f && inputDelegate != null) {
                    inputDelegate.promptInlineText("Seed Qty", String.valueOf(adminSeedQty),
                            false, true, 6, false, true,
                            toScreenX(px + 54f, w), toScreenY(topY, h),
                            toScreenX(px + 162f, w), toScreenY(topB, h), val -> {
                                try {
                                    int q = Integer.parseInt(val.trim());
                                    if (q >= 1) adminSeedQty = Math.min(999999, q);
                                    sound.playClick();
                                } catch (Exception ignored) {}
                                invalidate();
                            });
                } else if (x >= px + 166f && x <= px + 202f) {
                    adminSeedQty = Math.min(999999, adminSeedQty + (adminSeedQty >= 10 ? 5 : 1));
                    sound.playClick();
                } else if (x >= px + pw - 210f && x <= px + pw - 14f) {
                    adminShowAllSeeds = !adminShowAllSeeds;
                    adminScroll = 0f;
                    sound.playClick();
                }
                return;
            }
            float listT = py + 174f, listB = py + ph - 26f;
            float cardR = px + pw - 32f;
            if (!adminBusy && y >= listT && y <= listB && x >= cardR - 110f && x <= cardR - 6f) {
                List<GardenModels.CropType> items = adminShowAllSeeds
                        ? java.util.Arrays.asList(GardenModels.CropType.values())
                        : GardenModels.getLimitedSeedCrops();
                float maxScroll = adminRenderer.computeMaxScroll(w, h, adminSubTab, adminShowAllSeeds, adminEventsSubMode, adminPlayers.size());
                float scroll = Math.max(0f, Math.min(maxScroll, adminScroll));
                float relY = (y - listT) + scroll;
                int row = (int) (relY / 58f);
                if (row >= 0 && row < items.size() && (relY - row * 58f) <= 52f) {
                    String rec = adminRecipientId == null ? "" : adminRecipientId.trim().toUpperCase(Locale.US);
                    if (rec.isEmpty()) {
                        adminStatus = "Enter a valid Cloud ID first";
                        sound.playError();
                        return;
                    }
                    GardenModels.CropType ct = items.get(row);
                    adminBusy = true;
                    adminStatus = "Sending " + adminSeedQty + "x " + ct.displayName + "...";
                    cloudClient.sendAdminGift(adminToken, rec, "SEEDS", ct.ordinal(), adminSeedQty,
                            1.0f, "NORMAL", 0L, "Admin Limited Seed", (ok, msg) -> {
                                adminBusy = false;
                                adminStatus = msg;
                                if (ok) {
                                    sound.playLevelUp();
                                    if (rec.equals(data.cloudId)) refreshInbox(false);
                                } else {
                                    handleAdminUnauthorizedIfNeeded(msg);
                                    sound.playError();
                                }
                                invalidate();
                            });
                }
            }
            return;
        }

        if (adminSubTab == AdminPanelRenderer.SUB_ADMIN_ABUSE) {
            float r1T = py + 132f, r1B = r1T + 36f;
            if (y >= r1T && y <= r1B) {
                if (x >= px + 14f && x <= px + 114f && inputDelegate != null) {
                    inputDelegate.promptInlineText("Broadcast Name", adminBroadcastSender, false, false,
                            16, false, true,
                            toScreenX(px + 14f, w), toScreenY(r1T, h),
                            toScreenX(px + 114f, w), toScreenY(r1B, h), val -> {
                                if (val != null && !val.trim().isEmpty()) {
                                    adminBroadcastSender = val.trim();
                                    sound.playClick();
                                }
                                invalidate();
                            });
                } else if (x >= px + 118f && x <= px + pw - 88f && inputDelegate != null) {
                    inputDelegate.promptInlineText("On-screen global notice...", adminBroadcastDraft, false, false,
                            140, false, true,
                            toScreenX(px + 118f, w), toScreenY(r1T, h),
                            toScreenX(px + pw - 88f, w), toScreenY(r1B, h), val -> {
                                if (val != null) {
                                    adminBroadcastDraft = val.trim();
                                    sound.playClick();
                                }
                                invalidate();
                            });
                } else if (!adminBusy && x >= px + pw - 82f && x <= px + pw - 14f) {
                    String msgClean = adminBroadcastDraft == null ? "" : adminBroadcastDraft.trim();
                    if (msgClean.isEmpty()) {
                        adminStatus = "Type an on-screen message first!";
                        sound.playError();
                        return;
                    }
                    String senderClean = (adminBroadcastSender == null || adminBroadcastSender.trim().isEmpty())
                            ? "Dan" : adminBroadcastSender.trim();
                    activeBroadcastSender = senderClean;
                    activeBroadcastMessage = msgClean;
                    activeBroadcastExpiresAtMs = System.currentTimeMillis() + Math.max(20_000L, adminAbuseDurationSec * 1000L);
                    adminBroadcastDraft = "";
                    sound.playLevelUp();
                    if (cloudClient.isConfigured() && !adminToken.isEmpty()) {
                        adminBusy = true;
                        adminStatus = "Broadcasting global notice...";
                        cloudClient.sendAdminChat(adminToken, senderClean, msgClean,
                                Math.max(20, Math.min(300, adminAbuseDurationSec)), (ok, msg) -> {
                                    adminBusy = false;
                                    adminStatus = msg;
                                    if (ok) {
                                        refreshLiveStateSilently();
                                    } else {
                                        handleAdminUnauthorizedIfNeeded(msg);
                                    }
                                    invalidate();
                                });
                    } else {
                        adminStatus = "Displayed locally as " + senderClean;
                    }
                }
                return;
            }

            float r2T = py + 174f, r2B = r2T + 34f;
            if (y >= r2T && y <= r2B) {
                int[] presetSecs = {30, 60, 180, 300};
                float btnW = 48f;
                for (int i = 0; i < 4; i++) {
                    float bx = px + 14f + i * (btnW + 4f);
                    if (x >= bx && x <= bx + btnW) {
                        adminAbuseDurationSec = presetSecs[i];
                        sound.playClick();
                        return;
                    }
                }
                float customL = px + 14f + 4 * (btnW + 4f);
                float endL = px + pw - 148f;
                if (x >= customL && x <= endL - 6f && inputDelegate != null) {
                    inputDelegate.promptInlineText("Event Timer (5 - 3600s)", String.valueOf(adminAbuseDurationSec),
                            false, true, 4, false, true,
                            toScreenX(customL, w), toScreenY(r2T, h),
                            toScreenX(endL - 6f, w), toScreenY(r2B, h), val -> {
                                try {
                                    int s = Integer.parseInt(val.trim());
                                    if (s >= 5) adminAbuseDurationSec = Math.min(3600, s);
                                    sound.playClick();
                                } catch (Exception ignored) {
                                    sound.playError();
                                }
                                invalidate();
                            });
                } else if (!adminBusy && x >= endL && x <= px + pw - 14f) {
                    endAllActiveEvents(true);
                    sound.playClick();
                }
                return;
            }

            float listT = py + 216f, listB = py + ph - 24f;
            float cardR = px + pw - 32f;
            if (!adminBusy && y >= listT && y <= listB && x >= cardR - 92f && x <= cardR - 6f) {
                List<GardenModels.WorldEventType> limEvs = GardenModels.getLimitedAdminEvents();
                float maxScroll = adminRenderer.computeMaxScroll(w, h, adminSubTab, adminShowAllSeeds, adminEventsSubMode, adminPlayers.size());
                float scroll = Math.max(0f, Math.min(maxScroll, adminScroll));
                float relY = (y - listT) + scroll;
                int row = (int) (relY / 54f);
                if (row >= 0 && row < limEvs.size() && (relY - row * 54f) <= 48f) {
                    triggerAdminAbuseEvent(limEvs.get(row), adminAbuseDurationSec);
                }
            }
            return;
        }

        // SUB_PLAYERS_EVENTS
        float topY = py + 134f, topB = topY + 34f;
        if (y >= topY && y <= topB) {
            float thirdW = (pw - 40f) / 3f;
            if (x < px + 17f + thirdW) {
                adminEventsSubMode = false;
                adminScroll = 0f;
                sound.playClick();
            } else if (x < px + 23f + thirdW * 2f) {
                adminEventsSubMode = true;
                adminScroll = 0f;
                sound.playClick();
            } else {
                if (adminEventsSubMode) {
                    List<GardenModels.WorldEventType> evs = GardenModels.getRegularEvents();
                    if (!evs.isEmpty()) {
                        int pick = Math.min(evs.size() - 1, 20 + rng.nextInt(Math.max(1, evs.size() - 20)));
                        spawnAdminEvent(evs.get(pick));
                    }
                } else {
                    loadAdminPlayers();
                    sound.playClick();
                }
            }
            return;
        }

        float listT = py + 174f, listB = py + ph - 26f;
        float cardR = px + pw - 32f;
        if (y >= listT && y <= listB && x >= px + 14f && x <= cardR) {
            float maxScroll = adminRenderer.computeMaxScroll(w, h, adminSubTab, adminShowAllSeeds, adminEventsSubMode, adminPlayers.size());
            float scroll = Math.max(0f, Math.min(maxScroll, adminScroll));
            float relY = (y - listT) + scroll;
            int row = (int) (relY / 54f);
            if ((relY - row * 54f) > 48f) return;

            if (adminEventsSubMode) {
                List<GardenModels.WorldEventType> evs = GardenModels.getRegularEvents();
                if (row >= 0 && row < evs.size() && x >= cardR - 92f) {
                    spawnAdminEvent(evs.get(evs.size() - 1 - row));
                }
            } else if (row >= 0 && row < adminPlayers.size()) {
                CloudGiftClient.AdminPlayerSummary pl = adminPlayers.get(row);
                adminRecipientId = pl.cloudId;
                adminStatus = "Selected: " + pl.displayName + " (" + pl.cloudId + ")";
                adminSubTab = AdminPanelRenderer.SUB_CUSTOM_CROP;
                adminScroll = 0f;
                sound.playClick();
            }
        }
    }

    private void handleStorageTap(float x, float y, float px, float py, float pw, float ph) {
        if (data.basket.isEmpty()) return;

        float listT = py + 104f;
        float listB = py + ph - 66f;
        float cardR = px + pw - 32f;

        if (y >= py + ph - 62f && y <= py + ph - 8f) {
            sellAllBasket(getWidth() * 0.5f, getHeight() * 0.5f);
            return;
        }

        if (y >= listT && y <= listB && x >= px + 14f && x <= cardR) {
            float rowH = 56f;
            float step = rowH + 4f;
            float maxScroll = panelRenderer.getMaxPanelScroll(data, getWidth(), getHeight(), GardenPanelRenderer.TAB_MARKET, 0);
            float scroll = Math.max(0f, Math.min(maxScroll, panelScroll));
            float relY = (y - listT) + scroll;
            int r = (int) (relY / step);
            float inRowY = relY - r * step;
            if (r < 0 || r >= data.basket.size() || inRowY > rowH) return;

            GardenModels.HarvestItem item = data.basket.get(r);
            if (x >= cardR - 166f && x <= cardR - 102f) {
                item.favorite = !item.favorite;
                persistence.save(data);
                sound.playClick();
                spawnPopup(getWidth() * 0.5f, py + 72f,
                        item.favorite ? ("FAVORITED " + item.type.displayName.toUpperCase(Locale.US) + "!")
                                : ("UNFAVORITED " + item.type.displayName.toUpperCase(Locale.US)),
                        item.favorite ? 0xffffe566 : 0xffcbe2be);
                return;
            }
            if (x >= cardR - 96f && x <= cardR - 6f) {
                if (item.favorite) {
                    sound.playError();
                    spawnPopup(getWidth() * 0.5f, py + 72f, "FAVORITED! TAP FAV TO UNLOCK", 0xffffb38a);
                } else {
                    sellSingleBasketItem(r, getWidth() * 0.5f, getHeight() * 0.5f);
                }
            }
        }
    }

    private void sellSingleBasketItem(int index, float popX, float popY) {
        if (index < 0 || index >= data.basket.size()) return;
        GardenModels.HarvestItem item = data.basket.get(index);
        if (item.favorite) return;
        double earned = item.computePrice(data.activeEvents, data.surgeCropIndex);
        float kg = item.weightKg;
        data.basket.remove(index);
        data.coins += earned;
        data.totalSoldCoins += earned;
        addXp(Math.max(3, (int) Math.min(50_000.0, earned / 8.0)));
        advanceQuest(1, -1, kg);
        float maxS = panelRenderer.getMaxPanelScroll(data, getWidth(), getHeight(), GardenPanelRenderer.TAB_MARKET, 0);
        panelScroll = Math.max(0f, Math.min(panelScroll, maxS));
        persistence.save(data);
        spawnBurst(popX, popY, 0xffffdc54, 12);
        spawnPopup(popX, popY - 20f,
                String.format(Locale.US, "SOLD %s (%.2f KG)  +%s",
                        item.type.displayName.toUpperCase(Locale.US), kg, GardenModels.formatCoins(earned)),
                0xffffe573);
    }

    private void sellAllBasket(float popX, float popY) {
        double totalEarned = 0.0;
        float totalKg = 0f;
        int soldCount = 0;
        List<GardenModels.HarvestItem> kept = new ArrayList<>();
        for (GardenModels.HarvestItem item : data.basket) {
            if (item.favorite) {
                kept.add(item);
            } else {
                totalEarned += item.computePrice(data.activeEvents, data.surgeCropIndex);
                totalKg += item.weightKg;
                soldCount++;
            }
        }
        if (soldCount == 0) {
            sound.playError();
            spawnPopup(popX, popY - 20f, "ALL CROPS FAVORITED! TAP FAV TO UNLOCK", 0xffffb38a);
            return;
        }
        data.coins += totalEarned;
        data.totalSoldCoins += totalEarned;
        data.basket.clear();
        data.basket.addAll(kept);
        panelScroll = 0f;
        addXp(Math.max(8, (int) Math.min(50_000.0, totalEarned / 8.0)));
        advanceQuest(1, -1, totalKg);
        persistence.save(data);
        spawnBurst(popX, popY, 0xffffdc54, 18);
        String earnedStr = GardenModels.formatCoins(totalEarned);
        String msg = kept.isEmpty()
                ? String.format(Locale.US, "SOLD ALL %d (%.2f KG)  +%s", soldCount, totalKg, earnedStr)
                : String.format(Locale.US, "SOLD %d  +%s (KEPT %d FAV)", soldCount, earnedStr, kept.size());
        spawnPopup(popX, popY - 20f, msg, 0xffffe573);
        if (data.basket.isEmpty()) {
            activePanel = GardenPanelRenderer.TAB_GARDEN;
        }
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
            spawnPopup(getWidth() * 0.5f, 110f, "LEVEL UP! LV." + data.level + " (+" + GardenModels.formatCoins(bonus) + " COINS)", 0xffffe566);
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

    private void handleUpdateModalTap(float pxT, float pyT, int w, int h) {
        float mw = Math.min(480f, w - 36f);
        float mh = 232f;
        float mx = (w - mw) * 0.5f;
        float my = (h - mh) * 0.5f;
        float btnY = my + mh - 64f;
        float btnB = my + mh - 16f;
        float halfW = (mw - 44f) * 0.5f;

        // <NO> button
        if (pyT >= btnY && pyT <= btnB && pxT >= mx + 16f && pxT <= mx + 16f + halfW) {
            showUpdateModal = false;
            if (pendingUpdateInfo != null) {
                dismissedUpdateKey = pendingUpdateInfo.latestVersionName + "#" + pendingUpdateInfo.latestVersionCode;
            }
            sound.playClick();
            return;
        }
        // <UPDATE> button
        if (pyT >= btnY && pyT <= btnB && pxT >= mx + 28f + halfW && pxT <= mx + mw - 16f) {
            showUpdateModal = false;
            sound.playLevelUp();
            if (openUrlDelegate != null && pendingUpdateInfo != null) {
                openUrlDelegate.openUrl(pendingUpdateInfo.downloadUrl);
            }
        }
    }

    private void checkForUpdates(boolean manual) {
        if (!cloudClient.isConfigured()) {
            if (manual) {
                spawnPopup(getWidth() * 0.5f, 100f * mainScale(), "CLOUD URL NOT SET", 0xffff9e82);
                sound.playError();
            }
            return;
        }
        lastUpdateCheckMs = System.currentTimeMillis();
        if (manual && getWidth() > 0) {
            spawnPopup(getWidth() * 0.5f, 100f * mainScale(), "CHECKING FOR UPDATES...", 0xffcde8ff);
        }
        cloudClient.checkAppUpdate((ok, info, msg) -> {
            if (!ok || info == null) {
                if (manual && getWidth() > 0) {
                    spawnPopup(getWidth() * 0.5f, 100f * mainScale(), "UPDATE CHECK FAILED", 0xffff9e82);
                    sound.playError();
                }
                return;
            }
            onUpdateInfoReceived(info, manual);
        });
    }

    private void onUpdateInfoReceived(CloudGiftClient.UpdateInfo info, boolean manual) {
        if (info == null) return;
        pendingUpdateInfo = info;
        updateAvailable = info.outdated;
        if (info.outdated) {
            String key = info.latestVersionName + "#" + info.latestVersionCode;
            if (manual) {
                dismissedUpdateKey = "";
            }
            if (manual || !key.equals(dismissedUpdateKey)) {
                showUpdateModal = true;
                sound.playError();
            }
        } else {
            showUpdateModal = false;
            dismissedUpdateKey = "";
            if (manual && getWidth() > 0) {
                spawnPopup(getWidth() * 0.5f, 100f * mainScale(),
                        "UP TO DATE (v" + BuildConfig.VERSION_NAME + ")", 0xffa8f57b);
                sound.playPlant();
            }
        }
        invalidate();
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
            socialScroll = 0f;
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
            if (x >= px + pw - 254 && x <= px + pw - 136 && y >= bodyT && y <= bodyT + 38f) {
                if (!cloudBusy && !inboxGifts.isEmpty()) {
                    claimAllInboxGifts(w * 0.5f, h * 0.5f);
                }
                sound.playClick();
                return;
            }
            if (x >= px + pw - 134 && x <= px + pw - 12 && y >= bodyT && y <= bodyT + 38f) {
                if (!cloudBusy) refreshInbox(true);
                sound.playClick();
                return;
            }
            float listT = bodyT + 42f;
            float cardR = px + pw - 32f;
            if (!inboxGifts.isEmpty() && y >= listT && y <= bodyB && x >= px + 14f && x <= cardR) {
                float rowH = 62f;
                float step = rowH + 4f;
                float maxScroll = socialRenderer.getMaxSocialScroll(w, h, CloudSocialPanelRenderer.SUB_INBOX, inboxGifts.size());
                float scroll = Math.max(0f, Math.min(maxScroll, socialScroll));
                float relY = (y - listT) + scroll;
                int r = (int) (relY / step);
                float inRowY = relY - r * step;
                if (r >= 0 && r < inboxGifts.size() && inRowY <= rowH && x >= cardR - 94f && x <= cardR - 6f && !cloudBusy) {
                    claimInboxGift(inboxGifts.get(r), w * 0.5f, h * 0.5f);
                }
            }
            return;
        }

        if (socialSubTab == CloudSocialPanelRenderer.SUB_LEADERBOARD) {
            if (x >= px + pw - 136 && x <= px + pw - 12 && y >= bodyT && y <= bodyT + 34f) {
                if (!cloudBusy) refreshLeaderboard(true);
                sound.playClick();
                return;
            }
            float modeY = bodyT + 36f;
            float modeH = 32f;
            if (y >= modeY && y <= modeY + modeH) {
                float modeW = (pw - 36f) / 3f;
                int m = Math.max(0, Math.min(2, (int) ((x - (px + 14f)) / (modeW + 4f))));
                if (m != lbSortMode) {
                    lbSortMode = m;
                    socialScroll = 0f;
                    sortAndCapLeaderboard();
                    sound.playClick();
                    refreshLeaderboard(false);
                } else {
                    sound.playClick();
                }
            }
            return;
        }

        if (socialSubTab == CloudSocialPanelRenderer.SUB_SEND) {
            // 1. Friends Picker button & inline Recipient ID input
            if (y >= bodyT && y <= bodyT + 44f && !cloudBusy) {
                if (x >= px + pw - 248 && x <= px + pw - 150) {
                    openFriendsPopup();
                    sound.playClick();
                    return;
                }
                if (x >= px + pw - 148 || (x >= px + 14 && x <= px + pw - 250)) {
                    if (inputDelegate != null) {
                        float boxL = toScreenX(px + 14f, w);
                        float boxT = toScreenY(bodyT + 2f, h);
                        float boxR = toScreenX(x >= px + pw - 148 ? (px + pw - 18f) : (px + pw - 248f), w);
                        float boxB = toScreenY(bodyT + 40f, h);
                        inputDelegate.promptInlineText("e.g. GDN-A7B9C2", recipientCloudId, true, false,
                                12, false, false, boxL, boxT, boxR, boxB, val -> {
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
            }

            // 2. Category Pills: COINS | SEEDS | COMPOST | CROPS
            float optY = bodyT + 47f;
            float optH = 38f;
            if (y >= optY && y <= optY + optH) {
                float optW = (pw - 40f) / 4f;
                int opt = Math.max(0, Math.min(3, (int) ((x - (px + 14f)) / (optW + 4f))));
                selectedGiftOpt = opt;
                if (opt == CloudSocialPanelRenderer.GIFT_OPT_SEEDS) {
                    giftSeedIndex = findFirstOwnedSeedOrCurrent(giftSeedIndex);
                    giftItemQty = Math.max(1, Math.min(Math.max(1, data.seeds[giftSeedIndex]), giftItemQty));
                } else if (opt == CloudSocialPanelRenderer.GIFT_OPT_COMPOST) {
                    giftItemQty = Math.max(1, Math.min(Math.max(1, data.fertilizerCount), giftItemQty));
                } else if (opt == CloudSocialPanelRenderer.GIFT_OPT_CROP) {
                    if (!data.basket.isEmpty()) {
                        giftCropBasketIndex = Math.max(0, Math.min(data.basket.size() - 1, giftCropBasketIndex));
                    }
                }
                sound.playClick();
                return;
            }

            // 3. Item & Quantity Picker Card
            float pickY = optY + optH + 6f;
            float pickH = 66f;
            if (y >= pickY && y <= pickY + pickH && !cloudBusy) {
                handleGiftPickerTap(x, px, pw, pickY, w, h);
                return;
            }

            // 4. Bundle & Note Row
            float bundleY = pickY + pickH + 6f;
            if (y >= bundleY && y <= bundleY + 40f && !cloudBusy) {
                if (x >= px + pw - 238 && x <= px + pw - 152) {
                    addCurrentDraftToBundle();
                } else if (x >= px + pw - 148 && x <= px + pw - 96 && !giftBundle.isEmpty()) {
                    giftBundle.clear();
                    cloudStatus = "Gift bundle cleared";
                    sound.playClick();
                } else if (x >= px + pw - 92 && x <= px + pw - 18) {
                    if (inputDelegate != null) {
                        inputDelegate.promptInlineText("Short gift note...", giftNote, false, false, 80, false, true,
                                toScreenX(px + 14f, w), toScreenY(bundleY + 2f, h),
                                toScreenX(px + pw - 18f, w), toScreenY(bundleY + 38f, h), val -> {
                            if (val != null && !val.trim().isEmpty()) {
                                giftNote = val.trim();
                                invalidate();
                            }
                        });
                    }
                    sound.playClick();
                }
                return;
            }

            // 5. Send Button
            float sendY = bodyB - 44f;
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
            if (y >= nameY && y <= nameY + 60f && x >= px + 14 && x <= px + pw - 14 && !cloudBusy) {
                if (inputDelegate != null) {
                    inputDelegate.promptInlineText("Enter display name", data.displayName, false, false, 20, false, false,
                            toScreenX(px + 18f, w), toScreenY(nameY + 22f, h),
                            toScreenX(px + pw - 144f, w), toScreenY(nameY + 54f, h), val -> {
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

    private int findFirstOwnedSeedOrCurrent(int current) {
        if (current >= 0 && current < data.seeds.length && data.seeds[current] > 0) return current;
        for (int i = 0; i < data.seeds.length; i++) {
            if (data.seeds[i] > 0) return i;
        }
        return Math.max(0, Math.min(data.seeds.length - 1, current));
    }

    private void handleGiftPickerTap(float x, float px, float pw, float pickY, int w, int h) {
        if (selectedGiftOpt == CloudSocialPanelRenderer.GIFT_OPT_CROP) {
            if (data.basket.isEmpty()) {
                sound.playError();
                return;
            }
            if (x >= px + 18 && x <= px + 58) {
                giftCropBasketIndex = (giftCropBasketIndex - 1 + data.basket.size()) % data.basket.size();
                sound.playClick();
            } else if (x >= px + pw - 58 && x <= px + pw - 18) {
                giftCropBasketIndex = (giftCropBasketIndex + 1) % data.basket.size();
                sound.playClick();
            }
            return;
        }

        if (selectedGiftOpt == CloudSocialPanelRenderer.GIFT_OPT_SEEDS) {
            int cropLen = GardenModels.CropType.values().length;
            if (x >= px + 18 && x <= px + 54) {
                giftSeedIndex = (giftSeedIndex - 1 + cropLen) % cropLen;
                sound.playClick();
                return;
            }
            if (x >= px + pw - 294 && x <= px + pw - 258) {
                giftSeedIndex = (giftSeedIndex + 1) % cropLen;
                sound.playClick();
                return;
            }
        }

        // Right-side quantity controls: [-] [box] [+] [ALL/MAX]
        if (x >= px + pw - 254 && x <= px + pw - 214) {
            if (selectedGiftOpt == CloudSocialPanelRenderer.GIFT_OPT_COINS) {
                double step = giftCoinAmount > 1000.0 ? Math.max(500.0, Math.floor(giftCoinAmount * 0.1))
                        : (giftCoinAmount > 100.0 ? 50.0 : 10.0);
                giftCoinAmount = Math.max(1.0, Math.floor(giftCoinAmount - step));
            } else {
                giftItemQty = Math.max(1, giftItemQty - 1);
            }
            sound.playClick();
        } else if (x >= px + pw - 212 && x <= px + pw - 118) {
            if (inputDelegate != null) {
                boolean isCoins = selectedGiftOpt == CloudSocialPanelRenderer.GIFT_OPT_COINS;
                String initial = isCoins ? GardenModels.formatCoins(giftCoinAmount) : String.valueOf(giftItemQty);
                inputDelegate.promptInlineText(isCoins ? "Coins (e.g. 500 or 10.09SX)" : "Amount",
                        initial, false, !isCoins, isCoins ? 16 : 10, false, false,
                        toScreenX(px + pw - 212f, w), toScreenY(pickY + 14f, h),
                        toScreenX(px + pw - 118f, w), toScreenY(pickY + 52f, h), val -> {
                    try {
                        if (selectedGiftOpt == CloudSocialPanelRenderer.GIFT_OPT_COINS) {
                            double parsed = GardenModels.parseCoinInput(val);
                            if (Double.isFinite(parsed) && parsed >= 1.0) {
                                double maxAvail = Math.max(1.0, data.coins);
                                giftCoinAmount = Math.max(1.0, Math.min(maxAvail, Math.floor(parsed)));
                                invalidate();
                            }
                        } else {
                            long parsed = Long.parseLong(val.trim());
                            if (parsed >= 1L) {
                                giftItemQty = Math.max(1, (int) Math.min(Integer.MAX_VALUE, parsed));
                                invalidate();
                            }
                        }
                    } catch (Exception ignored) {}
                });
            }
            sound.playClick();
        } else if (x >= px + pw - 114 && x <= px + pw - 78) {
            if (selectedGiftOpt == CloudSocialPanelRenderer.GIFT_OPT_COINS) {
                double step = giftCoinAmount >= 1000.0 ? Math.max(500.0, Math.floor(giftCoinAmount * 0.1))
                        : (giftCoinAmount >= 100.0 ? 50.0 : 10.0);
                giftCoinAmount = Math.min(Math.max(1.0, data.coins), Math.floor(giftCoinAmount + step));
            } else {
                int maxAvail = selectedGiftOpt == CloudSocialPanelRenderer.GIFT_OPT_SEEDS
                        ? Math.max(1, data.seeds[giftSeedIndex])
                        : Math.max(1, data.fertilizerCount);
                giftItemQty = Math.min(maxAvail, giftItemQty + 1);
            }
            sound.playClick();
        } else if (x >= px + pw - 74 && x <= px + pw - 20) {
            if (selectedGiftOpt == CloudSocialPanelRenderer.GIFT_OPT_COINS) {
                giftCoinAmount = Math.max(1.0, Math.floor(data.coins));
            } else if (selectedGiftOpt == CloudSocialPanelRenderer.GIFT_OPT_SEEDS) {
                giftItemQty = Math.max(1, data.seeds[giftSeedIndex]);
            } else {
                giftItemQty = Math.max(1, data.fertilizerCount);
            }
            sound.playClick();
        }
    }

    private CloudGiftClient.GiftDraft buildCurrentGiftDraft() {
        if (selectedGiftOpt == CloudSocialPanelRenderer.GIFT_OPT_COINS) {
            double alreadyQueuedCoins = 0.0;
            for (CloudGiftClient.GiftDraft d : giftBundle) {
                if ("COINS".equals(d.giftType)) alreadyQueuedCoins += d.amount;
            }
            if (giftCoinAmount <= 0.0 || data.coins - alreadyQueuedCoins < giftCoinAmount) {
                cloudStatus = "Not enough coins (available: "
                        + GardenModels.formatCoins(Math.max(0.0, data.coins - alreadyQueuedCoins)) + " COINS)";
                sound.playError();
                return null;
            }
            return new CloudGiftClient.GiftDraft("COINS", 0, giftCoinAmount, 0.5f, "NORMAL", -1);
        } else if (selectedGiftOpt == CloudSocialPanelRenderer.GIFT_OPT_SEEDS) {
            int sIdx = Math.max(0, Math.min(data.seeds.length - 1, giftSeedIndex));
            int alreadyQueued = 0;
            for (CloudGiftClient.GiftDraft d : giftBundle) {
                if ("SEEDS".equals(d.giftType) && d.cropIndex == sIdx) alreadyQueued += d.amount;
            }
            int avail = data.seeds[sIdx] - alreadyQueued;
            if (avail < giftItemQty || giftItemQty <= 0) {
                cloudStatus = "Need " + giftItemQty + " " + GardenModels.CropType.values()[sIdx].displayName + " seeds (have " + Math.max(0, avail) + ")";
                sound.playError();
                return null;
            }
            return new CloudGiftClient.GiftDraft("SEEDS", sIdx, giftItemQty, 0.2f, "NORMAL", -1);
        } else if (selectedGiftOpt == CloudSocialPanelRenderer.GIFT_OPT_COMPOST) {
            int alreadyQueued = 0;
            for (CloudGiftClient.GiftDraft d : giftBundle) {
                if ("COMPOST".equals(d.giftType)) alreadyQueued += d.amount;
            }
            int avail = data.fertilizerCount - alreadyQueued;
            if (avail < giftItemQty || giftItemQty <= 0) {
                cloudStatus = "Need " + giftItemQty + " Compost (have " + Math.max(0, avail) + ")";
                sound.playError();
                return null;
            }
            return new CloudGiftClient.GiftDraft("COMPOST", 0, giftItemQty, 0.5f, "NORMAL", -1);
        } else {
            if (data.basket.isEmpty()) {
                cloudStatus = "Harvest a crop first to gift it!";
                sound.playError();
                return null;
            }
            int bIdx = Math.max(0, Math.min(data.basket.size() - 1, giftCropBasketIndex));
            for (CloudGiftClient.GiftDraft d : giftBundle) {
                if ("CROP".equals(d.giftType) && d.basketIndex == bIdx) {
                    cloudStatus = "That crop is already in your gift bundle! Pick another (< / >)";
                    sound.playError();
                    return null;
                }
            }
            GardenModels.HarvestItem item = data.basket.get(bIdx);
            if (item.favorite) {
                cloudStatus = "Crop is Favorited! Unfav in Storage first";
                sound.playError();
                return null;
            }
            return new CloudGiftClient.GiftDraft("CROP", item.type.ordinal(), 1, item.weightKg, item.quality.name(), bIdx, item.mutationsMask);
        }
    }

    private void addCurrentDraftToBundle() {
        if (giftBundle.size() >= 25) {
            cloudStatus = "Max 25 gifts per bundle";
            sound.playError();
            return;
        }
        CloudGiftClient.GiftDraft draft = buildCurrentGiftDraft();
        if (draft == null) return;
        giftBundle.add(draft);
        cloudStatus = "Added to bundle (" + giftBundle.size() + " items ready)";
        sound.playPlant();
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

    private void processIncomingGiftNotifications(List<CloudGiftClient.InboxGift> gifts, boolean showBanner) {
        List<CloudGiftClient.InboxGift> newlyArrived = FarmNotificationHelper.filterNewGifts(getContext(), gifts);
        if (!newlyArrived.isEmpty()) {
            FarmNotificationHelper.notifyGifts(getContext(), newlyArrived);
            sound.playGiftNotify();
            sound.vibrateSocialAlert();
            if (showBanner && getWidth() > 0) {
                String who = newlyArrived.get(0).senderDisplayName;
                if (who == null || who.trim().isEmpty()) who = "A FARMER";
                String msg = newlyArrived.size() == 1
                        ? "NEW GIFT FROM " + who.toUpperCase(Locale.US) + "!"
                        : newlyArrived.size() + " NEW GIFTS IN INBOX!";
                spawnPopup(getWidth() * 0.5f, 92f * mainScale(), msg, 0xffffe57a);
            }
        }
    }

    private void processIncomingFriendNotifications(List<CloudGiftClient.FriendRequestEntry> incoming, boolean showBanner) {
        List<CloudGiftClient.FriendRequestEntry> newlyArrived = FarmNotificationHelper.filterNewFriendRequests(getContext(), incoming);
        if (!newlyArrived.isEmpty()) {
            FarmNotificationHelper.notifyFriendRequests(getContext(), newlyArrived);
            sound.playFriendRequestNotify();
            sound.vibrateSocialAlert();
            if (showBanner && getWidth() > 0) {
                String who = newlyArrived.get(0).displayName;
                if (who == null || who.trim().isEmpty()) who = "A FARMER";
                String msg = newlyArrived.size() == 1
                        ? "FRIEND REQUEST FROM " + who.toUpperCase(Locale.US) + "!"
                        : newlyArrived.size() + " NEW FRIEND REQUESTS!";
                spawnPopup(getWidth() * 0.5f, 118f * mainScale(), msg, 0xffa8f278);
            }
        }
    }

    private void refreshInboxSilently() {
        if (!cloudClient.isConfigured()) return;
        cloudClient.fetchInbox(data, (ok, gifts, msg) -> {
            if (ok) {
                inboxGifts.clear();
                inboxGifts.addAll(gifts);
                processIncomingGiftNotifications(gifts, true);
                invalidate();
            }
        });
    }

    private void openFriendsPopup() {
        activePanel = GardenPanelRenderer.PANEL_FRIENDS;
        friendsScroll = 0f;
        activeDmFriend = null;
        dmMessages.clear();
        dmScroll = 0f;
        refreshFriends(false);
        if (friendsSubTab == FriendsPanelRenderer.SUB_ADD_FRIEND) {
            discoverCloudPlayers(friendSearchQuery, false);
        }
    }

    private void openFriendDm(CloudGiftClient.FriendEntry friend) {
        if (friend == null) return;
        activeDmFriend = friend;
        dmMessages.clear();
        dmScroll = 0f;
        dmPollAccumSec = 0f;
        cloudStatus = "Opening chat with " + friend.displayName + "...";
        sound.playClick();
        refreshFriendDm(false);
    }

    private void applyDmMessages(List<CloudGiftClient.ChatMessage> list, boolean forceScrollBottom) {
        if (list == null) return;
        float prevMaxScroll = friendsRenderer.computeMaxDmScroll(paint, getWidth(), getHeight(), dmMessages, dmDraft);
        boolean wasAtBottom = dmScroll >= prevMaxScroll - 12f;
        dmMessages.clear();
        dmMessages.addAll(list);
        float newMaxScroll = friendsRenderer.computeMaxDmScroll(paint, getWidth(), getHeight(), dmMessages, dmDraft);
        if (forceScrollBottom || wasAtBottom) {
            dmScroll = newMaxScroll;
        } else {
            dmScroll = Math.max(0f, Math.min(newMaxScroll, dmScroll));
        }
    }

    private void refreshFriendDmSilently() {
        CloudGiftClient.FriendEntry target = activeDmFriend;
        if (!cloudClient.isConfigured() || target == null || dmPolling) return;
        dmPolling = true;
        cloudClient.fetchFriendDm(data, target.cloudId, (ok, list, retryMs, msg) -> {
            dmPolling = false;
            if (activeDmFriend != null && activeDmFriend.cloudId.equalsIgnoreCase(target.cloudId) && ok && list != null) {
                applyDmMessages(list, false);
                invalidate();
            }
        });
    }

    private void refreshFriendDm(boolean playTone) {
        CloudGiftClient.FriendEntry target = activeDmFriend;
        if (!cloudClient.isConfigured() || target == null) {
            cloudStatus = "Cloud URL not configured";
            return;
        }
        cloudBusy = true;
        cloudClient.fetchFriendDm(data, target.cloudId, (ok, list, retryMs, msg) -> {
            cloudBusy = false;
            if (activeDmFriend != null && activeDmFriend.cloudId.equalsIgnoreCase(target.cloudId)) {
                if (ok && list != null) {
                    applyDmMessages(list, true);
                    if (playTone) sound.playClick();
                } else if (playTone) {
                    sound.playError();
                }
                cloudStatus = msg;
                invalidate();
            }
        });
    }

    private void promptAndSendDm(float px, float pw, float inputY, int w, int h) {
        if (inputDelegate == null || activeDmFriend == null) return;
        inputDelegate.promptInlineText("Message " + activeDmFriend.displayName + "...", dmDraft, false, false, 400, true, true,
                toScreenX(px + 14f, w), toScreenY(inputY, h),
                toScreenX(px + pw - 138f, w), toScreenY(inputY + 42f, h), val -> {
            if (val == null) return;
            String clean = val.replaceAll("\\s+", " ").trim();
            if (clean.length() > 400) clean = clean.substring(0, 400);
            dmDraft = clean;
            if (clean.isEmpty()) {
                invalidate();
                return;
            }
            long now = System.currentTimeMillis();
            if (now < dmCooldownUntilMs) {
                long remSec = (long) Math.ceil((dmCooldownUntilMs - now) / 1000.0);
                cloudStatus = "Draft saved! Wait " + remSec + "s to send";
                sound.playError();
                invalidate();
            } else {
                sendFriendDmAction(clean);
            }
        });
    }

    private void sendFriendDmAction(String text) {
        CloudGiftClient.FriendEntry target = activeDmFriend;
        if (target == null) return;
        if (!cloudClient.isConfigured()) {
            cloudStatus = "Cloud URL not configured";
            sound.playError();
            return;
        }
        String clean = text == null ? "" : text.replaceAll("\\s+", " ").trim();
        if (clean.isEmpty()) {
            cloudStatus = "Enter a message first";
            sound.playError();
            return;
        }
        if (clean.length() > 400) clean = clean.substring(0, 400);
        long now = System.currentTimeMillis();
        if (now < dmCooldownUntilMs) {
            long remSec = (long) Math.ceil((dmCooldownUntilMs - now) / 1000.0);
            cloudStatus = "Wait " + remSec + "s before messaging again";
            sound.playError();
            return;
        }
        cloudBusy = true;
        cloudClient.sendFriendDm(data, target.cloudId, clean, (ok, list, retryMs, msg) -> {
            cloudBusy = false;
            if (ok) {
                dmDraft = "";
                dmCooldownUntilMs = System.currentTimeMillis() + (retryMs > 0 ? retryMs : DM_COOLDOWN_MS);
                if (activeDmFriend != null && activeDmFriend.cloudId.equalsIgnoreCase(target.cloudId) && list != null) {
                    applyDmMessages(list, true);
                }
                sound.playPlant();
            } else {
                if (retryMs > 0) {
                    dmCooldownUntilMs = System.currentTimeMillis() + retryMs;
                }
                sound.playError();
            }
            cloudStatus = msg;
            invalidate();
        });
    }

    private String appendEmojiCode(String draft, GardenModels.PixelEmoji emoji, int maxLen) {
        String cur = draft == null ? "" : draft.trim();
        String addition = (cur.isEmpty() ? "" : " ") + emoji.code;
        if (cur.length() + addition.length() <= maxLen) {
            return cur + addition;
        }
        return cur;
    }

    private void handleFriendDmTap(float x, float y, float px, float py, float pw, float ph, int w, int h) {
        float topY = py + 56f;
        float topH = 38f;
        if (y >= topY && y <= topY + topH) {
            if (x >= px + 14 && x <= px + 94) {
                activeDmFriend = null;
                dmMessages.clear();
                dmScroll = 0f;
                cloudStatus = "";
                sound.playClick();
                refreshFriends(false);
                return;
            }
            if (x >= px + pw - 192 && x <= px + pw - 118 && !cloudBusy) {
                CloudGiftClient.FriendEntry target = activeDmFriend;
                activeDmFriend = null;
                dmMessages.clear();
                dmScroll = 0f;
                startDirectGiftToFriend(target);
                return;
            }
            if (x >= px + pw - 114 && x <= px + pw - 14 && !cloudBusy) {
                refreshFriendDm(true);
                return;
            }
        }

        float inputY = py + ph - 78f;
        float emojiTop = inputY - 36f;

        if (y >= emojiTop && y <= emojiTop + 32f && x >= px + 14f && x <= px + pw - 14f && !cloudBusy) {
            GardenModels.PixelEmoji[] emojis = GardenModels.PixelEmoji.values();
            float eGap = 4f;
            float eSlotW = (pw - 28f - eGap * (emojis.length - 1)) / emojis.length;
            int eIdx = (int) ((x - (px + 14f)) / (eSlotW + eGap));
            float inSlotX = (x - (px + 14f)) - eIdx * (eSlotW + eGap);
            if (eIdx >= 0 && eIdx < emojis.length && inSlotX <= eSlotW) {
                String updated = appendEmojiCode(dmDraft, emojis[eIdx], 400);
                if (!updated.equals(dmDraft)) {
                    dmDraft = updated;
                    sound.playClick();
                } else {
                    cloudStatus = "400 character limit reached";
                    sound.playError();
                }
            }
            return;
        }

        if (y >= inputY && y <= inputY + 42f && !cloudBusy) {
            if (x >= px + 14 && x <= px + pw - 138) {
                promptAndSendDm(px, pw, inputY, w, h);
                sound.playClick();
                return;
            }
            if (x >= px + pw - 132 && x <= px + pw - 14) {
                long rem = dmCooldownUntilMs - System.currentTimeMillis();
                if (rem > 0) {
                    cloudStatus = "Wait " + (long) Math.ceil(rem / 1000.0) + "s before messaging again";
                    sound.playError();
                } else if (dmDraft == null || dmDraft.trim().isEmpty()) {
                    sound.playClick();
                    promptAndSendDm(px, pw, inputY, w, h);
                } else {
                    sendFriendDmAction(dmDraft);
                }
            }
        }
    }

    private void refreshFriendsSilently() {
        if (!cloudClient.isConfigured()) return;
        cloudClient.fetchFriends(data, (ok, bundle, msg) -> {
            if (ok && bundle != null) {
                friendsList.clear();
                friendsList.addAll(bundle.friends);
                incomingRequests.clear();
                incomingRequests.addAll(bundle.incoming);
                outgoingRequests.clear();
                outgoingRequests.addAll(bundle.outgoing);
                processIncomingFriendNotifications(bundle.incoming, true);
                invalidate();
            }
        });
    }

    private void refreshFriends(boolean playTone) {
        if (!cloudClient.isConfigured()) return;
        cloudBusy = true;
        cloudClient.fetchFriends(data, (ok, bundle, msg) -> {
            cloudBusy = false;
            if (ok && bundle != null) {
                friendsList.clear();
                friendsList.addAll(bundle.friends);
                incomingRequests.clear();
                incomingRequests.addAll(bundle.incoming);
                outgoingRequests.clear();
                outgoingRequests.addAll(bundle.outgoing);
                processIncomingFriendNotifications(bundle.incoming, false);
                if (playTone) sound.playClick();
            } else if (playTone) {
                sound.playError();
            }
            cloudStatus = msg;
            invalidate();
        });
    }

    private void discoverCloudPlayers(String query, boolean playTone) {
        if (!cloudClient.isConfigured()) return;
        cloudBusy = true;
        cloudClient.discoverPlayers(data, query, (ok, players, msg) -> {
            cloudBusy = false;
            if (ok && players != null) {
                discoverPlayers.clear();
                discoverPlayers.addAll(players);
                friendsScroll = 0f;
                if (playTone) sound.playClick();
            } else if (playTone) {
                sound.playError();
            }
            cloudStatus = msg;
            invalidate();
        });
    }

    private void startDirectGiftToFriend(CloudGiftClient.FriendEntry friend) {
        recipientCloudId = friend.cloudId;
        recipientPreview = "Direct Gift -> " + friend.displayName + " (Lv." + friend.level + ")";
        activePanel = GardenPanelRenderer.PANEL_SOCIAL;
        socialSubTab = CloudSocialPanelRenderer.SUB_SEND;
        socialScroll = 0f;
        cloudStatus = "Ready to send direct gift to " + friend.displayName + "!";
        sound.playClick();
        invalidate();
    }

    private void handleFriendsTap(float x, float y, int w, int h) {
        float pw = (activeDmFriend != null)
                ? friendsRenderer.computeDmPopupWidth(paint, w, dmMessages, dmDraft)
                : Math.min(600f, w - 28f);
        float ph = Math.min(380f, h - 134f);
        float px = (w - pw) * 0.5f;
        float py = (h - ph) * 0.5f - 8f;

        if (handlePopupHeaderButtons(x, y, px + pw, py)) {
            return;
        }

        if (activeDmFriend != null) {
            handleFriendDmTap(x, y, px, py, pw, ph, w, h);
            return;
        }

        float tabY = py + 58f;
        float tabH = 40f;
        if (y >= tabY && y <= tabY + tabH) {
            float tabW = (pw - 36f) / 3f;
            int idx = Math.max(0, Math.min(2, (int) ((x - (px + 14f)) / (tabW + 4f))));
            friendsSubTab = idx;
            friendsScroll = 0f;
            sound.playClick();
            if (idx == FriendsPanelRenderer.SUB_ADD_FRIEND) {
                discoverCloudPlayers(friendSearchQuery, false);
            } else {
                refreshFriends(false);
            }
            return;
        }

        float bodyT = tabY + tabH + 8f;
        float bodyB = py + ph - 36f;
        float cardR = px + pw - 32f;

        if (friendsSubTab == FriendsPanelRenderer.SUB_FRIENDS) {
            if (x >= px + pw - 136 && x <= px + pw - 12 && y >= bodyT && y <= bodyT + 38f) {
                if (!cloudBusy) refreshFriends(true);
                return;
            }
            float listT = bodyT + 42f;
            if (!friendsList.isEmpty() && y >= listT && y <= bodyB && x >= px + 14f && x <= cardR) {
                float rowH = 62f;
                float step = rowH + 4f;
                float maxScroll = friendsRenderer.computeMaxScroll(w, h, FriendsPanelRenderer.SUB_FRIENDS, friendsList.size());
                float scroll = Math.max(0f, Math.min(maxScroll, friendsScroll));
                float relY = (y - listT) + scroll;
                int r = (int) (relY / step);
                float inRowY = relY - r * step;
                if (r >= 0 && r < friendsList.size() && inRowY <= rowH && !cloudBusy) {
                    CloudGiftClient.FriendEntry f = friendsList.get(r);
                    if (x >= cardR - 190f && x <= cardR - 122f) {
                        openFriendDm(f);
                    } else if (x >= cardR - 118f && x <= cardR - 50f) {
                        startDirectGiftToFriend(f);
                    } else if (x >= cardR - 46f && x <= cardR - 6f) {
                        cloudBusy = true;
                        cloudClient.removeFriend(data, f.cloudId, (ok, msg) -> {
                            cloudBusy = false;
                            cloudStatus = msg;
                            if (ok) {
                                if (activeDmFriend != null && activeDmFriend.cloudId.equalsIgnoreCase(f.cloudId)) {
                                    activeDmFriend = null;
                                    dmMessages.clear();
                                }
                                sound.playClick();
                                refreshFriends(false);
                            } else {
                                sound.playError();
                                invalidate();
                            }
                        });
                    }
                }
            }
            return;
        }

        if (friendsSubTab == FriendsPanelRenderer.SUB_REQUESTS) {
            if (x >= px + pw - 136 && x <= px + pw - 12 && y >= bodyT && y <= bodyT + 38f) {
                if (!cloudBusy) refreshFriends(true);
                return;
            }
            float listT = bodyT + 42f;
            int totalRows = incomingRequests.size() + outgoingRequests.size();
            if (totalRows > 0 && y >= listT && y <= bodyB && x >= px + 14f && x <= cardR) {
                float rowH = 62f;
                float step = rowH + 4f;
                float maxScroll = friendsRenderer.computeMaxScroll(w, h, FriendsPanelRenderer.SUB_REQUESTS, totalRows);
                float scroll = Math.max(0f, Math.min(maxScroll, friendsScroll));
                float relY = (y - listT) + scroll;
                int r = (int) (relY / step);
                float inRowY = relY - r * step;
                if (r >= 0 && r < totalRows && inRowY <= rowH && !cloudBusy) {
                    boolean isIncoming = r < incomingRequests.size();
                    CloudGiftClient.FriendRequestEntry req = isIncoming
                            ? incomingRequests.get(r)
                            : outgoingRequests.get(r - incomingRequests.size());
                    String reqAction = null;
                    if (isIncoming) {
                        if (x >= cardR - 160f && x <= cardR - 66f) reqAction = "ACCEPT";
                        else if (x >= cardR - 62f && x <= cardR - 6f) reqAction = "DECLINE";
                    } else {
                        if (x >= cardR - 98f && x <= cardR - 6f) reqAction = "CANCEL";
                    }
                    if (reqAction != null) {
                        final String chosenAction = reqAction;
                        cloudBusy = true;
                        cloudClient.respondFriendRequest(data, req.cloudId, chosenAction, (ok, msg) -> {
                            cloudBusy = false;
                            cloudStatus = msg;
                            if (ok) {
                                if ("ACCEPT".equals(chosenAction)) sound.playLevelUp();
                                else sound.playClick();
                                refreshFriends(false);
                            } else {
                                sound.playError();
                                invalidate();
                            }
                        });
                    }
                }
            }
            return;
        }

        // SUB_ADD_FRIEND
        if (y >= bodyT && y <= bodyT + 40f && !cloudBusy) {
            if (x >= px + 14 && x <= px + pw - 238) {
                if (inputDelegate != null) {
                    inputDelegate.promptInlineText("Name or GDN-...", friendSearchQuery, false, false, 24, true, false,
                            toScreenX(px + 14f, w), toScreenY(bodyT, h),
                            toScreenX(px + pw - 238f, w), toScreenY(bodyT + 38f, h), val -> {
                        friendSearchQuery = val == null ? "" : val.trim();
                        discoverCloudPlayers(friendSearchQuery, true);
                    });
                }
                sound.playClick();
                return;
            }
            if (x >= px + pw - 234 && x <= px + pw - 114) {
                if (inputDelegate != null) {
                    inputDelegate.promptInlineText("Friend Cloud ID (e.g. GDN-A7B9C2)", "", true, false, 12, true, false,
                            toScreenX(px + 14f, w), toScreenY(bodyT, h),
                            toScreenX(px + pw - 114f, w), toScreenY(bodyT + 38f, h), val -> {
                        String target = val == null ? "" : val.trim().toUpperCase(Locale.US);
                        if (!target.isEmpty()) {
                            cloudBusy = true;
                            invalidate();
                            cloudClient.sendFriendRequest(data, target, (ok, msg) -> {
                                cloudBusy = false;
                                cloudStatus = msg;
                                if (ok) {
                                    sound.playPlant();
                                    refreshFriends(false);
                                    discoverCloudPlayers(friendSearchQuery, false);
                                } else {
                                    sound.playError();
                                    invalidate();
                                }
                            });
                        }
                    });
                }
                sound.playClick();
                return;
            }
            if (x >= px + pw - 110 && x <= px + pw - 12) {
                discoverCloudPlayers(friendSearchQuery, true);
                return;
            }
        }

        float listT = bodyT + 44f;
        if (!discoverPlayers.isEmpty() && y >= listT && y <= bodyB && x >= px + 14f && x <= cardR) {
            float rowH = 62f;
            float step = rowH + 4f;
            float maxScroll = friendsRenderer.computeMaxScroll(w, h, FriendsPanelRenderer.SUB_ADD_FRIEND, discoverPlayers.size());
            float scroll = Math.max(0f, Math.min(maxScroll, friendsScroll));
            float relY = (y - listT) + scroll;
            int r = (int) (relY / step);
            float inRowY = relY - r * step;
            if (r >= 0 && r < discoverPlayers.size() && inRowY <= rowH && x >= cardR - 106f && x <= cardR - 6f && !cloudBusy) {
                CloudGiftClient.DiscoverPlayerEntry u = discoverPlayers.get(r);
                if ("INCOMING".equals(u.relation)) {
                    cloudBusy = true;
                    cloudClient.respondFriendRequest(data, u.cloudId, "ACCEPT", (ok, msg) -> {
                        cloudBusy = false;
                        cloudStatus = msg;
                        if (ok) {
                            sound.playLevelUp();
                            refreshFriends(false);
                            discoverCloudPlayers(friendSearchQuery, false);
                        } else {
                            sound.playError();
                            invalidate();
                        }
                    });
                } else if ("NONE".equals(u.relation)) {
                    cloudBusy = true;
                    cloudClient.sendFriendRequest(data, u.cloudId, (ok, msg) -> {
                        cloudBusy = false;
                        cloudStatus = msg;
                        if (ok) {
                            sound.playPlant();
                            refreshFriends(false);
                            discoverCloudPlayers(friendSearchQuery, false);
                        } else {
                            sound.playError();
                            invalidate();
                        }
                    });
                }
            }
        }
    }

    private void openChatPopup() {
        activePanel = GardenPanelRenderer.PANEL_CHAT;
        hasUnreadChat = false;
        chatPollAccumSec = 0f;
        chatScroll = chatRenderer.computeMaxScroll(paint, getWidth(), getHeight(), chatMessages, chatDraft);
        refreshGlobalChat(false);
    }

    private void applyChatMessages(List<CloudGiftClient.ChatMessage> list, boolean forceScrollBottom) {
        if (list == null) return;
        float prevMaxScroll = chatRenderer.computeMaxScroll(paint, getWidth(), getHeight(), chatMessages, chatDraft);
        boolean wasAtBottom = chatScroll >= prevMaxScroll - 12f;
        chatMessages.clear();
        chatMessages.addAll(list);

        if (!chatMessages.isEmpty()) {
            String newestId = chatMessages.get(chatMessages.size() - 1).id;
            if (!chatInitialSyncDone) {
                chatInitialSyncDone = true;
                lastSeenChatId = newestId;
                hasUnreadChat = false;
            } else if (!newestId.equals(lastSeenChatId)) {
                int startIdx = 0;
                if (!lastSeenChatId.isEmpty()) {
                    for (int i = 0; i < chatMessages.size(); i++) {
                        if (lastSeenChatId.equals(chatMessages.get(i).id)) {
                            startIdx = i + 1;
                            break;
                        }
                    }
                }
                CloudGiftClient.ChatMessage latestOther = null;
                for (int i = startIdx; i < chatMessages.size(); i++) {
                    CloudGiftClient.ChatMessage cm = chatMessages.get(i);
                    boolean isOwn = data.cloudId != null && !data.cloudId.isEmpty()
                            && data.cloudId.equalsIgnoreCase(cm.senderCloudId);
                    if (!isOwn) {
                        latestOther = cm;
                    }
                }
                lastSeenChatId = newestId;
                if (activePanel == GardenPanelRenderer.PANEL_CHAT) {
                    hasUnreadChat = false;
                } else if (latestOther != null) {
                    hasUnreadChat = true;
                }
                if (latestOther != null && !inLoading) {
                    sound.playChatNotify();
                    sound.vibrateChat();
                    if (activePanel != GardenPanelRenderer.PANEL_CHAT && getWidth() > 0) {
                        String preview = latestOther.message == null ? "" : latestOther.message.trim();
                        if (preview.length() > 28) preview = preview.substring(0, 25) + "...";
                        String who = latestOther.senderDisplayName == null ? "Farmer" : latestOther.senderDisplayName;
                        spawnPopup(getWidth() * 0.5f, 94f * mainScale(), who + ": " + preview, 0xff9ef7ff);
                    }
                }
            }
        } else if (!chatInitialSyncDone) {
            chatInitialSyncDone = true;
        }

        float newMaxScroll = chatRenderer.computeMaxScroll(paint, getWidth(), getHeight(), chatMessages, chatDraft);
        if (forceScrollBottom || wasAtBottom) {
            chatScroll = newMaxScroll;
        } else {
            chatScroll = Math.max(0f, Math.min(newMaxScroll, chatScroll));
        }
    }

    private void refreshGlobalChatSilently() {
        if (!cloudClient.isConfigured() || chatPolling) return;
        chatPolling = true;
        cloudClient.fetchGlobalChat((ok, list, retryMs, msg) -> {
            chatPolling = false;
            if (ok && list != null) {
                applyChatMessages(list, false);
                invalidate();
            }
        });
    }

    private void refreshGlobalChat(boolean playTone) {
        if (!cloudClient.isConfigured()) {
            cloudStatus = "Cloud URL not configured";
            return;
        }
        cloudBusy = true;
        cloudClient.fetchGlobalChat((ok, list, retryMs, msg) -> {
            cloudBusy = false;
            if (ok && list != null) {
                applyChatMessages(list, true);
                if (playTone) sound.playClick();
            } else if (playTone) {
                sound.playError();
            }
            cloudStatus = msg;
            invalidate();
        });
    }

    private void promptAndSendChat(float px, float pw, float inputY, int w, int h) {
        if (inputDelegate == null) return;
        inputDelegate.promptInlineText("Type message (5s cooldown)...", chatDraft, false, false, 400, true, true,
                toScreenX(px + 14f, w), toScreenY(inputY, h),
                toScreenX(px + pw - 138f, w), toScreenY(inputY + 42f, h), val -> {
            if (val == null) return;
            String clean = val.replaceAll("\\s+", " ").trim();
            if (clean.length() > 400) clean = clean.substring(0, 400);
            chatDraft = clean;
            if (clean.isEmpty()) {
                invalidate();
                return;
            }
            long now = System.currentTimeMillis();
            if (now < chatCooldownUntilMs) {
                long remSec = (long) Math.ceil((chatCooldownUntilMs - now) / 1000.0);
                cloudStatus = "Draft saved! Wait " + remSec + "s to send";
                sound.playError();
                invalidate();
            } else {
                sendChatMessageAction(clean);
            }
        });
    }

    private void sendChatMessageAction(String text) {
        if (!cloudClient.isConfigured()) {
            cloudStatus = "Cloud URL not configured";
            sound.playError();
            return;
        }
        String clean = text == null ? "" : text.replaceAll("\\s+", " ").trim();
        if (clean.isEmpty()) {
            cloudStatus = "Enter a message first";
            sound.playError();
            return;
        }
        if (clean.length() > 400) clean = clean.substring(0, 400);
        long now = System.currentTimeMillis();
        if (now < chatCooldownUntilMs) {
            long remSec = (long) Math.ceil((chatCooldownUntilMs - now) / 1000.0);
            cloudStatus = "Wait " + remSec + "s before chatting again";
            sound.playError();
            return;
        }
        cloudBusy = true;
        cloudClient.sendGlobalChat(data, clean, (ok, list, retryMs, msg) -> {
            cloudBusy = false;
            if (ok) {
                chatDraft = "";
                chatCooldownUntilMs = System.currentTimeMillis() + (retryMs > 0 ? retryMs : CHAT_COOLDOWN_MS);
                if (list != null) {
                    applyChatMessages(list, true);
                }
                sound.playPlant();
            } else {
                if (retryMs > 0) {
                    chatCooldownUntilMs = System.currentTimeMillis() + retryMs;
                }
                sound.playError();
            }
            cloudStatus = msg;
            invalidate();
        });
    }

    private void handleChatTap(float x, float y, int w, int h) {
        float pw = chatRenderer.computePopupWidth(paint, w, chatMessages, chatDraft);
        float ph = Math.min(380f, h - 134f);
        float px = (w - pw) * 0.5f;
        float py = (h - ph) * 0.5f - 8f;

        if (handlePopupHeaderButtons(x, y, px + pw, py)) {
            return;
        }

        float topY = py + 56f;
        float topH = 38f;
        if (y >= topY && y <= topY + topH) {
            if (x >= px + 14 && x <= px + pw - 130 && inputDelegate != null) {
                inputDelegate.promptInlineText("Your farmer name", data.displayName, false, false, 20, false, false,
                        toScreenX(px + 14f, w), toScreenY(topY, h),
                        toScreenX(px + pw - 130f, w), toScreenY(topY + topH, h), val -> {
                    String clean = val == null ? "" : val.trim();
                    if (!clean.isEmpty()) {
                        data.displayName = clean.length() > 20 ? clean.substring(0, 20) : clean;
                        persistence.save(data);
                        syncCloudSave(false);
                        sound.playClick();
                        invalidate();
                    }
                });
                sound.playClick();
                return;
            }
            if (x >= px + pw - 126 && x <= px + pw - 14 && !cloudBusy) {
                refreshGlobalChat(true);
                return;
            }
        }

        float inputY = py + ph - 78f;
        float emojiTop = inputY - 36f;

        if (y >= emojiTop && y <= emojiTop + 32f && x >= px + 14f && x <= px + pw - 14f && !cloudBusy) {
            GardenModels.PixelEmoji[] emojis = GardenModels.PixelEmoji.values();
            float eGap = 4f;
            float eSlotW = (pw - 28f - eGap * (emojis.length - 1)) / emojis.length;
            int eIdx = (int) ((x - (px + 14f)) / (eSlotW + eGap));
            float inSlotX = (x - (px + 14f)) - eIdx * (eSlotW + eGap);
            if (eIdx >= 0 && eIdx < emojis.length && inSlotX <= eSlotW) {
                String updated = appendEmojiCode(chatDraft, emojis[eIdx], 400);
                if (!updated.equals(chatDraft)) {
                    chatDraft = updated;
                    sound.playClick();
                } else {
                    cloudStatus = "400 character limit reached";
                    sound.playError();
                }
            }
            return;
        }

        if (y >= inputY && y <= inputY + 44f && !cloudBusy) {
            if (x >= px + 12 && x <= px + pw - 138) {
                sound.playClick();
                promptAndSendChat(px, pw, inputY, w, h);
                return;
            }
            if (x >= px + pw - 134 && x <= px + pw - 12) {
                long rem = chatCooldownUntilMs - System.currentTimeMillis();
                if (rem > 0) {
                    cloudStatus = "Wait " + (long) Math.ceil(rem / 1000.0) + "s before chatting again";
                    sound.playError();
                } else if (chatDraft == null || chatDraft.trim().isEmpty()) {
                    sound.playClick();
                    promptAndSendChat(px, pw, inputY, w, h);
                } else {
                    sendChatMessageAction(chatDraft);
                }
            }
        }
    }

    private String leaderboardSortKey() {
        if (lbSortMode == CloudSocialPanelRenderer.LB_MODE_COIN) return "coins";
        if (lbSortMode == CloudSocialPanelRenderer.LB_MODE_KG) return "kg";
        return "level";
    }

    private void sortAndCapLeaderboard() {
        java.util.Collections.sort(leaderboardEntries, (a, b) -> {
            if (lbSortMode == CloudSocialPanelRenderer.LB_MODE_COIN) {
                int c = Double.compare(b.coins, a.coins);
                if (c != 0) return c;
                int lv = Integer.compare(b.level, a.level);
                return lv != 0 ? lv : Float.compare(b.totalKg, a.totalKg);
            } else if (lbSortMode == CloudSocialPanelRenderer.LB_MODE_KG) {
                int kg = Float.compare(b.totalKg, a.totalKg);
                if (kg != 0) return kg;
                int lv = Integer.compare(b.level, a.level);
                return lv != 0 ? lv : Double.compare(b.coins, a.coins);
            } else {
                int lv = Integer.compare(b.level, a.level);
                if (lv != 0) return lv;
                int c = Double.compare(b.coins, a.coins);
                return c != 0 ? c : Float.compare(b.totalKg, a.totalKg);
            }
        });
        while (leaderboardEntries.size() > 20) {
            leaderboardEntries.remove(leaderboardEntries.size() - 1);
        }
    }

    private void refreshLeaderboardSilently() {
        if (!cloudClient.isConfigured()) return;
        cloudClient.fetchLeaderboard(leaderboardSortKey(), (ok, entries, msg) -> {
            if (ok) {
                leaderboardEntries.clear();
                leaderboardEntries.addAll(entries);
                sortAndCapLeaderboard();
                invalidate();
            }
        });
    }

    private void refreshLeaderboard(boolean playTone) {
        if (!cloudClient.isConfigured()) {
            cloudStatus = "Cloud URL not configured";
            return;
        }
        cloudBusy = true;
        cloudClient.fetchLeaderboard(leaderboardSortKey(), (ok, entries, msg) -> {
            cloudBusy = false;
            if (ok) {
                leaderboardEntries.clear();
                leaderboardEntries.addAll(entries);
                sortAndCapLeaderboard();
                socialScroll = 0f;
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
            cloudStatus = "Cloud URL not configured";
            return;
        }
        cloudBusy = true;
        cloudClient.fetchInbox(data, (ok, gifts, msg) -> {
            cloudBusy = false;
            if (ok) {
                inboxGifts.clear();
                inboxGifts.addAll(gifts);
                processIncomingGiftNotifications(gifts, false);
                socialScroll = 0f;
                if (playTone) sound.playClick();
            } else if (playTone) {
                sound.playError();
            }
            cloudStatus = msg;
            invalidate();
        });
    }

    private void applyClaimedGiftToData(CloudGiftClient.InboxGift claimed) {
        if ("COINS".equals(claimed.giftType)) {
            data.coins += claimed.amount;
        } else if ("COMPOST".equals(claimed.giftType)) {
            data.fertilizerCount += (int) Math.round(claimed.amount);
        } else if ("SEEDS".equals(claimed.giftType)) {
            int cIdx = Math.max(0, Math.min(GardenModels.CropType.values().length - 1, claimed.cropIndex));
            data.seeds[cIdx] += (int) Math.round(claimed.amount);
        } else {
            int cIdx = Math.max(0, Math.min(GardenModels.CropType.values().length - 1, claimed.cropIndex));
            GardenModels.QualityTier qt;
            try {
                qt = GardenModels.QualityTier.valueOf(claimed.quality);
            } catch (Exception ex) {
                qt = GardenModels.QualityTier.NORMAL;
            }
            data.basket.add(new GardenModels.HarvestItem(GardenModels.CropType.values()[cIdx], claimed.weightKg, qt, false, claimed.mutationsMask));
        }
    }

    private void claimAllInboxGifts(float popX, float popY) {
        if (inboxGifts.isEmpty()) return;
        cloudBusy = true;
        List<CloudGiftClient.InboxGift> snapshot = new ArrayList<>(inboxGifts);
        claimNextRecursive(snapshot, 0, 0, false, popX, popY);
    }

    private void claimNextRecursive(List<CloudGiftClient.InboxGift> queue, int idx, int claimedCount, boolean claimedNonCoin, float popX, float popY) {
        if (idx >= queue.size()) {
            cloudBusy = false;
            GardenPersistence.rebuildDynamicInv(data);
            syncDefaultActiveSlot();
            persistence.save(data);
            if (claimedCount > 0) {
                cloudStatus = "Claimed " + claimedCount + " gift(s)!";
                if (claimedNonCoin) {
                    sound.playGiant();
                }
                spawnBurst(popX, popY, 0xffffde59, 18);
                syncCloudSave(false);
            } else {
                cloudStatus = "Storage full (100/100)! Sell crops before claiming crop gifts";
                sound.playError();
            }
            invalidate();
            return;
        }
        CloudGiftClient.InboxGift g = queue.get(idx);
        if ("CROP".equals(g.giftType) && data.basket.size() >= GardenModels.MAX_STORAGE) {
            claimNextRecursive(queue, idx + 1, claimedCount, claimedNonCoin, popX, popY);
            return;
        }
        cloudClient.claimGift(data, g.giftId, (ok, claimed, msg) -> {
            int nextCount = claimedCount;
            boolean nextNonCoin = claimedNonCoin;
            if (ok && claimed != null) {
                inboxGifts.remove(g);
                applyClaimedGiftToData(claimed);
                nextCount++;
                if (!"COINS".equals(claimed.giftType)) {
                    nextNonCoin = true;
                }
            }
            claimNextRecursive(queue, idx + 1, nextCount, nextNonCoin, popX, popY);
        });
    }

    private void claimInboxGift(CloudGiftClient.InboxGift g, float popX, float popY) {
        if ("CROP".equals(g.giftType) && data.basket.size() >= GardenModels.MAX_STORAGE) {
            cloudStatus = "Storage full (100/100)! Sell crops before claiming crop gift";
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
            applyClaimedGiftToData(claimed);
            GardenPersistence.rebuildDynamicInv(data);
            syncDefaultActiveSlot();
            persistence.save(data);
            cloudStatus = "Claimed gift from " + claimed.senderDisplayName + "!";
            if (!"COINS".equals(claimed.giftType)) {
                sound.playGiant();
            }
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

        final List<CloudGiftClient.GiftDraft> toSend = new ArrayList<>(giftBundle);
        if (toSend.isEmpty()) {
            CloudGiftClient.GiftDraft single = buildCurrentGiftDraft();
            if (single == null) return;
            toSend.add(single);
        }

        cloudBusy = true;
        cloudClient.sendGifts(data, recipientCloudId, toSend, giftNote, (ok, msg) -> {
            cloudBusy = false;
            if (!ok) {
                cloudStatus = msg;
                sound.playError();
                invalidate();
                return;
            }
            // Deduct sent items (remove basket indices in descending order)
            List<Integer> basketRemovals = new ArrayList<>();
            boolean hasNonCoinGift = false;
            for (CloudGiftClient.GiftDraft d : toSend) {
                if ("COINS".equals(d.giftType)) {
                    data.coins = Math.max(0.0, data.coins - d.amount);
                } else if ("SEEDS".equals(d.giftType)) {
                    hasNonCoinGift = true;
                    data.seeds[d.cropIndex] = Math.max(0, data.seeds[d.cropIndex] - (int) Math.round(d.amount));
                } else if ("COMPOST".equals(d.giftType)) {
                    hasNonCoinGift = true;
                    data.fertilizerCount = Math.max(0, data.fertilizerCount - (int) Math.round(d.amount));
                } else if ("CROP".equals(d.giftType) && d.basketIndex >= 0) {
                    hasNonCoinGift = true;
                    basketRemovals.add(d.basketIndex);
                }
            }
            java.util.Collections.sort(basketRemovals, java.util.Collections.reverseOrder());
            for (int bIdx : basketRemovals) {
                if (bIdx >= 0 && bIdx < data.basket.size()) {
                    data.basket.remove(bIdx);
                }
            }
            if (!data.basket.isEmpty()) {
                giftCropBasketIndex = Math.max(0, Math.min(data.basket.size() - 1, giftCropBasketIndex));
            } else {
                giftCropBasketIndex = 0;
            }
            giftBundle.clear();

            GardenPersistence.rebuildDynamicInv(data);
            syncDefaultActiveSlot();
            data.lastCloudSync = nowClock();
            persistence.save(data);
            cloudStatus = msg;
            if (hasNonCoinGift) {
                sound.playPlant();
            }
            spawnBurst(popX, popY, 0xff9ef06b, 14);
            invalidate();
        });
    }

    private void syncCloudSave(boolean playTone) {
        if (!cloudClient.isConfigured()) {
            cloudStatus = "Cloud URL not configured";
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
            cloudStatus = "Set MANUAL_CLOUD_URL in CloudGiftClient.java";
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
