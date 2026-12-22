/*
 * Adapted from Sidepeek (https://github.com/Sidepeekapp/Sidepeek), GPL-3.0.
 * Copyright (C) 2026 Sidepeek developers
 *
 * Changes (2026-12-22): moved out of LineNotificationEnhancer.java.
 */
package app.andrewliang.extension;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;
import android.util.Log;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The picture of a group or a room in the header of its notification. LINE gives the sender, so this
 * class gets the picture of the chat from LINE's own loader, in the background.
 */
final class NotificationGroupPictures {

    private NotificationGroupPictures() {}

    private static final String TAG = "AndrewNotification";

    /** How long a picture of a group is used before it is loaded again. */
    private static final long PICTURE_MS = 60 * 60 * 1000;
    /** How long to wait before a new try when LINE had no picture. */
    private static final long NO_PICTURE_MS = 10 * 60 * 1000;
    private static final int MAX_PICTURES = 40;
    private static final int BADGE_PX = 128;
    /** The colors of the first-letter picture. The name of the group picks one. */
    private static final int[] BADGE_COLORS = {
            0xFF06C755, 0xFF2E7D32, 0xFF00838F, 0xFF1565C0, 0xFF3949AB, 0xFF6A1B9A,
            0xFFAD1457, 0xFFC62828, 0xFFD84315, 0xFFEF6C00, 0xFF5D4037, 0xFF546E7A,
    };

    private static final class Picture {
        /** The picture of the group, or null while there is none. */
        Icon photo;
        Bitmap photoBitmap;
        Icon badge;
        String badgeName;
        long loadedAt;
        boolean loading;
    }

    /**
     * The pictures of groups, by chat id. In memory only. The lock is
     * {@link LineNotificationEnhancer#LOCK}.
     */
    private static final Map<String, Picture> PICTURES = new LinkedHashMap<String, Picture>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Picture> eldest) {
            return size() > MAX_PICTURES;
        }
    };

    /**
     * The picture of a group: the one from LINE, or else its first letter. A missing or old picture is
     * loaded in the background, and the notification then changes without a sound. Null without a
     * name, so Android shows the senders.
     */
    static Icon get(Context context, int id, String chatId, String name) {
        Picture picture = PICTURES.get(chatId);
        if (picture == null) {
            picture = new Picture();
            PICTURES.put(chatId, picture);
        }
        long now = System.currentTimeMillis();
        long wait = picture.photo != null ? PICTURE_MS : NO_PICTURE_MS;
        if (!picture.loading && (picture.loadedAt == 0 || now - picture.loadedAt >= wait)) {
            picture.loading = true;
            Picture loading = picture;
            NotificationWorker.run(() -> loadGroupPicture(context, id, chatId, loading));
        }
        if (picture.photo != null) return picture.photo;
        if (LineNotificationEnhancer.isEmpty(name)) return null;
        if (picture.badge == null || !name.equals(picture.badgeName)) {
            picture.badge = Icon.createWithBitmap(badge(name));
            picture.badgeName = name;
        }
        return picture.badge;
    }

    private static void loadGroupPicture(Context context, int id, String chatId, Picture picture) {
        Bitmap bitmap = null;
        try {
            bitmap = chatPicture(context, chatId, null, null);
        } catch (Throwable t) {
            Log.e(TAG, "Could not load the picture of a group", t);
        }
        Bitmap loaded = bitmap;
        boolean changed;
        synchronized (LineNotificationEnhancer.LOCK) {
            picture.loading = false;
            picture.loadedAt = System.currentTimeMillis();
            changed = loaded != null && (picture.photoBitmap == null || !picture.photoBitmap.sameAs(loaded));
            if (changed) {
                picture.photo = Icon.createWithBitmap(loaded);
                picture.photoBitmap = loaded;
            }
        }
        if (changed) {
            LineNotificationEnhancer.refresh(context, id, "the picture of a group",
                    () -> PICTURES.get(chatId) == picture);
        }
    }

    /**
     * The picture of a chat from LINE's own loader, which can wait up to 3 seconds. The patch fills
     * in this method. Without the patch, it gives null. Not on the main thread.
     *
     * <p>{@code helper} and {@code none} are null. They give the patch two registers of its own, because
     * the compiler can leave this method with only the registers of its parameters.
     */
    static Bitmap chatPicture(Context context, String chatId, Object helper, String none) {
        return null;
    }

    /** The first letter of a name in white on a round color. */
    private static Bitmap badge(String name) {
        Bitmap bitmap = Bitmap.createBitmap(BADGE_PX, BADGE_PX, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(BADGE_COLORS[Math.floorMod(name.hashCode(), BADGE_COLORS.length)]);
        canvas.drawCircle(BADGE_PX / 2f, BADGE_PX / 2f, BADGE_PX / 2f, paint);
        String letter = new String(Character.toChars(name.codePointAt(0))).toUpperCase(java.util.Locale.ROOT);
        paint.setColor(0xFFFFFFFF);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(BADGE_PX * 0.5f);
        paint.setTextAlign(Paint.Align.CENTER);
        Rect bounds = new Rect();
        paint.getTextBounds(letter, 0, letter.length(), bounds);
        canvas.drawText(letter, BADGE_PX / 2f, BADGE_PX / 2f - bounds.exactCenterY(), paint);
        return bitmap;
    }
}
