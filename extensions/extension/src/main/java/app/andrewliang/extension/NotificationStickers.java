/*
 * Adapted from Sidepeek (https://github.com/Sidepeekapp/Sidepeek), GPL-3.0.
 * Copyright (C) 2026 Sidepeek developers
 *
 * Source: StickerLoader.kt and Notifier.kt. Changes (2026-12-18): rewritten from Kotlin to Java for
 * use in LINE's own process. It reads only LINE's two sticker extras, it tries two addresses and not
 * a list of guesses, it keeps the newest files only, and LINE's own file provider shares them.
 */
package app.andrewliang.extension;

import android.content.Context;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * The picture of a sticker in a notification. LINE gives only the id and the address of the sticker,
 * so this class downloads the picture from LINE's sticker server and keeps it in LINE's cache.
 * Android draws the notification in another process, so it needs a file that LINE can share.
 */
final class NotificationStickers {

    private NotificationStickers() {}

    private static final String TAG = "AndrewNotification";

    /** Every sticker is a PNG. An animated one shows its first picture. */
    static final String MIME = "image/png";
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};

    private static final String STICKER_ID = "line.sticker.id";
    private static final String STICKER_URL = "line.sticker.url";

    /** LINE's file provider shares the folder "external_share" of the cache under this name. */
    private static final String SHARED_FOLDER = "external_share";
    private static final String SHARED_NAME = "external-share-primary";
    private static final String FOLDER = "andrew_stickers";

    /** Only these hosts, and only with https. The address must not lead the phone to another server. */
    private static final String[] HOSTS = {"line-scdn.net", "line-cdn.net", "line.naver.jp"};

    private static final int MAX_FILES = 50;
    private static final int MAX_BYTES = 2 * 1024 * 1024;
    private static final int MAX_SIDE = 2048;
    private static final int MAX_REDIRECTS = 3;
    private static final int TIMEOUT_MS = 8000;

    /** The sticker of the message in LINE's notification, or 0. */
    static long id(Bundle extras) {
        return extras.getLong(STICKER_ID, 0);
    }

    /** The address to share with Android of a sticker that is already in the cache, or null. */
    static Uri cached(Context context, long id) {
        File file = file(context, id);
        if (!file.isFile()) return null;
        // The oldest files go first, so a sticker that is in use becomes new again.
        file.setLastModified(System.currentTimeMillis());
        return share(context, file);
    }

    /** Downloads a sticker in the background, and then runs {@code done} if the picture is there. */
    static void download(Context context, long id, Bundle extras, Runnable done) {
        Set<String> addresses = new LinkedHashSet<>();
        String address = extras.getString(STICKER_URL);
        if (address != null) addresses.add(address);
        addresses.add("https://stickershop.line-scdn.net/stickershop/v1/sticker/" + id + "/android/sticker.png");
        NotificationWorker.run(() -> {
            try {
                if (cached(context, id) != null || downloadFirst(context, id, addresses)) done.run();
            } catch (Throwable t) {
                Log.e(TAG, "Could not show a sticker", t);
            }
        });
    }

    private static boolean downloadFirst(Context context, long id, Set<String> addresses) {
        for (String address : addresses) {
            try {
                save(context, id, read(address));
                return true;
            } catch (Exception e) {
                // Without the address: it tells which sticker the user got.
                Log.w(TAG, "Could not download a sticker: " + e.getClass().getSimpleName());
            }
        }
        return false;
    }

    private static byte[] read(String address) throws IOException {
        URL url = new URL(address);
        for (int i = 0; i <= MAX_REDIRECTS; i++) {
            if (!isAllowed(url)) throw new IOException("not a sticker server");
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            try {
                // Each new address must pass the check above.
                connection.setInstanceFollowRedirects(false);
                connection.setConnectTimeout(TIMEOUT_MS);
                connection.setReadTimeout(TIMEOUT_MS);
                int code = connection.getResponseCode();
                String location = connection.getHeaderField("Location");
                if (code >= 300 && code < 400 && location != null) {
                    url = new URL(url, location);
                    continue;
                }
                if (code != HttpURLConnection.HTTP_OK) throw new IOException("HTTP " + code);
                try (InputStream in = connection.getInputStream()) {
                    return readAll(in);
                }
            } finally {
                connection.disconnect();
            }
        }
        throw new IOException("too many redirects");
    }

    static boolean isAllowed(URL url) {
        if (!"https".equals(url.getProtocol()) || url.getUserInfo() != null) return false;
        if (url.getPort() != -1 && url.getPort() != 443) return false;
        String host = url.getHost().toLowerCase(Locale.ROOT);
        for (String allowed : HOSTS) {
            if (host.equals(allowed) || host.endsWith("." + allowed)) return true;
        }
        return false;
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[16 * 1024];
        for (int count; (count = in.read(buffer)) != -1; ) {
            out.write(buffer, 0, count);
            if (out.size() > MAX_BYTES) throw new IOException("too large");
        }
        return out.toByteArray();
    }

    private static void save(Context context, long id, byte[] picture) throws IOException {
        if (picture.length < PNG.length || !Arrays.equals(Arrays.copyOf(picture, PNG.length), PNG)) {
            throw new IOException("not a PNG");
        }
        BitmapFactory.Options size = new BitmapFactory.Options();
        size.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(picture, 0, picture.length, size);
        if (size.outWidth <= 0 || size.outHeight <= 0
                || size.outWidth > MAX_SIDE || size.outHeight > MAX_SIDE) {
            throw new IOException("not a sticker picture");
        }
        File file = file(context, id);
        File folder = file.getParentFile();
        if (!folder.isDirectory() && !folder.mkdirs() && !folder.isDirectory()) {
            throw new IOException("no cache folder");
        }
        // Renamed when it is complete, so Android never reads half a file.
        File part = File.createTempFile("sticker", null, folder);
        try {
            try (OutputStream out = new FileOutputStream(part)) {
                out.write(picture);
            }
            if (!part.renameTo(file)) throw new IOException("could not rename");
        } finally {
            part.delete();
        }
        trim(folder);
    }

    private static void trim(File folder) {
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".png"));
        if (files == null || files.length <= MAX_FILES) return;
        // The times are read once: another thread can change them during the sort.
        long[][] order = new long[files.length][];
        for (int i = 0; i < files.length; i++) order[i] = new long[] {files[i].lastModified(), i};
        Arrays.sort(order, (a, b) -> Long.compare(a[0], b[0]));
        for (int i = 0; i < files.length - MAX_FILES; i++) files[(int) order[i][1]].delete();
    }

    private static File file(Context context, long id) {
        return new File(context.getCacheDir(), SHARED_FOLDER + "/" + FOLDER + "/" + id + ".png");
    }

    /** Null if LINE's file provider does not give the file back. The message then stays text. */
    private static Uri share(Context context, File file) {
        Uri uri = new Uri.Builder().scheme("content")
                .authority(context.getPackageName() + ".line.common.FileProvider")
                .appendPath(SHARED_NAME).appendPath(FOLDER).appendPath(file.getName()).build();
        try (ParcelFileDescriptor opened = context.getContentResolver().openFileDescriptor(uri, "r")) {
            if (opened == null) return null;
        } catch (Exception e) {
            Log.w(TAG, "Could not share a sticker: " + e.getClass().getSimpleName());
            return null;
        }
        try {
            // Android also gives this right when it gets the notification. Sidepeek does both.
            context.grantUriPermission("com.android.systemui", uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception e) {
            Log.w(TAG, "Could not grant a sticker: " + e.getClass().getSimpleName());
        }
        return uri;
    }
}
