/*
 * Adapted from Sidepeek (https://github.com/Sidepeekapp/Sidepeek), GPL-3.0.
 * Copyright (C) 2026 Sidepeek developers
 *
 * Changes (2026-12-22): moved out of LineNotificationEnhancer.java.
 */
package app.andrewliang.extension;

import android.app.Person;
import android.content.Context;
import android.content.Intent;
import android.content.LocusId;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.util.Log;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The long-lived shortcut of each chat. Android shows a notification in its "Conversations" section
 * only if it names one, and LINE's own shortcuts are not long-lived. The lock is
 * {@link LineNotificationEnhancer#LOCK}.
 */
final class NotificationShortcuts {

    private NotificationShortcuts() {}

    private static final String TAG = "AndrewNotification";

    static final String SHORTCUT_PREFIX = "andrew_chat_";

    /**
     * After the shortcuts of LINE (ranks 0 to 4). LINE's own actions thus stay first in the menu of
     * the app icon, and Android drops one of these shortcuts first when the list is full.
     */
    private static final int SHORTCUT_RANK = 100;

    /** Opens a chat from a shortcut on the home screen. The name and the extras are not obfuscated. */
    private static final String SHORTCUT_ACTIVITY =
            "jp.naver.line.android.activity.shortcut.ShortcutLauncherActivity";

    private static final int MAX_PUBLISHED = 40;

    /**
     * The shortcuts that this process published, with the picture of a group. A new picture publishes
     * the shortcut again. A chat that drops out of the map only publishes its shortcut again.
     */
    private static final Map<String, Bitmap> PUBLISHED = new LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Bitmap> eldest) {
            return size() > MAX_PUBLISHED;
        }
    };

    /**
     * Publishes the long-lived shortcut of a chat and gives its id, or null if that fails. The
     * notification then keeps LINE's shortcut and shows outside the "Conversations" section.
     */
    static String publish(Context context, String chatId, String label, Icon picture,
            Person person, Bitmap groupPicture) {
        String id = SHORTCUT_PREFIX + chatId;
        try {
            ShortcutManager manager = context.getSystemService(ShortcutManager.class);
            if (PUBLISHED.containsKey(id) && same(PUBLISHED.get(id), groupPicture)
                    && isPublished(manager, id, label)) {
                return id;
            }

            Intent open = new Intent("jp.naver.line.android.activity.shortcut.MAKE_SHOTCUT")
                    .setClassName(context, SHORTCUT_ACTIVITY)
                    .putExtra("shortcutType", LineNotificationEnhancer.ChatType.of(chatId).shortcutType)
                    .putExtra("shortcutTargetId", chatId)
                    .putExtra("shortcutTargetName", label);
            // LINE removes the shortcuts that it does not know, but not one with a locus id.
            ShortcutInfo.Builder shortcut = new ShortcutInfo.Builder(context, id)
                    .setShortLabel(label)
                    .setLongLived(true)
                    .setLocusId(new LocusId(id))
                    .setRank(SHORTCUT_RANK)
                    .setIntent(open);
            if (picture != null) shortcut.setIcon(picture);
            if (person != null) shortcut.setPerson(person);
            manager.pushDynamicShortcut(shortcut.build());
            PUBLISHED.put(id, groupPicture);
            return id;
        } catch (Throwable t) {
            Log.e(TAG, "Could not publish the shortcut of a chat", t);
            return null;
        }
    }

    /** LINE's loader can give a new bitmap with the same picture. */
    private static boolean same(Bitmap a, Bitmap b) {
        return a == b || (a != null && b != null && a.sameAs(b));
    }

    /** Android drops old shortcuts when the list is full, and LINE removes all of them on logout. */
    private static boolean isPublished(ShortcutManager manager, String id, String label) {
        int flags = ShortcutManager.FLAG_MATCH_DYNAMIC | ShortcutManager.FLAG_MATCH_CACHED;
        for (ShortcutInfo shortcut : manager.getShortcuts(flags)) {
            if (shortcut.getId().equals(id)) return label.contentEquals(shortcut.getShortLabel());
        }
        return false;
    }
}
