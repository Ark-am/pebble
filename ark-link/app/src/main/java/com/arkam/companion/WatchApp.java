package com.arkam.companion;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

import static com.arkam.companion.Capability.*;

/** Stable keys and Pebble UUIDs. The order here is the order shown in the app. */
public enum WatchApp {
    DIALER("8269f312-4d4c-4149-95fa-9f5042fcf467", "Phone Dialer", "535ac1ed5b164fcbac2ddc85",
            "Call from your wrist", "Dial a number or call someone from your favorites, contacts or recent watch calls.",
            R.drawable.phone, CALLS, EnumSet.of(CALLS, CONTACTS, LINK, END_CALLS)),
    RINGER("9e7fbef8-d934-4538-ae25-11f29029b3a4", "Phone Sound Mode", "phone-sound-mode_a3e613e0ba964d40820b6b88",
            "Ring, vibrate or silence", "Switch your phone between normal, vibrate and silent from your watch.",
            R.drawable.sound, SOUND, EnumSet.of(SOUND)),
    VOICE("01430625-332e-46aa-b212-89d36377c0a5", "Phone Voice Commands", "phone-voice-commands_d748d62b5c664410a7fd62bb",
            "Control your phone by voice", "Use Pebble dictation to control music, adjust volume or turn on the flashlight.",
            R.drawable.mic, null, EnumSet.of(LINK, CONTACTS, CALLS));

    public final UUID uuid;
    final String title, url, subtitle, summary;
    final int icon;
    final Capability required;
    final Set<Capability> capabilities;

    WatchApp(String id, String title, String slug, String subtitle, String summary,
             int icon, Capability required, Set<Capability> capabilities) {
        uuid = UUID.fromString(id);
        this.title = title;
        url = "https://apps.repebble.com/" + slug;
        this.subtitle = subtitle;
        this.summary = summary;
        this.icon = icon;
        this.required = required;
        this.capabilities = Collections.unmodifiableSet(capabilities);
    }

    static WatchApp from(UUID uuid) {
        for (WatchApp app : values()) if (app.uuid.equals(uuid)) return app;
        return null;
    }

    String key(Capability capability) {
        return uuid + "." + (capability == null ? "enabled" : capability.name());
    }

    boolean needsCallProfile() {
        return this == DIALER;
    }

    boolean usesPairedPicker(int sdk, boolean chosePaired) {
        return sdk >= 31 && supports(LINK, sdk) && (needsCallProfile() || chosePaired);
    }

    boolean supports(Capability capability, int sdk) {
        if (!capabilities.contains(capability)) return false;
        if (capability == END_CALLS) return sdk >= 28;
        if (capability == LINK) return sdk >= (this == DIALER ? 31 : 29);
        return true;
    }
}
