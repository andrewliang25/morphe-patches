package app.andrewliang.extension;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * The background threads of the notification patch: sticker downloads and chat pictures. Two threads
 * that stop when idle. With too many tasks at once, the others are dropped and the notification
 * stays as it is.
 */
final class NotificationWorker {

    private NotificationWorker() {}

    static final ThreadPoolExecutor POOL = new ThreadPoolExecutor(2, 2, 10, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(20), task -> {
                Thread thread = new Thread(task, "andrew-notifications");
                thread.setDaemon(true);
                return thread;
            }, new ThreadPoolExecutor.DiscardPolicy());

    static {
        POOL.allowCoreThreadTimeOut(true);
    }

    static void run(Runnable task) {
        POOL.execute(task);
    }
}
