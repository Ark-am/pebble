package com.arkam.companion;

import android.app.Activity;
import android.os.Build;

/** The foreground page travels farther than the page underneath it. */
final class NavigationMotion {
    private NavigationMotion() {}

    static void prepare(Screen activity) {
        // On Android 14+ the destination owns both transitions, including gesture back.
        if (Build.VERSION.SDK_INT < 34 || activity instanceof MainActivity) return;
        boolean animate = Motion.enabled(activity);
        activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN,
                animate ? R.anim.page_enter : 0, animate ? R.anim.page_recede : 0, activity.paper);
        activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE,
                animate ? R.anim.page_return : 0, animate ? R.anim.page_exit : 0, activity.paper);
    }

    static void opened(Screen activity) {
        pending(activity, R.anim.page_enter, R.anim.page_recede);
    }

    static void closed(Screen activity) {
        pending(activity, R.anim.page_return, R.anim.page_exit);
    }

    @SuppressWarnings("deprecation")
    private static void pending(Screen activity, int enter, int exit) {
        if (Build.VERSION.SDK_INT >= 34) return;
        if (!Motion.enabled(activity)) {
            activity.overridePendingTransition(0, 0);
        } else if (Build.VERSION.SDK_INT >= 33) {
            activity.overridePendingTransition(enter, exit, activity.paper);
        } else {
            activity.overridePendingTransition(enter, exit);
        }
    }
}
