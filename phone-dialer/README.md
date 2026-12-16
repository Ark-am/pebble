# Phone Dialer for Pebble

Dial a number, call a contact or redial a recent watch call through
[Ark-Link](../ark-link/).

## Store artwork

- [App icon](phone-dialer-icon.png): transparent artwork matching Phone Sound Mode's charcoal, teal, and amber style.
- [Watch screenshot](phone-dialer-screenshot.png): actual 144×168 Aplite menu with Dialer, Recent calls, Favorites, and Contacts.

## Install

Phone Dialer 1.2.0 supports Aplite, Basalt, Chalk, Diorite, Emery, Flint and
Gabbro. Update both the watch app and its Android companion. Older watch
builds route requests to the separate Android project in `android/`.

1. Pair the watch in a Pebble phone app that supports PebbleKit Android 2.
2. Install [Ark-Link](https://play.google.com/store/apps/details?id=com.arkam.companion)
   on Android 7.0 or later. Enable **Phone Dialer** and allow calls.
3. Choose Contacts to browse Favorites and Contacts. On Android 12 or newer,
   link your Pebble to follow call status and manage audio and mute. Ending
   calls is available on supported phones.
4. Update **Phone Dialer** through the Pebble app and open it on the watch.

Ark-Link keeps up to 50 recently dialed numbers and their timestamps
privately on your phone. Clear the list in Ark-Link. It never reads
the system call log.

## Watch controls

- **Settings**: in the Pebble phone app, open **Phone Dialer** and tap the
  settings (gear) button. This is the only place to change these options, so
  nothing can be rearranged or switched off by accident on the watch:
  - **Theme**: Dark or Light. Until it is saved once, colour watches start
    dark and black-and-white watches start light.
  - **Main menu order**: what appears first, second, third and fourth.
    Choosing an item that is already in another place swaps the two.
  - **Touch input** (touch watches only): switch tapping and swiping on or off.
    When off, the watch uses the buttons only.
  - **Vibrate on tap** (touch watches only): a short tick when you tap a
    keypad key or the Call button.

  Saved settings reach the watch straight away if the app is open, otherwise
  the next time it opens, and the watch keeps them while the phone is away.
- **Touch** (Pebble Time 2, Pebble Round 2): menus and lists scroll with a
  swipe; tap a row to highlight it and tap it again to open it, as in the
  watch's own menus. Swipe right to go back. On the keypad, tap a key to press
  it. On the call screen, tap the buttons: microphone, audio and **End**.
- **Dialer**: a phone keypad with Delete (backspace icon), `+` and a green
  Call key along the bottom. Tap keys on touch watches. With the buttons,
  Up/Down move the highlight and Select presses the highlighted key; hold
  Up/Down to move faster. After using touch, the first button press only
  brings the highlight back. `+` is available at the beginning only. Press
  **Call** to place the call. Up from the first key wraps directly to Call.
  Numbers can contain up to 31 characters.
- **Recent calls** shows recent outgoing calls from Phone Dialer, newest
  first. Select a row to dial that number again.
- **Favorites**: phone numbers of starred contacts.
- **Contacts**: grouped by A–Z and `#`, then listed by name and number type.
  Contacts with multiple numbers appear once per number. Select a number to
  call it.

Lists contain 20 rows per page, with **More** and **Previous** for navigation.
The original Pebble and Pebble Steel (Aplite) have only about 5 KB of memory
left for the app, so there lists show 10 rows per page, the inbox is 512 bytes,
and a list covered by another window frees its rows and fetches them again
when it comes back.
Contact names are shortened to fit the watch; dialing resolves the full number
from the current contact or local list of recent calls. No number is derived from
truncated display text.

Once Android accepts the call, the watch vibrates and shows the call screen:
a microphone button and an audio button along the top, the call status, the
name, the number, and a red **End** button at the bottom. With the Pebble
linked, the status follows the call: **Calling** until the other person
answers, then **Connected** with a timer (0:42), or **On hold** while held.
Without the link it stays **Calling**. A number typed on the keypad that
belongs to a contact shows the contact's name, with the number beneath it.
On Pebble Time 2 and Pebble Round 2, a round contact picture sits above the
status: the contact's photo from the phone, or their initials on a coloured
circle when they have no photo, or a person outline for a number not in
Contacts. Press Select (or tap the
microphone) to mute or unmute; while muted it turns red-orange and is crossed
out. The audio button shows where the call is heard (**Phone**,
**Speaker**, **Headset** or **Bluetooth**); press Up (or tap it) to move the
call to the next one available. This needs the Pebble linked in Ark-Link
(Android 12 and newer). Press Down (or tap **End** on touch watches) to
hang up. Press Back to leave the screen while the call
continues on the phone. When the call ends, whether from the watch, the phone
or the other person, the watch shows **Call ended** and returns to its
watchface. Calling means Android placed the call; it does not show whether the
other person is ringing or has answered. Android owns the call screen and SIM choice.
On dual-SIM phones, set a default calling SIM or complete selection on the phone.
Use the phone itself for emergency calls. Short/service-code support depends on
Android and the carrier.

If a list shows **No response**, verify the Pebble connection and select it to
retry. **Open Ark-Link** means check the Phone Dialer feature and its
access to calls or contacts on the phone.

Selecting a contact, a recent call or the keypad's **Call** key places the
call straight away. If the phone cannot be reached at that moment, the screen
stays open with a **Call** button and Select to try again. A call is never
automatically retried after a timeout: it might already have reached the
phone. Check the phone before going back and trying again. Repeated presses
cannot create a second request for the same call.

## Build and validate

With the Pebble SDK and Node.js installed, run these commands in `phone-dialer/`.

```sh
npm ci
pebble build
```

The PBW is at `build/phone-dialer.pbw`. To build all watch updates and check
their metadata, run `python3 ../ark-link/tools/build-watches.py`.
See [Ark-Link](../ark-link/) for Android build instructions.

On a physical phone and paired watch, check each permission independently,
calls with the phone locked, previously dialed numbers, clearing the list
and any dual-SIM prompt.

## Protocol and data

The watch and companion use the AppMessage keys in `package.json`. The watch
app also has a small PebbleKit JS part, `src/pkjs/`, which only serves the
Settings page; the Pebble phone app delivers the watch's messages to both it
and the Android companion. The watch UUID is unchanged. The Android package
is shared with other Ark-am apps.

```text
Watch UUID:      8269f312-4d4c-4149-95fa-9f5042fcf467
Android package: com.arkam.companion
```

| Request | Watch sends | Phone replies |
| --- | --- | --- |
| List (`REQUEST=1`) | `LIST` (0 favorites, 1 letters, 2 contacts, 3 recents), `FILTER`, `OFFSET`, `LIMIT`, `CAPACITY` | `TOTAL`, `OFFSET`, `ITEMS`; last packet also has `FINAL` |
| Call record (`REQUEST=2`) | `ITEM_ID` (decimal string), `LIST` (3 for local recents, otherwise contacts) | `RESULT` |
| Dial number (`REQUEST=3`) | `NUMBER` (validated keypad text) | `RESULT` |
| Hang up (`REQUEST=5`) | nothing else | `RESULT` |
| Audio output (`REQUEST=6`) | `AUDIO_ROUTE` (1 phone, 2 Bluetooth, 4 headset, 8 speaker) | An audio update (below) |
| Mute (`REQUEST=7`) | `AUDIO_MUTED` (1 mute, 0 unmute) | An audio update (below) |

A successful call reply also carries `NUMBER`, the number dialled, for the call
screen; for a keypad call (`REQUEST=3`) to a number in Contacts, it also
carries `CALL_NAME`, found with `ContactsContract.PhoneLookup` (the same
matching Android's phone app uses, so formatting and country code do not
matter; it needs the Contacts permission). Every call reply carries
`COMPANION_VERSION` (2: can hang up; 3: can also switch audio; 4: can also
mute).
Companions from before hang-up send no version; the watch then says
**Update Ark-Link** when End is pressed, instead of waiting
for a reply that never comes. While that call lasts, the companion checks Android's audio mode once
a second (`MODE_IN_CALL` needs no extra permission) and, when the call ends,
sends `CALL_STATE` (0, ended) to the watch unprompted. If the phone never
reports a call, the watch is not told anything, rather than being told a live
call has ended.

With the Pebble linked, `CallControlService` also follows the call itself:
the companion sends `CALL_STATUS` (1 calling, 2 connected, 3 on hold) with
`CALL_SECONDS` (seconds since it connected) whenever the status changes, and
`CALL_STATE` 0 when Android removes the call. The watch counts the timer from
its own clock minus `CALL_SECONDS`, so the two clocks need not agree. Android
does not report when the other phone starts ringing, so that is still
"calling". The status uses its own key because watch apps from before it
treat any `CALL_STATE` as the end of the call.

On watches with room for a picture (Pebble Time 2: 64 pixels; Pebble Round 2:
48 pixels), call requests also carry `AVATAR_SIZE`. If the contact has a photo
(`PHOTO_THUMBNAIL_URI` through `PhoneLookup`, which needs the Contacts
permission), the companion crops it to a square, scales it, adds saturation,
dithers it to Pebble's 64 colours and clears the corners outside the circle
(`AvatarImage`). It then sends the pixels after the call reply, one byte per
pixel in Pebble's 8-bit format, in pieces that fit the watch's inbox: each
piece has `AVATAR_SIZE`, `AVATAR_OFFSET` (the first pixel) and `AVATAR_DATA`,
and the last also has `AVATAR_DONE`. The watch draws the photo only once every
piece has arrived; until then, or without a photo, it shows the initials. Calls
the phone receives use the Pebble's own call screen, so they show no picture.

Audio updates (`AUDIO_ROUTE`, `AUDIO_ROUTES`, the routes available as a bit
mask, and `AUDIO_MUTED`) are sent unprompted during that call: when it starts,
when the output or mute changes (on the watch or the phone), and after
`REQUEST=6` or `REQUEST=7`. They come from `CallControlService`, an
`InCallService` with no UI. Android binds such a service only for apps
allowed `MANAGE_ONGOING_CALLS`, which linking the Pebble through
`CompanionDeviceManager` with the watch profile grants (Android 12 and newer).
That role is not exclusive, so the Pebble phone app keeps its own call
handling. `AUDIO_ROUTES` of 0 with `AUDIO_ASKED` set means the phone cannot
switch audio: 1, the Pebble is not linked; 2, the phone is older than
Android 12.

The companion can end a matching call through `CallControlService` when
linked. On Android 9 or newer it can also use `TelecomManager.endCall()`
with permission to end calls. `REQUEST=4` remains reserved.

The Settings page sends `THEME` (0 dark, 1 light), `MENU_1` to `MENU_4`
(0 Dialer, 1 Recent calls, 2 Favorites, 3 Contacts), `TOUCH_ENABLED` and
`TOUCH_VIBE` straight to the watch; the companion is not involved.

Every list, call and dial request carries a persistent, incrementing `TOKEN`, echoed in the reply.
Replies to abandoned requests are ignored. The companion also deduplicates the
last 64 call tokens per service lifetime. It accepts legacy integer contact IDs;
new IDs use strings to avoid truncating Android's 64-bit provider IDs.

`ITEMS` packs `id␟title␟subtitle`, separated by `␞` (ASCII unit/record
separators). Fields are sanitized and limited to 31 UTF-8 bytes without splitting
characters. Replies respect the watch inbox capacity and wait for ACK between
packets. The watch stores only one page of each open list.

The companion resolves each selected entry by ID before placing a call.
Recent calls contain only numbers and timestamps for calls started through
Phone Dialer. Contact data and recent calls are shared with your paired
watch for the requested actions.
