package com.qcl.launcher.utils.ui;

import android.view.View;

/** Let the current font scale and panel width determine the expanded size. */
public final class DetailsToggle {
    private DetailsToggle() {}

    public static void toggle(View body, View arrow) {
        boolean open = body.getVisibility() != View.VISIBLE;
        body.setVisibility(open ? View.VISIBLE : View.GONE);
        if (arrow != null) {
            arrow.animate().cancel();
            arrow.animate().rotation(open ? 180f : 0f).setDuration(140L).start();
        }
    }
}
