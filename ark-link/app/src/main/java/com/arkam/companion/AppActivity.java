package com.arkam.companion;

import android.Manifest;
import android.app.AlertDialog;
import android.transition.ChangeBounds;
import android.transition.Fade;
import android.transition.TransitionManager;
import android.transition.TransitionSet;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.companion.AssociationRequest;
import android.companion.BluetoothDeviceFilter;
import android.companion.BluetoothLeDeviceFilter;
import android.companion.CompanionDeviceManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.IntentSender;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import static com.arkam.companion.Capability.*;

public final class AppActivity extends Screen {
    private static final int PERMISSION = 1, SETTINGS = 2, ASSOCIATE = 3;
    private WatchApp app;
    private Capability pending;
    private LinkAttempt linking;
    private boolean showAllPaired;
    private String linkMessage;

    private static final class LinkAttempt {
        final boolean paired;
        boolean chooserOpen;
        CharSequence error;

        LinkAttempt(boolean paired) { this.paired = paired; }
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        app = WatchApp.valueOf(getIntent().getStringExtra("app"));
        if (state == null) return;
        if (state.containsKey("pending")) pending = Capability.valueOf(state.getString("pending"));
        linkMessage = state.getString("linkMessage");
        showAllPaired = state.getBoolean("showAllPaired");
        if (state.getBoolean("chooserOpen")) {
            linking = new LinkAttempt(state.getBoolean("paired"));
            linking.chooserOpen = true;
        }
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean("showAllPaired", showAllPaired);
        if (linking != null && !linking.chooserOpen) {
            // A pending callback belongs to the old Activity. Let the user retry after rotation.
            out.putString("linkMessage", "Watch search was interrupted. Tap Link to try again.");
        } else {
            if (pending != null) out.putString("pending", pending.name());
            out.putString("linkMessage", linkMessage);
            if (linking != null) {
                out.putBoolean("chooserOpen", true);
                out.putBoolean("paired", linking.paired);
            }
        }
        super.onSaveInstanceState(out);
    }

    @Override protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        body.removeAllViews();
        bar("Watch apps");
        boolean on = Access.enabled(this, app);
        LinearLayout header = row();
        header.addView(tile(app, 56));
        gap(header, 14);
        grow(header, text(app.title, 24, BOLD, ink));
        add(header, 21);
        paragraph(app.summary);

        LinearLayout master = row();
        master.setBackground(round(on ? tint : surface, 18));
        pad(master, 17, 6, 13, 6);
        TextView label = text("Enable on this phone", 16, MEDIUM, on ? accent : ink);
        grow(master, label);
        LinearLayout controls = column();
        AppSwitch toggle = new AppSwitch(this, "Enable " + app.title, on, enabled -> {
            Access.select(this, app, enabled);
            if (!enabled) {
                pending = null;
                linking = null;
                showAllPaired = false;
                linkMessage = null;
            }
            master.setBackground(round(enabled ? tint : surface, 18));
            label.setTextColor(enabled ? accent : ink);
            if (Motion.enabled(this)) {
                TransitionSet change = new TransitionSet();
                // Clear the old text before the new content appears in the same space.
                change.addTransition(new Fade(Fade.OUT).setDuration(80));
                change.addTransition(new ChangeBounds().setStartDelay(35).setDuration(225)
                        .setInterpolator(Motion.SETTLE));
                change.addTransition(new Fade(Fade.IN).setStartDelay(85).setDuration(155));
                TransitionManager.beginDelayedTransition(body, change);
            }
            showControls(controls, enabled);
        });
        master.addView(toggle);
        tap(master, 18, toggle::performClick);
        add(master, 20);
        add(controls, 0);
        showControls(controls, on);

        if (app == WatchApp.RINGER) {
            heading("On your watch");
            paragraph("Open Phone Sound Mode and press Select for Vibrate. Scroll to Normal or Silent to choose a different mode.");
            paragraph("For faster access, assign the watch app to a Quick Launch button in Pebble settings.");
        } else if (app == WatchApp.VOICE) {
            heading("Things to say");
            paragraph("“Pause the music”\n“Turn on the flashlight”\n“Set a timer for five minutes”");
            paragraph("Pebble handles dictation. You review and send text drafts in your messaging app.");
        } else {
            heading("Recent calls");
            paragraph("Your watch shows the last 50 numbers dialed with Phone Dialer. Clear them in Settings.");
        }
        LinearLayout store = action(R.drawable.store, "View in Pebble Store", true, () -> open(app.url));
        store.setBackground(round(surface, 17));
        add(store, 22);
    }

    private void showControls(LinearLayout controls, boolean enabled) {
        controls.removeAllViews();
        if (!enabled) {
            String copy = "Turn on " + app.title + " to choose what it can use. Other watch apps keep their own settings.";
            TextView off = text(copy, 15, NORMAL, muted);
            off.setLineSpacing(dp(5), 1);
            add(controls, off, 9);
            return;
        }
        add(controls, text(app.required == null ? "Optional access" : "Phone access", 20, BOLD, ink), 26);
        LinearLayout list = panel();
        for (Capability cap : app.capabilities) {
            if (!app.supports(cap, Build.VERSION.SDK_INT)) continue;
            if (cap == END_CALLS && Access.allowed(this, app, LINK)) continue;
            if (list.getChildCount() != 0) rule(list);
            add(list, permissionRow(cap), 0);
            if (cap == LINK && linkMessage != null) {
                TextView message = text(linkMessage, 14, NORMAL, ink);
                message.setBackgroundColor(tint);
                pad(message, 17, 12, 17, 12);
                message.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
                add(list, message, 0);
            }
        }
        add(controls, list, 12);
    }

    private String title(Capability cap) {
        switch (cap) {
            case CALLS: return "Phone calls";
            case CONTACTS: return "Contacts";
            case END_CALLS: return "End calls";
            case SOUND: return "Do Not Disturb";
            case LINK: return app == WatchApp.DIALER ? "Call controls" : "Watch link";
            default: throw new IllegalArgumentException();
        }
    }

    private String reason(Capability cap) {
        switch (cap) {
            case CALLS: return app == WatchApp.DIALER ? "Required to dial from your watch." : "Call a number or contact by voice.";
            case CONTACTS: return app == WatchApp.DIALER ? "Show names, numbers, favorites and photos on your watch." : "Match spoken names and show contact choices on your watch.";
            case END_CALLS: return "Hang up the foreground call without a watch link.";
            case LINK: return app == WatchApp.DIALER ? "Link your Pebble to mute, hang up or switch audio." : "Open apps, timers, directions and text drafts from your watch.";
            case SOUND: return "Let the watch switch your ringer to and from silent.";
            default: throw new IllegalArgumentException();
        }
    }

    private LinearLayout permissionRow(Capability cap) {
        boolean allowed = Access.allowed(this, app, cap);
        LinearLayout line = row();
        pad(line, 17, 14, 13, 14);
        LinearLayout copy = column();
        add(copy, text(title(cap), 16, MEDIUM, ink), 0);
        add(copy, text(reason(cap), 14, NORMAL, muted), 4);
        grow(line, copy);
        gap(line, 12);
        String button = allowed ? "Allowed" : cap == LINK ? "Link" : "Allow";
        TextView label = text(button, 14, MEDIUM, allowed ? green : accent);
        label.setGravity(Gravity.CENTER);
        label.setMinimumWidth(dp(73));
        pad(label, 12, 9, 12, 9);
        label.setBackground(round(allowed ? (dark ? 0xff173e35 : 0xffddf5e9) : tint, 24));
        line.addView(label);
        tap(line, 16, () -> {
            if (allowed) {
                dialog().setTitle("Turn off " + title(cap) + "?")
                    .setMessage("This changes access only for " + app.title + ". You can manage Android permissions for all watch apps in Settings.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Turn off", (d,w) -> { Access.consent(this, app, cap, false); render(); })
                    .show();
            } else confirm(cap);
        });
        return line;
    }

    private void confirm(Capability cap) {
        if (linking != null || !Access.enabled(this, app)) return;
        String explanation;
        switch (cap) {
            case CONTACTS:
                explanation = app == WatchApp.DIALER
                    ? "Ark-Link reads your contacts when you browse or dial from your Pebble. Names, numbers, favorites and available contact photos travel through the Pebble app to your watch."
                    : "Ark-Link looks up your contacts on this phone to match spoken names for calls and text drafts. Matching names and number choices may appear on your Pebble.";
                break;
            case CALLS:
                explanation = "Ark-Link can place calls directly when you request them from your watch. Carrier charges may apply."
                    + (app == WatchApp.DIALER ? " It keeps the last 50 numbers and times on this phone for Recent calls." : " Check the transcript on your watch before confirming.");
                break;
            case END_CALLS:
                explanation = "Android allows Ark-Link to end the foreground call. With overlapping calls, this may hang up a different call. Use linked call controls when possible.";
                break;
            case SOUND:
                explanation = "Ark-Link needs Do Not Disturb access to change your phone’s ringer mode. In Android settings, choose Ark-Link and allow access.";
                break;
            case LINK:
                explanation = app == WatchApp.DIALER
                        ? "Approve the Android watch profile so Ark-Link can check call status and control audio for calls you start in Phone Dialer."
                        : "Link your Pebble so Ark-Link can open the clock, maps, messaging and other apps when you ask from your watch. Review and send texts on your phone.";
                break;
            default: return;
        }
        boolean granted = Access.granted(this, app, cap);
        boolean offerPaired = cap == LINK && !granted
                && app.usesPairedPicker(Build.VERSION.SDK_INT, true);
        AlertDialog.Builder prompt = dialog().setTitle(title(cap) + " for " + app.title)
                .setNegativeButton("Cancel", null);
        if (cap == LINK && granted) {
            explanation += "\n\nAndroid already has a watch link. Choose Allow to use it here.";
        } else if (offerPaired) {
            explanation += "\n\nChoose Paired devices to use an existing pairing. This needs Nearby devices access. If your watch isn’t listed, use Find watch to search nearby.";
            prompt.setNeutralButton("Find watch", (d,w) -> request(cap, false));
        }
        prompt.setMessage(explanation)
                .setPositiveButton(granted ? "Allow" : offerPaired ? "Paired devices" : "Continue",
                        (d,w) -> request(cap, offerPaired))
                .show();
    }

    private void request(Capability cap, boolean chosePaired) {
        if (!Access.enabled(this, app) || linking != null) return;
        pending = cap;
        if (cap == LINK) linkMessage = null;
        if (Access.granted(this, app, cap)) {
            complete();
        } else if (cap == SOUND) {
            settings(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
        } else if (cap == LINK) {
            if (!app.usesPairedPicker(Build.VERSION.SDK_INT, chosePaired)) {
                associate(null);
            } else if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                    != PackageManager.PERMISSION_GRANTED) {
                askAndroid(Manifest.permission.BLUETOOTH_CONNECT);
            } else choosePairedWatch();
        } else askAndroid(cap.permission);
    }

    private void askAndroid(String permission) {
        if (getPreferences(MODE_PRIVATE).getBoolean(permission, false)
                && !shouldShowRequestPermissionRationale(permission)) {
            note("Open Permissions to allow access for Ark-Link.");
            settings(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
        } else requestPermissions(new String[]{permission}, PERMISSION);
    }

    private void settings(Intent intent) {
        try { startActivityForResult(intent, SETTINGS); }
        catch (ActivityNotFoundException | SecurityException unavailable) {
            if (pending == LINK) {
                linkFailed("Couldn’t open Android Settings. Allow Nearby devices for Ark-Link or use Find watch.");
                return;
            }
            pending = null;
            note("Open Android Settings to manage access for Ark-Link.");
        }
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code != PERMISSION || pending == null) return;
        if (results.length == 0 || permissions.length == 0) {
            if (pending == LINK) linkFailed("Nearby devices request was interrupted. Tap Link to try again.");
            else pending = null;
            return;
        }
        getPreferences(MODE_PRIVATE).edit().putBoolean(permissions[0], results[0] != PackageManager.PERMISSION_GRANTED).apply();
        afterSettings();
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code == SETTINGS) afterSettings();
        if (code == ASSOCIATE && pending == LINK && linking != null && linking.chooserOpen) {
            if (result == RESULT_OK) complete();
            else linkFailed(LinkFailure.message(result, linking.error, linking.paired, Build.VERSION.SDK_INT));
        }
    }

    private void afterSettings() {
        if (pending != LINK) {
            complete();
        } else if (Build.VERSION.SDK_INT >= 31 &&
                checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
            choosePairedWatch();
        } else {
            linkFailed(LinkFailure.NEARBY);
        }
    }

    private void complete() {
        if (pending == null) return;
        linking = null;
        Access.consent(this, app, pending, true);
        if (!Access.allowed(this, app, pending)) {
            if (pending == LINK) {
                linkMessage = Access.linkProblem(this, app);
                if (linkMessage == null) linkMessage = "Android just enabled the link. Tap Link and choose Allow.";
            } else note(title(pending) + " is still off.");
        } else if (pending == LINK) {
            linkMessage = null;
            showAllPaired = false;
        }
        pending = null;
        render();
    }

    private void choosePairedWatch() {
        if (Build.VERSION.SDK_INT < 31 || linking != null || !Access.enabled(this, app)) return;
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            linkFailed(LinkFailure.NEARBY);
            return;
        }
        pending = null;
        PairedWatches devices = new PairedWatches();
        try {
            BluetoothManager manager = getSystemService(BluetoothManager.class);
            BluetoothAdapter adapter = manager == null ? null : manager.getAdapter();
            if (adapter == null) {
                linkFailed("This phone has no available Bluetooth adapter.");
                return;
            }
            if (!adapter.isEnabled()) {
                linkFailed("Bluetooth is off. Turn it on, then tap Link again.");
                return;
            }
            // A connected watch may no longer advertise. Read the paired list once per attempt.
            for (BluetoothDevice device : adapter.getBondedDevices()) {
                devices.add(device.getName(), device.getAddress());
            }
        } catch (SecurityException denied) {
            linkFailed(LinkFailure.NEARBY);
            return;
        }

        String match = devices.suggestedAddress();
        if (match != null && !showAllPaired) {
            // If the suggestion is declined, the next attempt must include renamed watches.
            showAllPaired = true;
            associate(match);
            return;
        }
        String[] names = devices.labels();
        if (names.length == 0) {
            linkFailed("Android lists no paired devices. Pair your watch in Pebble or tap Link and choose Find watch.");
            return;
        }
        dialog().setTitle("Choose your Pebble")
                .setNegativeButton("Cancel", null)
                .setNeutralButton("Find watch", (d,w) -> associate(null))
                .setItems(names, (d,which) -> associate(devices.address(which)))
                .show();
    }

    /** Use a paired address when known, otherwise let Android scan Classic Bluetooth and BLE. */
    private void associate(String address) {
        if (Build.VERSION.SDK_INT < 29 || !app.supports(LINK, Build.VERSION.SDK_INT)
                || linking != null || !Access.enabled(this, app)) return;
        CompanionDeviceManager manager = getSystemService(CompanionDeviceManager.class);
        if (manager == null) {
            linkFailed("Android watch linking is unavailable on this phone.");
            return;
        }
        LinkAttempt attempt = new LinkAttempt(address != null);
        pending = LINK;
        linking = attempt;
        linkMessage = attempt.paired ? "Checking the paired watch with Android…" : "Searching for a nearby Pebble…";
        render();
        try {
            AssociationRequest.Builder builder = new AssociationRequest.Builder();
            if (attempt.paired) {
                builder.addDeviceFilter(new BluetoothDeviceFilter.Builder().setAddress(address).build())
                        .setSingleDevice(true);
            } else {
                builder.addDeviceFilter(new BluetoothDeviceFilter.Builder()
                                .setNamePattern(PairedWatches.WATCH_NAME).build())
                        .addDeviceFilter(new BluetoothLeDeviceFilter.Builder()
                                .setNamePattern(PairedWatches.WATCH_NAME).build());
            }
            if (Build.VERSION.SDK_INT >= 31 && app.needsCallProfile()) {
                builder.setDeviceProfile(AssociationRequest.DEVICE_PROFILE_WATCH);
            }
            manager.associate(builder.build(), new CompanionDeviceManager.Callback() {
                @Override public void onAssociationPending(IntentSender chooser) { show(chooser); }
                @Override public void onDeviceFound(IntentSender chooser) { show(chooser); }

                @Override public void onAssociationCreated(android.companion.AssociationInfo info) {
                    // Android can complete without opening the confirmation screen.
                    if (active() && !attempt.chooserOpen) complete();
                }

                @Override public void onFailure(CharSequence error) {
                    if (!active()) return;
                    // An open chooser returns the specific result after this callback.
                    if (attempt.chooserOpen) attempt.error = error;
                    else if (Build.VERSION.SDK_INT < 36) {
                        linkFailed(LinkFailure.message(LinkFailure.UNKNOWN, error, attempt.paired, Build.VERSION.SDK_INT));
                    }
                }

                @Override public void onFailure(int code, CharSequence error) {
                    if (active()) linkFailed(LinkFailure.message(code, error, attempt.paired, Build.VERSION.SDK_INT));
                }

                private boolean active() {
                    return !isDestroyed() && !isFinishing() && linking == attempt && pending == LINK
                            && Access.enabled(AppActivity.this, app);
                }

                private void show(IntentSender chooser) {
                    if (!active() || attempt.chooserOpen) return;
                    attempt.chooserOpen = true;
                    try { startIntentSenderForResult(chooser, ASSOCIATE, null, 0, 0, 0); }
                    catch (IntentSender.SendIntentException | SecurityException unavailable) {
                        linkFailed("Android couldn’t open watch confirmation. Tap Link to try again.");
                    }
                }
            }, null);
        } catch (SecurityException blocked) {
            linkFailed(LinkFailure.securityError(blocked.getMessage()));
        } catch (RuntimeException rejected) {
            linkFailed(LinkFailure.message(LinkFailure.UNKNOWN, rejected.getMessage(), attempt.paired, Build.VERSION.SDK_INT));
        }
    }

    private void linkFailed(String message) {
        linking = null;
        pending = null;
        linkMessage = message;
        render();
    }
}
