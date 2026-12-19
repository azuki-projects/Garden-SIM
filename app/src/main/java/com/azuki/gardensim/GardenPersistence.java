package com.azuki.gardensim;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

public final class GardenPersistence {
    private static final String PREFS_NAME = "garden_sim_save_v3";
    private static final String ID_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom SECURE_RNG = new SecureRandom();
    private final SharedPreferences prefs;

    public GardenPersistence(Context context) {
        this.prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static final class CustomTrack {
        public final String fileName;
        public final String displayName;

        public CustomTrack(String fileName, String displayName) {
            this.fileName = fileName;
            this.displayName = displayName;
        }
    }

    public static final class GameData {
        public String cloudId = "";
        public String syncToken = "";
        public String displayName = "Gardener";
        public String lastCloudSync = "Not synced yet";

        public double coins = 140.0;
        public int xp = 0;
        public int level = 1;
        public int unlockedPlotPermits = 2; // Free starter buildable plots!
        public int selectedSeed = 0;
        public boolean hotbarLocked = false;
        public int basketTier = 0;
        public int fertilizerCount = 3;
        public boolean soundEnabled = true;
        public boolean vibrationEnabled = true;
        public boolean musicEnabled = true;
        public boolean musicAutoReplay = true;
        public float musicVolume = 0.75f;
        public float sfxVolume = 0.85f;
        public String customMusicName = "";
        public int selectedTrackIndex = 0;
        public final List<CustomTrack> customTracks = new ArrayList<>();
        public float mainUiScale = 1.0f;
        public float popupUiScale = 1.0f;
        public int weatherIndex = 0;
        public long weatherChangedAt = System.currentTimeMillis();
        public long nextEventSpawnAt = System.currentTimeMillis() + 15_000L;
        public int surgeCropIndex = 2;
        public long surgeChangedAt = System.currentTimeMillis();
        public int questIndex = 0;
        public float questProgress = 0f;
        public int questsCompleted = 0;
        public float totalKgHarvested = 0f;
        public double totalSoldCoins = 0.0;
        public long lastSavedAt = System.currentTimeMillis();

        public final int[] seeds = new int[GardenModels.CropType.values().length];
        public final int[] decorBag = new int[GardenModels.DecorType.values().length];
        public final int[] sprinklerBag = new int[GardenModels.SprinklerType.values().length];
        public final float[] bestWeightKg = new float[GardenModels.CropType.values().length];
        public final int[] harvestCounts = new int[GardenModels.CropType.values().length];

        public final List<GardenModels.PlotState> plots = new ArrayList<>();
        public final List<GardenModels.DecorProp> placedProps = new ArrayList<>();
        public final List<GardenModels.PlacedSprinkler> placedSprinklers = new ArrayList<>();
        public final List<GardenModels.ActiveEvent> activeEvents = new ArrayList<>();
        public final List<GardenModels.HarvestItem> basket = new ArrayList<>();
        public final List<GardenModels.InvSlot> dynamicInv = new ArrayList<>();

        public GameData() {
            // Starter 12 plots in a 4x3 grid
            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 4; c++) {
                    plots.add(new GardenModels.PlotState(c, r));
                }
            }
            // Starter seeds & decor
            seeds[0] = 6; // Carrot
            seeds[1] = 2; // Radish
            seeds[2] = 2; // Strawberry
            decorBag[1] = 1; // 1 Flower Bed ready to place

            // Starter scenic props safely outside Barn, Market, and 10x5 fixed plots
            placedProps.add(new GardenModels.DecorProp(GardenModels.DecorType.SUNFLOWER, -0.78f, -0.62f));
            placedProps.add(new GardenModels.DecorProp(GardenModels.DecorType.WATER_BARREL, 10.12f, -0.55f));
            placedProps.add(new GardenModels.DecorProp(GardenModels.DecorType.HAY_BALE, -0.80f, 4.30f));
            placedProps.add(new GardenModels.DecorProp(GardenModels.DecorType.FLOWER_PATCH, 10.20f, 5.15f));
            placedProps.add(new GardenModels.DecorProp(GardenModels.DecorType.PINE_TREE, -1.75f, -0.72f));

            rebuildDynamicInv(this);
        }
    }

    public static void enforceFixedPlotsAndSafeProps(GameData d) {
        // Keep only unique plots inside fixed 10x5 grid (max 50 plots)
        List<GardenModels.PlotState> clean = new ArrayList<>();
        boolean[][] occupied = new boolean[10][5];
        List<GardenModels.PlotState> overflow = new ArrayList<>();
        for (GardenModels.PlotState p : d.plots) {
            if (GardenModels.isValidFixedPlotCell(p.col, p.row) && !occupied[p.col][p.row]) {
                occupied[p.col][p.row] = true;
                clean.add(p);
            } else {
                overflow.add(p);
            }
        }
        // If legacy save had plots outside 0..9 x 0..4, relocate them into open fixed slots up to MAX_PLOTS
        for (GardenModels.PlotState p : overflow) {
            if (clean.size() >= GardenModels.MAX_PLOTS) break;
            boolean placed = false;
            for (int r = 0; r < 5 && !placed; r++) {
                for (int c = 0; c < 10 && !placed; c++) {
                    if (!occupied[c][r]) {
                        occupied[c][r] = true;
                        p.col = c;
                        p.row = r;
                        clean.add(p);
                        placed = true;
                    }
                }
            }
        }
        if (clean.size() > GardenModels.MAX_PLOTS) {
            clean = new ArrayList<>(clean.subList(0, GardenModels.MAX_PLOTS));
        }
        d.plots.clear();
        d.plots.addAll(clean);
        int maxAdditional = Math.max(0, GardenModels.MAX_PLOTS - d.plots.size());
        if (d.unlockedPlotPermits > maxAdditional) {
            d.unlockedPlotPermits = maxAdditional;
        }

        // Push any legacy placedProps out of the 10x5 plot rectangle ([-0.65..10.02] x [-0.65..5.02]) or Harvest Stand zone
        for (int i = 0; i < d.placedProps.size(); i++) {
            GardenModels.DecorProp prop = d.placedProps.get(i);
            if (prop.gridX > -0.65f && prop.gridX < 10.02f && prop.gridY > -0.65f && prop.gridY < 5.02f) {
                if (prop.gridX < 5.0f) {
                    prop.gridX = -0.82f;
                } else {
                    prop.gridX = 10.12f;
                }
            }
            if (prop.gridX >= 9.95f && prop.gridX <= 12.15f && prop.gridY >= 2.25f && prop.gridY <= 4.95f) {
                prop.gridY = 5.15f;
            }
        }
    }

    public static void rebuildDynamicInv(GameData d) {
        // Keep existing slot order for items still owned (>0), then append newly acquired items
        List<GardenModels.InvSlot> kept = new ArrayList<>();
        for (GardenModels.InvSlot slot : d.dynamicInv) {
            if (getCountForSlot(d, slot) > 0) {
                kept.add(slot);
            }
        }
        // Check all seeds
        for (int i = 0; i < d.seeds.length; i++) {
            if (d.seeds[i] > 0 && !containsSlot(kept, GardenModels.InvKind.SEED, i)) {
                kept.add(new GardenModels.InvSlot(GardenModels.InvKind.SEED, i));
            }
        }
        // Check compost
        if (d.fertilizerCount > 0 && !containsSlot(kept, GardenModels.InvKind.COMPOST, 0)) {
            kept.add(new GardenModels.InvSlot(GardenModels.InvKind.COMPOST, 0));
        }
        // Check sprinklers bag
        for (int i = 0; i < d.sprinklerBag.length; i++) {
            if (d.sprinklerBag[i] > 0 && !containsSlot(kept, GardenModels.InvKind.SPRINKLER, i)) {
                kept.add(new GardenModels.InvSlot(GardenModels.InvKind.SPRINKLER, i));
            }
        }
        // Check decor bag
        for (int i = 0; i < d.decorBag.length; i++) {
            if (d.decorBag[i] > 0 && !containsSlot(kept, GardenModels.InvKind.DECOR, i)) {
                kept.add(new GardenModels.InvSlot(GardenModels.InvKind.DECOR, i));
            }
        }
        d.dynamicInv.clear();
        d.dynamicInv.addAll(kept);
    }

    public static int getCountForSlot(GameData d, GardenModels.InvSlot slot) {
        if (slot.kind == GardenModels.InvKind.SEED) {
            return (slot.itemIndex >= 0 && slot.itemIndex < d.seeds.length) ? d.seeds[slot.itemIndex] : 0;
        }
        if (slot.kind == GardenModels.InvKind.COMPOST) {
            return d.fertilizerCount;
        }
        if (slot.kind == GardenModels.InvKind.DECOR) {
            return (slot.itemIndex >= 0 && slot.itemIndex < d.decorBag.length) ? d.decorBag[slot.itemIndex] : 0;
        }
        if (slot.kind == GardenModels.InvKind.SPRINKLER) {
            return (slot.itemIndex >= 0 && slot.itemIndex < d.sprinklerBag.length) ? d.sprinklerBag[slot.itemIndex] : 0;
        }
        return 0;
    }

    private static boolean containsSlot(List<GardenModels.InvSlot> list, GardenModels.InvKind kind, int idx) {
        for (GardenModels.InvSlot s : list) {
            if (s.matches(kind, idx)) return true;
        }
        return false;
    }

    public static void pruneExpired(GameData d, long nowMs) {
        for (int i = d.placedSprinklers.size() - 1; i >= 0; i--) {
            if (nowMs >= d.placedSprinklers.get(i).endsAtMs) {
                d.placedSprinklers.remove(i);
            }
        }
        for (int i = d.activeEvents.size() - 1; i >= 0; i--) {
            if (nowMs >= d.activeEvents.get(i).endsAtMs) {
                d.activeEvents.remove(i);
            }
        }
    }

    public static int applyOfflineGrowth(GameData d, long nowMs) {
        long elapsedMs = Math.max(0L, nowMs - d.lastSavedAt);
        if (elapsedMs > 0L) {
            int newlyRipe = 0;
            int cropLen = GardenModels.CropType.values().length;
            GardenModels.WeatherType weather = GardenModels.WeatherType.values()[d.weatherIndex];
            float evGrow = GardenModels.computeEventsGrowMultiplier(d.activeEvents, weather);
            boolean evAutoWater = GardenModels.hasAutoWaterEvent(d.activeEvents, weather);

            for (GardenModels.PlotState p : d.plots) {
                if (p.cropIndex >= 0 && p.cropIndex < cropLen && p.progress < 1f) {
                    boolean wasRipe = p.isRipe();
                    GardenModels.CropType ct = GardenModels.CropType.values()[p.cropIndex];
                    // Sum active sprinkler speed scaled by fraction of offline time each sprinkler remained active
                    float spSpeedBonus = 0f;
                    boolean spWatered = false;
                    for (GardenModels.PlacedSprinkler sp : d.placedSprinklers) {
                        if (sp.endsAtMs > d.lastSavedAt && sp.coversPlot(p.col, p.row)) {
                            long activeMs = Math.min(elapsedMs, sp.endsAtMs - d.lastSavedAt);
                            float frac = (float) activeMs / (float) elapsedMs;
                            spSpeedBonus += sp.type.speedBonus * frac;
                            spWatered = true;
                        }
                    }
                    if (evAutoWater || spWatered) {
                        p.watered = true;
                    }
                    float speed = evGrow * (1.0f + spSpeedBonus) * (p.watered ? 1.50f : 1.0f) * (p.fertilized ? 1.15f : 1.0f);
                    p.progress = Math.min(1f, p.progress + (elapsedMs * speed) / (float) ct.growMs);
                    if (!wasRipe && p.isRipe()) newlyRipe++;
                }
            }
            pruneExpired(d, nowMs);
            d.lastSavedAt = nowMs;
            return newlyRipe;
        }
        pruneExpired(d, nowMs);
        d.lastSavedAt = nowMs;
        return 0;
    }

    private static String generateCloudId() {
        StringBuilder sb = new StringBuilder("GDN-");
        for (int i = 0; i < 6; i++) {
            sb.append(ID_ALPHABET.charAt(SECURE_RNG.nextInt(ID_ALPHABET.length())));
        }
        return sb.toString();
    }

    private static String generateSyncToken() {
        byte[] bytes = new byte[16];
        SECURE_RNG.nextBytes(bytes);
        StringBuilder sb = new StringBuilder(32);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    public GameData load() {
        GameData d = new GameData();

        String storedId = prefs.getString("cloud_id", "");
        if (storedId.isEmpty()) {
            storedId = generateCloudId();
            prefs.edit().putString("cloud_id", storedId).apply();
        }
        d.cloudId = storedId;

        String storedToken = prefs.getString("sync_token", "");
        if (storedToken.isEmpty()) {
            storedToken = generateSyncToken();
            prefs.edit().putString("sync_token", storedToken).apply();
        }
        d.syncToken = storedToken;

        d.displayName = prefs.getString("display_name", "Gardener");
        d.lastCloudSync = prefs.getString("last_cloud_sync", "Not synced yet");

        d.coins = readDoublePref(prefs, "coins_d", prefs.getInt("coins", 140));
        d.xp = prefs.getInt("xp", 0);
        d.level = Math.max(1, prefs.getInt("level", 1));
        d.unlockedPlotPermits = prefs.getInt("plot_permits", 2);
        int cropLen = GardenModels.CropType.values().length;
        d.selectedSeed = Math.max(0, Math.min(cropLen - 1, prefs.getInt("selected_seed", 0)));
        d.hotbarLocked = prefs.getBoolean("hotbar_locked", false);
        d.basketTier = Math.max(0, Math.min(GardenModels.BasketTier.values().length - 1, prefs.getInt("basket_tier", 0)));
        d.fertilizerCount = prefs.getInt("fertilizer_count", 3);
        d.soundEnabled = prefs.getBoolean("sound_enabled", true);
        d.vibrationEnabled = prefs.getBoolean("vibration_enabled", true);
        d.musicEnabled = prefs.getBoolean("music_enabled", true);
        d.musicAutoReplay = prefs.getBoolean("music_auto_replay", true);
        d.musicVolume = Math.max(0f, Math.min(1f, prefs.getFloat("music_vol", 0.75f)));
        d.sfxVolume = Math.max(0f, Math.min(1f, prefs.getFloat("sfx_vol", 0.85f)));
        d.customMusicName = prefs.getString("custom_music_name", "");
        d.selectedTrackIndex = Math.max(0, prefs.getInt("selected_track_idx", 0));
        String tracksJson = prefs.getString("custom_tracks_json", "");
        if (!tracksJson.isEmpty()) {
            try {
                JSONArray arr = new JSONArray(tracksJson);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    String f = o.optString("f", "");
                    String n = o.optString("n", "Uploaded Song");
                    if (!f.isEmpty()) {
                        d.customTracks.add(new CustomTrack(f, n));
                    }
                }
            } catch (Exception ignored) {}
        }
        d.mainUiScale = Math.max(0.75f, Math.min(1.30f, prefs.getFloat("main_ui_scale", 1.0f)));
        d.popupUiScale = Math.max(0.75f, Math.min(1.30f, prefs.getFloat("popup_ui_scale", 1.0f)));
        d.weatherIndex = Math.max(0, Math.min(GardenModels.WeatherType.values().length - 1, prefs.getInt("weather_idx", 0)));
        d.weatherChangedAt = prefs.getLong("weather_ts", System.currentTimeMillis());
        d.nextEventSpawnAt = prefs.getLong("next_event_spawn_ts", System.currentTimeMillis() + 15_000L);
        d.surgeCropIndex = Math.max(0, Math.min(cropLen - 1, prefs.getInt("surge_crop", 2)));
        d.surgeChangedAt = prefs.getLong("surge_ts", System.currentTimeMillis());
        d.questIndex = Math.max(0, Math.min(GardenModels.QUEST_POOL.length - 1, prefs.getInt("quest_idx", 0)));
        d.questProgress = prefs.getFloat("quest_prog", 0f);
        d.questsCompleted = prefs.getInt("quests_done", 0);
        d.totalKgHarvested = prefs.getFloat("total_kg", 0f);
        d.totalSoldCoins = readDoublePref(prefs, "total_sold_d", prefs.getInt("total_sold", 0));
        d.lastSavedAt = prefs.getLong("last_saved", System.currentTimeMillis());

        for (int i = 0; i < cropLen; i++) {
            int def = (i == 0) ? 6 : ((i == 1 || i == 2) ? 2 : 0);
            d.seeds[i] = prefs.getInt("seed_" + i, def);
            d.bestWeightKg[i] = prefs.getFloat("best_kg_" + i, 0f);
            d.harvestCounts[i] = prefs.getInt("harvest_cnt_" + i, 0);
        }

        int decorLen = GardenModels.DecorType.values().length;
        for (int i = 0; i < decorLen; i++) {
            d.decorBag[i] = prefs.getInt("decor_bag_" + i, i == 1 ? 1 : 0);
        }
        int sprinklerLen = GardenModels.SprinklerType.values().length;
        for (int i = 0; i < sprinklerLen; i++) {
            d.sprinklerBag[i] = Math.max(0, prefs.getInt("sprinkler_bag_" + i, 0));
        }

        // Load plots JSON if present
        String plotsJson = prefs.getString("plots_json", "");
        if (!plotsJson.isEmpty()) {
            try {
                JSONArray arr = new JSONArray(plotsJson);
                d.plots.clear();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    GardenModels.PlotState ps = new GardenModels.PlotState(o.optInt("col", 0), o.optInt("row", 0));
                    int cIdx = o.optInt("c", -1);
                    ps.cropIndex = (cIdx >= 0 && cIdx < cropLen) ? cIdx : -1;
                    ps.progress = (float) Math.max(0.0, Math.min(1.0, o.optDouble("p", 0.0)));
                    ps.watered = o.optBoolean("w", false);
                    ps.fertilized = o.optBoolean("f", false);
                    ps.hasWeed = o.optBoolean("d", false);
                    ps.mutationsMask = ps.cropIndex >= 0 ? (o.optLong("m", 0L) & GardenModels.MUTATION_MASK_ALL) : 0L;
                    ps.locked = ps.cropIndex >= 0 && o.optBoolean("lk", false);
                    d.plots.add(ps);
                }
            } catch (Exception ignored) {}
        }

        // Load placed sprinklers JSON if present
        String sprinklersJson = prefs.getString("placed_sprinklers_json", "");
        d.placedSprinklers.clear();
        if (!sprinklersJson.isEmpty()) {
            try {
                JSONArray arr = new JSONArray(sprinklersJson);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    int tIdx = o.optInt("t", 0);
                    long endsAt = o.optLong("e", 0L);
                    if (tIdx >= 0 && tIdx < sprinklerLen && endsAt > 0L) {
                        d.placedSprinklers.add(new GardenModels.PlacedSprinkler(
                                GardenModels.SprinklerType.values()[tIdx],
                                (float) o.optDouble("x", 1.0),
                                (float) o.optDouble("y", 1.0),
                                endsAt
                        ));
                    }
                }
            } catch (Exception ignored) {}
        }

        // Load active events JSON if present
        String eventsJson = prefs.getString("active_events_json", "");
        d.activeEvents.clear();
        int eventLen = GardenModels.WorldEventType.values().length;
        if (!eventsJson.isEmpty()) {
            try {
                JSONArray arr = new JSONArray(eventsJson);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    int tIdx = o.optInt("t", 0);
                    long startedAt = o.optLong("s", System.currentTimeMillis());
                    long endsAt = o.optLong("e", 0L);
                    if (tIdx >= 0 && tIdx < eventLen && endsAt > System.currentTimeMillis()) {
                        GardenModels.ActiveEvent ev = new GardenModels.ActiveEvent(
                                GardenModels.WorldEventType.values()[tIdx], startedAt, endsAt);
                        ev.lastMutateAtMs = o.optLong("lm", startedAt);
                        d.activeEvents.add(ev);
                    }
                }
            } catch (Exception ignored) {}
        }

        // Load placed decor props JSON if present
        String propsJson = prefs.getString("props_json", "");
        if (!propsJson.isEmpty()) {
            try {
                JSONArray arr = new JSONArray(propsJson);
                d.placedProps.clear();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    int tIdx = o.optInt("t", 0);
                    if (tIdx >= 0 && tIdx < decorLen) {
                        d.placedProps.add(new GardenModels.DecorProp(
                                GardenModels.DecorType.values()[tIdx],
                                (float) o.optDouble("x", 0.0),
                                (float) o.optDouble("y", 0.0)
                        ));
                    }
                }
            } catch (Exception ignored) {}
        }

        // Load dynamic inventory order
        String invJson = prefs.getString("inv_order_json", "");
        if (!invJson.isEmpty()) {
            try {
                JSONArray arr = new JSONArray(invJson);
                d.dynamicInv.clear();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    int kIdx = o.optInt("k", 0);
                    int idx = o.optInt("i", 0);
                    if (kIdx >= 0 && kIdx < GardenModels.InvKind.values().length) {
                        d.dynamicInv.add(new GardenModels.InvSlot(GardenModels.InvKind.values()[kIdx], idx));
                    }
                }
            } catch (Exception ignored) {}
        }
        rebuildDynamicInv(d);

        // Load basket
        String basketRaw = prefs.getString("basket_items", "");
        d.basket.clear();
        if (!basketRaw.isEmpty()) {
            String[] entries = basketRaw.split(";");
            for (String entry : entries) {
                if (entry.isEmpty()) continue;
                String[] parts = entry.split(",");
                if (parts.length >= 3) {
                    try {
                        int typeIdx = Integer.parseInt(parts[0]);
                        float kg = Float.parseFloat(parts[1]);
                        int qualIdx = Integer.parseInt(parts[2]);
                        boolean fav = parts.length >= 4 && "1".equals(parts[3]);
                        long mutMask = parts.length >= 5 ? (Long.parseLong(parts[4]) & GardenModels.MUTATION_MASK_ALL) : 0L;
                        if (typeIdx >= 0 && typeIdx < cropLen && qualIdx >= 0 && qualIdx < GardenModels.QualityTier.values().length) {
                            d.basket.add(new GardenModels.HarvestItem(
                                    GardenModels.CropType.values()[typeIdx],
                                    kg,
                                    GardenModels.QualityTier.values()[qualIdx],
                                    fav,
                                    mutMask
                            ));
                        }
                    } catch (Exception ignored) {}
                }
            }
        }

        enforceFixedPlotsAndSafeProps(d);

        // Apply offline growth for time away
        applyOfflineGrowth(d, System.currentTimeMillis());
        return d;
    }

    private static double readDoublePref(SharedPreferences prefs, String key, double fallback) {
        String raw = prefs.getString(key, "");
        if (raw == null || raw.isEmpty()) return fallback;
        try {
            double v = Double.parseDouble(raw);
            return Double.isFinite(v) && v >= 0.0 ? v : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    private static double sanitizeCoinDouble(double v) {
        if (Double.isNaN(v) || v < 0.0) return 0.0;
        if (!Double.isFinite(v)) return 1e306;
        return Math.min(1e306, Math.floor(v));
    }

    public void save(GameData d) {
        long now = System.currentTimeMillis();
        d.lastSavedAt = now;
        d.coins = sanitizeCoinDouble(d.coins);
        d.totalSoldCoins = sanitizeCoinDouble(d.totalSoldCoins);
        SharedPreferences.Editor e = prefs.edit()
                .putString("cloud_id", d.cloudId)
                .putString("sync_token", d.syncToken)
                .putString("display_name", d.displayName)
                .putString("last_cloud_sync", d.lastCloudSync)
                .putString("coins_d", Double.toString(d.coins))
                .putInt("coins", (int) Math.min(Integer.MAX_VALUE, d.coins))
                .putInt("xp", d.xp)
                .putInt("level", d.level)
                .putInt("plot_permits", d.unlockedPlotPermits)
                .putInt("selected_seed", d.selectedSeed)
                .putBoolean("hotbar_locked", d.hotbarLocked)
                .putInt("basket_tier", d.basketTier)
                .putInt("fertilizer_count", d.fertilizerCount)
                .putBoolean("sound_enabled", d.soundEnabled)
                .putBoolean("vibration_enabled", d.vibrationEnabled)
                .putBoolean("music_enabled", d.musicEnabled)
                .putBoolean("music_auto_replay", d.musicAutoReplay)
                .putFloat("music_vol", d.musicVolume)
                .putFloat("sfx_vol", d.sfxVolume)
                .putString("custom_music_name", d.customMusicName)
                .putInt("selected_track_idx", d.selectedTrackIndex)
                .putFloat("main_ui_scale", d.mainUiScale)
                .putFloat("popup_ui_scale", d.popupUiScale)
                .putInt("weather_idx", d.weatherIndex)
                .putLong("weather_ts", d.weatherChangedAt)
                .putLong("next_event_spawn_ts", d.nextEventSpawnAt)
                .putInt("surge_crop", d.surgeCropIndex)
                .putLong("surge_ts", d.surgeChangedAt)
                .putInt("quest_idx", d.questIndex)
                .putFloat("quest_prog", d.questProgress)
                .putInt("quests_done", d.questsCompleted)
                .putFloat("total_kg", d.totalKgHarvested)
                .putString("total_sold_d", Double.toString(d.totalSoldCoins))
                .putInt("total_sold", (int) Math.min(Integer.MAX_VALUE, d.totalSoldCoins))
                .putLong("last_saved", now);

        for (int i = 0; i < d.seeds.length; i++) {
            e.putInt("seed_" + i, d.seeds[i]);
            e.putFloat("best_kg_" + i, d.bestWeightKg[i]);
            e.putInt("harvest_cnt_" + i, d.harvestCounts[i]);
        }
        for (int i = 0; i < d.decorBag.length; i++) {
            e.putInt("decor_bag_" + i, d.decorBag[i]);
        }
        for (int i = 0; i < d.sprinklerBag.length; i++) {
            e.putInt("sprinkler_bag_" + i, d.sprinklerBag[i]);
        }

        try {
            JSONArray plotsArr = new JSONArray();
            for (GardenModels.PlotState p : d.plots) {
                JSONObject o = new JSONObject();
                o.put("col", p.col);
                o.put("row", p.row);
                o.put("c", p.cropIndex);
                o.put("p", p.progress);
                o.put("w", p.watered);
                o.put("f", p.fertilized);
                o.put("d", p.hasWeed);
                o.put("m", p.mutationsMask);
                o.put("lk", p.locked);
                plotsArr.put(o);
            }
            e.putString("plots_json", plotsArr.toString());

            JSONArray spArr = new JSONArray();
            for (GardenModels.PlacedSprinkler sp : d.placedSprinklers) {
                JSONObject o = new JSONObject();
                o.put("t", sp.type.ordinal());
                o.put("x", sp.gridX);
                o.put("y", sp.gridY);
                o.put("e", sp.endsAtMs);
                spArr.put(o);
            }
            e.putString("placed_sprinklers_json", spArr.toString());

            JSONArray evArr = new JSONArray();
            for (GardenModels.ActiveEvent ev : d.activeEvents) {
                JSONObject o = new JSONObject();
                o.put("t", ev.type.ordinal());
                o.put("s", ev.startedAtMs);
                o.put("e", ev.endsAtMs);
                o.put("lm", ev.lastMutateAtMs);
                evArr.put(o);
            }
            e.putString("active_events_json", evArr.toString());

            JSONArray propsArr = new JSONArray();
            for (GardenModels.DecorProp prop : d.placedProps) {
                JSONObject o = new JSONObject();
                o.put("t", prop.type.ordinal());
                o.put("x", prop.gridX);
                o.put("y", prop.gridY);
                propsArr.put(o);
            }
            e.putString("props_json", propsArr.toString());

            JSONArray invArr = new JSONArray();
            for (GardenModels.InvSlot s : d.dynamicInv) {
                JSONObject o = new JSONObject();
                o.put("k", s.kind.ordinal());
                o.put("i", s.itemIndex);
                invArr.put(o);
            }
            e.putString("inv_order_json", invArr.toString());

            JSONArray tracksArr = new JSONArray();
            for (CustomTrack tr : d.customTracks) {
                JSONObject o = new JSONObject();
                o.put("f", tr.fileName);
                o.put("n", tr.displayName);
                tracksArr.put(o);
            }
            e.putString("custom_tracks_json", tracksArr.toString());
        } catch (Exception ignored) {}

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < d.basket.size(); i++) {
            GardenModels.HarvestItem item = d.basket.get(i);
            if (i > 0) sb.append(';');
            sb.append(item.type.ordinal()).append(',').append(item.weightKg).append(',').append(item.quality.ordinal())
                    .append(',').append(item.favorite ? '1' : '0')
                    .append(',').append(item.mutationsMask);
        }
        e.putString("basket_items", sb.toString());
        e.apply();
    }

    public static JSONObject toCloudFarmJson(GameData d) throws Exception {
        JSONObject state = new JSONObject();
        state.put("coins", d.coins);
        state.put("xp", d.xp);
        state.put("level", d.level);
        state.put("plotCount", d.plots.size());
        state.put("unlockedPlotPermits", d.unlockedPlotPermits);
        state.put("selectedSeed", d.selectedSeed);
        state.put("hotbarLocked", d.hotbarLocked);
        state.put("basketTier", d.basketTier);
        state.put("fertilizerCount", d.fertilizerCount);
        state.put("questIndex", d.questIndex);
        state.put("questProgress", d.questProgress);
        state.put("questsCompleted", d.questsCompleted);
        state.put("totalKgHarvested", d.totalKgHarvested);
        state.put("totalSoldCoins", d.totalSoldCoins);
        state.put("lastSavedAt", System.currentTimeMillis());

        JSONArray seedsArr = new JSONArray();
        JSONArray bestArr = new JSONArray();
        JSONArray cntArr = new JSONArray();
        for (int i = 0; i < d.seeds.length; i++) {
            seedsArr.put(d.seeds[i]);
            bestArr.put(d.bestWeightKg[i]);
            cntArr.put(d.harvestCounts[i]);
        }
        state.put("seeds", seedsArr);
        state.put("bestWeightKg", bestArr);
        state.put("harvestCounts", cntArr);

        JSONArray decorArr = new JSONArray();
        for (int v : d.decorBag) decorArr.put(v);
        state.put("decorBag", decorArr);

        JSONArray spBagArr = new JSONArray();
        for (int v : d.sprinklerBag) spBagArr.put(v);
        state.put("sprinklerBag", spBagArr);

        JSONArray plotsArr = new JSONArray();
        for (GardenModels.PlotState p : d.plots) {
            JSONObject po = new JSONObject();
            po.put("col", p.col);
            po.put("row", p.row);
            po.put("c", p.cropIndex);
            po.put("p", p.progress);
            po.put("w", p.watered);
            po.put("f", p.fertilized);
            po.put("d", p.hasWeed);
            po.put("m", p.mutationsMask);
            po.put("lk", p.locked);
            plotsArr.put(po);
        }
        state.put("plots", plotsArr);

        JSONArray placedSpArr = new JSONArray();
        for (GardenModels.PlacedSprinkler sp : d.placedSprinklers) {
            JSONObject so = new JSONObject();
            so.put("t", sp.type.ordinal());
            so.put("x", sp.gridX);
            so.put("y", sp.gridY);
            so.put("e", sp.endsAtMs);
            placedSpArr.put(so);
        }
        state.put("placedSprinklers", placedSpArr);

        JSONArray evArr = new JSONArray();
        for (GardenModels.ActiveEvent ev : d.activeEvents) {
            JSONObject eo = new JSONObject();
            eo.put("t", ev.type.ordinal());
            eo.put("s", ev.startedAtMs);
            eo.put("e", ev.endsAtMs);
            evArr.put(eo);
        }
        state.put("activeEvents", evArr);

        JSONArray propsArr = new JSONArray();
        for (GardenModels.DecorProp prop : d.placedProps) {
            JSONObject o = new JSONObject();
            o.put("t", prop.type.ordinal());
            o.put("x", prop.gridX);
            o.put("y", prop.gridY);
            propsArr.put(o);
        }
        state.put("placedProps", propsArr);

        JSONArray basketArr = new JSONArray();
        for (GardenModels.HarvestItem item : d.basket) {
            JSONObject bo = new JSONObject();
            bo.put("t", item.type.ordinal());
            bo.put("k", item.weightKg);
            bo.put("q", item.quality.ordinal());
            bo.put("fav", item.favorite);
            bo.put("m", item.mutationsMask);
            basketArr.put(bo);
        }
        state.put("basket", basketArr);
        return state;
    }

    public static void applyCloudFarmJson(GameData d, JSONObject state) {
        if (state == null) return;
        double cloudCoins = state.optDouble("coins", d.coins);
        d.coins = Double.isFinite(cloudCoins) ? sanitizeCoinDouble(cloudCoins) : d.coins;
        d.xp = Math.max(0, state.optInt("xp", d.xp));
        d.level = Math.max(1, state.optInt("level", d.level));
        d.unlockedPlotPermits = Math.max(0, state.optInt("unlockedPlotPermits", d.unlockedPlotPermits));
        int cropLen = GardenModels.CropType.values().length;
        int decorLen = GardenModels.DecorType.values().length;
        int sprinklerLen = GardenModels.SprinklerType.values().length;
        d.selectedSeed = Math.max(0, Math.min(cropLen - 1, state.optInt("selectedSeed", d.selectedSeed)));
        d.hotbarLocked = state.optBoolean("hotbarLocked", d.hotbarLocked);
        d.basketTier = Math.max(0, Math.min(GardenModels.BasketTier.values().length - 1, state.optInt("basketTier", d.basketTier)));
        d.fertilizerCount = Math.max(0, state.optInt("fertilizerCount", d.fertilizerCount));
        d.questIndex = Math.max(0, Math.min(GardenModels.QUEST_POOL.length - 1, state.optInt("questIndex", d.questIndex)));
        d.questProgress = (float) Math.max(0.0, state.optDouble("questProgress", d.questProgress));
        d.questsCompleted = Math.max(0, state.optInt("questsCompleted", d.questsCompleted));
        d.totalKgHarvested = (float) Math.max(0.0, state.optDouble("totalKgHarvested", d.totalKgHarvested));
        double cloudSold = state.optDouble("totalSoldCoins", d.totalSoldCoins);
        d.totalSoldCoins = Double.isFinite(cloudSold) ? sanitizeCoinDouble(cloudSold) : d.totalSoldCoins;
        d.lastSavedAt = state.optLong("lastSavedAt", System.currentTimeMillis());

        JSONArray seedsArr = state.optJSONArray("seeds");
        JSONArray bestArr = state.optJSONArray("bestWeightKg");
        JSONArray cntArr = state.optJSONArray("harvestCounts");
        for (int i = 0; i < cropLen; i++) {
            if (seedsArr != null && i < seedsArr.length()) d.seeds[i] = Math.max(0, seedsArr.optInt(i, d.seeds[i]));
            if (bestArr != null && i < bestArr.length()) d.bestWeightKg[i] = (float) Math.max(0.0, bestArr.optDouble(i, d.bestWeightKg[i]));
            if (cntArr != null && i < cntArr.length()) d.harvestCounts[i] = Math.max(0, cntArr.optInt(i, d.harvestCounts[i]));
        }

        JSONArray decorArr = state.optJSONArray("decorBag");
        for (int i = 0; i < decorLen; i++) {
            if (decorArr != null && i < decorArr.length()) d.decorBag[i] = Math.max(0, decorArr.optInt(i, d.decorBag[i]));
        }

        JSONArray spBagArr = state.optJSONArray("sprinklerBag");
        for (int i = 0; i < sprinklerLen; i++) {
            if (spBagArr != null && i < spBagArr.length()) d.sprinklerBag[i] = Math.max(0, spBagArr.optInt(i, d.sprinklerBag[i]));
        }

        JSONArray plotsArr = state.optJSONArray("plots");
        if (plotsArr != null && plotsArr.length() > 0) {
            d.plots.clear();
            for (int i = 0; i < plotsArr.length(); i++) {
                JSONObject po = plotsArr.optJSONObject(i);
                if (po == null) continue;
                int col = po.has("col") ? po.optInt("col", i % 4) : (i % 6);
                int row = po.has("row") ? po.optInt("row", i / 4) : (i / 6);
                GardenModels.PlotState p = new GardenModels.PlotState(col, row);
                int cIdx = po.optInt("c", -1);
                p.cropIndex = (cIdx >= 0 && cIdx < cropLen) ? cIdx : -1;
                p.progress = (float) Math.max(0.0, Math.min(1.0, po.optDouble("p", 0.0)));
                p.watered = po.optBoolean("w", false);
                p.fertilized = po.optBoolean("f", false);
                p.hasWeed = po.optBoolean("d", false);
                p.mutationsMask = p.cropIndex >= 0 ? (po.optLong("m", 0L) & GardenModels.MUTATION_MASK_ALL) : 0L;
                p.locked = p.cropIndex >= 0 && po.optBoolean("lk", false);
                d.plots.add(p);
            }
        }

        JSONArray placedSpArr = state.optJSONArray("placedSprinklers");
        if (placedSpArr != null) {
            d.placedSprinklers.clear();
            for (int i = 0; i < placedSpArr.length(); i++) {
                JSONObject so = placedSpArr.optJSONObject(i);
                if (so == null) continue;
                int tIdx = so.optInt("t", 0);
                long endsAt = so.optLong("e", 0L);
                if (tIdx >= 0 && tIdx < sprinklerLen && endsAt > 0L) {
                    d.placedSprinklers.add(new GardenModels.PlacedSprinkler(
                            GardenModels.SprinklerType.values()[tIdx],
                            (float) so.optDouble("x", 1.0),
                            (float) so.optDouble("y", 1.0),
                            endsAt
                    ));
                }
            }
        }

        JSONArray evArr = state.optJSONArray("activeEvents");
        int evLen = GardenModels.WorldEventType.values().length;
        if (evArr != null) {
            d.activeEvents.clear();
            for (int i = 0; i < evArr.length(); i++) {
                JSONObject eo = evArr.optJSONObject(i);
                if (eo == null) continue;
                int tIdx = eo.optInt("t", 0);
                long sAt = eo.optLong("s", System.currentTimeMillis());
                long eAt = eo.optLong("e", 0L);
                if (tIdx >= 0 && tIdx < evLen && eAt > System.currentTimeMillis()) {
                    d.activeEvents.add(new GardenModels.ActiveEvent(
                            GardenModels.WorldEventType.values()[tIdx], sAt, eAt));
                }
            }
        }

        JSONArray propsArr = state.optJSONArray("placedProps");
        if (propsArr != null) {
            d.placedProps.clear();
            for (int i = 0; i < propsArr.length(); i++) {
                JSONObject o = propsArr.optJSONObject(i);
                if (o == null) continue;
                int tIdx = o.optInt("t", 0);
                if (tIdx >= 0 && tIdx < decorLen) {
                    d.placedProps.add(new GardenModels.DecorProp(
                            GardenModels.DecorType.values()[tIdx],
                            (float) o.optDouble("x", 0.0),
                            (float) o.optDouble("y", 0.0)
                    ));
                }
            }
        }

        JSONArray basketArr = state.optJSONArray("basket");
        if (basketArr != null) {
            d.basket.clear();
            for (int i = 0; i < basketArr.length(); i++) {
                JSONObject bo = basketArr.optJSONObject(i);
                if (bo != null) {
                    int tIdx = bo.optInt("t", -1);
                    float kg = (float) Math.max(0.1, bo.optDouble("k", 0.5));
                    int qIdx = bo.optInt("q", 1);
                    if (tIdx >= 0 && tIdx < cropLen && qIdx >= 0 && qIdx < GardenModels.QualityTier.values().length) {
                        d.basket.add(new GardenModels.HarvestItem(
                                GardenModels.CropType.values()[tIdx],
                                kg,
                                GardenModels.QualityTier.values()[qIdx],
                                bo.optBoolean("fav", false),
                                bo.optLong("m", 0L)
                        ));
                    }
                }
            }
        }
        enforceFixedPlotsAndSafeProps(d);
        rebuildDynamicInv(d);
        applyOfflineGrowth(d, System.currentTimeMillis());
    }
}
