package com.qcl.launcher.launcher.q2;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import com.qcl.launcher.R;

/** The Releases list contains pre-releases even when there is no stable release. */
public final class PublicReleases {
    private PublicReleases() {}

    public static void open(Activity owner) {
        if (owner.isFinishing() || owner.isDestroyed()) return;
        Intent page = new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://github.com/ALLEN201123/QCL2/releases"));
        try {
            owner.startActivity(page);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            Toast.makeText(owner, R.string.flow_browser_missing, Toast.LENGTH_SHORT).show();
        }
    }
}
