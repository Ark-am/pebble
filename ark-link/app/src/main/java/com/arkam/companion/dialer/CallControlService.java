package com.arkam.companion.dialer;

import android.os.Build;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.InCallService;
import android.telephony.PhoneNumberUtils;

import com.arkam.companion.Access;
import com.arkam.companion.Capability;
import com.arkam.companion.WatchApp;

/**
 * Android can bind the watch-profile InCallService for any phone call. Only
 * observe a matching outgoing call placed by this dialer while its own call
 * controls are enabled. Android invokes the service on the main thread, as
 * does DialerHandler. Android's phone app continues to own the call UI.
 */
public final class CallControlService extends InCallService {
    interface Listener {
        void onAudioChanged(CallAudioState state);
        void onCallState(int state, long connectedAtMillis);
        void onCallEnded();
    }

    private static CallControlService running;
    private static Listener listener;
    private static String number;
    private static long startedAt;
    private Call tracked;

    private final Call.Callback callback = new Call.Callback() {
        @Override
        public void onStateChanged(Call call, int state) {
            if (tracked == call && allowed()) {
                listener.onCallState(state, call.getDetails().getConnectTimeMillis());
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        running = this;
    }

    @Override
    public void onDestroy() {
        detach();
        if (running == this) {
            running = null;
        }
        super.onDestroy();
    }

    private boolean allowed() {
        return running == this && listener != null
                && Access.allowed(this, WatchApp.DIALER, Capability.CALLS)
                && Access.allowed(this, WatchApp.DIALER, Capability.LINK);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onCallAdded(Call call) {
        if (Build.VERSION.SDK_INT < 31 || tracked != null || !allowed()) {
            return;
        }
        Call.Details details = call.getDetails();
        if (details.getCallDirection() != Call.Details.DIRECTION_OUTGOING
                || details.getCreationTimeMillis() < startedAt || details.getHandle() == null) {
            return;
        }
        String handle = details.getHandle().getSchemeSpecificPart();
        if (handle == null || !PhoneNumberUtils.normalizeNumber(number)
                .equals(PhoneNumberUtils.normalizeNumber(handle))) {
            return;
        }
        tracked = call;
        call.registerCallback(callback);
        callback.onStateChanged(call, details.getState());
        onCallAudioStateChanged(getCallAudioState());
    }

    @Override
    public void onCallRemoved(Call call) {
        if (tracked == call) {
            detach();
            if (allowed()) {
                listener.onCallEnded();
            }
        }
    }

    private void detach() {
        if (tracked != null) {
            tracked.unregisterCallback(callback);
            tracked = null;
        }
    }

    // Audio and mute are device-wide. Never change or report them if a
    // second call is using the phone, even if our call is still on hold.
    private boolean controlsAudio() {
        return tracked != null && allowed() && getCalls().size() == 1
                && getCalls().contains(tracked);
    }

    @Override
    public void onCallAudioStateChanged(CallAudioState state) {
        if (state != null && controlsAudio()) {
            listener.onAudioChanged(state);
        }
    }

    static void watch(String dialedNumber, long requestTime, Listener updates) {
        stop();
        number = dialedNumber;
        startedAt = requestTime;
        listener = updates;
        // Telecom may have bound us before placeCall() returned.
        if (running != null) {
            for (Call call : running.getCalls()) {
                running.onCallAdded(call);
            }
        }
    }

    static void stop() {
        if (running != null) {
            running.detach();
        }
        listener = null;
        number = null;
    }

    static boolean disconnect() {
        if (running == null || running.tracked == null || !running.allowed()) {
            return false;
        }
        running.tracked.disconnect();
        return true;
    }

    @SuppressWarnings("deprecation")
    static boolean setRoute(int route) {
        if (running == null || !running.controlsAudio()) {
            return false;
        }
        CallAudioState state = running.getCallAudioState();
        if (state == null || Integer.bitCount(route) != 1
                || (state.getSupportedRouteMask() & route) == 0) {
            return false;
        }
        try {
            running.setAudioRoute(route);
            return true;
        } catch (SecurityException | IllegalArgumentException error) {
            // The watch profile or selected output may have gone away.
            return false;
        }
    }

    static boolean requestMute(boolean muted) {
        if (running == null || !running.controlsAudio()) {
            return false;
        }
        try {
            running.setMuted(muted);
            return true;
        } catch (SecurityException error) {
            return false;
        }
    }
}
