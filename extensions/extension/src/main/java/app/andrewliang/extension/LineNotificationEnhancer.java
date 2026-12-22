/*
 * Adapted from Sidepeek (https://github.com/Sidepeekapp/Sidepeek), GPL-3.0.
 * Copyright (C) 2026 Sidepeek developers
 *
 * Source: LineListenerService.kt, Notifier.kt and ConversationTitles.kt. Changes (2026-12-16):
 * rewritten from Kotlin to Java for use in LINE's own process, with the Android framework classes
 * only. It edits LINE's notification before LINE posts it, so there is no listener, no second
 * notification and no hidden one. The store on disk, the picture comparison and the support for
 * other apps are left out. The sticker download is in NotificationStickers.java. The shortcut opens the chat through LINE's own
 * activity.
 */
package app.andrewliang.extension;

import android.app.Application;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.Person;
import android.content.Context;
import android.content.Intent;
import android.content.LocusId;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;
import android.os.Parcelable;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * "[Notification] Show recent messages by chat in notifications": the notification of a chat shows
 * its last messages, and not only the newest one.
 *
 * <p>LINE posts each message with the tag {@link #MESSAGE_TAG} and an id for each chat, so a new
 * message replaces the old one. This class keeps the last messages of each chat in memory and gives
 * them to Android as one conversation. It saves no message and sends none.
 *
 * <p>A sticker is the one exception to "in memory": {@link NotificationStickers} downloads its
 * picture from LINE and keeps it in the cache. The notification first shows the text of LINE, and
 * this class posts it again without a sound when the picture is there.
 *
 * <p>LINE gives the picture of the sender in a group notification. The header of a group shows the
 * picture of the group: LINE's own loader for its group call notifications gets it in the background,
 * and the first letter of the group stands in until then. The messages keep their senders' pictures.
 *
 * <p>Android shows a notification in its "Conversations" section, above the others, only if it names
 * a long-lived shortcut. The shortcuts of LINE are not long-lived, so this class publishes its own.
 * Android keeps the name and the picture of the chat in the shortcut.
 *
 * <p>Calls, missed calls, reactions, invitations, backups and the group summary have another tag or
 * no message id. They go to Android without a change.
 */
public final class LineNotificationEnhancer {

    private LineNotificationEnhancer() {}

    /**
     * The type of a chat, from the first letter of its LINE id: c group, r room, m OpenChat,
     * t OpenChat thread, and any other letter a person. {@link #shortcutType} is the type for
     * {@link #SHORTCUT_ACTIVITY}. LINE uses {@code chatmid} for a room too. An OpenChat thread uses
     * {@code chatsquare}, because the launcher finds a thread id in LINE's thread table.
     */
    enum ChatType {
        PERSON("chatmid"), GROUP("chatgroup"), ROOM("chatmid"), OPEN_CHAT("chatsquare");

        final String shortcutType;

        ChatType(String shortcutType) {
            this.shortcutType = shortcutType;
        }

        static ChatType of(String chatId) {
            switch (chatId.charAt(0)) {
                case 'c': return GROUP;
                case 'r': return ROOM;
                case 'm':
                case 't': return OPEN_CHAT;
                default: return PERSON;
            }
        }

        /** More than two people: LINE gives the sender of each message. */
        boolean isGroup() {
            return this != PERSON;
        }

        /** A group or a room. Their notification gets the picture of the chat from the extension. */
        boolean hasGroupPicture() {
            return this == GROUP || this == ROOM;
        }
    }

    private static final String TAG = "AndrewNotification";

    private static final String MESSAGE_TAG = "NOTIFICATION_TAG_MESSAGE";
    private static final String CHAT_ID = "line.chat.id";
    private static final String MESSAGE_ID = "line.message.id";

    /** The extra of each message in a conversation that holds its id. LINE uses the same name. */
    private static final String ITEM_MESSAGE_ID = "MESSAGE_ID";

    /** The title when LINE hides the sender and the text ("Show message content" is off). */
    private static final String HIDDEN_TITLE = "LINE";

    /** The androidx copy of the style name. It is wrong after the style changes. */
    private static final String COMPAT_TEMPLATE = "androidx.core.app.extra.COMPAT_TEMPLATE";

    private static final String SHORTCUT_PREFIX = "andrew_chat_";

    /**
     * After the shortcuts of LINE (ranks 0 to 4). LINE's own actions thus stay first in the menu of
     * the app icon, and Android drops one of these shortcuts first when the list is full.
     */
    private static final int SHORTCUT_RANK = 100;

    /** Opens a chat from a shortcut on the home screen. The name and the extras are not obfuscated. */
    private static final String SHORTCUT_ACTIVITY =
            "jp.naver.line.android.activity.shortcut.ShortcutLauncherActivity";

    private static final int MAX_MESSAGES = 8;
    private static final int MAX_CHATS = 100;

    /** How long to wait for a new notification in Android's list, if a download is faster than it. */
    private static final int REFRESH_TRIES = 4;
    private static final long REFRESH_WAIT_MS = 500;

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

    /** The pictures of groups, by chat id. In memory only. The lock is {@link #HISTORY}. */
    private static final Map<String, Picture> PICTURES = new LinkedHashMap<String, Picture>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Picture> eldest) {
            return size() > MAX_PICTURES;
        }
    };

    /** The chats whose last LINE notification is kept for a sticker that comes later. */
    private static final int MAX_LATEST = 20;

    private static final class Item {
        final String id;
        final CharSequence text;
        final long time;
        final String sender;
        final Icon icon;
        /** The picture of a sticker, or null. */
        final Uri sticker;

        Item(String id, CharSequence text, long time, String sender, Icon icon, Uri sticker) {
            this.id = id;
            this.text = text;
            this.time = time;
            this.sender = sender;
            this.icon = icon;
            this.sticker = sticker;
        }
    }

    private static final NotificationHistory<Item> HISTORY =
            new NotificationHistory<>(MAX_MESSAGES, MAX_CHATS);

    /**
     * The shortcuts that this process published, with the picture of a group. The first message of a
     * chat refreshes its picture. The lock is {@link #HISTORY}. A chat that drops out of the map only
     * publishes its shortcut again.
     */
    private static final Map<String, Icon> PUBLISHED = new LinkedHashMap<String, Icon>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Icon> eldest) {
            return size() > MAX_PICTURES;
        }
    };

    /** LINE's own notification of the last message of a chat. The lock is {@link #HISTORY}. */
    private static final Map<Integer, Notification> LATEST = new LinkedHashMap<Integer, Notification>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, Notification> eldest) {
            return size() > MAX_LATEST;
        }
    };

    /** The chats whose notification this class posted again for a sticker, after LINE's last post. */
    private static final Set<Integer> REFRESHED = new HashSet<>();

    /**
     * Called before LINE's own call for every notification of the shared LINE sender. Returns null
     * after it posted the grouped notification, or the notification for LINE's own call to post,
     * so that LINE's own code posts it if anything fails.
     */
    public static Notification notify(String tag, int id, Notification notification) {
        if (!MESSAGE_TAG.equals(tag)) return notification;
        // LINE posts from more than one thread. The lock keeps the newest message last. The Android
        // calls in it stay there: the check of the active notification, the shortcut that must
        // exist before the post, and the post itself.
        synchronized (HISTORY) {
            REFRESHED.remove(id);
            LATEST.remove(id);
            try {
                Application app = LineSettings.application();
                if (app == null) return notification;
                NotificationManager manager =
                        (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);
                Notification grouped = group(app, manager, id, notification);
                if (grouped != null) {
                    manager.notify(tag, id, grouped);
                    LATEST.put(id, notification);
                    return null;
                }
            } catch (Throwable t) {
                Log.e(TAG, "Posting LINE's own notification", t);
            }
        }
        return notification;
    }

    /** LINE removes a notification, for example because the chat was read. Called by the patch. */
    public static void onCancel(String tag, int id) {
        if (!MESSAGE_TAG.equals(tag)) return;
        try {
            synchronized (HISTORY) {
                HISTORY.clear(id, System.currentTimeMillis());
                LATEST.remove(id);
                // This runs after LINE's cancel. A sticker can arrive between the two and bring the
                // notification back, so remove it again.
                if (REFRESHED.remove(id)) {
                    LineSettings.application().getSystemService(NotificationManager.class).cancel(tag, id);
                }
            }
        } catch (Throwable t) {
            Log.e(TAG, "Could not clear a chat", t);
        }
    }

    /** The conversation for {@code stock}, or null to post {@code stock} as it is. */
    private static Notification group(Context context, NotificationManager manager, int id, Notification stock) {
        long now = System.currentTimeMillis();
        Bundle extras = stock.extras;
        String chatId = extras.getString(CHAT_ID);
        String messageId = extras.getString(MESSAGE_ID);
        Notification.MessagingStyle.Message stockMessage = last(messages(extras));
        Person person = stockMessage == null ? null : stockMessage.getSenderPerson();
        String sender = sender(extras, person);
        if (!LineSettings.groupNotifications() || isEmpty(chatId) || isEmpty(messageId)
                || isEmpty(sender) || HIDDEN_TITLE.equals(sender)) {
            HISTORY.clear(id, now);
            return null;
        }

        CharSequence body = stockMessage != null ? stockMessage.getText() : null;
        if (body == null) body = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (body == null) body = extras.getCharSequence(Notification.EXTRA_TEXT);
        if (body == null || body.length() == 0) return null;

        Notification active = active(manager, id);
        HISTORY.sync(id, active != null, now);
        if (active != null && HISTORY.needsSeed(id, now)) seed(id, chatId, active, now);

        // In a chat of two people or a group, LINE gives the picture of the sender. In an OpenChat it
        // gives only the picture of the chat, so Android draws the first letter of the sender.
        Item old = HISTORY.get(id, messageId);
        HISTORY.put(id, messageId, new Item(messageId, body, old != null ? old.time : now, sender,
                person == null ? null : person.getIcon(), sticker(context, id, messageId, extras)), now);

        List<Item> items = HISTORY.messages(id);
        Notification grouped = build(context, id, stock, chatId, items);
        Log.d(TAG, "Grouped id=" + id + " messages=" + items.size()
                + " conversation=" + (grouped.getShortcutId() != null && grouped.getShortcutId().startsWith(SHORTCUT_PREFIX)));
        return grouped;
    }

    /** The sticker of a message if it is in the cache. If not, it comes later through a refresh. */
    private static Uri sticker(Context context, int id, String messageId, Bundle extras) {
        try {
            long sticker = NotificationStickers.id(extras);
            if (sticker <= 0 || !LineSettings.notificationStickers()) return null;
            Uri cached = NotificationStickers.cached(context, sticker);
            if (cached == null) {
                NotificationStickers.download(context, sticker, extras,
                        () -> refresh(context, id, messageId, sticker));
            }
            return cached;
        } catch (Throwable t) {
            Log.e(TAG, "Showing a sticker as text", t);
            return null;
        }
    }

    /** Posts the notification of a chat again with a sticker that is now in the cache. */
    private static void refresh(Context context, int id, String messageId, long sticker) {
        refresh(context, id, "a sticker", () -> {
            // The chat was read, or the content is hidden now.
            Item item = HISTORY.get(id, messageId);
            if (item == null || !LineSettings.notificationStickers()) return false;
            Uri picture = NotificationStickers.cached(context, sticker);
            if (picture == null) return false;
            HISTORY.replace(id, messageId, new Item(item.id, item.text, item.time, item.sender, item.icon, picture));
            return true;
        });
    }

    /**
     * Posts the notification of a chat again, if it is still on the screen and {@code change} says
     * yes. {@code change} runs with the lock.
     */
    private static void refresh(Context context, int id, String what, java.util.function.BooleanSupplier change) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        for (int i = 0; i < REFRESH_TRIES; i++) {
            if (i > 0) SystemClock.sleep(REFRESH_WAIT_MS);
            synchronized (HISTORY) {
                Notification stock = LATEST.get(id);
                if (stock == null || !LineSettings.groupNotifications()) return;
                // Not on the screen: the user removed it, or Android has not listed it yet.
                if (active(manager, id) == null) continue;
                if (!change.getAsBoolean()) return;
                Notification grouped = build(context, id, stock, stock.extras.getString(CHAT_ID), HISTORY.messages(id));
                // No second sound. "setSilent" also takes back a heads-up that is on the screen.
                grouped.flags |= Notification.FLAG_ONLY_ALERT_ONCE;
                manager.notify(MESSAGE_TAG, id, grouped);
                REFRESHED.add(id);
                Log.d(TAG, "Added " + what + " id=" + id);
                return;
            }
        }
    }

    private static Notification build(Context context, int id, Notification stock, String chatId, List<Item> items) {
        Bundle extras = stock.extras;
        ChatType type = ChatType.of(chatId);
        boolean isGroup = type.isGroup();
        String chatTitle = text(extras, Notification.EXTRA_CONVERSATION_TITLE);
        String subText = text(extras, Notification.EXTRA_SUB_TEXT);
        if (isEmpty(chatTitle)) chatTitle = subText;

        Notification.MessagingStyle style = new Notification.MessagingStyle(self(extras));
        style.setGroupConversation(isGroup);
        if (isGroup && !isEmpty(chatTitle)) style.setConversationTitle(chatTitle);

        // One person for each name, with the newest picture.
        Map<String, Icon> icons = new HashMap<>();
        for (Item item : items) {
            if (item.icon != null) icons.put(item.sender, item.icon);
        }
        Map<String, Person> people = new HashMap<>();
        for (Item item : items) {
            Person person = people.get(item.sender);
            if (person == null) {
                person = new Person.Builder()
                        .setName(item.sender)
                        .setKey(chatId + "|" + item.sender)
                        .setIcon(icons.get(item.sender))
                        .build();
                people.put(item.sender, person);
            }
            style.addMessage(message(item, person));
            // Android draws a message with a picture without its text, so the picture is a second one.
            if (item.sticker != null && LineSettings.notificationStickers()) {
                style.addMessage(message(item, person).setData(NotificationStickers.MIME, item.sticker));
            }
        }

        // The builder keeps the buttons, the intents, the channel, the sound and the other extras. It
        // changes the notification that it gets, so it gets a copy: the stock one is the fallback.
        Notification.Builder builder = Notification.Builder.recoverBuilder(context, stock.clone());
        builder.setStyle(style);
        // The conversation title already shows the name of the group.
        if (isGroup && subText != null && subText.equals(chatTitle)) builder.setSubText(null);

        Item newest = last(items);
        String label = isGroup ? chatTitle : newest.sender;
        // LINE's large icon of a group is the sender, and that of an OpenChat is the OpenChat.
        Icon picture = !isGroup ? icons.get(newest.sender) : !type.hasGroupPicture() ? stock.getLargeIcon()
                : groupPicture(context, id, chatId, chatTitle);
        // A null picture removes LINE's icon, which is the sender. Android then shows the faces of the
        // senders, not one sender as the picture of the group.
        if (type.hasGroupPicture()) builder.setLargeIcon(picture);
        String shortcutId = publishShortcut(context, chatId, isEmpty(label) ? HIDDEN_TITLE : label, picture,
                isGroup ? null : people.get(newest.sender), type.hasGroupPicture() ? picture : null);
        if (shortcutId != null) {
            builder.setShortcutId(shortcutId);
            builder.setLocusId(new LocusId(shortcutId));
        }
        Notification grouped = builder.build();
        grouped.extras.remove(Notification.EXTRA_BIG_TEXT);
        grouped.extras.remove(COMPAT_TEMPLATE);
        return grouped;
    }

    private static Notification.MessagingStyle.Message message(Item item, Person person) {
        Notification.MessagingStyle.Message message =
                new Notification.MessagingStyle.Message(item.text, item.time, person);
        message.getExtras().putString(ITEM_MESSAGE_ID, item.id);
        return message;
    }

    /**
     * Publishes the long-lived shortcut of a chat and gives its id, or null if that fails. The
     * notification then keeps LINE's shortcut and shows outside the "Conversations" section.
     */
    private static String publishShortcut(Context context, String chatId, String label, Icon picture,
            Person person, Icon groupPicture) {
        String id = SHORTCUT_PREFIX + chatId;
        try {
            ShortcutManager manager = context.getSystemService(ShortcutManager.class);
            if (PUBLISHED.containsKey(id) && PUBLISHED.get(id) == groupPicture && isPublished(manager, id, label)) {
                return id;
            }

            Intent open = new Intent("jp.naver.line.android.activity.shortcut.MAKE_SHOTCUT")
                    .setClassName(context, SHORTCUT_ACTIVITY)
                    .putExtra("shortcutType", ChatType.of(chatId).shortcutType)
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

    /**
     * The picture of a group: the one from LINE, or else its first letter. A missing or old picture is
     * loaded in the background, and the notification then changes without a sound. Null without a
     * name, so Android shows the senders.
     */
    private static Icon groupPicture(Context context, int id, String chatId, String name) {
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
        if (isEmpty(name)) return null;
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
        synchronized (HISTORY) {
            picture.loading = false;
            picture.loadedAt = System.currentTimeMillis();
            changed = loaded != null && (picture.photoBitmap == null || !picture.photoBitmap.sameAs(loaded));
            if (changed) {
                picture.photo = Icon.createWithBitmap(loaded);
                picture.photoBitmap = loaded;
            }
        }
        if (changed) refresh(context, id, "the picture of a group", () -> PICTURES.get(chatId) == picture);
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

    /** Android drops old shortcuts when the list is full, and LINE removes all of them on logout. */
    private static boolean isPublished(ShortcutManager manager, String id, String label) {
        int flags = ShortcutManager.FLAG_MATCH_DYNAMIC | ShortcutManager.FLAG_MATCH_CACHED;
        for (ShortcutInfo shortcut : manager.getShortcuts(flags)) {
            if (shortcut.getId().equals(id)) return label.contentEquals(shortcut.getShortLabel());
        }
        return false;
    }

    /**
     * Fills the history from the notification on the screen. LINE's process can stop while the
     * notification stays, and then the memory is empty.
     */
    private static void seed(int id, String chatId, Notification active, long now) {
        if (!chatId.equals(active.extras.getString(CHAT_ID))) return;
        for (Notification.MessagingStyle.Message message : messages(active.extras)) {
            Person person = message.getSenderPerson();
            String messageId = message.getExtras().getString(ITEM_MESSAGE_ID);
            if (isEmpty(messageId) || person == null || person.getName() == null) continue;
            String sender = person.getName().toString();
            if (HIDDEN_TITLE.equals(sender) || message.getText() == null) continue;
            // The picture of a sticker comes after its text with the same id, and replaces it.
            HISTORY.put(id, messageId, new Item(messageId, message.getText(),
                    message.getTimestamp(), sender, person.getIcon(), message.getDataUri()), now);
        }
    }

    /**
     * The name of the sender. In a group, LINE sets the conversation title, and Android then changes
     * the title of the notification to "group: sender". Thus the title is only for an OpenChat, which
     * has no person.
     */
    private static String sender(Bundle extras, Person person) {
        if (person != null && !isEmpty(person.getName())) return person.getName().toString().trim();
        return text(extras, Notification.EXTRA_TITLE);
    }

    private static Notification active(NotificationManager manager, int id) {
        for (StatusBarNotification active : manager.getActiveNotifications()) {
            if (active.getId() == id && MESSAGE_TAG.equals(active.getTag())) return active.getNotification();
        }
        return null;
    }

    private static Person self(Bundle extras) {
        Person self = extras.getParcelable(Notification.EXTRA_MESSAGING_PERSON);
        if (self != null && !isEmpty(self.getName())) return self;
        return new Person.Builder().setName("LINE").build();
    }

    private static List<Notification.MessagingStyle.Message> messages(Bundle extras) {
        Parcelable[] bundles = extras.getParcelableArray(Notification.EXTRA_MESSAGES);
        return Notification.MessagingStyle.Message.getMessagesFromBundleArray(bundles);
    }

    private static <T> T last(List<T> list) {
        return list.isEmpty() ? null : list.get(list.size() - 1);
    }

    private static String text(Bundle extras, String key) {
        CharSequence value = extras.getCharSequence(key);
        return value == null ? null : value.toString().trim();
    }

    private static boolean isEmpty(CharSequence text) {
        return text == null || text.length() == 0;
    }
}
