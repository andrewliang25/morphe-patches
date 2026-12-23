/*
 * Adapted from Sidepeek (https://github.com/Sidepeekapp/Sidepeek), GPL-3.0.
 * Copyright (C) 2026 Sidepeek developers
 *
 * Source: LineListenerService.kt, Notifier.kt and ConversationTitles.kt. Changes (2026-12-16):
 * rewritten from Kotlin to Java for use in LINE's own process, with the Android framework classes
 * only. It edits LINE's notification before LINE posts it, so there is no listener, no second
 * notification and no hidden one. The store on disk, the picture comparison and the support for
 * other apps are left out. The sticker download is in NotificationStickers.java and the shortcuts in
 * NotificationShortcuts.java. The picture of a group comes from LINE's own loader and its image
 * cache. The shortcut opens the chat through LINE's own activity.
 */
package app.andrewliang.extension;

import android.app.Application;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.Person;
import android.content.Context;
import android.content.LocusId;
import android.graphics.Bitmap;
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
     * LINE's shortcut launcher. LINE uses {@code chatmid} for a room too. An OpenChat thread uses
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

    private static final int MAX_MESSAGES = 8;
    private static final int MAX_CHATS = 100;

    /** How long to wait for a new notification in Android's list, if a download is faster than it. */
    private static final int REFRESH_TRIES = 4;
    private static final long REFRESH_WAIT_MS = 500;

    /** The chats whose last LINE notification is kept for a sticker that comes later. */
    private static final int MAX_LATEST = 20;

    /** LINE's notification of the last message of a chat, and the picture of the group posted with it. */
    private static final class Latest {
        final Notification stock;
        final Bitmap groupPicture;

        Latest(Notification stock, Bitmap groupPicture) {
            this.stock = stock;
            this.groupPicture = groupPicture;
        }
    }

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

    /** The lock of the history and of {@link NotificationShortcuts}. */
    static final Object LOCK = HISTORY;

    /** LINE's own notification of the last message of a chat. The lock is {@link #HISTORY}. */
    private static final Map<Integer, Latest> LATEST = new LinkedHashMap<Integer, Latest>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, Latest> eldest) {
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
        Application app = LineSettings.application();
        if (app == null) return notification;
        // Outside the lock: LINE's loader can wait for the network.
        Bitmap groupPicture = groupPicture(app, notification);
        // LINE posts from more than one thread. The lock keeps the newest message last. The Android
        // calls in it stay there: the check of the active notification, the shortcut that must
        // exist before the post, and the post itself.
        synchronized (HISTORY) {
            REFRESHED.remove(id);
            LATEST.remove(id);
            try {
                NotificationManager manager =
                        (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);
                Notification grouped = group(app, manager, id, notification, groupPicture);
                if (grouped != null) {
                    manager.notify(tag, id, grouped);
                    LATEST.put(id, new Latest(notification, groupPicture));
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
    private static Notification group(Context context, NotificationManager manager, int id, Notification stock,
            Bitmap groupPicture) {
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
        Notification grouped = build(context, stock, chatId, items, groupPicture);
        Log.d(TAG, "Grouped id=" + id + " messages=" + items.size()
                + " conversation=" + (grouped.getShortcutId() != null && grouped.getShortcutId().startsWith(NotificationShortcuts.SHORTCUT_PREFIX)));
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
                Latest latest = LATEST.get(id);
                if (latest == null || !LineSettings.groupNotifications()) return;
                // Not on the screen: the user removed it, or Android has not listed it yet.
                if (active(manager, id) == null) continue;
                if (!change.getAsBoolean()) return;
                Notification grouped = build(context, latest.stock, latest.stock.extras.getString(CHAT_ID),
                        HISTORY.messages(id), latest.groupPicture);
                // No second sound. "setSilent" also takes back a heads-up that is on the screen.
                grouped.flags |= Notification.FLAG_ONLY_ALERT_ONCE;
                manager.notify(MESSAGE_TAG, id, grouped);
                REFRESHED.add(id);
                Log.d(TAG, "Added " + what + " id=" + id);
                return;
            }
        }
    }

    private static Notification build(Context context, Notification stock, String chatId, List<Item> items,
            Bitmap groupPicture) {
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
                : groupPicture == null ? null : Icon.createWithBitmap(groupPicture);
        // A null picture (LINE's loader failed) removes LINE's icon, which is the sender. Android then
        // shows the faces of the senders, not one sender as the picture of the group.
        if (type.hasGroupPicture()) builder.setLargeIcon(picture);
        String shortcutId = NotificationShortcuts.publish(context, chatId, isEmpty(label) ? HIDDEN_TITLE : label, picture,
                isGroup ? null : people.get(newest.sender), type.hasGroupPicture() ? groupPicture : null);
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
     * The picture of a group or a room from LINE's own loader, which uses LINE's image cache. LINE
     * gives its default picture to a group without one, and the pictures of the members to a room.
     * Null for another chat, or if the loader fails.
     */
    private static Bitmap groupPicture(Context context, Notification stock) {
        String chatId = stock.extras.getString(CHAT_ID);
        if (!LineSettings.groupNotifications() || isEmpty(chatId) || !ChatType.of(chatId).hasGroupPicture()) {
            return null;
        }
        try {
            return chatPicture(context, chatId, null, null);
        } catch (Throwable t) {
            Log.e(TAG, "Could not load the picture of a group", t);
            return null;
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

    static boolean isEmpty(CharSequence text) {
        return text == null || text.length() == 0;
    }
}
