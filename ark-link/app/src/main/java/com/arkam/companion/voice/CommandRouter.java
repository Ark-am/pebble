package com.arkam.companion.voice;

import android.app.KeyguardManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.hardware.camera2.CameraAccessException;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.AlarmClock;
import android.telecom.TelecomManager;
import android.text.format.DateFormat;
import android.view.KeyEvent;

import com.arkam.companion.Access;
import com.arkam.companion.Capability;
import com.arkam.companion.WatchApp;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;

/** Works out what a dictated command asks for and carries it out. */
final class CommandRouter {
    // Never start a delayed command after the watch has timed out.
    private static final long COMMAND_TIMEOUT_MS = 10_000;
    // The longest timer Android's AlarmClock contract accepts.
    private static final int MAX_TIMER_SECONDS = 24 * 60 * 60;
    private static final String GOOGLE_MAPS = "com.google.android.apps.maps";

    // Points to "help", which lists examples on the watch.
    private static final String NOT_UNDERSTOOD_REPLY = "Sorry, I didn't get that. Say \"help\" for examples";
    private static final String NEED_CONTACTS = "Allow contacts for Voice Commands";
    private static final String NEED_CALLS = "Allow calls for Voice Commands";
    private static final String NEED_LINK = "Link your Pebble for Voice Commands";

    private final Context context;
    private final String watch;
    private final PendingChoices choices;
    private final long receivedAt;

    CommandRouter(Context context, String watch, PendingChoices choices, long receivedAt) {
        this.context = context;
        this.watch = watch;
        this.choices = choices;
        this.receivedAt = receivedAt;
    }

    private boolean active() {
        return !Thread.currentThread().isInterrupted()
                && SystemClock.elapsedRealtime() - receivedAt < COMMAND_TIMEOUT_MS
                && Access.enabled(context, WatchApp.VOICE);
    }

    private boolean allowed(Capability capability) {
        return active() && Access.allowed(context, WatchApp.VOICE, capability);
    }

    private boolean canLaunch() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                ? allowed(Capability.LINK) : active();
    }

    /** Runs on a background thread, so actions may block briefly. */
    CommandResult handle(String transcript) {
        // A new command replaces any "Which one?" still waiting.
        choices.discard(watch);
        Calendar now = Calendar.getInstance();
        int nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        ParsedCommand command = CommandParser.parse(transcript, nowMinutes);
        if (command == null) {
            String suggestion = Suggester.suggest(transcript, nowMinutes);
            // The watch sends the suggestion back as if spoken, so it must fit unchanged.
            if (suggestion != null
                    && WatchText.fit(suggestion, WatchText.MAX_TRANSCRIPT_BYTES).equals(suggestion.trim())) {
                return CommandResult.suggest(suggestion);
            }
            return CommandResult.notUnderstood(NOT_UNDERSTOOD_REPLY);
        }
        if (!active()) {
            return CommandResult.failed("Command expired");
        }

        switch (command.action) {
            case HELP:
                return CommandResult.ok("Try “call Mom”, “timer 5 minutes”, “next song” or “open Maps”");
            case FLASHLIGHT_ON:
            case FLASHLIGHT_OFF:
            case FLASHLIGHT_TOGGLE:
                return setFlashlight(command.action);
            case TIMER:
                return setTimer(command.value);
            case ALARM:
                return setAlarm(command.value);
            case CHANGE_ALARM:
                return CommandResult.failed("Can't change alarms yet. Use the phone's Clock app");
            case CHANGE_TIMER:
                return CommandResult.failed("Can't stop timers yet. Use the phone's Clock app");
            case VOLUME_UP:
                return adjustVolume(AudioManager.ADJUST_RAISE);
            case VOLUME_DOWN:
                return adjustVolume(AudioManager.ADJUST_LOWER);
            case VOLUME_SET:
                return setVolume(command.value);
            case VOLUME_MUTE:
                return adjustVolume(AudioManager.ADJUST_MUTE);
            case VOLUME_UNMUTE:
                return adjustVolume(AudioManager.ADJUST_UNMUTE);
            case MEDIA_PLAY:
                return pressMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY, "Playing");
            case MEDIA_PAUSE:
                return pressMediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE, "Paused");
            case MEDIA_NEXT:
                return pressMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT, "Next track");
            case MEDIA_PREVIOUS:
                return pressMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS, "Previous track");
            case OPEN_APP:
                return openApp(command.text);
            case CALL_CONTACT:
                return callContact(command.text, command.value);
            case CALL_NUMBER:
                return placeCall(command.text, command.text);
            case SEND_TEXT:
                return draftText(command.text);
            case NAVIGATE:
                return navigate(command.text, command.value == 1);
            default:
                return CommandResult.notUnderstood(NOT_UNDERSTOOD_REPLY);
        }
    }

    private CommandResult setFlashlight(ParsedCommand.Action action) {
        // Only talk to the camera service in response to a flashlight command.
        try (Flashlight flashlight = new Flashlight(context)) {
            if (!flashlight.available()) {
                return CommandResult.failed("This phone has no flashlight");
            }
            boolean enabled = action == ParsedCommand.Action.FLASHLIGHT_TOGGLE
                    ? !flashlight.isOn() : action == ParsedCommand.Action.FLASHLIGHT_ON;
            if (!active()) {
                return CommandResult.failed("Command expired");
            }
            flashlight.set(enabled);
            return CommandResult.ok(enabled ? "Flashlight on" : "Flashlight off");
        } catch (CameraAccessException | SecurityException | IllegalStateException unavailable) {
            return CommandResult.failed("Flashlight unavailable");
        }
    }

    private CommandResult setTimer(int seconds) {
        if (seconds <= 0) {
            return CommandResult.notUnderstood("How long? Say \"timer for 5 minutes\"");
        }
        if (seconds > MAX_TIMER_SECONDS) {
            return CommandResult.failed("Timers can be up to 24 hours");
        }
        Intent intent = new Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true);
        return startActivity(intent, "Timer: " + Formats.duration(seconds), "No clock app found");
    }

    private CommandResult setAlarm(int minutesOfDay) {
        if (minutesOfDay < 0) {
            return CommandResult.notUnderstood("What time? Say \"alarm for 7 am\"");
        }
        Intent intent = new Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, minutesOfDay / 60)
                .putExtra(AlarmClock.EXTRA_MINUTES, minutesOfDay % 60)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true);
        String time = Formats.clock(minutesOfDay, DateFormat.is24HourFormat(context));
        return startActivity(intent, "Alarm set for " + time, "No clock app found");
    }

    private CommandResult adjustVolume(int direction) {
        AudioManager audio = context.getSystemService(AudioManager.class);
        try {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, 0);
        }
        catch (SecurityException error) {
            // Thrown when Do Not Disturb blocks the change.
            return CommandResult.failed("Android blocked the change");
        }
        if (direction == AudioManager.ADJUST_MUTE) {
            return CommandResult.ok("Media muted");
        }
        return CommandResult.ok("Volume " + volumePercent(audio) + "%");
    }

    private CommandResult setVolume(int percent) {
        AudioManager audio = context.getSystemService(AudioManager.class);
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        try {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(percent * max / 100f), 0);
        }
        catch (SecurityException error) {
            return CommandResult.failed("Android blocked the change");
        }
        return CommandResult.ok("Volume " + volumePercent(audio) + "%");
    }

    private static int volumePercent(AudioManager audio) {
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int current = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        return max == 0 ? 0 : Math.round(current * 100f / max);
    }

    /** Goes to whichever app is playing, or last played, media. */
    private CommandResult pressMediaKey(int keyCode, String reply) {
        AudioManager audio = context.getSystemService(AudioManager.class);
        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, keyCode));
        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, keyCode));
        return CommandResult.ok(reply);
    }

    private CommandResult openApp(String spokenName) {
        if (!canLaunch()) {
            return CommandResult.permissionRequired(NEED_LINK);
        }
        PackageManager packages = context.getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = packages.queryIntentActivities(launcher, 0);
        List<String> labels = new ArrayList<>();
        for (ResolveInfo app : apps) {
            labels.add(String.valueOf(app.loadLabel(packages)));
        }

        int index = AppMatcher.best(spokenName, labels);
        if (index < 0) {
            return CommandResult.notUnderstood("No unique match. Say the full app name");
        }
        // Open only the exact launcher activity whose label matched.
        ResolveInfo target = apps.get(index);
        Intent intent = Intent.makeMainActivity(new ComponentName(
                target.activityInfo.packageName, target.activityInfo.name));

        KeyguardManager keyguard = context.getSystemService(KeyguardManager.class);
        String reply = keyguard != null && keyguard.isKeyguardLocked()
                ? "Unlock phone to see " + labels.get(index)
                : "Opened " + labels.get(index);
        return startActivity(intent, reply, "Could not open " + labels.get(index));
    }

    private CommandResult callContact(String spokenName, int kind) {
        if (!allowed(Capability.CALLS)) {
            return CommandResult.permissionRequired(NEED_CALLS);
        }
        if (!allowed(Capability.CONTACTS)) {
            return CommandResult.permissionRequired(NEED_CONTACTS);
        }
        return withContact(spokenName, Contacts.load(context), kind, null);
    }

    /** Telecom owns the call screen, so this needs no background activity start. */
    private CommandResult placeCall(String number, String who) {
        String dial = PhoneNumber.clean(number);
        if (dial == null) {
            return CommandResult.failed("Check the phone number");
        }
        TelecomManager telecom = context.getSystemService(TelecomManager.class);
        if (telecom == null || !context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) {
            return CommandResult.failed("This phone cannot make calls");
        }
        if (!allowed(Capability.CALLS)) {
            return CommandResult.permissionRequired(NEED_CALLS);
        }
        try {
            telecom.placeCall(Uri.fromParts("tel", dial, null), new Bundle());
            return CommandResult.ok("Calling " + who);
        } catch (SecurityException denied) {
            return CommandResult.permissionRequired(NEED_CALLS);
        }
    }

    private CommandResult draftText(String dictated) {
        if (!canLaunch()) {
            return CommandResult.permissionRequired(NEED_LINK);
        }
        // Numeric recipients work without even querying the address book.
        MessageSplitter.Split split = MessageSplitter.split(dictated, name -> false);
        if (split.isNumber) {
            return compose(split.recipient, split.body);
        }
        if (!allowed(Capability.CONTACTS)) {
            return CommandResult.permissionRequired(NEED_CONTACTS);
        }
        List<Contact> contacts = Contacts.load(context);
        split = MessageSplitter.split(dictated, name -> ContactMatcher.matchesAny(name, contacts));
        if (split.body.isEmpty()) {
            return CommandResult.notUnderstood("What should it say? Try “text Sam on my way”");
        }
        return withContact(split.recipient, contacts, Contact.KIND_ANY, split.body);
    }

    /** Hand Android a draft. The user reviews and sends it in their messaging app. */
    private CommandResult compose(String number, String body) {
        String recipient = PhoneNumber.clean(number);
        if (recipient == null) {
            return CommandResult.failed("Check the phone number");
        }
        if (body.isEmpty()) {
            return CommandResult.notUnderstood("What should it say? Try “text Sam on my way”");
        }
        Intent intent = new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", recipient, null))
                .putExtra("sms_body", body);
        return startActivity(intent, "Review and send on your phone", "No messaging app found");
    }

    private CommandResult withContact(String spokenName, List<Contact> contacts, int kind, String body) {
        ContactMatcher.Match match = ContactMatcher.best(spokenName, contacts);
        if (!allowed(Capability.CONTACTS)) {
            return CommandResult.permissionRequired(NEED_CONTACTS);
        }
        if (match.index >= 0) {
            return useContact(new PendingChoices.Selection(contacts.get(match.index), kind, body));
        }
        if (match.ties.isEmpty()) {
            return CommandResult.notUnderstood("No contact called " + spokenName);
        }

        List<String> tiedNames = new ArrayList<>();
        for (int index : match.ties) {
            tiedNames.add(contacts.get(index).name);
        }
        List<String> listed = Choices.fit(tiedNames);
        if (listed.isEmpty() || new HashSet<>(listed).size() != listed.size()) {
            return CommandResult.notUnderstood("Please use the phone number");
        }
        List<PendingChoices.Selection> rows = new ArrayList<>();
        for (int i = 0; i < listed.size(); i++) {
            rows.add(new PendingChoices.Selection(contacts.get(match.ties.get(i)), kind, body));
        }
        choices.offer(watch, rows, SystemClock.elapsedRealtime());
        return CommandResult.choose("Which one? " + Choices.describe(listed), listed);
    }

    CommandResult choose(int index) {
        PendingChoices.Selection pick = choices.take(watch, index, SystemClock.elapsedRealtime());
        if (pick == null) {
            return CommandResult.notUnderstood("That list has expired. Please say it again");
        }
        return useContact(pick);
    }

    private CommandResult useContact(PendingChoices.Selection selection) {
        if (!allowed(Capability.CONTACTS)) {
            return CommandResult.permissionRequired(NEED_CONTACTS);
        }
        Contact contact = selection.contact;
        boolean draft = selection.draftBody != null;
        Contact.Number picked = contact.pick(selection.kind, draft);
        if (picked == null) {
            return CommandResult.failed("No matching number for " + contact.name);
        }
        if (draft) {
            return compose(picked.value, selection.draftBody);
        }
        String who = selection.kind == Contact.KIND_ANY && contact.numbers.size() > 1
                ? contact.name + " (" + Contact.kindName(picked.kind) + ")"
                : contact.name;
        return placeCall(picked.value, who);
    }

    private CommandResult navigate(String destination, boolean walking) {
        if (!canLaunch()) {
            return CommandResult.permissionRequired(NEED_LINK);
        }
        PackageManager packages = context.getPackageManager();
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(
                "google.navigation:q=" + Uri.encode(destination) + (walking ? "&mode=w" : "")))
                .setPackage(GOOGLE_MAPS);
        if (intent.resolveActivity(packages) == null) {
            // Other maps apps understand a geo: search instead of turn-by-turn.
            intent = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("geo:0,0?q=" + Uri.encode(destination)));
        }
        return startActivity(intent, "Directions to " + destination, "No maps app found");
    }

    private CommandResult startActivity(Intent intent, String success, String missing) {
        // Android drops background activity starts silently, so check first.
        if (!canLaunch()) {
            return CommandResult.permissionRequired(NEED_LINK);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(intent);
            return CommandResult.ok(success);
        }
        catch (ActivityNotFoundException error) {
            return CommandResult.failed(missing);
        }
        catch (SecurityException error) {
            return CommandResult.failed(missing);
        }
    }
}
