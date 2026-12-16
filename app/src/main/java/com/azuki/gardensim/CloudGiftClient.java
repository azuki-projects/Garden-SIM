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
     * Put your Garden Sim Node.js cloud server URL directly here, e.g.:
     * "https://your-garden-server.example.com" or "http://10.0.2.2:3000"
     * Leave empty ("") to fall back to BuildConfig.GARDEN_API_URL.
     */
    public static final String MANUAL_CLOUD_URL = "https://garden-sim.onrender.com";

    public static final class InboxGift {
        public final String giftId;
        public final String senderCloudId;
        public final String senderDisplayName;
        public final String giftType;
        public final int cropIndex;
        public final int amount;
        public final float weightKg;
        public final String quality;
        public final String message;

        public InboxGift(String giftId, String senderCloudId, String senderDisplayName,
                         String giftType, int cropIndex, int amount, float weightKg,
                         String quality, String message) {
            this.giftId = giftId;
            this.senderCloudId = senderCloudId;
            this.senderDisplayName = senderDisplayName;
            this.giftType = giftType;
            this.cropIndex = cropIndex;
            this.amount = amount;
            this.weightKg = weightKg;
            this.quality = quality;
            this.message = message;
        }
    }

    public static final class LeaderboardEntry {
        public final int rank;
        public final String cloudId;
        public final String displayName;
        public final int level;
        public final int coins;
        public final float totalKg;
        public final int plotCount;

        public LeaderboardEntry(int rank, String cloudId, String displayName,
                                int level, int coins, float totalKg, int plotCount) {
            this.rank = rank;
            this.cloudId = cloudId;
            this.displayName = displayName;
            this.level = level;
            this.coins = coins;
            this.totalKg = totalKg;
            this.plotCount = plotCount;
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

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private String getBaseUrl() {
        String raw = MANUAL_CLOUD_URL;
        if (raw == null || raw.trim().isEmpty()) {
            raw = BuildConfig.GARDEN_API_URL;
        }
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
        executor.execute(() -> {
            try {
                JSONObject res = requestJson("GET", "/api/leaderboard", null, null);
                JSONArray arr = res.optJSONArray("entries");
                List<LeaderboardEntry> list = new ArrayList<>();
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        list.add(new LeaderboardEntry(
                                o.optInt("rank", i + 1),
                                o.optString("cloudId", ""),
                                o.optString("displayName", "Gardener"),
                                o.optInt("level", 1),
                                o.optInt("coins", 0),
                                (float) o.optDouble("totalKg", 0.0),
                                o.optInt("plotCount", 12)
                        ));
                    }
                }
                post(() -> cb.onComplete(true, list, list.isEmpty() ? "No cloud gardeners yet" : "Updated leaderboard"));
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
                                g.optInt("amount", 1),
                                (float) g.optDouble("weightKg", 0.5),
                                g.optString("quality", "NORMAL"),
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
                         int cropIndex, int amount, float weightKg, String quality, String message,
                         ResultCallback cb) {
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
                body.put("giftType", giftType);
                body.put("cropIndex", cropIndex);
                body.put("amount", amount);
                body.put("weightKg", weightKg);
                body.put("quality", quality);
                body.put("message", message);

                requestJson("POST", "/api/gifts/send", body, data.syncToken);
                post(() -> cb.onComplete(true, "Gift delivered to " + recipientCloudId.trim().toUpperCase() + "!"));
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
                        g.optInt("amount", 1),
                        (float) g.optDouble("weightKg", 0.5),
                        g.optString("quality", "NORMAL"),
                        g.optString("message", "")
                );
                post(() -> cb.onComplete(true, claimed, "Gift claimed!"));
            } catch (Exception e) {
                post(() -> cb.onComplete(false, null, formatError(e)));
            }
        });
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
            throw new IllegalStateException(json.optString("error", "Server error (" + code + ")"));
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
