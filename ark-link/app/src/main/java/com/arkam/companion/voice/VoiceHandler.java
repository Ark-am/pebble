package com.arkam.companion.voice;

import android.content.Context;
import android.os.SystemClock;

import com.arkam.companion.Access;
import com.arkam.companion.Capability;
import com.arkam.companion.WatchApp;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import io.rebble.pebblekit2.client.java.DefaultJavaPebbleSender;
import io.rebble.pebblekit2.client.java.JavaPebbleSender;
import io.rebble.pebblekit2.common.model.PebbleDictionaryItem;
import io.rebble.pebblekit2.common.model.ReceiveResult;
import io.rebble.pebblekit2.common.model.WatchIdentifier;

/** Phone Voice Commands. The shared Pebble service selects this handler by UUID. */
public final class VoiceHandler implements AutoCloseable {
    private static final int KEY_TRANSCRIPT = 1;
    private static final int KEY_RESULT = 2;
    private static final int KEY_REPLY = 3;
    private static final int KEY_SUGGESTION = 9;
    private static final int KEY_CHOICES = 16;
    private static final int KEY_CHOICE = 17;

    private final Context context;
    private final JavaPebbleSender sender;
    private final PendingChoices choices = new PendingChoices();
    // Serialise contact lookups, commands and replies without blocking Pebble's thread.
    private final ScheduledThreadPoolExecutor executor = new ScheduledThreadPoolExecutor(1);

    public VoiceHandler(Context context) {
        this.context = context.getApplicationContext();
        sender = new DefaultJavaPebbleSender(this.context);
    }

    public void receive(Map<Integer, ? extends PebbleDictionaryItem> data, String watch,
                        Consumer<ReceiveResult> responder) {
        PebbleDictionaryItem choice = data.get(KEY_CHOICE);
        PebbleDictionaryItem text = data.get(KEY_TRANSCRIPT);
        if (!Access.enabled(context, WatchApp.VOICE) || watch == null || watch.isEmpty()
                || data.size() != 1 || (!(choice instanceof PebbleDictionaryItem.Int32)
                && !(text instanceof PebbleDictionaryItem.Text))) {
            responder.accept(ReceiveResult.Nack.INSTANCE);
            return;
        }

        String transcript = text == null ? null : ((PebbleDictionaryItem.Text) text).getValue();
        int index = choice == null ? -1 : ((PebbleDictionaryItem.Int32) choice).getValue();
        if (transcript != null && (transcript.trim().isEmpty()
                || transcript.getBytes(StandardCharsets.UTF_8).length > WatchText.MAX_TRANSCRIPT_BYTES)) {
            responder.accept(ReceiveResult.Nack.INSTANCE);
            return;
        }

        long receivedAt = SystemClock.elapsedRealtime();
        try {
            executor.execute(() -> run(watch, transcript, index, receivedAt));
        } catch (RejectedExecutionException closed) {
            responder.accept(ReceiveResult.Nack.INSTANCE);
            return;
        }
        responder.accept(ReceiveResult.Ack.INSTANCE);
    }

    private void run(String watch, String transcript, int index, long receivedAt) {
        if (executor.isShutdown() || !Access.enabled(context, WatchApp.VOICE)) {
            choices.discard(watch);
            return;
        }
        CommandRouter router = new CommandRouter(context, watch, choices, receivedAt);
        CommandResult result;
        try {
            result = transcript != null ? router.handle(transcript) : router.choose(index);
        } catch (RuntimeException ignored) {
            // Android exceptions can include private URI and contact data.
            choices.discard(watch);
            result = CommandResult.failed("Could not run that command");
        }

        if (executor.isShutdown() || !Access.enabled(context, WatchApp.VOICE)) {
            choices.discard(watch);
            return;
        }
        if (result.choices != null) {
            if (!Access.allowed(context, WatchApp.VOICE, Capability.CONTACTS)) {
                choices.discard(watch);
                result = CommandResult.permissionRequired("Allow contacts for Voice Commands");
            } else {
                // No transcript, contact or message captured by the expiry task.
                executor.schedule(() -> choices.expire(SystemClock.elapsedRealtime()),
                        PendingChoices.TIMEOUT_MS, TimeUnit.MILLISECONDS);
            }
        }
        sendResult(watch, result);
    }

    private void sendResult(String watch, CommandResult result) {
        Map<Integer, PebbleDictionaryItem> response = new HashMap<>();
        response.put(KEY_RESULT, new PebbleDictionaryItem.Int32(result.code));
        response.put(KEY_REPLY, new PebbleDictionaryItem.Text(
                WatchText.fit(result.reply, WatchText.MAX_REPLY_BYTES)));
        if (result.suggestion != null) {
            response.put(KEY_SUGGESTION, new PebbleDictionaryItem.Text(result.suggestion));
        }
        if (result.choices != null) {
            response.put(KEY_CHOICES, new PebbleDictionaryItem.Text(result.choices));
        }
        sender.sendDataToPebble(WatchApp.VOICE.uuid, response, transmission -> { },
                Collections.singletonList(new WatchIdentifier(watch)));
    }

    @Override
    public void close() {
        executor.shutdownNow();
        choices.clear();
        try {
            sender.close();
        } catch (Exception ignored) {
            // The Pebble transport may already have disconnected.
        }
    }
}
