package com.qcl.launcher.utils.ui;

import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.TransitionDrawable;
import android.view.View;
import android.widget.TextView;
import android.content.Context;
import android.content.ContextWrapper;
import android.view.ViewGroup;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.graphics.ColorUtils;
import com.qcl.launcher.R;

/**
 * Optional wallpaper lens. No window readback, child capture, game surface, GPU blur requirement,
 * timer or animation loop. One small texture belongs to one visible launcher, never a static cache.
 */
public final class LiquidGlass {
    private LiquidGlass() {}

    public interface Store { void save(boolean enabled); }

    public static void bind(Activity owner, boolean enabled, Store store) {
        SwitchCompat toggle = owner.findViewById(R.id.q2_glass_switch);
        View row = owner.findViewById(R.id.q2_glass_row);
        if (toggle == null || row == null) return;
        // Do not write settings while binding or restoring the view hierarchy.
        toggle.setOnCheckedChangeListener(null);
        toggle.setSaveEnabled(false);
        toggle.setChecked(enabled);
        toggle.jumpDrawablesToCurrentState();
        reflect(owner, row, enabled);
        row.setOnClickListener(v -> {
            if (toggle.isEnabled()) toggle.performClick();
        });
        toggle.setOnCheckedChangeListener((v, on) -> {
            store.save(on);
            reflect(owner, row, on);
            apply(owner, on);
        });
    }

    private static void reflect(Activity owner, View row, boolean enabled) {
        row.setActivated(enabled);
        TextView indicator = owner.findViewById(R.id.flow_glass_status);
        if (indicator != null) {
            indicator.setText(enabled ? R.string.flow_glass_active : R.string.flow_glass_idle);
            indicator.setTextColor(owner.getColor(enabled ? R.color.flow_selected_text : R.color.qcl_detail));
        }
        TextView hint = owner.findViewById(R.id.flow_glass_hint);
        if (hint != null) hint.setText(enabled ? R.string.flow_glass_details_on : R.string.flow_glass_details);
    }

    /** Apply to the content of a newly created window, never the system decor or WebViews. */
    public static void attachWindow(View root) {
        if (root == null) return;
        Context c = root.getContext();
        for (int depth = 0; depth < 12 && c instanceof ContextWrapper; depth++) {
            if (c instanceof Activity) {
                attach((Activity)c, root);
                return;
            }
            Context next = ((ContextWrapper)c).getBaseContext();
            if (next == c) break;
            c = next;
        }
    }

    public static void apply(Activity owner, boolean enabled) {
        View wallpaper = owner.findViewById(R.id.launcher_layout);
        if (wallpaper == null) return;
        Pool previous = (Pool) wallpaper.getTag(R.id.q2_glass_pool);
        if (previous == null && !enabled) return;
        Pool pool = enabled ? (previous == null ? new Pool(wallpaper) : previous) : null;
        wallpaper.setTag(R.id.q2_glass_pool, pool);
        // Navigation and slide-out panes are siblings, not descendants of launcher_layout.
        update(surface(wallpaper), pool);
        if (pool == null && previous != null) {
            // A dialog may be in another window. Remove its lenses and drop the shared texture.
            for (View extra : previous.windows.keySet()) if (extra != null) update(extra, null);
            previous.windows.clear();
            previous.texture = null;
        }
    }

    public static void attach(Activity owner, View root) {
        View wallpaper = owner.findViewById(R.id.launcher_layout);
        if (wallpaper == null || root == null) return;
        Pool pool = (Pool) wallpaper.getTag(R.id.q2_glass_pool);
        if (pool != null) {
            if (wallpaper.getRootView() != root.getRootView()) pool.windows.put(root, Boolean.TRUE);
            update(root, pool);
        }
    }

    public static void wallpaperChanged(View wallpaper) {
        Pool pool = (Pool) wallpaper.getTag(R.id.q2_glass_pool);
        if (pool == null) return;
        pool.sampled = false;
        // Reuse the mesh. Do not retain references to detached or recycled rows.
        invalidate(surface(wallpaper));
        for (View extra : pool.windows.keySet()) if (extra != null) invalidate(extra);
    }

    private static View surface(View wallpaper) {
        return wallpaper.getParent() instanceof View ? (View) wallpaper.getParent() : wallpaper;
    }

    private static void invalidate(View v) {
        if (v.getBackground() instanceof Lens) v.invalidate();
        if (v instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) v;
            for (int i = 0; i < group.getChildCount(); i++) invalidate(group.getChildAt(i));
        }
    }

    public static boolean card(Drawable drawable) {
        if (drawable instanceof Lens) drawable = ((Lens) drawable).original;
        return drawable instanceof LayerDrawable &&
                ((LayerDrawable) drawable).findDrawableByLayerId(R.id.q2_glass_card) != null;
    }

    /** Keep custom color hints, but never let an accent invert the text/background contrast. */
    public static int cardColor(View view, int selected) {
        PanelColors colors = PanelColors.of(view.getContext());
        int base = colors.card;
        int requested = ColorUtils.compositeColors(selected, base);
        int detail = colors.detail, link = colors.link, body = colors.body;
        for (int i = 0; i < 10; i++) {
            int c = ColorUtils.blendARGB(requested, base, i / 10f);
            // Leave room for the underlying photograph and the glass highlight.
            if ((colors.dark ? DeckColor.luminance(c) <= .031 : DeckColor.luminance(c) >= .84)
                    && ColorUtils.calculateContrast(detail, c) >= 4.5 &&
                    ColorUtils.calculateContrast(link, c) >= 4.5 &&
                    ColorUtils.calculateContrast(body, c) >= 4.5) return c;
        }
        return base;
    }

    public static void tint(View view, int selected) {
        Drawable bg = view.getBackground();
        if (!card(bg)) return;
        int color = cardColor(view, selected);
        if (bg instanceof Lens) {
            Lens lens = (Lens) bg;
            lens.base = color;
            lens.invalidateSelf();
            bg = lens.original;
        }
        LayerDrawable layers = (LayerDrawable) bg.mutate();
        Drawable fill = layers.findDrawableByLayerId(R.id.q2_glass_card);
        // A tint on the whole layer would paint over the 1dp border.
        if (fill instanceof android.graphics.drawable.GradientDrawable) {
            ((android.graphics.drawable.GradientDrawable) fill).setColor(color);
        }
    }

    private static boolean marked(Drawable drawable, int marker) {
        return drawable instanceof LayerDrawable &&
                ((LayerDrawable) drawable).findDrawableByLayerId(marker) != null;
    }

    private static void update(View view, Pool pool) {
        if (view instanceof android.webkit.WebView || view instanceof android.view.SurfaceView ||
                view instanceof android.view.TextureView) return;
        Drawable bg = view.getBackground();
        if (bg instanceof Lens) {
            if (pool == null) view.setBackground(((Lens) bg).original);
        } else if (pool != null) {
            int id = view.getId();
            boolean bar = id == R.id.new_left_nav || id == R.id.q2_foot ||
                    id == R.id.q2_migrate || id == R.id.qcl_back_bar ||
                    id == R.id.launch_version_row || marked(bg, R.id.flow_glass_hook);
            boolean scene = marked(bg, R.id.q2_glass_scene);
            boolean preview = marked(bg, R.id.flow_glass_preview);
            boolean rail = marked(bg, R.id.flow_glass_rail);
            if (bar || scene || preview || rail || card(bg)) {
                view.setBackground(new Lens(view, pool, bg, bar, scene, preview, rail));
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) update(group.getChildAt(i), pool);
        }
    }

    private static final class Pool {
        final View wallpaper;
        final java.util.WeakHashMap<View, Boolean> windows = new java.util.WeakHashMap<>();
        private Drawable sampledSource;
        boolean sampled;
        Bitmap texture;
        Pool(View wallpaper) { this.wallpaper = wallpaper; }

        Bitmap get() {
            Drawable source = wallpaper.getBackground();
            if (sampled && sampledSource == source) return texture;
            sampled = true;
            sampledSource = source;
            texture = null;
            while (source instanceof TransitionDrawable) {
                LayerDrawable group = (LayerDrawable) source;
                source = group.getDrawable(group.getNumberOfLayers() - 1);
            }
            if (source == null || source.getConstantState() == null) return null;
            try {
                Drawable local = source.getConstantState().newDrawable(wallpaper.getResources()).mutate();
                // Downsample twice. The texture never includes user interface text or account data.
                Bitmap low = Bitmap.createBitmap(64, 36, Bitmap.Config.ARGB_8888);
                local.setBounds(0, 0, 64, 36);
                local.draw(new Canvas(low));
                Bitmap soft = Bitmap.createScaledBitmap(low, 28, 16, true);
                texture = Bitmap.createScaledBitmap(soft, 112, 64, true);
            } catch (RuntimeException | OutOfMemoryError unavailable) {
                // Hardware-only wallpapers can reject a software Canvas. Keep the readable tint.
                texture = null;
            }
            return texture;
        }
    }

    private static final class Lens extends Drawable {
        private static final int X = 18, Y = 10;
        final Pool pool;
        final Drawable original;
        final boolean bar, scene, preview, rail, dark;
        final View target;
        private final int[] location = new int[2];
        private final int[] origin = new int[2];
        private int lastX, lastY, lastW = -1, lastH;
        private boolean pressed;
        final float density;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final RectF box = new RectF();
        final Path mask = new Path();
        private Shader shimmer, edge;
        private float[] vertices;
        private float radius;
        int base;
        private final int pressedFill;
        int alpha = 255;
        Lens(View owner, Pool pool, Drawable bg, boolean bar, boolean scene, boolean preview, boolean rail) {
            this.target = owner;
            this.preview = preview;
            this.rail = rail;
            PanelColors palette = PanelColors.of(owner.getContext());
            this.dark = bar || palette.dark;
            this.pressedFill = bar ? 0xff164541 : palette.pressed;
            this.pool = pool;
            this.original = bg;
            this.bar = bar;
            this.scene = scene;
            this.density = owner.getResources().getDisplayMetrics().density;
            base = owner.getContext().getColor(bar ? R.color.qcl_chrome_bg :
                    scene ? R.color.qcl_surface : rail ? R.color.flow_rail :
                    preview ? R.color.flow_banner : R.color.qcl_card) | 0xff000000;
            if (!scene && !bar && !preview && !rail && bg instanceof LayerDrawable) {
                Drawable fill = ((LayerDrawable) bg).findDrawableByLayerId(R.id.q2_glass_card);
                if (fill instanceof android.graphics.drawable.GradientDrawable) {
                    android.content.res.ColorStateList colors =
                            ((android.graphics.drawable.GradientDrawable) fill).getColor();
                    if (colors != null) base = colors.getDefaultColor() | 0xff000000;
                }
            }
        }
        @Override protected void onBoundsChange(Rect b) {
            if (b.isEmpty()) return;
            float w = b.width(), h = b.height();
            box.set(b);
            box.inset(.5f * density, .5f * density);
            radius = Math.min((scene ? 21 : 16) * density, Math.min(w, h) * .38f);
            mask.reset();
            mask.addRoundRect(box, radius, radius, Path.Direction.CW);
            lastW = -1;
            if (vertices == null) vertices = new float[(X+1)*(Y+1)*2];
            shimmer = new LinearGradient(b.left, b.top, b.right, b.bottom,
                    dark ? new int[]{0x1283DFF1,0x01000000,0x0920D2AE,0x1E5792E6}
                         : new int[]{0x8AFFFFFF,0x36FFFFFF,0x195AEFCD,0x29ACDEFF},
                    new float[]{0,.30f,.67f,1}, Shader.TileMode.CLAMP);
            edge = new LinearGradient(b.left, b.top, b.left+w*.28f, b.bottom,
                    dark ? new int[]{0xB0E8FFFF,0x3395EED7,0x17CCECFF,0x7896ECE5}
                         : new int[]{0xFFFFFFFF,0xB2FFFFFF,0x31A1C3D0,0xDEFFFFFF},
                    new float[]{0,.26f,.64f,1}, Shader.TileMode.CLAMP);
        }

        // Project a single soft wallpaper into the coordinate space of each panel. The distortion
        // is local to the rim; neighbouring cards no longer each show the entire wallpaper.
        private void project() {
            int w = pool.wallpaper.getWidth(), h = pool.wallpaper.getHeight();
            if (w == 0 || h == 0) { w = Math.max(1, getBounds().width()); h = Math.max(1, getBounds().height()); }
            pool.wallpaper.getLocationOnScreen(origin);
            target.getLocationOnScreen(location);
            int left = origin[0] - location[0], top = origin[1] - location[1];
            if (w == lastW && h == lastH && lastX == left && lastY == top) return;
            lastW=w; lastH=h; lastX=left; lastY=top;
            int pos=0;
            float inset=radius*.53f;
            for (int y=0; y<=Y; y++) for (int x=0; x<=X; x++) {
                float px=left-inset + x*(w+2*inset)/X, py=top-inset + y*(h+2*inset)/Y;
                float dx=Math.max(-1,Math.min(1,(px-box.centerX())/Math.max(1,box.width()*.5f)));
                float dy=Math.max(-1,Math.min(1,(py-box.centerY())/Math.max(1,box.height()*.5f)));
                float bend=(dx*dx*dx*dx+dy*dy*dy*dy)*radius*.31f;
                vertices[pos++]=px+dx*bend;
                vertices[pos++]=py+dy*bend;
            }
        }
        @Override public boolean isStateful() { return bar; }
        @Override protected boolean onStateChange(int[] state) {
            boolean active=false;
            for(int s : state) if(s==android.R.attr.state_pressed || s==android.R.attr.state_focused)active=true;
            if (active == pressed) return false;
            pressed=active;
            invalidateSelf(); return true;
        }
        @Override public void draw(Canvas canvas) {
            if (vertices == null || getBounds().isEmpty()) return;
            Bitmap texture = pool.get();
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(null);
            paint.setColor(Color.WHITE);
            paint.setAlpha(alpha);
            if (texture != null) {
                project();
                int save = canvas.save();
                canvas.clipPath(mask);
                canvas.drawBitmapMesh(texture, X, Y, vertices, 0, null, 0, paint);
                canvas.restoreToCount(save);
            }
            paint.setColor(base);
            // Tune light and dark coverage separately to preserve the contrast of secondary text.
            int coverage = pressed ? 255 : texture == null ? 250 : bar ? 229 : preview ? (dark ? 236 : 245) :
                    dark ? (scene ? 214 : rail ? 221 : 230) : (scene ? 238 : rail ? 233 : 237);
            if (pressed) paint.setColor(pressedFill);
            paint.setAlpha(alpha * coverage / 255);
            canvas.drawRoundRect(box, radius, radius, paint);
            paint.setShader(shimmer);
            paint.setAlpha(alpha);
            canvas.drawRoundRect(box, radius, radius, paint);
            paint.setShader(edge);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(density * (preview || bar ? 1.3f : 1f));
            canvas.drawRoundRect(box, radius, radius, paint);
        }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public void setAlpha(int value) { alpha=value; invalidateSelf(); }
        @Override public int getAlpha() { return alpha; }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    }
}
