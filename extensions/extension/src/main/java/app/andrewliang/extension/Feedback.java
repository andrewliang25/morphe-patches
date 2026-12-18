package app.andrewliang.extension;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

/** Shows a short message (toast) to the user from any thread. */
final class Feedback {

    private Feedback() {}

    private static final String TAG = "AndrewFeedback";

    static void show(Context applicationContext, String text, boolean longToast) {
        if (applicationContext == null || text == null) return;

        try {
            new Handler(Looper.getMainLooper()).post(() -> {
                // This runs on the main thread, so it has its own guard. An exception here
                // reaches the looper and stops the app.
                try {
                    Toast.makeText(
                        applicationContext,
                        text,
                        longToast ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT
                    ).show();
                } catch (Throwable t) {
                    Log.w(TAG, "could not show a message", t);
                }
            });
        } catch (Throwable t) {
            Log.w(TAG, "could not reach the main thread", t);
        }
    }
}
