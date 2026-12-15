package com.arkam.pebblevoicecommands;

import android.util.Log;

import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;

import io.rebble.pebblekit2.client.java.BaseJavaPebbleListenerService;
import io.rebble.pebblekit2.client.java.DefaultJavaPebbleSender;
import io.rebble.pebblekit2.client.java.JavaPebbleSender;
import io.rebble.pebblekit2.common.model.PebbleDictionaryItem;
import io.rebble.pebblekit2.common.model.ReceiveResult;
import io.rebble.pebblekit2.common.model.WatchIdentifier;

public final class VoiceCommandService extends BaseJavaPebbleListenerService {
    private static final String TAG = "PhoneVoiceCommands";
    private static final UUID WATCHAPP_UUID =
            UUID.fromString("01430625-332e-46aa-b212-89d36377c0a5");

    private static final int KEY_TRANSCRIPT = 1;
    private static final int KEY_RESULT = 2;
    private static final int KEY_REPLY = 3;
    // Keys 4 to 8 carry the watch's own settings.
    private static final int KEY_SUGGESTION = 9;
    // Keys 10 to 15 carry the watch's quick commands.
    private static final int KEY_CHOICES = 16;
    private static final int KEY_CHOICE = 17;

    // Commands run in order, off the main thread, one at a time.
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private JavaPebbleSender sender;
    private Flashlight flashlight;
    private CommandRouter router;

    @Override
    public void onCreate() {
        super.onCreate();
        sender = new DefaultJavaPebbleSender(this);
        flashlight = new Flashlight(this);
        router = new CommandRouter(this, flashlight);
    }

    @Override
    public void onDestroy() {
        executor.shutdownNow();
        flashlight.close();
        try {
            sender.close();
        }
        catch (Exception error) {
            Log.w(TAG, "Could not close Pebble sender", error);
        }
        super.onDestroy();
    }

    @Override
    protected void onMessageReceived(
            @NotNull UUID watchappUUID,
            @NotNull Map<Integer, ? extends PebbleDictionaryItem> data,
            @NotNull String watch,
            @NotNull Consumer<ReceiveResult> responder) {
        if (!WATCHAPP_UUID.equals(watchappUUID)) {
            responder.accept(ReceiveResult.Nack.INSTANCE);
            return;
        }

        PebbleDictionaryItem choice = data.get(KEY_CHOICE);
        if (choice instanceof PebbleDictionaryItem.Int32) {
            int index = ((PebbleDictionaryItem.Int32) choice).getValue();
            responder.accept(ReceiveResult.Ack.INSTANCE);
            // The pick list's row, from an earlier "Which one?".
            run(watch, () -> "Picked " + router.choiceName(index), () -> router.choose(index));
            return;
        }

        PebbleDictionaryItem item = data.get(KEY_TRANSCRIPT);
        if (!(item instanceof PebbleDictionaryItem.Text)) {
            responder.accept(ReceiveResult.Nack.INSTANCE);
            return;
        }

        String transcript = ((PebbleDictionaryItem.Text) item).getValue();
        responder.accept(ReceiveResult.Ack.INSTANCE);
        run(watch, () -> transcript, () -> router.handle(transcript));
    }

    /** Runs a command in turn, records it for the phone screen and replies to the watch. */
    private void run(String watch, Supplier<String> describe, Supplier<CommandResult> command) {
        executor.execute(() -> {
            String description = describe.get();
            CommandResult result;
            try {
                result = command.get();
            }
            catch (RuntimeException error) {
                Log.e(TAG, "Command failed: " + description, error);
                result = CommandResult.failed("Something went wrong");
            }
            CommandLog.record(this, description, result);
            sendResult(watch, result);
        });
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

        sender.sendDataToPebble(
                WATCHAPP_UUID,
                response,
                transmission -> { },
                Collections.singletonList(new WatchIdentifier(watch)));
    }
}
