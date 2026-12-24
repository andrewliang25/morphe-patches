# LINE message notifications

How LINE posts and removes a message notification, and the patch that groups the messages of a chat. See [README.md](README.md) for the other LINE docs.

## "[Notification] Show recent messages by chat in notifications" (`patches/line/groupnotifications/`)

Read statically from the patched `arm64-v8a` APKs of `patched-apps` (releases 98, 106 and 109), for
LINE 26.19.0, 26.19.2 and 26.20.0. No patch in those builds changes the notification code. Names are
from 26.19.2.

The patch is device-tested on a Pixel 10 (Android 17, LINE 26.19.2). The tests covered these items:

- The messages of a chat in one notification, and the sender of each message in a group.
- The "Conversations" section.
- Stickers, and the picture of the group in the header.

26.19.0 and 26.20.0 are read statically only.

### One sender for both message paths

| Step | FCM (LINE is closed) | LEGY (LINE is open or in the background) |
|---|---|---|
| Makes the message data (`j34.h`) | `uj8.l` | `yi8.b` |
| Builds the notification | `k34.i` (`MessageNotificationRegistrant`) | the same |
| Posts it | `yi8.l.g` → `h34.f.b` | the same |

`h34.f.b(tag, id, summaryId, builder, wearable)` calls androidx `NotificationManagerCompat.notify`
two times: for the notification, and then for the group summary (no tag, id 16880000). Friend
requests, invitations, backups, reactions and missed calls use the same sender. Thus the tag must
decide what the patch changes.

The sender class has the same shape in the three versions: `h34.f` (26.19.0 and 26.19.2) and `f34.e`
(26.20.0). The fingerprint uses the string `EXCLUDED_NOTIFICATION` and the
signature of the `notify` call.

### What a message notification holds

| Field | Value |
|---|---|
| Tag and id | `NOTIFICATION_TAG_MESSAGE`, and the hash code of the chat id. One slot for each chat, so a new message replaces the old one. |
| Channel and category | `jp.naver.line.android.notification.NewMessages`, or `…GeneralNotifications` when LINE updates a message that it already posted. The category is `msg`. |
| `line.chat.id`, `line.message.id` | The chat id and the message id. The first letter of the chat id gives the type: `u` person, `c` group, `r` room, `m` OpenChat, `t` OpenChat thread. |
| `line.sticker.id`, `line.sticker.url` | Only for a sticker, and only when "Show message content" is on. The id is a long. The address is the PNG on LINE's public sticker server. The notification holds no picture. |
| Title | The sender. For the start of a group call, the chat. In a group, LINE also sets the conversation title, and Android then changes the title to "group: sender". Read the sender from the person of the message. |
| Subtext | The name of the group or OpenChat. LINE sets it for a group only on Android 12 and later. |
| Style | `MessagingStyle` with one message. An OpenChat has `BigTextStyle`. |
| Large icon | The sender. In an OpenChat, the picture of the chat. |
| Shortcut id | The chat id, but not for an OpenChat. The shortcut is not long-lived (see "The Conversations section"). |
| Buttons | Mute chat and Reply. "Mark all as read" is an *invisible* action, for Android Auto and similar. LINE shows no button for it on the phone. |

### Notifications that the patch leaves alone

- **Missed call** (`k34.s`): tag `NOTIFICATION_TAG_MISSED_CALL`. Its channel and category are those of
  a message, so do not use them to find messages.
- **Incoming and current calls:** `com.linecorp.voip2.common.notification` posts them without the
  shared sender.
- **Reactions, chat music, invitations and OpenChat events:** their own `NOTIFICATION_TAG_…` tags.
- **Uploads and backups:** no tag, or no shared sender.
- **`r61.c`** uses the message tag, but has no `line.message.id`. The patch needs both ids.

### When LINE removes it

`h34.f.a(tag, id, summaryId, group)` removes a notification and, if it was the last one, the group
summary. LINE calls it when the chat is read and after a reply from the notification is sent. The
patch clears the chat there. These cases do not reach it:

- The user swipes the notification away or taps it, and the bulk removals of LINE. Before each
  message, the patch looks at the active notifications. If the notification of the chat is gone, it
  starts with an empty history.
- LINE's process stops while the notification stays. The patch then reads the messages back from the
  notification on the screen.

### The Conversations section

Android shows a notification in "Conversations", above the others, only if it has `MessagingStyle`
and names an enabled, **long-lived** shortcut of the app (`ShortcutHelper.isConversationShortcut` and
`NotificationRecord.isConversation` in the Android 15 system code). LINE fails the second rule. Its
androidx shortcut builder (`j7.c.h`) always calls `setLongLived(false)`, and its registrar
(`nc8.b`, `AppShortcutRegistrar`) publishes only some recent chats. Thus the first test build, which
kept LINE's shortcut id, showed the chats among the other notifications (Pixel 10, Android 17).

The extension publishes its own shortcut, `andrew_chat_<chat id>`, before it posts:

- **Its own id,** so LINE does not replace it with one that is not long-lived.
- **A locus id.** The cleanup of `nc8.b` removes each dynamic shortcut that it does not know, but it
  skips one with a locus id.
- **Rank 100.** LINE's actions use ranks up to 4, so they stay first in the menu of the app icon.
- **The intent** opens `jp.naver.line.android.activity.shortcut.ShortcutLauncherActivity`, as LINE's
  own chat shortcut does. The extra `shortcutType` is `chatmid`, `chatgroup` or `chatsquare`. The
  names are the same in the three versions. An OpenChat thread (`t…`) also uses `chatsquare`: the
  launcher looks a thread id up in LINE's thread table and opens the chat (static check only).
- **The picture** is the person, the OpenChat, or the picture of the group (see below). A new
  picture of a group publishes the shortcut again.

If the shortcut fails, the notification is still grouped, outside the section.

### The picture of a group

LINE's large icon of a group notification is the newest sender, so the header of the grouped
notification showed that person. The patch shows the picture of the group in the header, and each
message keeps the picture of its sender.

LINE has its own loader for the picture of a chat, and uses it only for the start of a group call:
`k34.n` (`MessageNotificationRegistrant$getIconBitmap$2`) calls `yi8.t.a(new yi8.t(context), chatId,
null)`. It returns a `Bitmap` and can wait up to 3 seconds. The helper is `yi8.s` in
26.19.0 and `vi8.q` in 26.20.0. The
fingerprint uses the string `LINEAND-201318` and the shape of the method, and the patch takes the
static call that returns a `Bitmap`. It fills in `LineNotificationEnhancer.chatPicture`.

The loader goes through LINE's own image cache (Glide, in memory and on disk). The key holds the
picture path from LINE's database, so a new picture of the group shows at the next message. A group
without a picture gets LINE's default picture, and a room gets the pictures of its members.

The extension calls the loader for each message of a group or a room, never for a person or an
OpenChat. It calls it before it takes its lock, on LINE's thread, as LINE itself loads the picture of
the sender. The extension keeps no picture of its own, except the one posted with the last message
of a chat, for a sticker that comes later. If the loader fails, the header shows no picture, and
Android shows the faces of the senders.

### Stickers (`NotificationStickers`)

LINE shows only a text such as "sent a sticker". The extension adds the picture:

1. It posts the text at once, so a slow network never delays a notification.
2. It downloads the PNG in the background, from `line.sticker.url`. LINE sets this address with the
   sticker id. It connects only to LINE's sticker servers with https, also after a redirect. It
   refuses a file that is not a PNG, is larger than 2 MB, or is wider or taller than 2048 px. It
   never reads an address from a message.
3. It saves the file in `cache/external_share/andrew_stickers`, and keeps the 50 newest. LINE's
   `LineCommonFileProvider` shares `external_share` in the three versions, so the patch changes no
   manifest. Android draws the notification in another process and needs a `content://` address.
   The extension also gives `com.android.systemui` the right to read the file, because the right
   that Android gives with the notification is not enough on every version.
4. It posts the notification again with `FLAG_ONLY_ALERT_ONCE`, so there is no second sound. It does
   not do this if the chat was read or the notification is gone.

Android draws a message with a picture without its text, so the text and the picture are two messages
with the same id. LINE's cancel runs before the hook of the patch. If a sticker arrives between the
two, the hook removes the notification again.

The switch "Show stickers in notifications" turns off the download and the pictures.

### Rules of the extension (`LineNotificationEnhancer`)

- **Never lose a notification.** The extension runs before LINE's call. If it posts the grouped
  notification, it returns null and the patch skips LINE's call. If not, or if anything fails, LINE's
  own call posts LINE's notification. `recoverBuilder` changes the notification that it gets, so the
  extension gives it a copy.
- **The message id decides.** The same id replaces the old text in its place, because LINE posts a
  message again when its text arrives late. Two ids with the same text are two messages.
- **The sender is the person of the message,** not the title (see the table above). Only an OpenChat
  has no person, and its title is the sender.
- **Hidden content stays hidden.** When "Show message content" is off, the sender is `LINE`. The patch
  then posts LINE's notification and clears the chat.
- **Messages are in memory only.** It keeps 8 messages for each chat. It saves no message and sends
  none. Android keeps the name and the picture of the chat in the shortcut. The pictures of stickers
  are in the cache of LINE, and the download tells LINE's sticker server which sticker it is.

### Limits

- A message that the sender unsends stays in the notification until LINE removes the notification.
- When another device reads only some of the messages, LINE keeps the notification, and the patch
  keeps all its messages.
- An OpenChat notification has no picture of the sender, so Android draws the first letter.
- When the picture of a group is not in LINE's cache, its download delays the notification, as
  LINE's own picture of the sender does.
- On Android 11, a group notification has no name of the group.
- An animated sticker shows as a still picture. A sticker with custom text shows without that text.
- A photo has no picture in the notification, because LINE gives no address for it.
- An emoji sent alone shows as LINE's text ("sent a sticker."), because LINE gives no sticker id for it.
