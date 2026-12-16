package com.arkam.companion;

import android.content.Context;
import android.media.AudioManager;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import io.rebble.pebblekit2.client.java.DefaultJavaPebbleSender;
import io.rebble.pebblekit2.client.java.JavaPebbleSender;
import io.rebble.pebblekit2.common.model.PebbleDictionaryItem;
import io.rebble.pebblekit2.common.model.ReceiveResult;
import io.rebble.pebblekit2.common.model.WatchIdentifier;

final class SoundMode {
    static final int OK = 0, FAILED = 1, NEEDS_ACCESS = 2;

    static void receive(Context context, Map<Integer, ? extends PebbleDictionaryItem> data,
                        String watch, Consumer<ReceiveResult> reply) {
        if (!(data.get(1) instanceof PebbleDictionaryItem.Int32)) {
            reply.accept(ReceiveResult.Nack.INSTANCE);
            return;
        }
        int mode = ((PebbleDictionaryItem.Int32) data.get(1)).getValue();
        if (mode < 0 || mode > 2) {
            reply.accept(ReceiveResult.Nack.INSTANCE);
            return;
        }
        AudioManager audio = context.getSystemService(AudioManager.class);
        int result = NEEDS_ACCESS;
        int current = AudioManager.RINGER_MODE_NORMAL;
        if (Access.allowed(context, WatchApp.RINGER, Capability.SOUND)) {
            result = FAILED;
            try {
                // Pebble values 0, 1 and 2 equal Android silent, vibrate and normal respectively.
                if (audio != null && !audio.isVolumeFixed()) {
                    audio.setRingerMode(mode);
                    current = audio.getRingerMode();
                    result = current == mode ? OK : FAILED;
                }
            } catch (SecurityException blocked) {
                result = NEEDS_ACCESS;
            }
        }
        reply.accept(ReceiveResult.Ack.INSTANCE);
        Map<Integer, PebbleDictionaryItem> response = new HashMap<>();
        response.put(2, new PebbleDictionaryItem.Int32(result));
        response.put(3, new PebbleDictionaryItem.Int32(current));
        JavaPebbleSender sender = new DefaultJavaPebbleSender(context);
        sender.sendDataToPebble(WatchApp.RINGER.uuid, response, sent -> {
            try { sender.close(); } catch (Exception ignored) { }
        }, Collections.singletonList(new WatchIdentifier(watch)));
    }
}
