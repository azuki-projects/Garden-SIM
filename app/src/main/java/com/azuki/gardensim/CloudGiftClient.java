package com.azuki.gardensim;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class CloudGiftClient {

    /**
     * Garden Sim Node.js cloud server URL configured directly in code.
     */
    public static final String MANUAL_CLOUD_URL = "https://garden-sim.onrender.com";

    public static final class UpdateInfo {
        public final boolean outdated;
        public final int latestVersionCode;
        public final String latestVersionName;
        public final String message;
        public final String downloadUrl;

        public UpdateInfo(boolean outdated, int latestVersionCode, String latestVersionName,
                          String message, String downloadUrl) {
            this.outdated = outdated;
            this.latestVersionCode = latestVersionCode;
            this.latestVersionName = latestVersionName;
            this.message = message;
            this.downloadUrl = downloadUrl;
        }
    }

    public static final class GiftDraft {
        public final String giftType;
        public final int cropIndex;
        public final double amount;
        public final float weightKg;
        public final String quality;
        public final int basketIndex;
        public final long mutationsMask;

        public GiftDraft(String giftType, int cropIndex, double amount, float weightKg, String quality, int basketIndex) {
            this(giftType, cropIndex, amount, weightKg, quality, basketIndex, 0L);
        }

        public GiftDraft(String giftType, int cropIndex, double amount, float weightKg, String quality,
                         int basketIndex, long mutationsMask) {
            this.giftType = giftType;
            this.cropIndex = cropIndex;
            this.amount = amount;
            this.weightKg = weightKg;
            this.quality = quality;
            this.basketIndex = basketIndex;
            this.mutationsMask = mutationsMask & GardenModels.MUTATION_MASK_ALL;
        }
    }

    public static final class InboxGift {
        public final String giftId;
        public final String senderCloudId;
        public final String senderDisplayName;
        public final String giftType;
        public final int cropIndex;
        public final double amount;
        public final float weightKg;
        public final String quality;
        public final long mutationsMask;
        public final String message;

        public InboxGift(String giftId, String senderCloudId, String senderDisplayName,
                         String giftType, int cropIndex, double amount, float weightKg,
                         String quality, String message) {
            this(giftId, senderCloudId, senderDisplayName, giftType, cropIndex, amount, weightKg, quality, 0L, message);
        }

        public InboxGift(String giftId, String senderCloudId, String senderDisplayName,
                         String giftType, int cropIndex, double amount, float weightKg,
                         String quality, long mutationsMask, String message) {
            this.giftId = giftId;
            this.senderCloudId = senderCloudId;
            this.senderDisplayName = senderDisplayName;
            this.giftType = giftType;
            this.cropIndex = cropIndex;
            this.amount = amount;
            this.weightKg = weightKg;
            this.quality = quality;
            this.mutationsMask = mutationsMask & GardenModels.MUTATION_MASK_ALL;
            this.message = message;
        }
    }

    public static final class LeaderboardEntry {
        public final int rank;
        public final String cloudId;
        public final String displayName;
        public final int level;
        public final double coins;
        public final float totalKg;
        public final int plotCount;

        public LeaderboardEntry(int rank, String cloudId, String displayName,
                                int level, double coins, float totalKg, int plotCount) {
            this.rank = rank;
            this.cloudId = cloudId;
            this.displayName = displayName;
            this.level = level;
            this.coins = coins;
            this.totalKg = totalKg;
            this.plotCount = plotCount;
        }
    }

    public static final class FriendEntry {
        public final String cloudId;
        public final String displayName;
        public final int level;
        public final float totalKg;

        public FriendEntry(String cloudId, String displayName, int level, float totalKg) {
            this.cloudId = cloudId;
            this.displayName = displayName;
            this.level = level;
            this.totalKg = totalKg;
        }
    }

    public static final class FriendRequestEntry {
        public final String cloudId;
        public final String displayName;
        public final int level;

        public FriendRequestEntry(String cloudId, String displayName, int level) {
            this.cloudId = cloudId;
            this.displayName = displayName;
            this.level = level;
        }
    }

    public static final class DiscoverPlayerEntry {
        public final String cloudId;
        public final String displayName;
        public final int level;
        public final float totalKg;
        public final String relation; // NONE, FRIEND, INCOMING, OUTGOING

        public DiscoverPlayerEntry(String cloudId, String displayName, int level, float totalKg, String relation) {
            this.cloudId = cloudId;
            this.displayName = displayName;
            this.level = level;
            this.totalKg = totalKg;
            this.relation = relation;
        }
    }

    public static final class ChatMessage {
        public final String id;
        public final String senderCloudId;
        public final String senderDisplayName;
        public final int senderLevel;
        public final String message;
        public final long createdAtMs;

        public ChatMessage(String id, String senderCloudId, String senderDisplayName,
                           int senderLevel, String message, long createdAtMs) {
            this.id = id;
            this.senderCloudId = senderCloudId;
            this.senderDisplayName = senderDisplayName;
            this.senderLevel = senderLevel;
            this.message = message;
            this.createdAtMs = createdAtMs;
        }
    }

    public static final class FriendsBundle {
        public final List<FriendEntry> friends;
        public final List<FriendRequestEntry> incoming;
        public final List<FriendRequestEntry> outgoing;

        public FriendsBundle(List<FriendEntry> friends, List<FriendRequestEntry> incoming, List<FriendRequestEntry> outgoing) {
            this.friends = friends;
            this.incoming = incoming;
            this.outgoing = outgoing;
        }
    }

    public interface ResultCallback {
        void onComplete(boolean ok, String message);
    }

    public interface InboxCallback {
        void onComplete(boolean ok, List<InboxGift> gifts, String message);
    }

    public interface ClaimCallback {
        void onComplete(boolean ok, InboxGift gift, String message);
    }

    public interface LookupCallback {
        void onComplete(boolean ok, boolean exists, String displayName, int level, String message);
    }

    public interface LeaderboardCallback {
        void onComplete(boolean ok, List<LeaderboardEntry> entries, String message);
    }

    public interface FriendsCallback {
        void onComplete(boolean ok, FriendsBundle bundle, String message);
    }

    public interface DiscoverCallback {
        void onComplete(boolean ok, List<DiscoverPlayerEntry> players, String message);
    }

    public interface ChatCallback {
        void onComplete(boolean ok, List<ChatMessage> messages, long retryAfterMs, String message);
    }

    public interface UpdateCallback {
        void onComplete(boolean ok, UpdateInfo info, String message);
    }

    public interface AutoOutdatedListener {
        void onOutdatedDetected(UpdateInfo info);
    }

    public static final class AdminBroadcast {
        public final String id;
        public final String senderName;
        public final String message;
        public final long expiresAtMs;

        public AdminBroadcast(String id, String senderName, String message, long expiresAtMs) {
            this.id = id;
            this.senderName = senderName;
            this.message = message;
            this.expiresAtMs = expiresAtMs;
        }
    }

    public static final class ServerAbuseEvent {
        public final String id;
        public final int eventIndex;
        public final long startedAtMs;
        public final long endsAtMs;

        public ServerAbuseEvent(String id, int eventIndex, long startedAtMs, long endsAtMs) {
            this.id = id;
            this.eventIndex = eventIndex;
            this.startedAtMs = startedAtMs;
            this.endsAtMs = endsAtMs;
        }
    }

    public static final class LiveStateInfo {
        public final AdminBroadcast adminBroadcast;
        public final List<ServerAbuseEvent> abuseEvents;
        public final int endAllSeq;
        public final long serverNowMs;

        public LiveStateInfo(AdminBroadcast adminBroadcast, List<ServerAbuseEvent> abuseEvents,
                             int endAllSeq, long serverNowMs) {
            this.adminBroadcast = adminBroadcast;
            this.abuseEvents = abuseEvents;
            this.endAllSeq = endAllSeq;
            this.serverNowMs = serverNowMs;
        }
    }

    public interface LiveStateCallback {
        void onComplete(boolean ok, LiveStateInfo info);
    }

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile AutoOutdatedListener autoOutdatedListener;

    public void setAutoOutdatedListener(AutoOutdatedListener listener) {
        this.autoOutdatedListener = listener;
    }

    private String getBaseUrl() {
        String raw = MANUAL_CLOUD_URL;
        if (raw == null) return "";
        raw = raw.trim();
        while (raw.endsWith("/")) {
            raw = raw.substring(0, raw.length() - 1);
        }
        return raw;
    }

    public boolean isConfigured() {
        return !getBaseUrl().isEmpty();
    }

    public void shutdown() {
        executor.shutdownNow();
    }

    public void checkAppUpdate(UpdateCallback cb) {
        executor.execute(() -> {
            try {
                String path = "/api/version?versionCode=" + BuildConfig.VERSION_CODE
                        + "&versionName=" + java.net.URLEncoder.encode(BuildConfig.VERSION_NAME, "UTF-8");
                JSONObject res = requestJson("GET", path, null, null);
                UpdateInfo info = parseUpdateInfo(res);
                post(() -> cb.onComplete(true, info, info.message));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, null, formatError(e)));
            }
        });
    }

    private static Integer compareVersionNames(String a, String b) {
        if (a == null || b == null) return null;
        String ca = a.trim().replaceFirst("^[vV]", "");
        String cb = b.trim().replaceFirst("^[vV]", "");
        if (!ca.matches("\\d+(?:\\.\\d+){0,3}") || !cb.matches("\\d+(?:\\.\\d+){0,3}")) {
            return null;
        }
        String[] pa = ca.split("\\.");
        String[] pb = cb.split("\\.");
        int len = Math.max(pa.length, pb.length);
        for (int i = 0; i < len; i++) {
            int va = i < pa.length ? Integer.parseInt(pa[i]) : 0;
            int vb = i < pb.length ? Integer.parseInt(pb[i]) : 0;
            if (va < vb) return -1;
            if (va > vb) return 1;
        }
        return 0;
    }

    private UpdateInfo parseUpdateInfo(JSONObject res) {
        boolean outdated = res.optBoolean("outdated", false);
        int latestCode = res.optInt("latestVersionCode", BuildConfig.VERSION_CODE);
        String latestName = res.optString("latestVersionName", BuildConfig.VERSION_NAME);
        if (outdated) {
            Integer nameCmp = compareVersionNames(BuildConfig.VERSION_NAME, latestName);
            if (nameCmp != null) {
                if (nameCmp >= 0) {
                    outdated = false;
                }
            } else if (BuildConfig.VERSION_CODE >= latestCode) {
                outdated = false;
            }
        }
        String msg = res.optString("message",
                outdated ? "Your game version is outdated. Please update it." : "You are up to date!");
        if (!outdated) {
            msg = "You are up to date (v" + BuildConfig.VERSION_NAME + ").";
        }
        String dl = res.optString("downloadUrl", getBaseUrl() + "/app/game.apk").trim();
        if (dl.startsWith("/")) {
            dl = getBaseUrl() + dl;
        } else if (!dl.startsWith("https://") && !dl.startsWith("http://")) {
            dl = getBaseUrl() + "/app/game.apk";
        }
        return new UpdateInfo(outdated, latestCode, latestName, msg, dl);
    }

    public void syncSave(GardenPersistence.GameData data, ResultCallback cb) {
        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("cloudId", data.cloudId);
                body.put("displayName", data.displayName);
                body.put("farmState", GardenPersistence.toCloudFarmJson(data));

                JSONObject res = requestJson("POST", "/api/players/sync", body, data.syncToken);
                boolean created = res.optBoolean("created", false);
                String msg = created ? "Cloud profile created & saved!" : "Saved to MongoDB!";
                post(() -> cb.onComplete(true, msg));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, formatError(e)));
            }
        });
    }

    public void loadSave(GardenPersistence.GameData data, ResultCallback cb) {
        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("cloudId", data.cloudId);
                JSONObject res = requestJson("POST", "/api/players/load", body, data.syncToken);
                JSONObject farmState = res.optJSONObject("farmState");
                String loadedName = res.optString("displayName", data.displayName);
                post(() -> {
                    if (farmState != null) {
                        data.displayName = loadedName;
                        GardenPersistence.applyCloudFarmJson(data, farmState);
                        cb.onComplete(true, "Farm restored from MongoDB!");
                    } else {
                        cb.onComplete(false, "No cloud save found yet");
                    }
                });
            } catch (Exception e) {
                post(() -> cb.onComplete(false, formatError(e)));
            }
        });
    }

    public void lookupRecipient(String targetCloudId, LookupCallback cb) {
        executor.execute(() -> {
            try {
                JSONObject res = requestJson("GET", "/api/players/lookup/" + targetCloudId.trim().toUpperCase(), null, null);
                boolean exists = res.optBoolean("exists", false);
                String name = res.optString("displayName", "Offline Gardener");
                int level = res.optInt("level", 1);
                post(() -> cb.onComplete(true, exists, name, level, exists ? "Player found" : "Offline ID ready"));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, false, "", 1, formatError(e)));
            }
        });
    }

    public void fetchLeaderboard(LeaderboardCallback cb) {
        fetchLeaderboard("level", cb);
    }

    public void fetchLeaderboard(String sortMode, LeaderboardCallback cb) {
        String safeSort = ("coins".equalsIgnoreCase(sortMode) || "kg".equalsIgnoreCase(sortMode))
                ? sortMode.toLowerCase(java.util.Locale.US) : "level";
        executor.execute(() -> {
            try {
                JSONObject res = requestJson("GET", "/api/leaderboard?sort=" + safeSort + "&limit=20", null, null);
                JSONArray arr = res.optJSONArray("entries");
                List<LeaderboardEntry> list = new ArrayList<>();
                if (arr != null) {
                    for (int i = 0; i < arr.length() && i < 20; i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        list.add(new LeaderboardEntry(
                                o.optInt("rank", i + 1),
                                o.optString("cloudId", ""),
                                o.optString("displayName", "Gardener"),
                                o.optInt("level", 1),
                                Math.max(0.0, o.optDouble("coins", 0.0)),
                                (float) o.optDouble("totalKg", 0.0),
                                o.optInt("plotCount", 12)
                        ));
                    }
                }
                post(() -> cb.onComplete(true, list, list.isEmpty() ? "No cloud gardeners yet" : "Top 20 updated"));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, new ArrayList<>(), formatError(e)));
            }
        });
    }

    public void fetchInbox(GardenPersistence.GameData data, InboxCallback cb) {
        executor.execute(() -> {
            try {
                JSONObject res = requestJson("GET", "/api/gifts/inbox/" + data.cloudId, null, data.syncToken);
                JSONArray arr = res.optJSONArray("gifts");
                List<InboxGift> list = new ArrayList<>();
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject g = arr.optJSONObject(i);
                        if (g == null) continue;
                        list.add(new InboxGift(
                                g.optString("giftId", ""),
                                g.optString("senderCloudId", ""),
                                g.optString("senderDisplayName", "Gardener"),
                                g.optString("giftType", "COINS"),
                                g.optInt("cropIndex", 0),
                                Math.max(1.0, g.optDouble("amount", 1.0)),
                                (float) g.optDouble("weightKg", 0.5),
                                g.optString("quality", "NORMAL"),
                                g.optLong("mutationsMask", 0L),
                                g.optString("message", "")
                        ));
                    }
                }
                post(() -> cb.onComplete(true, list, list.isEmpty() ? "Inbox is empty" : list.size() + " gift(s) waiting!"));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, new ArrayList<>(), formatError(e)));
            }
        });
    }

    public void sendGift(GardenPersistence.GameData data, String recipientCloudId, String giftType,
                         int cropIndex, double amount, float weightKg, String quality, String message,
                         ResultCallback cb) {
        List<GiftDraft> one = new ArrayList<>();
        one.add(new GiftDraft(giftType, cropIndex, amount, weightKg, quality, -1));
        sendGifts(data, recipientCloudId, one, message, cb);
    }

    public void sendGifts(GardenPersistence.GameData data, String recipientCloudId,
                          List<GiftDraft> items, String message, ResultCallback cb) {
        executor.execute(() -> {
            try {
                // Ensure sender profile exists in MongoDB before sending
                JSONObject syncBody = new JSONObject();
                syncBody.put("cloudId", data.cloudId);
                syncBody.put("displayName", data.displayName);
                syncBody.put("farmState", GardenPersistence.toCloudFarmJson(data));
                requestJson("POST", "/api/players/sync", syncBody, data.syncToken);

                JSONObject body = new JSONObject();
                body.put("senderCloudId", data.cloudId);
                body.put("senderDisplayName", data.displayName);
                body.put("recipientCloudId", recipientCloudId.trim().toUpperCase());
                body.put("message", message);

                JSONArray itemsArr = new JSONArray();
                for (GiftDraft d : items) {
                    JSONObject itemObj = new JSONObject();
                    itemObj.put("giftType", d.giftType);
                    itemObj.put("cropIndex", d.cropIndex);
                    itemObj.put("amount", d.amount);
                    itemObj.put("weightKg", d.weightKg);
                    itemObj.put("quality", d.quality);
                    itemObj.put("mutationsMask", d.mutationsMask);
                    itemsArr.put(itemObj);
                }
                body.put("items", itemsArr);

                requestJson("POST", "/api/gifts/send", body, data.syncToken);
                String okMsg = items.size() > 1
                        ? (items.size() + " gifts delivered to " + recipientCloudId.trim().toUpperCase() + "!")
                        : ("Gift delivered to " + recipientCloudId.trim().toUpperCase() + "!");
                post(() -> cb.onComplete(true, okMsg));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, formatError(e)));
            }
        });
    }

    public void claimGift(GardenPersistence.GameData data, String giftId, ClaimCallback cb) {
        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("cloudId", data.cloudId);
                body.put("giftId", giftId);
                JSONObject res = requestJson("POST", "/api/gifts/claim", body, data.syncToken);
                JSONObject g = res.optJSONObject("gift");
                if (g == null) {
                    post(() -> cb.onComplete(false, null, "Gift not found"));
                    return;
                }
                InboxGift claimed = new InboxGift(
                        g.optString("giftId", giftId),
                        g.optString("senderCloudId", ""),
                        g.optString("senderDisplayName", "Gardener"),
                        g.optString("giftType", "COINS"),
                        g.optInt("cropIndex", 0),
                        Math.max(1.0, g.optDouble("amount", 1.0)),
                        (float) g.optDouble("weightKg", 0.5),
                        g.optString("quality", "NORMAL"),
                        g.optLong("mutationsMask", 0L),
                        g.optString("message", "")
                );
                post(() -> cb.onComplete(true, claimed, "Gift claimed!"));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, null, formatError(e)));
            }
        });
    }

    private void ensureProfileSynced(GardenPersistence.GameData data) throws Exception {
        JSONObject syncBody = new JSONObject();
        syncBody.put("cloudId", data.cloudId);
        syncBody.put("displayName", data.displayName);
        syncBody.put("farmState", GardenPersistence.toCloudFarmJson(data));
        requestJson("POST", "/api/players/sync", syncBody, data.syncToken);
    }

    public void fetchFriends(GardenPersistence.GameData data, FriendsCallback cb) {
        executor.execute(() -> {
            try {
                ensureProfileSynced(data);
                JSONObject res = requestJson("GET", "/api/friends/list/" + data.cloudId, null, data.syncToken);
                List<FriendEntry> friends = new ArrayList<>();
                JSONArray fArr = res.optJSONArray("friends");
                if (fArr != null) {
                    for (int i = 0; i < fArr.length(); i++) {
                        JSONObject o = fArr.optJSONObject(i);
                        if (o == null) continue;
                        friends.add(new FriendEntry(
                                o.optString("cloudId", ""),
                                o.optString("displayName", "Gardener"),
                                o.optInt("level", 1),
                                (float) o.optDouble("totalKg", 0.0)
                        ));
                    }
                }
                List<FriendRequestEntry> incoming = parseReqArray(res.optJSONArray("incoming"));
                List<FriendRequestEntry> outgoing = parseReqArray(res.optJSONArray("outgoing"));
                FriendsBundle bundle = new FriendsBundle(friends, incoming, outgoing);
                String msg = friends.size() + " friend(s), " + incoming.size() + " request(s)";
                post(() -> cb.onComplete(true, bundle, msg));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, new FriendsBundle(new ArrayList<>(), new ArrayList<>(), new ArrayList<>()), formatError(e)));
            }
        });
    }

    private List<FriendRequestEntry> parseReqArray(JSONArray arr) {
        List<FriendRequestEntry> list = new ArrayList<>();
        if (arr == null) return list;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            list.add(new FriendRequestEntry(
                    o.optString("cloudId", ""),
                    o.optString("displayName", "Gardener"),
                    o.optInt("level", 1)
            ));
        }
        return list;
    }

    public void discoverPlayers(GardenPersistence.GameData data, String query, DiscoverCallback cb) {
        executor.execute(() -> {
            try {
                ensureProfileSynced(data);
                String q = query == null ? "" : query.trim();
                String path = "/api/friends/discover/" + data.cloudId;
                if (!q.isEmpty()) {
                    path += "?q=" + java.net.URLEncoder.encode(q, "UTF-8");
                }
                JSONObject res = requestJson("GET", path, null, data.syncToken);
                List<DiscoverPlayerEntry> list = new ArrayList<>();
                JSONArray arr = res.optJSONArray("players");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        list.add(new DiscoverPlayerEntry(
                                o.optString("cloudId", ""),
                                o.optString("displayName", "Gardener"),
                                o.optInt("level", 1),
                                (float) o.optDouble("totalKg", 0.0),
                                o.optString("relation", "NONE")
                        ));
                    }
                }
                post(() -> cb.onComplete(true, list, list.isEmpty() ? "No other players found" : list.size() + " gardener(s) found"));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, new ArrayList<>(), formatError(e)));
            }
        });
    }

    public void sendFriendRequest(GardenPersistence.GameData data, String targetCloudId, ResultCallback cb) {
        executor.execute(() -> {
            try {
                ensureProfileSynced(data);
                JSONObject body = new JSONObject();
                body.put("cloudId", data.cloudId);
                body.put("targetCloudId", targetCloudId.trim().toUpperCase());
                JSONObject res = requestJson("POST", "/api/friends/request", body, data.syncToken);
                String msg = res.optString("message", "Friend request sent!");
                post(() -> cb.onComplete(true, msg));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, formatError(e)));
            }
        });
    }

    public void respondFriendRequest(GardenPersistence.GameData data, String targetCloudId, String action, ResultCallback cb) {
        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("cloudId", data.cloudId);
                body.put("targetCloudId", targetCloudId.trim().toUpperCase());
                body.put("action", action);
                JSONObject res = requestJson("POST", "/api/friends/respond", body, data.syncToken);
                String msg = res.optString("message", "Updated!");
                post(() -> cb.onComplete(true, msg));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, formatError(e)));
            }
        });
    }

    public void removeFriend(GardenPersistence.GameData data, String targetCloudId, ResultCallback cb) {
        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("cloudId", data.cloudId);
                body.put("targetCloudId", targetCloudId.trim().toUpperCase());
                JSONObject res = requestJson("POST", "/api/friends/remove", body, data.syncToken);
                String msg = res.optString("message", "Friend removed");
                post(() -> cb.onComplete(true, msg));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, formatError(e)));
            }
        });
    }

    private List<ChatMessage> parseChatArray(JSONArray arr) {
        List<ChatMessage> list = new ArrayList<>();
        if (arr == null) return list;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            list.add(new ChatMessage(
                    o.optString("id", ""),
                    o.optString("senderCloudId", ""),
                    o.optString("senderDisplayName", "Gardener"),
                    o.optInt("senderLevel", 1),
                    o.optString("message", ""),
                    o.optLong("createdAtMs", System.currentTimeMillis())
            ));
        }
        return list;
    }

    public void fetchGlobalChat(ChatCallback cb) {
        executor.execute(() -> {
            try {
                JSONObject res = requestJson("GET", "/api/chat?limit=40", null, null);
                List<ChatMessage> list = parseChatArray(res.optJSONArray("messages"));
                String msg = list.isEmpty() ? "No chat messages yet - say hi!" : ("Live chat (" + list.size() + " msgs)");
                post(() -> cb.onComplete(true, list, 0L, msg));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, new ArrayList<>(), 0L, formatError(e)));
            }
        });
    }

    public void sendGlobalChat(GardenPersistence.GameData data, String text, ChatCallback cb) {
        executor.execute(() -> {
            try {
                if ("Not synced yet".equals(data.lastCloudSync)) {
                    ensureProfileSynced(data);
                }
                JSONObject body = new JSONObject();
                body.put("cloudId", data.cloudId);
                body.put("message", text);

                JSONObject res;
                try {
                    res = requestJson("POST", "/api/chat", body, data.syncToken);
                } catch (ServerApiException apiEx) {
                    if (apiEx.statusCode == 404) {
                        ensureProfileSynced(data);
                        res = requestJson("POST", "/api/chat", body, data.syncToken);
                    } else {
                        throw apiEx;
                    }
                }
                List<ChatMessage> list = parseChatArray(res.optJSONArray("messages"));
                long cdMs = res.optLong("cooldownMs", 5000L);
                post(() -> cb.onComplete(true, list, cdMs, "Message sent!"));
            } catch (ServerApiException apiEx) {
                long retryMs = apiEx.payload != null ? apiEx.payload.optLong("retryAfterMs", 0L) : 0L;
                post(() -> cb.onComplete(false, null, retryMs, apiEx.getMessage()));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, null, 0L, formatError(e)));
            }
        });
    }

    public void fetchFriendDm(GardenPersistence.GameData data, String friendCloudId, ChatCallback cb) {
        executor.execute(() -> {
            try {
                if ("Not synced yet".equals(data.lastCloudSync)) {
                    ensureProfileSynced(data);
                }
                String target = friendCloudId == null ? "" : friendCloudId.trim().toUpperCase();
                JSONObject res = requestJson("GET", "/api/friends/dm/" + data.cloudId + "/" + target + "?limit=50", null, data.syncToken);
                List<ChatMessage> list = parseChatArray(res.optJSONArray("messages"));
                long cdMs = res.optLong("cooldownMs", 1500L);
                String msg = list.isEmpty() ? "No private messages yet - say hi!" : ("Private chat (" + list.size() + " msgs)");
                post(() -> cb.onComplete(true, list, cdMs, msg));
            } catch (ServerApiException apiEx) {
                long retryMs = apiEx.payload != null ? apiEx.payload.optLong("retryAfterMs", 0L) : 0L;
                post(() -> cb.onComplete(false, null, retryMs, apiEx.getMessage()));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, new ArrayList<>(), 0L, formatError(e)));
            }
        });
    }

    public void sendFriendDm(GardenPersistence.GameData data, String friendCloudId, String text, ChatCallback cb) {
        executor.execute(() -> {
            try {
                if ("Not synced yet".equals(data.lastCloudSync)) {
                    ensureProfileSynced(data);
                }
                String target = friendCloudId == null ? "" : friendCloudId.trim().toUpperCase();
                JSONObject body = new JSONObject();
                body.put("cloudId", data.cloudId);
                body.put("friendCloudId", target);
                body.put("message", text);

                JSONObject res = requestJson("POST", "/api/friends/dm/send", body, data.syncToken);
                List<ChatMessage> list = parseChatArray(res.optJSONArray("messages"));
                long cdMs = res.optLong("cooldownMs", 1500L);
                post(() -> cb.onComplete(true, list, cdMs, "Private message sent!"));
            } catch (ServerApiException apiEx) {
                long retryMs = apiEx.payload != null ? apiEx.payload.optLong("retryAfterMs", 0L) : 0L;
                post(() -> cb.onComplete(false, null, retryMs, apiEx.getMessage()));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, null, 0L, formatError(e)));
            }
        });
    }

    public static final class AdminPlayerSummary {
        public final String cloudId;
        public final String displayName;
        public final int level;
        public final double coins;
        public final float totalKg;
        public final int plotCount;

        public AdminPlayerSummary(String cloudId, String displayName, int level, double coins, float totalKg, int plotCount) {
            this.cloudId = cloudId;
            this.displayName = displayName;
            this.level = level;
            this.coins = coins;
            this.totalKg = totalKg;
            this.plotCount = plotCount;
        }
    }

    public interface AdminAuthCallback {
        void onComplete(boolean ok, String token, String message);
    }

    public interface AdminAuthExpiryCallback {
        void onComplete(boolean ok, String token, long expiresAtMs, String message);
    }

    public interface AdminSessionCallback {
        void onComplete(boolean ok, boolean unauthorized, long expiresAtMs, String message);
    }

    public interface AdminPlayersCallback {
        void onComplete(boolean ok, List<AdminPlayerSummary> players, String message);
    }

    public interface AdminActionCallback {
        void onComplete(boolean ok, String message);
    }

    public static boolean isUnauthorizedMessage(String msg) {
        if (msg == null) return false;
        String lower = msg.toLowerCase(java.util.Locale.US);
        return lower.contains("401") || lower.contains("unauthorized")
                || lower.contains("session expired") || lower.contains("invalid admin");
    }

    public void adminLogin(String password, AdminAuthCallback cb) {
        adminLoginWithExpiry(password, (ok, tok, exp, msg) -> cb.onComplete(ok, tok, msg));
    }

    public void adminLoginWithExpiry(String password, AdminAuthExpiryCallback cb) {
        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("password", password != null ? password : "");
                JSONObject res = requestJson("POST", "/api/admin/login", body, null);
                String tok = res.optString("token", "");
                long exp = res.optLong("expiresAtMs", System.currentTimeMillis() + 4L * 60L * 60L * 1000L);
                if (tok.isEmpty()) {
                    post(() -> cb.onComplete(false, "", 0L, "Server returned empty admin token"));
                    return;
                }
                post(() -> cb.onComplete(true, tok, exp, "Admin unlocked!"));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, "", 0L, formatError(e)));
            }
        });
    }

    public void verifyAdminSession(String adminToken, AdminSessionCallback cb) {
        if (adminToken == null || adminToken.isEmpty()) {
            post(() -> cb.onComplete(false, true, 0L, "No saved session"));
            return;
        }
        executor.execute(() -> {
            try {
                JSONObject res = requestJson("GET", "/api/admin/session", null, adminToken);
                long exp = res.optLong("expiresAtMs", System.currentTimeMillis() + 4L * 60L * 60L * 1000L);
                post(() -> cb.onComplete(true, false, exp, "Admin session restored!"));
            } catch (ServerApiException se) {
                boolean unauth = se.statusCode == 401 || se.statusCode == 403;
                post(() -> cb.onComplete(false, unauth, 0L, formatError(se)));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, false, 0L, formatError(e)));
            }
        });
    }

    public void adminLogout(String adminToken) {
        if (adminToken == null || adminToken.isEmpty()) return;
        executor.execute(() -> {
            try {
                requestJson("POST", "/api/admin/logout", new JSONObject(), adminToken);
            } catch (Exception ignored) {
            }
        });
    }

    public void fetchAdminPlayers(String adminToken, String query, AdminPlayersCallback cb) {
        executor.execute(() -> {
            try {
                String q = query != null ? java.net.URLEncoder.encode(query.trim(), "UTF-8") : "";
                JSONObject res = requestJson("GET", "/api/admin/players?q=" + q, null, adminToken);
                JSONArray arr = res.optJSONArray("players");
                List<AdminPlayerSummary> list = new ArrayList<>();
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        list.add(new AdminPlayerSummary(
                                o.optString("cloudId", ""),
                                o.optString("displayName", "Gardener"),
                                o.optInt("level", 1),
                                o.optDouble("coins", 0.0),
                                (float) o.optDouble("totalKg", 0.0),
                                o.optInt("plotCount", 12)
                        ));
                    }
                }
                post(() -> cb.onComplete(true, list, "Loaded " + list.size() + " synced players"));
            } catch (ServerApiException se) {
                String prefix = (se.statusCode == 401 || se.statusCode == 403) ? "401 " : "";
                post(() -> cb.onComplete(false, new ArrayList<>(), prefix + formatError(se)));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, new ArrayList<>(), formatError(e)));
            }
        });
    }

    public void sendAdminGift(String adminToken, String recipientCloudId, String giftType,
                              int cropIndex, double amount, float weightKg, String quality,
                              long mutationsMask, String message, AdminActionCallback cb) {
        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("recipientCloudId", recipientCloudId != null ? recipientCloudId.trim().toUpperCase() : "");
                body.put("giftType", giftType);
                body.put("cropIndex", cropIndex);
                body.put("amount", amount);
                body.put("weightKg", weightKg);
                body.put("quality", quality);
                body.put("mutationsMask", mutationsMask & GardenModels.MUTATION_MASK_ALL);
                body.put("message", message != null ? message : "Admin Gift");
                JSONObject res = requestJson("POST", "/api/admin/gift", body, adminToken);
                String recName = res.optString("recipientDisplayName", recipientCloudId);
                post(() -> cb.onComplete(true, "Sent " + giftType + " to " + recName + "!"));
            } catch (ServerApiException se) {
                String prefix = (se.statusCode == 401 || se.statusCode == 403) ? "401 " : "";
                post(() -> cb.onComplete(false, prefix + formatError(se)));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, formatError(e)));
            }
        });
    }

    public void fetchLiveState(LiveStateCallback cb) {
        executor.execute(() -> {
            try {
                JSONObject res = requestJson("GET", "/api/live-state", null, null);
                long serverNow = res.optLong("serverNowMs", System.currentTimeMillis());
                int endSeq = res.optInt("endAllSeq", 0);
                AdminBroadcast broadcast = null;
                JSONObject bObj = res.optJSONObject("adminBroadcast");
                if (bObj != null) {
                    String msg = bObj.optString("message", "").trim();
                    long exp = bObj.optLong("expiresAtMs", 0L);
                    if (!msg.isEmpty() && exp > serverNow) {
                        long localExp = System.currentTimeMillis() + Math.max(1000L, exp - serverNow);
                        broadcast = new AdminBroadcast(
                                bObj.optString("id", ""),
                                bObj.optString("senderName", "Dan"),
                                msg,
                                localExp
                        );
                    }
                }
                List<ServerAbuseEvent> evs = new ArrayList<>();
                JSONArray arr = res.optJSONArray("adminAbuseEvents");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject eo = arr.optJSONObject(i);
                        if (eo == null) continue;
                        long endsAt = eo.optLong("endsAtMs", 0L);
                        if (endsAt <= serverNow) continue;
                        long remMs = Math.max(1000L, endsAt - serverNow);
                        long nowLocal = System.currentTimeMillis();
                        evs.add(new ServerAbuseEvent(
                                eo.optString("id", ""),
                                eo.optInt("eventIndex", 0),
                                nowLocal,
                                nowLocal + remMs
                        ));
                    }
                }
                LiveStateInfo info = new LiveStateInfo(broadcast, evs, endSeq, serverNow);
                post(() -> cb.onComplete(true, info));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, null));
            }
        });
    }

    public void sendAdminChat(String adminToken, String senderName, String message,
                              int durationSec, AdminActionCallback cb) {
        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("senderName", senderName != null ? senderName.trim() : "Dan");
                body.put("message", message != null ? message.trim() : "");
                body.put("durationSec", Math.max(5, Math.min(3600, durationSec)));
                requestJson("POST", "/api/admin/chat", body, adminToken);
                post(() -> cb.onComplete(true, "Broadcast sent: " + (senderName == null || senderName.trim().isEmpty() ? "Dan" : senderName.trim()) + ": " + message));
            } catch (ServerApiException se) {
                String prefix = (se.statusCode == 401 || se.statusCode == 403) ? "401 " : "";
                post(() -> cb.onComplete(false, prefix + formatError(se)));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, formatError(e)));
            }
        });
    }

    public void triggerAdminAbuse(String adminToken, int eventIndex, int durationSec, AdminActionCallback cb) {
        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("eventIndex", eventIndex);
                body.put("durationSec", Math.max(5, Math.min(3600, durationSec)));
                JSONObject res = requestJson("POST", "/api/admin/abuse", body, adminToken);
                String lbl = res.optString("label", "Event");
                post(() -> cb.onComplete(true, "Triggered " + lbl + " for " + durationSec + "s!"));
            } catch (ServerApiException se) {
                String prefix = (se.statusCode == 401 || se.statusCode == 403) ? "401 " : "";
                post(() -> cb.onComplete(false, prefix + formatError(se)));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, formatError(e)));
            }
        });
    }

    public void endAllAdminEvents(String adminToken, AdminActionCallback cb) {
        executor.execute(() -> {
            try {
                requestJson("POST", "/api/admin/abuse/end", new JSONObject(), adminToken);
                post(() -> cb.onComplete(true, "Ended all active server & plot events!"));
            } catch (ServerApiException se) {
                String prefix = (se.statusCode == 401 || se.statusCode == 403) ? "401 " : "";
                post(() -> cb.onComplete(false, prefix + formatError(se)));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, formatError(e)));
            }
        });
    }

    private static final class ServerApiException extends IllegalStateException {
        final int statusCode;
        final JSONObject payload;

        ServerApiException(int statusCode, String message, JSONObject payload) {
            super(message);
            this.statusCode = statusCode;
            this.payload = payload;
        }
    }

    private JSONObject requestJson(String method, String path, JSONObject body, String bearerToken) throws Exception {
        String base = getBaseUrl();
        if (base.isEmpty()) {
            throw new IllegalStateException("Cloud API URL not configured");
        }
        URL url = new URL(base + path);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setConnectTimeout(6000);
        conn.setReadTimeout(8000);
        conn.setRequestMethod(method);
        conn.setRequestProperty("Accept", "application/json");
        conn.setRequestProperty("X-App-Version-Code", String.valueOf(BuildConfig.VERSION_CODE));
        conn.setRequestProperty("X-App-Version-Name", BuildConfig.VERSION_NAME);
        if (bearerToken != null && !bearerToken.isEmpty()) {
            conn.setRequestProperty("Authorization", "Bearer " + bearerToken);
        }
        if (body != null) {
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload);
            }
        }

        int code = conn.getResponseCode();
        InputStream stream = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
        StringBuilder sb = new StringBuilder();
        if (stream != null) {
            try (BufferedReader br = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line);
                }
            }
        }
        conn.disconnect();

        String raw = sb.toString().trim();
        JSONObject json = raw.isEmpty() ? new JSONObject() : new JSONObject(raw);
        if (code < 200 || code >= 300) {
            throw new ServerApiException(code, json.optString("error", "Server error (" + code + ")"), json);
        }
        if (json.optBoolean("appOutdated", false)) {
            JSONObject uObj = json.optJSONObject("updateInfo");
            if (uObj != null) {
                UpdateInfo info = parseUpdateInfo(uObj);
                AutoOutdatedListener l = autoOutdatedListener;
                if (l != null && info.outdated) {
                    post(() -> l.onOutdatedDetected(info));
                }
            }
        }
        return json;
    }

    private String formatError(Exception e) {
        String msg = e.getMessage();
        if (msg == null || msg.trim().isEmpty()) {
            return "Cloud server offline";
        }
        if (msg.contains("Failed to connect") || msg.contains("ECONNREFUSED") || msg.contains("Unable to resolve")) {
            return "Cloud server offline - start Node.js server";
        }
        return msg;
    }

    private void post(Runnable r) {
        mainHandler.post(r);
    }
}
