package com.qcl.launcher.launcher.view.list;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import androidx.recyclerview.widget.RecyclerView;
import com.qcl.launcher.R;
import com.qcl.launcher.utils.convert.ConvertUtils;

/* loaded from: classes2.dex */
public class MaxHeightRecyclerView extends RecyclerView {
    private int maxHeight;

    public MaxHeightRecyclerView(Context context) {
        super(context);
        this.maxHeight = 300;
        init(context, null);
    }

    public MaxHeightRecyclerView(Context context, AttributeSet attributeSet) {
        super(context, attributeSet);
        this.maxHeight = 300;
        init(context, attributeSet);
    }

    private void init(Context context, AttributeSet attributeSet) {
        TypedArray obtainStyledAttributes = attributeSet == null ? null : context.obtainStyledAttributes(attributeSet, R.styleable.MaxHeightRecycler);
        if (obtainStyledAttributes != null) {
            try {
                this.maxHeight = obtainStyledAttributes.getInteger(0, 300);
            } finally {
                obtainStyledAttributes.recycle();
            }
        }
        this.maxHeight = ConvertUtils.dip2px(getContext(), this.maxHeight);
    }

    /* JADX INFO: Access modifiers changed from: protected */
    @Override
    public void onMeasure(int widthSpec, int heightSpec) {
        // Specs contain mode bits. Let RecyclerView measure actual rows and cap the viewport in px.
        int mode = MeasureSpec.getMode(heightSpec);
        int cap = mode == MeasureSpec.UNSPECIFIED ? maxHeight
                : Math.min(maxHeight, MeasureSpec.getSize(heightSpec));
        super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(cap,
                mode == MeasureSpec.EXACTLY ? mode : MeasureSpec.AT_MOST));
    }
}
