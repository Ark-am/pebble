package com.arkam.pebblevoicecommands;

import android.content.Context;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** The phone's torch. Needs no permission, only a camera with a flash. */
final class Flashlight extends CameraManager.TorchCallback {
    private static final String TAG = "PhoneVoiceCommands";
    // Android reports the torch's state within moments of registering.
    private static final long STATE_WAIT_MS = 500;

    private final CameraManager cameras;
    private final String cameraId;
    // Android reports the torch state on registration and on every change.
    private volatile boolean on;
    // Opened by the first report, so a command straight after the service
    // starts does not take the torch to be off when it is on.
    private final CountDownLatch stateKnown = new CountDownLatch(1);

    Flashlight(Context context) {
        cameras = context.getSystemService(CameraManager.class);
        cameraId = findCamera(cameras);
        if (cameraId != null) {
            cameras.registerTorchCallback(this, new Handler(Looper.getMainLooper()));
        }
    }

    boolean available() {
        return cameraId != null;
    }

    /**
     * Waits briefly for Android's first report, so never call it on the main
     * thread, where the report arrives.
     */
    boolean isOn() {
        try {
            if (!stateKnown.await(STATE_WAIT_MS, TimeUnit.MILLISECONDS)) {
                Log.w(TAG, "Torch state not reported yet");
            }
        }
        catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        }
        return on;
    }

    void set(boolean enabled) throws CameraAccessException {
        cameras.setTorchMode(cameraId, enabled);
        on = enabled;
    }

    void close() {
        if (cameraId != null) {
            cameras.unregisterTorchCallback(this);
        }
    }

    @Override
    public void onTorchModeChanged(String id, boolean enabled) {
        if (id.equals(cameraId)) {
            on = enabled;
            stateKnown.countDown();
        }
    }

    @Override
    public void onTorchModeUnavailable(String id) {
        if (id.equals(cameraId)) {
            on = false;
            stateKnown.countDown();
        }
    }

    /** Prefers the rear camera, since that is where the flash usually is. */
    private static String findCamera(CameraManager cameras) {
        if (cameras == null) {
            return null;
        }
        String fallback = null;
        try {
            for (String id : cameras.getCameraIdList()) {
                CameraCharacteristics characteristics = cameras.getCameraCharacteristics(id);
                if (!Boolean.TRUE.equals(characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) {
                    continue;
                }
                Integer facing = characteristics.get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    return id;
                }
                if (fallback == null) {
                    fallback = id;
                }
            }
        }
        catch (CameraAccessException error) {
            Log.w(TAG, "Could not list cameras", error);
        }
        return fallback;
    }
}
