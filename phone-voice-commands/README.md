# Phone Voice Commands for Pebble

Speak a command into your Pebble and have your Android phone carry it out.

The watch turns your speech into text with Pebble dictation and sends the
text to [Ark-Link](../ark-link/). The companion carries out the
command and sends a short reply to the watch.

## Store artwork

- [App icon](phone-voice-commands-icon.png): 1254 × 1254 transparent artwork
  in the charcoal, teal and amber style of Phone Dialer and Phone Sound Mode,
  drawn from [phone-voice-commands-icon.svg](phone-voice-commands-icon.svg).
  [store/](store/) has it at the store's 144 × 144 and 80 × 80 sizes.
- [Watch screenshot](phone-voice-commands-screenshot.png): 144 × 168 Pebble
  Time capture after "Set a timer for 5 minutes".
  [store/screenshots/](store/screenshots/) has four shots for each watch,
  named by watch model: the timer reply, the quick commands list, the
  **Which one?** contact list and **Did you mean…?**.

Release files and store submission steps are in [PUBLISHING.md](PUBLISHING.md).

## Requirements

- A Pebble with a microphone: Pebble Time, Time Steel, Time Round, Pebble 2
  (not the 2 SE), Pebble 2 Duo, Pebble Time 2 or Pebble Round 2. On the
  Pebble 2 SE, which has no microphone, only quick commands work. The original
  Pebble and Pebble Steel (Aplite) are not supported.
- An Android 7.0+ phone with a Pebble/Core phone app that supports
  dictation and PebbleKit Android 2.
- [Ark-Link for Android](https://play.google.com/store/apps/details?id=com.arkam.companion).

## Build the watch app

From this directory:

```sh
npm install      # the settings page library (Clay)
pebble build
```

The installable bundle is created at:

```text
build/phone-voice-commands.pbw
```

## Set up

1. Install [Ark-Link](../ark-link/) on the phone and update
   **Phone Voice Commands** to 1.2.0 through the Pebble phone app. The
   legacy project in `android/` serves older watch builds.
2. In Ark-Link, enable **Phone Voice Commands**. Allow calls for voice
   dialing and Contacts to look up people by name. Leave either off if you
   do not need it.
3. On Android 10 or later, link your watch for timers, alarms, directions,
   app launches and text drafts. Review and send drafts in your messaging app.

## Use

Open **Phone Voice Commands** on the watch. A **Get ready** screen explains
what to do, and about 1.5 seconds later the listening screen opens; the pause
gives the phone's speech recognition a moment to be ready. Speak once the
microphone appears, press **Select** when you have finished, then check the
transcription on the confirmation screen and accept it. Pressing **Select**
on the **Get ready** screen skips the pause.

Press **Select** to speak again, **Up** or **Down** for quick commands, or
**Back** to leave.

The phone's reply appears in the bar at the bottom of the screen. While it
says **Sending...**, the buttons other than **Back** wait for the reply, or
for **No response from phone** after 10 seconds, so a late reply cannot cover
the next command. One short
vibration means the command worked; two mean it did not.

Ark-Link processes the command on your phone and keeps no transcript
history. Your Pebble app handles dictation. Review its settings for details
about speech recognition.

## Quick commands

Press **Up** or **Down** to open a list of saved commands and **Select** to
run one, without speaking. A quick command is sent to the phone exactly as if
it had been dictated, so anything you can say works, and it runs straight away
without the confirmation screen. While **Did you mean this?** is showing,
**Down** still means "speak again".

The list has six slots, set on the Settings page (below). It starts with
"Flashlight on", "Flashlight off", "Set a timer for 5 minutes", "Pause" and
"Next song"; an empty slot is hidden. Quick commands also work on watches
without a microphone, such as the Pebble 2 SE.

## Did you mean…?

When the phone does not recognise what it heard, it checks whether a small
change would make it a command: a word close in spelling to a command word
("time for 5 minutes"), a common sound-alike ("paws the music"), or a word
split in two ("un mute"). If so, the watch shows the corrected phrase and asks
**Did you mean this?** Press **Select** to run it, or **Down** to speak again.
The words that were not changed are kept exactly as dictated, so a corrected
text message keeps its wording. At most two words are changed, and contact,
app and place names are never altered.

Add misheard words to the sound-alike list in `Suggester` and cover them in
`SuggesterTest`.

## Settings

In the Pebble phone app, open **Phone Voice Commands** and tap the settings
(gear) button:

- **Theme**: Dark or Light.
- **Start listening when opened**: on by default. When off, the app waits for
  **Select**.
- **Confirm before sending**: on by default, showing what you said so you can
  accept or retry it. When off, the words go to the phone as soon as you stop
  speaking. Calls start immediately. Texts still need confirmation on your phone.
- **When it works**: stay open (default), or return to the watchface two
  seconds after a successful command. A failed command always stays on screen.
- **Vibrate**: one pulse for success and two for failure; on by default.
- **Quick commands**: six phrases, written the way you would say them, such
  as "Call Mom" or "Navigate home". Leave a box empty to hide it. **Move up**
  under a command swaps it with the one above, to change the order the watch
  lists them in; the change is sent when you tap **Save**.

The watch keeps these settings between launches.

## Commands

Words such as "hey", "please" and "can you" are ignored, and numbers can be
spoken or dictated as digits.

| Say | Does |
| --- | --- |
| "Flashlight on", "turn off the torch", "flashlight" | Turns the flashlight on, off, or the other way |
| "Set a timer for 5 minutes", "an hour and a half timer", "timer for 5" | Starts a timer in the clock app (a bare number means minutes) |
| "Set an alarm for 7:30 am", "wake me up at 6", "alarm at noon" | Sets an alarm; without am or pm it picks whichever comes next |
| "Wake me up in 20 minutes" | Sets an alarm that far from now |
| "Volume up", "turn it down", "mute", "unmute" | Changes the media volume |
| "Volume 50 percent", "volume 7", "max volume" | Sets the media volume; a number up to 10 means tenths |
| "Play", "pause", "next song", "previous song" | Controls whichever app is playing, or last played, media |
| "Open Spotify", "launch the camera" | Opens a matching installed app when the name is unambiguous |
| "Call Mom", "call Sam on his mobile", "ring Dad at work" | Calls the contact: the number asked for, or else their default |
| "Call 555 1234", "dial +1 555 123 4567" | Calls the number |
| "Text Sam I'm running late", "send a message to Mom saying happy birthday" | Opens a draft in your messaging app |
| "Navigate to the airport", "take me home", "walk to the park" | Starts directions in Google Maps, or searches in another maps app |
| "Help" | Lists a few examples on the watch |

Cancelling or changing an existing alarm or timer is not supported; asking to
("cancel my alarm", "stop the timer") replies that it can't, and to use the
phone's Clock app. Opening an app while the phone is locked opens it behind the
lock screen.

Contact names must match whole words, so "Al" does not call Alice. A unique
favorite wins a tie. For other ties, the watch asks **Which one?** and lists
up to six names. Pick one with **Select** to start the call or open a draft.
Press **Back** to close the list and try a full name. If two entries would
look the same on the watch, the app asks for a phone number.

The companion passes the draft to your messaging app using Android's
`ACTION_SENDTO`. The watch prompts you to review and send on your phone.
Ark-Link does not ask for SMS permission.

The phrases are recognised by `CommandParser`; its unit tests list every
accepted form.

## Watch–phone messages

| Key | Name | Direction | Value |
| --- | --- | --- | --- |
| 1 | `TRANSCRIPT` | watch → phone | The dictated text |
| 2 | `RESULT` | phone → watch | `0` OK, `1` failed, `2` not understood, `3` permission required |
| 3 | `REPLY` | phone → watch | Optional text to show, up to 127 bytes |
| 4–8 | `THEME`, `AUTO_LISTEN`, `CONFIRM`, `AFTER_SUCCESS`, `VIBRATE` | settings page → watch | Settings, sent by Clay in PebbleKit JS |
| 9 | `SUGGESTION` | phone → watch | With `RESULT` 2, a corrected phrase to offer as "Did you mean…?"; up to 255 bytes |
| 10–15 | `QUICK_1` … `QUICK_6` | settings page → watch | Quick command phrases: up to 63 characters on the Settings page, sent as at most 191 bytes of UTF-8 each |
| 16 | `CHOICES` | phone → watch | With `RESULT` 2, contact names for the **Which one?** list, one per line; up to six names, 255 bytes in all |
| 17 | `CHOICE` | watch → phone | The zero-based row to use for the call or draft |

The watch app UUID and Android package name are matched:

```text
Watch UUID:      01430625-332e-46aa-b212-89d36377c0a5
Android package: com.arkam.companion
```
