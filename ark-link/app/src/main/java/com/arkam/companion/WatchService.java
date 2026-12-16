package com.arkam.companion;

import android.content.SharedPreferences;

import com.arkam.companion.dialer.DialerHandler;
import com.arkam.companion.voice.VoiceHandler;

import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import io.rebble.pebblekit2.client.DefaultPebbleAndroidAppPicker;
import io.rebble.pebblekit2.client.PebbleAndroidAppPicker;
import io.rebble.pebblekit2.client.java.BaseJavaPebbleListenerService;
import io.rebble.pebblekit2.client.java.JavaPebbleAndroidAppPicker;
import io.rebble.pebblekit2.common.model.PebbleDictionaryItem;
import io.rebble.pebblekit2.common.model.ReceiveResult;

/** PebbleKit delivers messages for every supported UUID to this single service on main. */
public final class WatchService extends BaseJavaPebbleListenerService {
    static final String PEBBLE_PACKAGE = "coredevices.coreapp";
    private DialerHandler dialer;
    private VoiceHandler voice;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener = (prefs, key) -> {
        if (dialer != null && !Access.enabled(this, WatchApp.DIALER)) {
            dialer.close();
            dialer = null;
        }
        if (voice != null && (!Access.enabled(this, WatchApp.VOICE)
                || WatchApp.VOICE.key(Capability.CONTACTS).equals(key))) {
            voice.close();
            voice = null;
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        selectPebble(this);
        Access.prefs(this).registerOnSharedPreferenceChangeListener(listener);
    }

    static void selectPebble(android.content.Context context) {
        // Do not let an unrelated app claiming the service action become the automatic sender.
        PebbleAndroidAppPicker picker = DefaultPebbleAndroidAppPicker.getInstance(context.getApplicationContext());
        picker.setEnableAutoSelect(false);
        if (picker.getAllEligibleApps().contains(PEBBLE_PACKAGE)) {
            JavaPebbleAndroidAppPicker.selectApp(picker, PEBBLE_PACKAGE);
        }
    }

    @Override public void onDestroy() {
        Access.prefs(this).unregisterOnSharedPreferenceChangeListener(listener);
        if (dialer != null) dialer.close();
        if (voice != null) voice.close();
        super.onDestroy();
    }

    @Override protected void onMessageReceived(UUID uuid, Map<Integer, ? extends PebbleDictionaryItem> data,
                                               String watch, Consumer<ReceiveResult> reply) {
        WatchApp app = WatchApp.from(uuid);
        if (app == null || !Access.enabled(this, app) || watch.isEmpty()) {
            reply.accept(ReceiveResult.Nack.INSTANCE);
            return;
        }
        switch (app) {
            case DIALER:
                if (dialer == null) dialer = new DialerHandler(this);
                dialer.receive(data, watch, reply);
                break;
            case RINGER:
                SoundMode.receive(this, data, watch, reply);
                break;
            case VOICE:
                if (voice == null) voice = new VoiceHandler(this);
                voice.receive(data, watch, reply);
                break;
            default:
                reply.accept(ReceiveResult.Nack.INSTANCE);
        }
    }
}
