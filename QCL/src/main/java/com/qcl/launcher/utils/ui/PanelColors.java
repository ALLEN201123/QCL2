package com.qcl.launcher.utils.ui;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.view.View;
import com.qcl.launcher.R;

/**
 * Keep late rows in the palette of the visible panel. Time-based AppCompat mode and
 * the system mode may differ while the activity receives a configuration change.
 * Never cache a Context or a palette across windows.
 */
public final class PanelColors {
    public final int body,detail,link,icon,unchecked;
    final int card,pressed;
    private final double edge;
    public final boolean dark;
    private PanelColors(Context c){
        body=c.getColor(R.color.colorPureBlack);
        detail=c.getColor(R.color.qcl_detail);
        link=c.getColor(R.color.colorLinkBlue);
        icon=c.getColor(R.color.qcl_muted_icon);
        unchecked=c.getColor(R.color.qcl_check_off);
        dark=DeckColor.luminance(body)>.5;
        card=c.getColor(R.color.qcl_card);
        pressed=c.getColor(R.color.qcl_pressed);
        // Worst luminance for body ink. Include the glass highlight on white/black wallpaper.
        double bound=DeckColor.luminance(dark ? 0xff405967 : 0xffb5ded5);
        int[] samples={card,pressed,c.getColor(R.color.qcl_selected),c.getColor(R.color.qcl_field),
                c.getColor(R.color.flow_tile),c.getColor(R.color.flow_rail),c.getColor(R.color.qcl_surface)};
        for (int sample : samples) {
            double y=DeckColor.luminance(sample);
            bound=dark ? Math.max(bound,y) : Math.min(bound,y);
        }
        edge=bound+.05;
    }
    public static void bind(Activity a){
        a.getWindow().getDecorView().setTag(R.id.q2_panel_colors,new PanelColors(a));
    }
    public static PanelColors of(Context c){
        Context base=c;
        for(int depth=0;depth<12&&base instanceof ContextWrapper;depth++){
            if(base instanceof Activity){
                Activity activity=(Activity)base;
                View decor=activity.getWindow()==null?null:activity.getWindow().peekDecorView();
                Object value=decor==null?null:decor.getTag(R.id.q2_panel_colors);
                if(value instanceof PanelColors)return (PanelColors)value;
                break;
            }
            Context next=((ContextWrapper)base).getBaseContext();
            if(next==base)break;
            base=next;
        }
        return new PanelColors(c);
    }
    private double contrast(int color){
        double x=DeckColor.luminance(color)+.05;
        return dark ? x/edge : edge/x;
    }
    public int control(int accent){
        int solid=accent|0xff000000;
        return contrast(solid)>=3.0?solid:link;
    }
    public int readable(int preference){
        return (preference>>>24)==255&&contrast(preference)>=4.5?preference:body;
    }
}
