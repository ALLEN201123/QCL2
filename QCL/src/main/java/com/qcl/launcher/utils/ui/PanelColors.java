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
    private final int surface;
    public final boolean dark;
    private PanelColors(Context c){
        body=c.getColor(R.color.colorPureBlack);
        detail=c.getColor(R.color.qcl_detail);
        link=c.getColor(R.color.colorLinkBlue);
        icon=c.getColor(R.color.qcl_muted_icon);
        unchecked=c.getColor(R.color.qcl_check_off);
        surface=c.getColor(R.color.qcl_panel_gray);
        dark=DeckColor.luminance(body)>.5;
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
        double x=DeckColor.luminance(color)+.05,y=DeckColor.luminance(surface)+.05;
        return x>y?x/y:y/x;
    }
    public int control(int accent){
        int solid=accent|0xff000000;
        return contrast(solid)>=3.0?solid:link;
    }
    public int readable(int preference){
        return (preference>>>24)==255&&contrast(preference)>=4.5?preference:body;
    }
}
