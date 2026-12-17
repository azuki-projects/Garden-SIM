package com.azuki.gardensim;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class FarmNotificationHelper {
    public static final String CHANNEL_ID = "garden_social_alerts";
    public static final String CHANNEL_NAME = "Farm Gifts & Friends";
    public static final String EXTRA_OPEN_PANEL = "open_panel";
    public static final String ROUTE_INBOX = "INBOX";
    public static final String ROUTE_FRIENDS = "FRIENDS";

    private static final int NOTIF_ID_GIFT = 7101;
    private static final int NOTIF_ID_FRIEND = 7102;

    private static final String PREFS_NAME = "garden_notif_seen_v1";
    private static final String KEY_SEEN_GIFTS = "seen_gift_ids";
    private static final String KEY_SEEN_FRIEND_REQS = "seen_friend_req_ids";
    private static final int MAX_TRACKED_GIFTS = 150;

    private FarmNotificationHelper() {}

    public static void ensureChannel(Context context) {
        if (context == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel existing = nm.getNotificationChannel(CHANNEL_ID);
        if (existing != null) return;

        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
        );
        channel.setDescription("Alerts when friends send you farm gifts or friend requests.");
        channel.enableVibration(true);
        nm.createNotificationChannel(channel);
    }

    public static boolean canPostNotifications(Context context) {
        if (context == null) return false;
        if (Build.VERSION.SDK_INT >= 33) {
            if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            return nm.areNotificationsEnabled();
        }
        return true;
    }

    public static synchronized List<CloudGiftClient.InboxGift> filterNewGifts(
            Context context, List<CloudGiftClient.InboxGift> gifts) {
        List<CloudGiftClient.InboxGift> fresh = new ArrayList<>();
        if (context == null || gifts == null || gifts.isEmpty()) return fresh;

        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        List<String> seenList = loadStringList(prefs.getString(KEY_SEEN_GIFTS, ""));
        Set<String> seenSet = new HashSet<>(seenList);
        boolean changed = false;

        for (CloudGiftClient.InboxGift g : gifts) {
            if (g == null || g.giftId == null || g.giftId.isEmpty()) continue;
            if (!seenSet.contains(g.giftId)) {
                fresh.add(g);
                seenSet.add(g.giftId);
                seenList.add(g.giftId);
                changed = true;
            }
        }

        if (changed) {
            while (seenList.size() > MAX_TRACKED_GIFTS) {
                seenList.remove(0);
            }
            prefs.edit().putString(KEY_SEEN_GIFTS, saveStringList(seenList)).apply();
        }
        return fresh;
    }

    public static synchronized List<CloudGiftClient.FriendRequestEntry> filterNewFriendRequests(
            Context context, List<CloudGiftClient.FriendRequestEntry> incoming) {
        List<CloudGiftClient.FriendRequestEntry> fresh = new ArrayList<>();
        if (context == null || incoming == null) return fresh;

        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        List<String> seenList = loadStringList(prefs.getString(KEY_SEEN_FRIEND_REQS, ""));
        Set<String> seenSet = new HashSet<>(seenList);

        Set<String> activeIds = new HashSet<>();
        for (CloudGiftClient.FriendRequestEntry r : incoming) {
            if (r != null && r.cloudId != null && !r.cloudId.isEmpty()) {
                activeIds.add(r.cloudId);
            }
        }

        // Prune requests that are no longer pending so a future re-request notifies again
        List<String> updatedSeen = new ArrayList<>();
        for (String id : seenList) {
            if (activeIds.contains(id)) {
                updatedSeen.add(id);
            }
        }

        for (CloudGiftClient.FriendRequestEntry r : incoming) {
            if (r == null || r.cloudId == null || r.cloudId.isEmpty()) continue;
            if (!seenSet.contains(r.cloudId)) {
                fresh.add(r);
                updatedSeen.add(r.cloudId);
            }
        }

        prefs.edit().putString(KEY_SEEN_FRIEND_REQS, saveStringList(updatedSeen)).apply();
        return fresh;
    }

    public static void notifyGifts(Context context, List<CloudGiftClient.InboxGift> newGifts) {
        if (context == null || newGifts == null || newGifts.isEmpty()) return;
        ensureChannel(context);
        if (!canPostNotifications(context)) return;

        CloudGiftClient.InboxGift first = newGifts.get(0);
        String sender = safeName(first.senderDisplayName, "A Farmer");
        String title;
        String text;
        if (newGifts.size() == 1) {
            title = "New Farm Gift from " + sender + "!";
            text = describeGift(first) + " — Tap to claim in your Inbox.";
        } else {
            title = newGifts.size() + " New Farm Gifts Received!";
            text = "From " + sender + " and friends. Tap to open Inbox!";
        }

        postNotification(context, NOTIF_ID_GIFT, title, text, ROUTE_INBOX);
    }

    public static void notifyFriendRequests(Context context, List<CloudGiftClient.FriendRequestEntry> newRequests) {
        if (context == null || newRequests == null || newRequests.isEmpty()) return;
        ensureChannel(context);
        if (!canPostNotifications(context)) return;

        CloudGiftClient.FriendRequestEntry first = newRequests.get(0);
        String sender = safeName(first.displayName, "A Farmer");
        String title;
        String text;
        if (newRequests.size() == 1) {
            title = "New Friend Request!";
            text = sender + " (" + first.cloudId + ", Lv." + first.level + ") wants to be friends!";
        } else {
            title = newRequests.size() + " New Friend Requests!";
            text = sender + " and others want to add you as a farm friend.";
        }

        postNotification(context, NOTIF_ID_FRIEND, title, text, ROUTE_FRIENDS);
    }

    @SuppressWarnings("deprecation")
    private static void postNotification(Context context, int notifId, String title, String text, String route) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        Intent launchIntent = new Intent(context, MainActivity.class);
        launchIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        launchIntent.putExtra(EXTRA_OPEN_PANEL, route);

        int pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            pendingFlags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent contentIntent = PendingIntent.getActivity(context, notifId, launchIntent, pendingFlags);

        Notification.Builder builder = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);

        builder.setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setContentIntent(contentIntent);

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setDefaults(Notification.DEFAULT_SOUND | Notification.DEFAULT_VIBRATE);
        }

        try {
            nm.notify(notifId, builder.build());
        } catch (SecurityException ignored) {
        } catch (Exception ignored) {
        }
    }

    private static String describeGift(CloudGiftClient.InboxGift g) {
        if ("COINS".equals(g.giftType)) {
            return GardenModels.formatCoins(g.amount) + "G Coins";
        }
        if ("COMPOST".equals(g.giftType)) {
            return ((int) Math.round(g.amount)) + "x Compost";
        }
        GardenModels.CropType[] crops = GardenModels.CropType.values();
        int idx = Math.max(0, Math.min(crops.length - 1, g.cropIndex));
        String cropName = crops[idx].displayName;
        if ("SEEDS".equals(g.giftType)) {
            return ((int) Math.round(g.amount)) + "x " + cropName + " Seeds";
        }
        String desc = String.format(Locale.US, "%s (%.2f kg %s)", cropName, g.weightKg, g.quality);
        if (g.mutationsMask != 0) {
            desc += " [" + GardenModels.MutationType.formatTags(g.mutationsMask, 2) + "]";
        }
        return desc;
    }

    private static String safeName(String name, String fallback) {
        if (name == null) return fallback;
        String clean = name.trim();
        return clean.isEmpty() ? fallback : clean;
    }

    private static List<String> loadStringList(String json) {
        List<String> out = new ArrayList<>();
        if (json == null || json.isEmpty()) return out;
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                String v = arr.optString(i, "");
                if (!v.isEmpty()) out.add(v);
            }
        } catch (Exception ignored) {}
        return out;
    }

    private static String saveStringList(List<String> list) {
        JSONArray arr = new JSONArray();
        for (String s : list) {
            arr.put(s);
        }
        return arr.toString();
    }
}
