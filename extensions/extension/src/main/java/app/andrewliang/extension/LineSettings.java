package app.andrewliang.extension;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The runtime switches of "[General] Andrew's Patch Setting" for LINE.
 *
 * <p>Each patch with a switch calls its method here before it changes LINE's behaviour, and does
 * nothing when the method returns false. Every switch is on by default, so a build behaves as its
 * patches were chosen until the user turns a switch off.
 *
 * <p>The {@code …Included()} methods return false here. At patch time, each patch rewrites its own
 * method to return true, and the settings patch does the same to {@link #rowIncluded()}. The screen
 * shows only the switches of the patches in the build. A stored value counts only while the
 * settings row is in the build: without the row, the user cannot turn a switch on again.
 */
public final class LineSettings {

    private LineSettings() {}

    static final String PREFERENCES = "andrew_line_settings";

    static final String KEEP_CHATS_UNREAD = "keep_chats_unread";
    static final String KEEP_UNSENT_MESSAGES = "keep_unsent_messages";
    static final String SHOW_READERS = "show_readers";
    static final String EXTERNAL_BROWSER = "external_browser";
    static final String DISABLE_VOOM = "disable_voom";
    static final String HIDE_TODAY_TAB = "hide_today_tab";
    static final String HIDE_SHOPPING_TAB = "hide_shopping_tab";
    static final String HIDE_OPENCHAT_TAB = "hide_openchat_tab";
    static final String HIDE_VOOM_TAB = "hide_voom_tab";
    static final String HIDE_WALLET_TAB = "hide_wallet_tab";
    static final String HIDE_AI_FRIENDS = "hide_ai_friends";
    static final String HIDE_COMMUNITY_BUTTON = "hide_community_button";
    static final String HIDE_CALENDAR = "hide_calendar";
    static final String HIDE_EVENTS = "hide_events";
    static final String HIDE_GIFT = "hide_gift";
    static final String HIDE_TRANSFER = "hide_transfer";
    static final String HIDE_ATTACH_TOOLS = "hide_attach_tools";
    static final String HIDE_CHAT_TIPS = "hide_chat_tips";
    static final String HIDE_LINE_AI_IMAGE_EDIT = "hide_line_ai_image_edit";
    static final String HIDE_AGENT_I = "hide_agent_i";
    static final String CUSTOM_FONT = "custom_font";
    static final String AUTO_RECORD_CALLS = "auto_record_calls";
    static final String SILENT_CALL_RECORDING = "silent_call_recording";
    static final String SAVE_CALL_RECORDINGS_TO_DEVICE = "save_call_recordings_to_device";
    static final String REMOVE_CALL_RECORDING_LIMIT = "remove_call_recording_limit";
    static final String DISABLE_PREMIUM = "disable_premium";
    static final String UNLOCK_APP_ICONS = "unlock_app_icons";
    static final String BLOCK_ANALYTICS = "block_analytics";
    static final String CHECK_MICROG_CERT = "check_microg_cert";

    /** The resource name of the row title. The settings patch adds it to strings.xml. */
    private static final String TITLE_RESOURCE = "andrew_patch_settings";

    /** A gear like the other Settings row icons. The settings patch adds it. */
    private static final String ICON_RESOURCE = "andrew_ic_settings";

    // keepunsent reads its switch on the database path of each unsent message, so the values are
    // read from storage once and then kept here. Only the settings screen writes them.
    private static final Map<String, Boolean> VALUES = new ConcurrentHashMap<>();

    public static boolean keepChatsUnread() {
        return isOn(KEEP_CHATS_UNREAD);
    }

    public static boolean keepUnsentMessages() {
        return isOn(KEEP_UNSENT_MESSAGES);
    }

    public static boolean showReaders() {
        return isOn(SHOW_READERS);
    }

    public static boolean externalBrowser() {
        return isOn(EXTERNAL_BROWSER);
    }

    public static boolean disableVoom() {
        return isOn(DISABLE_VOOM);
    }

    public static boolean hideTodayTab() {
        return isOn(HIDE_TODAY_TAB);
    }

    public static boolean hideShoppingTab() {
        return isOn(HIDE_SHOPPING_TAB);
    }

    public static boolean hideOpenChatTab() {
        return isOn(HIDE_OPENCHAT_TAB);
    }

    public static boolean hideVoomTab() {
        return isOn(HIDE_VOOM_TAB);
    }

    public static boolean hideWalletTab() {
        return isOn(HIDE_WALLET_TAB);
    }

    public static boolean hideAiFriends() {
        return isOn(HIDE_AI_FRIENDS);
    }

    public static boolean hideCommunityButton() {
        return isOn(HIDE_COMMUNITY_BUTTON);
    }

    public static boolean hideCalendar() {
        return isOn(HIDE_CALENDAR);
    }

    public static boolean hideEvents() {
        return isOn(HIDE_EVENTS);
    }

    public static boolean hideGift() {
        return isOn(HIDE_GIFT);
    }

    public static boolean hideTransfer() {
        return isOn(HIDE_TRANSFER);
    }

    /**
     * Removes the hidden tiles from the set of "+" attach-menu tile types. LINE 26.17.1 and later
     * show a built-in tile only if its type is in this set. The types are enum constants, and
     * their names are not obfuscated. Called by the patch.
     */
    public static void hideAttachTiles(Set<?> types) {
        for (Iterator<?> it = types.iterator(); it.hasNext(); ) {
            String name = ((Enum<?>) it.next()).name();
            if (("GIFT".equals(name) && hideGiftIncluded() && hideGift())
                    || ("PAY".equals(name) && hideTransferIncluded() && hideTransfer())
                    || ("CALENDAR".equals(name) && hideCalendarIncluded() && hideCalendar())) {
                it.remove();
            }
        }
    }

    public static boolean hideAttachTools() {
        return isOn(HIDE_ATTACH_TOOLS);
    }

    public static boolean hideChatTips() {
        return isOn(HIDE_CHAT_TIPS);
    }

    public static boolean hideLineAiImageEdit() {
        return isOn(HIDE_LINE_AI_IMAGE_EDIT);
    }

    public static boolean hideAgentI() {
        return isOn(HIDE_AGENT_I);
    }

    public static boolean customFont() {
        return isOn(CUSTOM_FONT);
    }

    public static boolean autoRecordCalls() {
        return isOn(AUTO_RECORD_CALLS);
    }

    public static boolean silentCallRecording() {
        return isOn(SILENT_CALL_RECORDING);
    }

    public static boolean saveCallRecordingsToDevice() {
        return isOn(SAVE_CALL_RECORDINGS_TO_DEVICE);
    }

    public static boolean removeCallRecordingLimit() {
        return isOn(REMOVE_CALL_RECORDING_LIMIT);
    }

    public static boolean disablePremium() {
        return isOn(DISABLE_PREMIUM);
    }

    public static boolean unlockAppIcons() {
        return isOn(UNLOCK_APP_ICONS);
    }

    /** The App icon gate: true while the switch is on, and the value LINE computed while it is off. */
    public static boolean unlockAppIcons(boolean available) {
        return available || unlockAppIcons();
    }

    public static boolean checkMicrogCert() {
        return isOn(CHECK_MICROG_CERT);
    }

    public static boolean blockAnalytics() {
        return isOn(BLOCK_ANALYTICS);
    }

    // The patches that clear a "shown" boolean in place call these: they give false while the
    // switch is on, and the value LINE computed while it is off.

    public static boolean hideAiFriends(boolean shown) {
        return shown && !hideAiFriends();
    }

    public static boolean hideCalendar(boolean shown) {
        return shown && !hideCalendar();
    }

    public static boolean hideCommunityButton(boolean shown) {
        return shown && !hideCommunityButton();
    }

    public static boolean hideEvents(boolean shown) {
        return shown && !hideEvents();
    }

    public static boolean hideChatTips(boolean shown) {
        return shown && !hideChatTips();
    }

    public static boolean disablePremium(boolean shown) {
        return shown && !disablePremium();
    }

    /** The LINE AI entry point list: empty while the switch is on. */
    public static List<?> hideLineAiImageEdit(List<?> entries) {
        return hideLineAiImageEdit() ? Collections.emptyList() : entries;
    }

    public static boolean hideAgentI(boolean shown) {
        return shown && !hideAgentI();
    }

    /**
     * The main Settings list without the rows that have the key {@code key} while the switch is
     * on. The row key is a String field of the obfuscated row class, so each String field is
     * compared. The original list is not changed.
     */
    public static List<?> hideAgentI(List<?> rows, String key) {
        if (rows == null || key == null || !hideAgentI()) return rows;
        ArrayList<Object> result = null;
        for (int i = 0; i < rows.size(); i++) {
            Object row = rows.get(i);
            if (hasStringField(row, key)) {
                if (result == null) result = new ArrayList<>(rows.subList(0, i));
            } else if (result != null) {
                result.add(row);
            }
        }
        return result == null ? rows : result;
    }

    private static boolean hasStringField(Object row, String value) {
        if (row == null) return false;
        for (Class<?> type = row.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (field.getType() != String.class || Modifier.isStatic(field.getModifiers())) continue;
                try {
                    field.setAccessible(true);
                    if (value.equals(field.get(row))) return true;
                } catch (Throwable ignored) {
                    // Keep the row if a field cannot be read.
                }
            }
        }
        return false;
    }

    /** The Font page list syncs from LINE's server only while the custom font switch is off. */
    public static boolean customFont(boolean sync) {
        return sync && !customFont();
    }

    // The patches rewrite these methods to return true. Keep each one a plain "return false".

    static boolean rowIncluded() {
        return false;
    }

    static boolean keepChatsUnreadIncluded() {
        return false;
    }

    static boolean keepUnsentMessagesIncluded() {
        return false;
    }

    static boolean showReadersIncluded() {
        return false;
    }

    static boolean externalBrowserIncluded() {
        return false;
    }

    static boolean disableVoomIncluded() {
        return false;
    }

    static boolean hideTodayTabIncluded() {
        return false;
    }

    static boolean hideShoppingTabIncluded() {
        return false;
    }

    static boolean hideOpenChatTabIncluded() {
        return false;
    }

    static boolean hideVoomTabIncluded() {
        return false;
    }

    static boolean hideWalletTabIncluded() {
        return false;
    }

    static boolean hideAiFriendsIncluded() {
        return false;
    }

    static boolean hideCommunityButtonIncluded() {
        return false;
    }

    static boolean hideCalendarIncluded() {
        return false;
    }

    static boolean hideEventsIncluded() {
        return false;
    }

    static boolean hideGiftIncluded() {
        return false;
    }

    static boolean hideTransferIncluded() {
        return false;
    }

    static boolean hideAttachToolsIncluded() {
        return false;
    }

    static boolean hideChatTipsIncluded() {
        return false;
    }

    static boolean hideLineAiImageEditIncluded() {
        return false;
    }

    static boolean hideAgentIIncluded() {
        return false;
    }

    static boolean customFontIncluded() {
        return false;
    }

    static boolean autoRecordCallsIncluded() {
        return false;
    }

    static boolean silentCallRecordingIncluded() {
        return false;
    }

    static boolean saveCallRecordingsToDeviceIncluded() {
        return false;
    }

    static boolean removeCallRecordingLimitIncluded() {
        return false;
    }

    static boolean disablePremiumIncluded() {
        return false;
    }

    static boolean unlockAppIconsIncluded() {
        return false;
    }

    static boolean blockAnalyticsIncluded() {
        return false;
    }

    static boolean checkMicrogCertIncluded() {
        return false;
    }

    static boolean isOn(String key) {
        if (!rowIncluded()) return true;
        Boolean value = VALUES.get(key);
        if (value != null) return value;
        SharedPreferences preferences = preferences();
        boolean stored = preferences == null || preferences.getBoolean(key, true);
        VALUES.put(key, stored);
        return stored;
    }

    static void set(String key, boolean on) {
        VALUES.put(key, on);
        SharedPreferences preferences = preferences();
        // Written at once, because a user can close LINE right after a change.
        if (preferences != null) preferences.edit().putBoolean(key, on).commit();
    }

    /** The string id of the row title, or 0 if the resource is missing. Called by the patch. */
    public static int titleId() {
        return identifier(TITLE_RESOURCE, "string");
    }

    /** The icon of the row. Called by the patch. */
    public static Integer iconId() {
        return identifier(ICON_RESOURCE, "drawable");
    }

    /**
     * Gives the rows of LINE's Settings list with {@code row} below the row at {@code index}, or
     * first if {@code index} is not in the list. Called by the patch, which finds the "Profile" row
     * and builds {@code row} from the "About LINE" row.
     */
    public static List<Object> insertRow(List<Object> rows, int index, Object row) {
        ArrayList<Object> result = new ArrayList<>(rows);
        result.add(index >= 0 && index < rows.size() ? index + 1 : 0, row);
        return result;
    }

    private static int identifier(String name, String type) {
        Context context = application();
        return context == null ? 0 : context.getResources().getIdentifier(name, type, context.getPackageName());
    }

    private static SharedPreferences preferences() {
        Context context = application();
        return context == null ? null : context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }

    static Application application() {
        try {
            return (Application) Class.forName("android.app.ActivityThread")
                    .getMethod("currentApplication")
                    .invoke(null);
        } catch (Throwable t) {
            return null;
        }
    }
}
