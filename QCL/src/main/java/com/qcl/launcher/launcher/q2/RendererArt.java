package com.qcl.launcher.launcher.q2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import com.qcl.launcher.R;

/** Small vector marks for the rail and an exploded GPU die for the preview. No bitmap/GL context. */
final class RendererArt extends View {
    enum Design {
        HOLY(0xff79ddff, "OpenGL 2.1", R.string.q2_renderer_holy),
        KRYPTON(0xff7df4c9, "OpenGL 3.1+", R.string.q2_renderer_krypton),
        ZINK(0xffb5acff, "OpenGL 4.6  /  Vulkan", R.string.q2_renderer_zink),
        VIRGL(0xff85c1ff, "OpenGL 4.3  /  Mesa", R.string.q2_renderer_virgl),
        FREEDRENO(0xffffc181, "OpenGL 4.6  /  Adreno", R.string.q2_renderer_freedreno),
        VGPU(0xffffa8b3, "OpenGL 2.1+", R.string.q2_renderer_vgpu),
        MG(0xff7bedea, "OpenGL ES", R.string.q2_renderer_mg);

        final int color, description;
        final String api;
        Design(int color, String api, int description) {
            this.color = color;
            this.api = api;
            this.description = description;
        }

        static Design of(String id) {
            switch (id) {
                case "opengles2": return HOLY;
                case "ng_gl4es": return KRYPTON;
                case "zink": return ZINK;
                case "opengles3_virgl": return VIRGL;
                case "opengles3_virgl_osmesa8": return FREEDRENO;
                case "opengles3_vgpu": return VGPU;
                default: return MG;
            }
        }
    }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF circle = new RectF();
    private final boolean preview;
    private final Design style;

    RendererArt(Context c, Design style, boolean preview) {
        super(c);
        this.style = style;
        this.preview = preview;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeCap(Paint.Cap.ROUND);
    }

    static int tint(int color, int alpha) { return (color & 0xffffff) | (alpha << 24); }

    private void color(int value, float stroke) {
        p.setStyle(stroke == 0 ? Paint.Style.FILL : Paint.Style.STROKE);
        p.setColor(value);
        p.setStrokeWidth(stroke);
    }

    private void diamond(Canvas c, int y, int width, int height, int fill, int stroke) {
        path.rewind();
        path.moveTo(0,y-height);
        path.lineTo(width,y);
        path.lineTo(0,y+height);
        path.lineTo(-width,y);
        path.close();
        color(fill,0);
        c.drawPath(path,p);
        color(stroke,1.25f);
        c.drawPath(path,p);
    }

    private void mark(Canvas c, int ink) {
        color(ink,2.1f);
        switch (style) {
            case HOLY:
                c.drawCircle(0,0,10,p);
                c.drawLine(-10,0,10,0,p);
                circle.set(-4.6f,-10,4.6f,10);
                c.drawOval(circle,p);
                break;
            case KRYPTON:
                diamond(c,-5,11,5,tint(ink,40),ink);
                for (int y = 0; y <= 5; y += 5) {
                    color(ink,2.1f);
                    c.drawLine(-10,y,0,y+5,p);
                    c.drawLine(0,y+5,10,y,p);
                }
                break;
            case ZINK:
                path.rewind();
                path.moveTo(2,-11); path.lineTo(-8,2); path.lineTo(-1,2);
                path.lineTo(-2,11); path.lineTo(8,-2); path.lineTo(1,-2);
                path.close();
                c.drawPath(path,p);
                break;
            case VIRGL:
                for (int x = -9; x <= 2; x += 11)
                    for (int y = -9; y <= 2; y += 11)
                        c.drawRoundRect(x,y,x+7,y+7,1.5f,1.5f,p);
                break;
            case FREEDRENO:
                c.drawRoundRect(-7,-7,7,7,2,2,p);
                c.drawRect(-2,-2,2,2,p);
                for (int i = 0; i < 4; i++) {
                    c.drawLine(-3,-10,-3,-7,p);
                    c.drawLine(3,-10,3,-7,p);
                    c.rotate(90);
                }
                break;
            case VGPU:
                c.drawLine(-10,-8,0,9,p);
                c.drawLine(0,9,10,-8,p);
                c.drawLine(-4,-8,0,-1,p);
                c.drawLine(0,-1,4,-8,p);
                break;
            case MG:
                circle.set(-11,-5,11,5);
                c.rotate(-42);
                c.drawOval(circle,p);
                c.rotate(84);
                c.drawOval(circle,p);
                break;
        }
    }

    @Override protected void onDraw(Canvas c) {
        int ink = style.color;
        c.save();
        c.translate(getWidth()/2f,getHeight()/2f);
        float scale = preview ? Math.min(getWidth()/140f,getHeight()/110f)
                : Math.min(getWidth(),getHeight())/34f;
        c.scale(scale,scale);
        if (preview) {
            for (int x = -6; x <= 6; x++) for (int y = -4; y <= 4; y++) {
                color(tint(ink,58),0);
                c.drawCircle(x*11,y*11,0.85f,p);
            }
            for (int i = 0; i < 3; i++) {
                int y = 21 - 18*i;
                diamond(c,y+5,46,24,0xff0c2d39,tint(ink,96+i*36));
                diamond(c,y,46,24,0xff143644,tint(ink,160));
                diamond(c,y,46,24,tint(ink,36+i*39),tint(ink,128+i*55));
                if (i == 2) {
                    diamond(c,y,33,17,0xff183742,ink);
                    c.save();
                    c.translate(0,y);
                    c.scale(1.15f,0.82f);
                    mark(c,Color.WHITE);
                    c.restore();
                }
            }
            color(ink,1.4f);
            c.drawLine(-58,-23,-50,-23,p);
            c.drawLine(-54,-27,-54,-19,p);
            c.drawLine(41,30,47,30,p);
            c.drawLine(44,27,44,33,p);
            color(ink,0);
            c.drawCircle(47,-32,2.5f,p);
            c.drawCircle(-41,27,1.8f,p);
        } else {
            color(tint(ink,27),0);
            c.drawRoundRect(-17,-17,17,17,9,9,p);
            mark(c,ink);
        }
        c.restore();
    }
}
