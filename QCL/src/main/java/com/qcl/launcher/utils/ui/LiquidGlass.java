package com.qcl.launcher.utils.ui;

import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.TransitionDrawable;
import android.view.View;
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
        if (toggle == null) return;
        toggle.setOnCheckedChangeListener(null);
        toggle.setChecked(enabled);
        owner.findViewById(R.id.q2_glass_row).setOnClickListener(v -> toggle.toggle());
        toggle.setOnCheckedChangeListener((v, on) -> {
            store.save(on);
            apply(owner, on);
        });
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
    }

    public static void attach(Activity owner, View root) {
        View wallpaper = owner.findViewById(R.id.launcher_layout);
        if (wallpaper == null || root == null) return;
        Pool pool = (Pool) wallpaper.getTag(R.id.q2_glass_pool);
        if (pool != null) update(root, pool);
    }

    public static void wallpaperChanged(View wallpaper) {
        Pool pool = (Pool) wallpaper.getTag(R.id.q2_glass_pool);
        if (pool == null) return;
        pool.sampled = false;
        // Reuse the mesh. Do not retain references to detached or recycled rows.
        invalidate(surface(wallpaper));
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
        int base = view.getContext().getColor(R.color.qcl_card);
        int requested = ColorUtils.compositeColors(selected, base);
        int detail = view.getContext().getColor(R.color.qcl_detail);
        int link = view.getContext().getColor(R.color.colorLinkBlue);
        int body = view.getContext().getColor(R.color.colorPureBlack);
        for (int i = 0; i < 10; i++) {
            int c = ColorUtils.blendARGB(requested, base, i / 10f);
            if (ColorUtils.calculateContrast(detail, c) >= 4.5 &&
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

    private static void update(View view, Pool pool) {
        Drawable bg = view.getBackground();
        if (bg instanceof Lens) {
            if (pool == null) view.setBackground(((Lens) bg).original);
        } else if (pool != null) {
            int id = view.getId();
            boolean bar = id == R.id.new_left_nav || id == R.id.q2_foot ||
                    id == R.id.q2_migrate || id == R.id.qcl_back_bar;
            boolean scene = bg instanceof LayerDrawable &&
                    ((LayerDrawable) bg).findDrawableByLayerId(R.id.q2_glass_scene) != null;
            if (bar || scene || card(bg)) view.setBackground(new Lens(view, pool, bg, bar, scene));
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) update(group.getChildAt(i), pool);
        }
    }

    private static final class Pool {
        final View wallpaper;
        boolean sampled;
        Bitmap texture;
        Pool(View wallpaper) { this.wallpaper = wallpaper; }

        Bitmap get() {
            if (sampled) return texture;
            sampled = true;
            texture = null;
            Drawable source = wallpaper.getBackground();
            while (source instanceof TransitionDrawable) {
                LayerDrawable group = (LayerDrawable) source;
                source = group.getDrawable(group.getNumberOfLayers() - 1);
            }
            if (source == null || source.getConstantState() == null) return null;
            try {
                Drawable local = source.getConstantState().newDrawable(wallpaper.getResources()).mutate();
                // Downsample twice. The texture never includes user interface text or account data.
                Bitmap low = Bitmap.createBitmap(42, 24, Bitmap.Config.ARGB_8888);
                local.setBounds(0, 0, 42, 24);
                local.draw(new Canvas(low));
                Bitmap soft = Bitmap.createScaledBitmap(low, 18, 10, true);
                texture = Bitmap.createScaledBitmap(soft, 84, 48, true);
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
        final boolean bar, scene;
        final float density;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final RectF box = new RectF();
        final Path mask = new Path();
        private Shader shimmer, edge;
        private float[] vertices;
        private float radius;
        int base;
        int alpha = 255;
        Lens(View owner, Pool pool, Drawable bg, boolean bar, boolean scene) {
            this.pool = pool;
            this.original = bg;
            this.bar = bar;
            this.scene = scene;
            this.density = owner.getResources().getDisplayMetrics().density;
            base = owner.getContext().getColor(bar ? R.color.qcl_chrome_bg :
                    scene ? R.color.qcl_surface : R.color.qcl_card) | 0xff000000;
            if (!scene && !bar && bg instanceof LayerDrawable) {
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
            if (vertices == null) vertices = new float[(X+1)*(Y+1)*2];
            int pos = 0;
            // Nonlinear edge refraction. Only recompute on resize; keep the centre undistorted.
            for (int y=0; y<=Y; y++) for (int x=0; x<=X; x++) {
                float u = x / (float) X, v = y / (float) Y;
                float a = u * 2 - 1, c = v * 2 - 1;
                float bend = (a*a*a*a + c*c*c*c) * radius * .48f;
                vertices[pos++] = b.left + u*w + a*bend;
                vertices[pos++] = b.top + v*h + c*bend;
            }
            shimmer = new LinearGradient(b.left, b.top, b.right, b.bottom,
                    new int[]{0x258bf9df,0x04ffffff,0x0011cdb9,0x1e8bc7f5},
                    new float[]{0,.33f,.64f,1}, Shader.TileMode.CLAMP);
            edge = new LinearGradient(b.left, b.top, b.left+w*.15f, b.bottom,
                    new int[]{0xa6ffffff,0x2495eed7,0x13ffffff,0x6b99e4e6},
                    new float[]{0,.24f,.65f,1}, Shader.TileMode.CLAMP);
        }
        @Override public void draw(Canvas canvas) {
            if (vertices == null || getBounds().isEmpty()) return;
            Bitmap texture = pool.get();
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(null);
            paint.setColor(Color.WHITE);
            paint.setAlpha(alpha);
            if (texture != null) {
                int save = canvas.save();
                canvas.clipPath(mask);
                canvas.drawBitmapMesh(texture, X, Y, vertices, 0, null, 0, paint);
                canvas.restoreToCount(save);
            }
            paint.setColor(base);
            int coverage = texture == null ? 249 : bar ? 203 : scene ? 215 : 233;
            paint.setAlpha(alpha * coverage / 255);
            canvas.drawRoundRect(box, radius, radius, paint);
            paint.setShader(shimmer);
            paint.setAlpha(alpha);
            canvas.drawRoundRect(box, radius, radius, paint);
            paint.setShader(edge);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(density);
            canvas.drawRoundRect(box, radius, radius, paint);
        }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public void setAlpha(int value) { alpha=value; invalidateSelf(); }
        @Override public int getAlpha() { return alpha; }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    }
}
