/*
 * Adapted from Sidepeek (https://github.com/Sidepeekapp/Sidepeek), GPL-3.0.
 * Copyright (C) 2026 Sidepeek developers
 *
 * Source: MessageStore.kt. Changes (2026-12-16): rewritten from Kotlin to Java, kept in memory only,
 * limited to the last messages of each chat, and a message that LINE posts again replaces the old
 * copy. The text, sender and time rules for notifications without a message id are left out.
 */
package app.andrewliang.extension;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The last messages of each chat notification, oldest first. It is in memory only. It has no Android
 * types, so that it can run outside a phone. The caller holds the lock.
 */
final class NotificationHistory<T> {

    /**
     * How long the store trusts itself over the list of active notifications. Android adds a new
     * notification to that list a moment after {@code notify()} returns, and removes a cancelled
     * one a moment after {@code cancel()} returns.
     */
    static final long SETTLE_MS = 2000;

    private final int maxMessages;
    private final int maxChats;

    private static final class Chat<T> {
        final LinkedHashMap<String, T> messages = new LinkedHashMap<>();
        long postedAt;
    }

    private final LinkedHashMap<Integer, Chat<T>> chats = new LinkedHashMap<>(16, 0.75f, true);
    private final Map<Integer, Long> clearedAt = new LinkedHashMap<>();

    NotificationHistory(int maxMessages, int maxChats) {
        this.maxMessages = maxMessages;
        this.maxChats = maxChats;
    }

    /**
     * Drops the messages of a chat whose notification is gone: the user swiped it away, or tapped it.
     * LINE does not report these.
     */
    void sync(int id, boolean active, long now) {
        Chat<T> chat = chats.get(id);
        if (chat != null && !active && now - chat.postedAt >= SETTLE_MS) chats.remove(id);
    }

    /** True if the store has nothing for the chat and the active notification can fill it. */
    boolean needsSeed(int id, long now) {
        Long cleared = clearedAt.get(id);
        return !chats.containsKey(id) && (cleared == null || now - cleared >= SETTLE_MS);
    }

    /** Adds a message, or replaces it in its place if LINE posts the same message id again. */
    void put(int id, String messageId, T message, long now) {
        Chat<T> chat = chats.get(id);
        if (chat == null) {
            chat = new Chat<>();
            chats.put(id, chat);
            trim(chats, maxChats);
        }
        chat.messages.put(messageId, message);
        trim(chat.messages, maxMessages);
        chat.postedAt = now;
    }

    /** Changes a message that is in the history. The chat does not count as posted again. */
    void replace(int id, String messageId, T message) {
        Chat<T> chat = chats.get(id);
        if (chat != null && chat.messages.containsKey(messageId)) chat.messages.put(messageId, message);
    }

    T get(int id, String messageId) {
        Chat<T> chat = chats.get(id);
        return chat == null ? null : chat.messages.get(messageId);
    }

    List<T> messages(int id) {
        Chat<T> chat = chats.get(id);
        return chat == null ? new ArrayList<>() : new ArrayList<>(chat.messages.values());
    }

    void clear(int id, long now) {
        chats.remove(id);
        clearedAt.remove(id);
        clearedAt.put(id, now);
        trim(clearedAt, maxChats);
    }

    private static void trim(Map<?, ?> map, int max) {
        Iterator<?> keys = map.keySet().iterator();
        while (map.size() > max) {
            keys.next();
            keys.remove();
        }
    }
}
