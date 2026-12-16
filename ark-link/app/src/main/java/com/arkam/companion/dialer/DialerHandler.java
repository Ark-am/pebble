package com.arkam.companion.dialer;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.telecom.CallAudioState;
import android.telecom.TelecomManager;
import android.util.Log;

import com.arkam.companion.Access;
import com.arkam.companion.Capability;
import com.arkam.companion.WatchApp;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import io.rebble.pebblekit2.client.java.DefaultJavaPebbleSender;
import io.rebble.pebblekit2.client.java.JavaPebbleSender;
import io.rebble.pebblekit2.common.model.PebbleDictionaryItem;
import io.rebble.pebblekit2.common.model.ReceiveResult;
import io.rebble.pebblekit2.common.model.TransmissionResult;
import io.rebble.pebblekit2.common.model.WatchIdentifier;

public final class DialerHandler implements AutoCloseable {
    private static final String TAG = "PhoneDialer";
    // Must match messageKeys in the watch app's package.json.
    private static final int KEY_REQUEST = 1;
    private static final int KEY_TOKEN = 2;
    private static final int KEY_LIST = 3;
    private static final int KEY_FILTER = 4;
    private static final int KEY_OFFSET = 5;
    private static final int KEY_LIMIT = 6;
    private static final int KEY_CAPACITY = 7;
    private static final int KEY_ITEM_ID = 8;
    private static final int KEY_RESULT = 9;
    private static final int KEY_TOTAL = 10;
    private static final int KEY_ITEMS = 11;
    private static final int KEY_FINAL = 12;
    private static final int KEY_NUMBER = 13;
    private static final int KEY_CALL_STATE = 24;
    private static final int KEY_COMPANION_VERSION = 25;
    private static final int KEY_AUDIO_ROUTE = 26;
    private static final int KEY_AUDIO_ROUTES = 27;
    private static final int KEY_AUDIO_ASKED = 28;
    private static final int KEY_AUDIO_MUTED = 29;
    private static final int KEY_CALL_STATUS = 30;
    private static final int KEY_CALL_SECONDS = 31;
    private static final int KEY_CALL_NAME = 32;
    private static final int KEY_AVATAR_SIZE = 33;
    private static final int KEY_AVATAR_OFFSET = 34;
    private static final int KEY_AVATAR_DATA = 35;
    private static final int KEY_AVATAR_DONE = 36;
    // Room in each photo message for the keys other than the pixels.
    private static final int AVATAR_MESSAGE_OVERHEAD = 48;
    private static final int MAX_AVATAR_SIZE = 96;

    private static final int REQUEST_LIST = 1;
    private static final int REQUEST_CALL = 2;
    private static final int REQUEST_DIAL = 3;
    // 4 was the old settings sync; keep it unused so an old watch app is not misread.
    private static final int REQUEST_HANGUP = 5;
    // Not reply-driven: the watch asks for an audio output (AUDIO_ROUTE) and
    // gets the result as an ordinary audio update.
    private static final int REQUEST_AUDIO = 6;
    // Not reply-driven either: mutes or unmutes the call (AUDIO_MUTED).
    private static final int REQUEST_MUTE = 7;
    // Matches the watch's RESPONSE_TIMEOUT_MS. A blocked contacts provider
    // must not cause a new call to start after the watch has timed out.
    private static final long REQUEST_TIMEOUT_MS = 10_000;

    // Sent with every call reply, so the watch knows what this app can do.
    // 2: can end calls (REQUEST_HANGUP). 3: can switch audio (REQUEST_AUDIO).
    // 4: can mute (REQUEST_MUTE). Older companions sent nothing.
    private static final int COMPANION_VERSION = 4;

    // Sent to the watch, unprompted, when a call it started has ended.
    private static final int CALL_STATE_ENDED = 0;
    // Sent unprompted as that call progresses (CALL_STATUS), with how long it
    // has been connected (CALL_SECONDS). A separate key from CALL_STATE, which
    // watch apps from before this treat as "ended" whatever its value.
    private static final int CALL_STATUS_CALLING = 1;
    private static final int CALL_STATUS_CONNECTED = 2;
    private static final int CALL_STATUS_ON_HOLD = 3;
    // How often, and for how long, to check whether a call is still going.
    private static final long CALL_POLL_MS = 1000;
    private static final long CALL_START_TIMEOUT_MS = 60_000;

    private static final int LIST_FAVORITES = 0;
    private static final int LIST_LETTERS = 1;
    private static final int LIST_CONTACTS = 2;
    private static final int LIST_RECENTS = 3;

    private static final int RESULT_OK = 0;
    private static final int RESULT_FAILED = 1;
    private static final int RESULT_PERMISSION_REQUIRED = 2;
    private static final int RESULT_NOT_FOUND = 3;
    private static final int RESULT_INVALID_NUMBER = 5;
    private static final int RESULT_HANGUP_PERMISSION = 6;
    private static final int RESULT_HANGUP_UNSUPPORTED = 7;

    // Separators the watch splits ITEMS on; stripped from names before sending.
    private static final char FIELD_SEPARATOR = '\u001f';
    private static final char ENTRY_SEPARATOR = '\u001e';

    // Matches the watch's TITLE_SIZE and SUBTITLE_SIZE, less the terminator.
    private static final int MAX_FIELD_BYTES = 31;
    private static final int MAX_PAGE_SIZE = 50;
    private static final int MIN_CAPACITY = 200;
    private static final int MAX_CAPACITY = 4000;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    // Only the newest request's pages are worth sending.
    private final AtomicInteger latestToken = new AtomicInteger();
    private final JavaPebbleSender sender;
    private final Context context;
    private final ContactDirectory directory = new ContactDirectory();
    private volatile boolean closed;

    // Watching the call this app placed, to tell the watch when it ends. Main thread only.
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private String callWatch;
    private boolean linkedCall;
    private boolean startedWhileIdle;
    private int callStatus;
    private boolean callSeen;
    private long callStartedAt;
    private final Runnable callPoll = this::pollCall;
    // Accessed only on executor. Retransmitted call messages must not dial twice.
    private final Map<String, Integer> callResults = new java.util.LinkedHashMap<String, Integer>() {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Integer> eldest) {
            return size() > 64;
        }
    };

    public DialerHandler(Context context) {
        this.context = context.getApplicationContext();
        sender = new DefaultJavaPebbleSender(this.context);
    }

    private boolean enabled() {
        return !closed && Access.enabled(context, WatchApp.DIALER);
    }

    private boolean allowed(Capability capability) {
        return !closed && Access.allowed(context, WatchApp.DIALER, capability);
    }

    @Override
    public synchronized void close() {
        closed = true;
        mainHandler.removeCallbacksAndMessages(null);
        stopWatchingCall();
        executor.shutdownNow();
        try {
            sender.close();
        } catch (Exception error) {
            Log.w(TAG, "Could not close Pebble sender");
        }
    }

    public synchronized void receive(
            Map<Integer, ? extends PebbleDictionaryItem> data,
            String watch, Consumer<ReceiveResult> responder) {
        if (watch == null || watch.isEmpty() || !enabled()) {
            responder.accept(ReceiveResult.Nack.INSTANCE);
            return;
        }

        long deadline = SystemClock.elapsedRealtime() + REQUEST_TIMEOUT_MS;
        int request = intValue(data.get(KEY_REQUEST), -1);
        if (request == REQUEST_AUDIO) {
            // Outside the token-ordered requests, so it never cancels anything.
            int route = intValue(data.get(KEY_AUDIO_ROUTE), -1);
            if (Integer.bitCount(route) != 1) {
                responder.accept(ReceiveResult.Nack.INSTANCE);
                return;
            }
            responder.accept(ReceiveResult.Ack.INSTANCE);
            mainHandler.post(() -> {
                if (SystemClock.elapsedRealtime() < deadline) switchAudio(watch, route);
            });
            return;
        }
        if (request == REQUEST_MUTE) {
            int muted = intValue(data.get(KEY_AUDIO_MUTED), -1);
            if (muted != 0 && muted != 1) {
                responder.accept(ReceiveResult.Nack.INSTANCE);
                return;
            }
            responder.accept(ReceiveResult.Ack.INSTANCE);
            mainHandler.post(() -> {
                if (SystemClock.elapsedRealtime() < deadline) setMuted(watch, muted == 1);
            });
            return;
        }
        int token = intValue(data.get(KEY_TOKEN), 0);
        if (token <= 0 || (request != REQUEST_LIST && request != REQUEST_CALL
                && request != REQUEST_DIAL && request != REQUEST_HANGUP)) {
            responder.accept(ReceiveResult.Nack.INSTANCE);
            return;
        }

        responder.accept(ReceiveResult.Ack.INSTANCE);
        latestToken.set(token);

        // Contact queries can be slow on large address books; keep them off the main thread.
        Map<Integer, PebbleDictionaryItem> requestData = new HashMap<>(data);
        executor.execute(() -> {
            if (!enabled() || SystemClock.elapsedRealtime() >= deadline) {
                return;
            }
            if (request == REQUEST_LIST) {
                sendList(watch, token, requestData);
            } else if (request == REQUEST_HANGUP) {
                mainHandler.post(() -> {
                    if (SystemClock.elapsedRealtime() < deadline && token == latestToken.get()) {
                        sendResult(watch, token, hangUp(watch));
                    }
                });
            } else {
                makeCall(watch, token, request, requestData, deadline);
            }
        });
    }

    private void makeCall(String watch, int token, int request,
                          Map<Integer, PebbleDictionaryItem> data, long deadline) {
        String callKey = watch + ":" + token;
        Integer previous = callResults.get(callKey);
        CallResult result = previous == null
                ? placeCall(watch, token, request, data, deadline)
                : new CallResult(previous, null);
        callResults.put(callKey, result.code);

        Map<Integer, PebbleDictionaryItem> reply = resultMessage(token, result.code);
        reply.put(KEY_COMPANION_VERSION, new PebbleDictionaryItem.Int32(COMPANION_VERSION));
        List<Map<Integer, PebbleDictionaryItem>> messages = new ArrayList<>();
        messages.add(reply);
        if (result.number != null && allowed(Capability.CALLS)) {
            reply.put(KEY_NUMBER, new PebbleDictionaryItem.Text(result.number));
            if (request == REQUEST_DIAL) {
                String name = contactName(result.number);
                if (name != null) {
                    reply.put(KEY_CALL_NAME, new PebbleDictionaryItem.Text(field(name)));
                }
            }
            messages.addAll(avatarMessages(result.number, data));
        }
        send(watch, token, messages, 0, result.number == null ? null : Capability.CALLS);
    }

    private void sendResult(String watch, int token, int code) {
        send(watch, token, Collections.singletonList(resultMessage(token, code)), 0, null);
    }

    private void sendList(String watch, int token, Map<Integer, PebbleDictionaryItem> request) {
        int list = intValue(request.get(KEY_LIST), -1);
        Capability required = list == LIST_RECENTS ? Capability.CALLS : Capability.CONTACTS;
        if (!allowed(required)) {
            sendResult(watch, token, RESULT_PERMISSION_REQUIRED);
            return;
        }

        List<String> entries;
        try {
            entries = listEntries(list, textValue(request.get(KEY_FILTER)));
        } catch (SecurityException error) {
            sendResult(watch, token, RESULT_PERMISSION_REQUIRED);
            return;
        } catch (RuntimeException error) {
            sendResult(watch, token, RESULT_FAILED);
            return;
        }
        if (entries == null) {
            sendResult(watch, token, RESULT_FAILED);
            return;
        }

        int offset = clamp(intValue(request.get(KEY_OFFSET), 0), 0, entries.size());
        int limit = clamp(intValue(request.get(KEY_LIMIT), 20), 1, MAX_PAGE_SIZE);
        int capacity = clamp(intValue(request.get(KEY_CAPACITY), MIN_CAPACITY),
                MIN_CAPACITY, MAX_CAPACITY);
        int end = Math.min(entries.size(), offset + limit);

        // Pack as many entries into each message as the watch's inbox can hold.
        List<Map<Integer, PebbleDictionaryItem>> messages = new ArrayList<>();
        StringBuilder batch = new StringBuilder();
        int batchBytes = 0;
        int batchStart = offset;
        for (int i = offset; i < end; i++) {
            String entry = entries.get(i);
            int entryBytes = entry.getBytes(StandardCharsets.UTF_8).length + 1;
            if (batchBytes > 0 && batchBytes + entryBytes > capacity) {
                messages.add(pageMessage(token, entries.size(), batchStart, batch.toString()));
                batch.setLength(0);
                batchBytes = 0;
                batchStart = i;
            }
            if (batchBytes > 0) {
                batch.append(ENTRY_SEPARATOR);
            }
            batch.append(entry);
            batchBytes += entryBytes;
        }
        Map<Integer, PebbleDictionaryItem> last =
                pageMessage(token, entries.size(), batchStart, batch.toString());
        last.put(KEY_FINAL, new PebbleDictionaryItem.Int32(1));
        messages.add(last);

        send(watch, token, messages, 0, required);
    }

    /** Encoded "id, title, subtitle" entries for a whole list, or null for an unknown list. */
    private List<String> listEntries(int list, String filter) {
        List<String> entries = new ArrayList<>();
        switch (list) {
            case LIST_RECENTS:
                java.text.DateFormat clock = android.text.format.DateFormat.getTimeFormat(context);
                for (RecentCalls.Entry entry : RecentCalls.load(context)) {
                    Date date = new Date(entry.timestamp);
                    String when = android.text.format.DateFormat.format("MMM d", date)
                            + " " + clock.format(date);
                    entries.add(encode(entry.id, entry.number, "Outgoing · " + when));
                }
                return entries;
            case LIST_FAVORITES:
                for (ContactDirectory.PhoneEntry entry : directory.favorites(context)) {
                    entries.add(encodeNumber(entry));
                }
                return entries;
            case LIST_LETTERS:
                for (Map.Entry<String, Integer> group : directory.groupSizes(context).entrySet()) {
                    int size = group.getValue();
                    entries.add(encode(0, group.getKey(),
                            size + (size == 1 ? " contact" : " contacts")));
                }
                return entries;
            case LIST_CONTACTS:
                if (filter == null || filter.isEmpty()) {
                    return null;
                }
                for (ContactDirectory.PhoneEntry entry : directory.inGroup(context, filter)) {
                    entries.add(encodeNumber(entry));
                }
                return entries;
            default:
                return null;
        }
    }

    private static final class CallResult {
        final int code;
        final String number;

        CallResult(int code, String number) {
            this.code = code;
            this.number = number;
        }
    }

    // Access.allowed checks both Android grants and the dialer-specific switches.
    @SuppressLint("MissingPermission")
    private CallResult placeCall(String watch, int token, int request,
                                 Map<Integer, PebbleDictionaryItem> data, long deadline) {
        if (!allowed(Capability.CALLS)) {
            return new CallResult(RESULT_PERMISSION_REQUIRED, null);
        }
        boolean contact = request == REQUEST_CALL
                && intValue(data.get(KEY_LIST), LIST_CONTACTS) != LIST_RECENTS;
        String number;
        try {
            if (request == REQUEST_DIAL) {
                number = textValue(data.get(KEY_NUMBER));
            } else {
                if (contact && !allowed(Capability.CONTACTS)) {
                    return new CallResult(RESULT_PERMISSION_REQUIRED, null);
                }
                long id = idValue(data.get(KEY_ITEM_ID));
                if (id <= 0) {
                    return new CallResult(RESULT_NOT_FOUND, null);
                }
                number = contact ? ContactDirectory.numberFor(context, id)
                        : RecentCalls.numberFor(context, id);
                if (number == null) {
                    return new CallResult(RESULT_NOT_FOUND, null);
                }
            }
            if (!DialNumber.isValid(number)) {
                return new CallResult(RESULT_INVALID_NUMBER, null);
            }
            TelecomManager telecom = context.getSystemService(TelecomManager.class);
            if (telecom == null || !context.getPackageManager()
                    .hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) {
                return new CallResult(RESULT_FAILED, null);
            }
            boolean idle = audioMode() == AudioManager.MODE_NORMAL;
            long startedAt = System.currentTimeMillis();
            if (!allowed(Capability.CALLS) || (contact && !allowed(Capability.CONTACTS))) {
                return new CallResult(RESULT_PERMISSION_REQUIRED, null);
            }
            if (token != latestToken.get() || SystemClock.elapsedRealtime() >= deadline) {
                return new CallResult(RESULT_FAILED, null);
            }
            // Android owns the phone UI and SIM selection.
            telecom.placeCall(Uri.fromParts("tel", number, null), new Bundle());
            mainHandler.post(() -> watchCall(watch, number, startedAt, idle));
        } catch (SecurityException error) {
            return new CallResult(RESULT_PERMISSION_REQUIRED, null);
        } catch (RuntimeException error) {
            return new CallResult(RESULT_FAILED, null);
        }

        // Never signal a failed dial if Telecom accepted it but local storage failed.
        try {
            if (allowed(Capability.CALLS)) {
                RecentCalls.record(context, number);
            }
        } catch (RuntimeException error) {
            Log.w(TAG, "Could not save recent call");
        }
        return new CallResult(RESULT_OK, number);
    }

    /**
     * The contact's photo as watch messages: the pixels in pieces that fit
     * the watch's inbox, the last one marked done. Empty when the watch did
     * not ask (no room on its screen), or the number has no contact photo.
     */
    private List<Map<Integer, PebbleDictionaryItem>> avatarMessages(
            String number, Map<Integer, PebbleDictionaryItem> request) {
        List<Map<Integer, PebbleDictionaryItem>> messages = new ArrayList<>();
        int size = intValue(request.get(KEY_AVATAR_SIZE), 0);
        if (size <= 0 || size > MAX_AVATAR_SIZE
                || !allowed(Capability.CONTACTS)) {
            return messages;
        }
        byte[] pixels;
        try {
            android.graphics.Bitmap photo = ContactDirectory.photoFor(context, number);
            if (photo == null) {
                return messages;
            }
            pixels = AvatarImage.toPebble(photo, size);
            photo.recycle();
        }
        catch (RuntimeException error) {
            Log.w(TAG, "Could not prepare the contact photo");
            return messages;
        }

        int capacity = clamp(intValue(request.get(KEY_CAPACITY), MIN_CAPACITY),
                MIN_CAPACITY, MAX_CAPACITY);
        int piece = capacity - AVATAR_MESSAGE_OVERHEAD;
        for (int offset = 0; offset < pixels.length; offset += piece) {
            int length = Math.min(piece, pixels.length - offset);
            byte[] data = new byte[length];
            System.arraycopy(pixels, offset, data, 0, length);
            Map<Integer, PebbleDictionaryItem> message = new HashMap<>();
            message.put(KEY_AVATAR_SIZE, new PebbleDictionaryItem.Int32(size));
            message.put(KEY_AVATAR_OFFSET, new PebbleDictionaryItem.Int32(offset));
            message.put(KEY_AVATAR_DATA, new PebbleDictionaryItem.Bytes(data));
            if (offset + length >= pixels.length) {
                message.put(KEY_AVATAR_DONE, new PebbleDictionaryItem.Int32(1));
            }
            messages.add(message);
        }
        return messages;
    }

    /** The contact name for a dialled number, or null without a match or permission. */
    private String contactName(String number) {
        if (!allowed(Capability.CONTACTS)) {
            return null;
        }
        try {
            return ContactDirectory.nameFor(context, number);
        }
        catch (RuntimeException error) {
            Log.w(TAG, "Could not look up the dialled number");
            return null;
        }
    }

    /** Only the originating watch can operate its call. */
    private boolean ownsCall(String watch) {
        return watch.equals(callWatch) && allowed(Capability.CALLS);
    }

    @SuppressLint("MissingPermission")
    @SuppressWarnings("deprecation")
    private int hangUp(String watch) {
        if (!ownsCall(watch)) {
            return RESULT_HANGUP_PERMISSION;
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return RESULT_HANGUP_UNSUPPORTED;
        }
        try {
            if (linkedCall) {
                // Never fall through to ending an arbitrary foreground call
                // when a linked watch's own call cannot be identified.
                if (!allowed(Capability.LINK) || !CallControlService.disconnect()) {
                    return RESULT_FAILED;
                }
            } else {
                // Legacy unlinked phones expose only endCall(), which acts on
                // the foreground call. Require an explicit opt-in and a live
                // phone call after an idle-to-call transition.
                if (!allowed(Capability.END_CALLS)) {
                    return RESULT_HANGUP_PERMISSION;
                }
                TelecomManager telecom = context.getSystemService(TelecomManager.class);
                if (!startedWhileIdle || audioMode() != AudioManager.MODE_IN_CALL
                        || telecom == null || !telecom.endCall()) {
                    return RESULT_FAILED;
                }
            }
            stopWatchingCall();
            return RESULT_OK;
        } catch (SecurityException error) {
            return RESULT_HANGUP_PERMISSION;
        } catch (RuntimeException error) {
            return RESULT_FAILED;
        }
    }

    private void watchCall(String watch, String number, long startedAt, boolean idle) {
        if (!allowed(Capability.CALLS)) {
            return;
        }
        stopWatchingCall();
        callWatch = watch;
        callStatus = 0;
        startedWhileIdle = idle;
        callSeen = false;
        callStartedAt = SystemClock.elapsedRealtime();
        linkedCall = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && allowed(Capability.LINK);
        if (linkedCall) {
            CallControlService.watch(number, startedAt, new CallControlService.Listener() {
                @Override
                public void onAudioChanged(CallAudioState state) {
                    sendAudio(watch, state.getRoute(), state.getSupportedRouteMask(), state.isMuted(), 0);
                }

                @Override
                public void onCallState(int state, long connectedAtMillis) {
                    sendCallStatus(watch, state, connectedAtMillis);
                }

                @Override
                public void onCallEnded() {
                    stopWatchingCall();
                    sendCallEnded(watch);
                }
            });
        }
        mainHandler.postDelayed(callPoll, CALL_POLL_MS);
    }

    private void stopWatchingCall() {
        callWatch = null;
        if (linkedCall) {
            CallControlService.stop();
            linkedCall = false;
        }
        mainHandler.removeCallbacks(callPoll);
    }

    private int audioMode() {
        AudioManager audio = context.getSystemService(AudioManager.class);
        return audio == null ? AudioManager.MODE_NORMAL : audio.getMode();
    }

    private void pollCall() {
        if (callWatch == null || !allowed(Capability.CALLS)) {
            stopWatchingCall();
            return;
        }
        int mode = audioMode();
        boolean inCall = mode == AudioManager.MODE_IN_CALL;
        if (inCall) {
            callSeen = true;
        } else if (callSeen) {
            String watch = callWatch;
            stopWatchingCall();
            sendCallEnded(watch);
            return;
        } else if (SystemClock.elapsedRealtime() - callStartedAt > CALL_START_TIMEOUT_MS) {
            stopWatchingCall();
            return;
        }
        mainHandler.postDelayed(callPoll, CALL_POLL_MS);
    }

    // Why the watch was told there are no audio outputs (AUDIO_ASKED).
    private static final int AUDIO_NOT_LINKED = 1;
    private static final int AUDIO_NEEDS_ANDROID_12 = 2;

    private void sendCallEnded(String watch) {
        if (!allowed(Capability.CALLS)) {
            return;
        }
        Map<Integer, PebbleDictionaryItem> message = new HashMap<>();
        message.put(KEY_CALL_STATE, new PebbleDictionaryItem.Int32(CALL_STATE_ENDED));
        sender.sendDataToPebble(WatchApp.DIALER.uuid, message, results -> { },
                Collections.singletonList(new WatchIdentifier(watch)));
    }

    /**
     * Tells the watch how its call is going, when that changes: calling,
     * connected or on hold, with the seconds since it connected. Android does
     * not say when the other phone starts ringing, so that is still calling.
     */
    private void sendCallStatus(String watch, int state, long connectedAtMillis) {
        if (!ownsCall(watch) || !allowed(Capability.LINK)) {
            return;
        }
        int status;
        switch (state) {
            case android.telecom.Call.STATE_ACTIVE:
                status = CALL_STATUS_CONNECTED;
                break;
            case android.telecom.Call.STATE_HOLDING:
                status = CALL_STATUS_ON_HOLD;
                break;
            case android.telecom.Call.STATE_DISCONNECTING:
            case android.telecom.Call.STATE_DISCONNECTED:
                // The end is reported when Android removes the call.
                return;
            default:
                status = CALL_STATUS_CALLING;
                break;
        }
        if (status == callStatus) {
            return;
        }
        callStatus = status;
        long seconds = connectedAtMillis > 0
                ? Math.max(0, (System.currentTimeMillis() - connectedAtMillis) / 1000) : 0;
        Map<Integer, PebbleDictionaryItem> message = new HashMap<>();
        message.put(KEY_CALL_STATUS, new PebbleDictionaryItem.Int32(status));
        message.put(KEY_CALL_SECONDS, new PebbleDictionaryItem.Int32((int) seconds));
        sender.sendDataToPebble(WatchApp.DIALER.uuid, message, results -> { },
                Collections.singletonList(new WatchIdentifier(watch)));
    }

    /** Moves the call to the route the watch asked for; main thread. */
    private void switchAudio(String watch, int route) {
        if (!ownsCall(watch) || !linkedCall || !allowed(Capability.LINK)
                || !CallControlService.setRoute(route)) {
            sendAudioUnavailable(watch);
        }
    }

    /** Mutes or unmutes the call as the watch asked; main thread. */
    private void setMuted(String watch, boolean muted) {
        if (!ownsCall(watch) || !linkedCall || !allowed(Capability.LINK)
                || !CallControlService.requestMute(muted)) {
            sendAudioUnavailable(watch);
        }
    }

    // Android only lets companion watch apps control call audio, from Android
    // 12: tell the watch there are no outputs, and why.
    private void sendAudioUnavailable(String watch) {
        sendAudio(watch, 0, 0, false, Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                ? AUDIO_NOT_LINKED : AUDIO_NEEDS_ANDROID_12);
    }

    /** Sends the call's audio state; asked is 0, or why there are no outputs. */
    private void sendAudio(String watch, int route, int routes, boolean muted, int asked) {
        if (!ownsCall(watch) || (asked == 0 && !allowed(Capability.LINK))) {
            return;
        }
        Map<Integer, PebbleDictionaryItem> message = new HashMap<>();
        message.put(KEY_AUDIO_ROUTE, new PebbleDictionaryItem.Int32(route));
        message.put(KEY_AUDIO_ROUTES, new PebbleDictionaryItem.Int32(routes));
        message.put(KEY_AUDIO_MUTED, new PebbleDictionaryItem.Int32(muted ? 1 : 0));
        if (asked != 0) {
            message.put(KEY_AUDIO_ASKED, new PebbleDictionaryItem.Int32(asked));
        }
        sender.sendDataToPebble(WatchApp.DIALER.uuid, message, results -> { },
                Collections.singletonList(new WatchIdentifier(watch)));
    }

    private static long idValue(PebbleDictionaryItem item) {
        if (item instanceof PebbleDictionaryItem.Int32) {
            return ((PebbleDictionaryItem.Int32) item).getValue();
        }
        try {
            return Long.parseLong(textValue(item));
        } catch (NumberFormatException error) {
            return -1;
        }
    }

    /** Sends messages one at a time, as each needs the watch's ACK before the next. */
    private void send(String watch, int token, List<Map<Integer, PebbleDictionaryItem>> messages,
                      int index, Capability required) {
        if (index >= messages.size() || token != latestToken.get() || !enabled()
                || (required != null && !allowed(required))) {
            return;
        }
        Map<Integer, PebbleDictionaryItem> message = messages.get(index);
        // A user can revoke contact sharing while a batch is in flight.
        if (message.containsKey(KEY_AVATAR_DATA) && !allowed(Capability.CONTACTS)) {
            return;
        }
        if (message.containsKey(KEY_CALL_NAME) && !allowed(Capability.CONTACTS)) {
            message.remove(KEY_CALL_NAME);
        }
        sender.sendDataToPebble(
                WatchApp.DIALER.uuid,
                message,
                results -> {
                    TransmissionResult result = results == null || results.isEmpty()
                            ? null
                            : results.values().iterator().next();
                    if (result instanceof TransmissionResult.Success) {
                        send(watch, token, messages, index + 1, required);
                    } else {
                        Log.w(TAG, "Stopped sending to the watch");
                    }
                },
                Collections.singletonList(new WatchIdentifier(watch)));
    }

    private static Map<Integer, PebbleDictionaryItem> resultMessage(int token, int result) {
        Map<Integer, PebbleDictionaryItem> message = new HashMap<>();
        message.put(KEY_TOKEN, new PebbleDictionaryItem.Int32(token));
        message.put(KEY_RESULT, new PebbleDictionaryItem.Int32(result));
        message.put(KEY_FINAL, new PebbleDictionaryItem.Int32(1));
        return message;
    }

    private static Map<Integer, PebbleDictionaryItem> pageMessage(int token, int total, int offset,
                                                                  String items) {
        Map<Integer, PebbleDictionaryItem> message = new HashMap<>();
        message.put(KEY_TOKEN, new PebbleDictionaryItem.Int32(token));
        message.put(KEY_RESULT, new PebbleDictionaryItem.Int32(RESULT_OK));
        message.put(KEY_TOTAL, new PebbleDictionaryItem.Int32(total));
        message.put(KEY_OFFSET, new PebbleDictionaryItem.Int32(offset));
        message.put(KEY_ITEMS, new PebbleDictionaryItem.Text(items));
        return message;
    }

    private static String encodeNumber(ContactDirectory.PhoneEntry entry) {
        String subtitle = entry.label.isEmpty() ? entry.number : entry.label + " " + entry.number;
        return encode(entry.dataId, entry.name, subtitle);
    }

    private static String encode(long id, String title, String subtitle) {
        return String.valueOf(id) + FIELD_SEPARATOR + field(title) + FIELD_SEPARATOR + field(subtitle);
    }

    /** Removes separators and control characters and trims to whole UTF-8 characters. */
    static String field(String text) {
        StringBuilder clean = new StringBuilder();
        int bytes = 0;
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            i += Character.charCount(codePoint);
            if (Character.isISOControl(codePoint)) {
                codePoint = ' ';
            }
            int size = new String(Character.toChars(codePoint))
                    .getBytes(StandardCharsets.UTF_8).length;
            if (bytes + size > MAX_FIELD_BYTES) {
                break;
            }
            clean.appendCodePoint(codePoint);
            bytes += size;
        }
        return clean.toString().trim();
    }

    private static int intValue(PebbleDictionaryItem item, int fallback) {
        return item instanceof PebbleDictionaryItem.Int32
                ? ((PebbleDictionaryItem.Int32) item).getValue()
                : fallback;
    }

    private static String textValue(PebbleDictionaryItem item) {
        return item instanceof PebbleDictionaryItem.Text
                ? ((PebbleDictionaryItem.Text) item).getValue()
                : null;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
