package com.qcl.launcher.utils.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import com.qcl.launcher.R;

/** Static vector behind the user model. No changes to the renderer or touch handling. */
public final class HomeIllustration extends FrameLayout {
    private Drawable island;
    private Drawable halo;
    private final int inset;
    public HomeIllustration(Context c, AttributeSet attrs) {
        super(c, attrs);
        inset = Math.round(getResources().getDisplayMetrics().density * 5);
    }

    private boolean showsModel() {
        ViewGroup host = findViewById(R.id.account_model_view);
        if (host == null || !host.isShown()) return false;
        for (int i = 0; i < host.getChildCount(); i++) {
            View part = host.getChildAt(i);
            if (part.getVisibility() == VISIBLE && part.getAlpha() > 0f) return true;
        }
        return false;
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        final Drawable artwork;
        if (showsModel()) {
            if (halo == null) halo = getContext().getDrawable(R.drawable.flow_orbit);
            artwork = halo;
        } else {
            if (island == null) island = getContext().getDrawable(R.drawable.flow_islet);
            artwork = island;
        }
        int w = getWidth(), h = getHeight();
        float scale = Math.min((float) (w-2*inset) / artwork.getIntrinsicWidth(),
                (float) (h-2*inset) / artwork.getIntrinsicHeight());
        if (scale > 0) {
            int x = Math.round(scale*artwork.getIntrinsicWidth()), y = Math.round(scale*artwork.getIntrinsicHeight());
            artwork.setBounds((w-x)/2, (h-y)/2, (w+x)/2, (h+y)/2);
            artwork.draw(canvas);
        }
        super.dispatchDraw(canvas);
    }
}
