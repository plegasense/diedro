// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) Plegasense
package app.diedro.planos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;

/**
 * Dibujo de la presentación: la D del logo convertida en pieza (48 × 56 × 16, taladro Ø12) que pasa a plano,
 * se acota y entra en un conjunto. Todo por código, en un lienzo lógico de 280 × 310 que se ajusta al hueco.
 */
final class TutorialArt extends View {
    private static final int INK = 0xFF17222E, DIM = 0xFF0D7F74, CENTER = 0xFF5B6E7E, NODEF = 0xFFD0342C;
    int scene;
    float t, yawDrag;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), tx = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG);
    private final float[][] d, h;
    private Canvas c;

    TutorialArt(Context ctx) {
        super(ctx);
        d = new float[28][];
        d[0] = new float[]{-24, -28};
        d[1] = new float[]{-4, -28};
        for (int i = 0; i <= 24; i++) {
            double a = Math.toRadians(-90 + 7.5 * i);
            d[2 + i] = new float[]{(float) (-4 + 28 * Math.cos(a)), (float) (28 * Math.sin(a))};
        }
        d[27] = new float[]{-24, 28};
        h = new float[36][];
        for (int i = 0; i < 36; i++) {
            double a = Math.toRadians(10 * i);
            h[i] = new float[]{(float) (-2 + 6 * Math.cos(a)), (float) (6 * Math.sin(a))};
        }
    }

    // ------------------------------------------------------------ utilidades
    private static float clamp(float v) { return Math.max(0, Math.min(1, v)); }
    private static float ease(float v) { v = clamp(v); return v < .5f ? 4 * v * v * v : 1 - (float) Math.pow(-2 * v + 2, 3) / 2; }
    private static float mix(float a, float b, float k) { return a + (b - a) * k; }
    private static int fade(int color, float a) { return (color & 0xFFFFFF) | (Math.round((color >>> 24) * clamp(a)) << 24); }
    private static String tr(String es) { return I18n.tr(es); }
    /** Medida de la pieza en las unidades elegidas. */
    private static String len(float mm) { return I18n.imperial() ? I18n.num(mm / 25.4).replaceFirst("^0", "") : I18n.num(mm); }

    private static float[] proj(float x, float y, float z, float yaw, float pitch) {
        float cy = (float) Math.cos(yaw), sy = (float) Math.sin(yaw), x1 = x * cy + z * sy, z1 = -x * sy + z * cy;
        float cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
        return new float[]{x1, y * cp - z1 * sp, y * sp + z1 * cp};
    }

    private static float[][] projAll(float[][] pts, float z, float yaw, float pitch) {
        float[][] r = new float[pts.length][];
        for (int i = 0; i < pts.length; i++) r[i] = proj(pts[i][0], pts[i][1], z, yaw, pitch);
        return r;
    }

    private static Path path(float[][] pts, boolean close) {
        Path r = new Path();
        for (int i = 0; i < pts.length; i++) if (i == 0) r.moveTo(pts[i][0], -pts[i][1]); else r.lineTo(pts[i][0], -pts[i][1]);
        if (close) r.close();
        return r;
    }

    private void stroke(Path q, int color, float w) {
        p.setStyle(Paint.Style.STROKE);
        p.setColor(color);
        p.setStrokeWidth(w);
        c.drawPath(q, p);
    }

    private void fill(Path q, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawPath(q, p);
    }

    private void line(float x1, float y1, float x2, float y2, int color, float w) {
        p.setStyle(Paint.Style.STROKE);
        p.setColor(color);
        p.setStrokeWidth(w);
        c.drawLine(x1, y1, x2, y2, p);
    }

    private void dashed(float x1, float y1, float x2, float y2, int color, float w, float... dash) {
        p.setPathEffect(new DashPathEffect(dash, 0));
        Path q = new Path();
        q.moveTo(x1, y1);
        q.lineTo(x2, y2);
        stroke(q, color, w);
        p.setPathEffect(null);
    }

    private void rect(float l, float top, float r, float b, int color, float w, boolean filled) {
        p.setStyle(filled ? Paint.Style.FILL : Paint.Style.STROKE);
        p.setColor(color);
        p.setStrokeWidth(w);
        c.drawRect(l, top, r, b, p);
    }

    private void circle(float x, float y, float r, int color, boolean filled, float w) {
        p.setStyle(filled ? Paint.Style.FILL : Paint.Style.STROKE);
        p.setColor(color);
        p.setStrokeWidth(w);
        c.drawCircle(x, y, r, p);
    }

    /** Texto centrado verticalmente en y; si no cabe en maxW, se reduce (idiomas largos). align: -1 izquierda, 0 centro, 1 derecha. */
    private void text(String s, float x, float y, int color, float size, int align, boolean bold, float maxW) {
        tx.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tx.setTextSize(size);
        float w = tx.measureText(s);
        if (w > maxW) tx.setTextSize(size * maxW / w);
        tx.setColor(color);
        tx.setTextAlign(align < 0 ? Paint.Align.LEFT : align > 0 ? Paint.Align.RIGHT : Paint.Align.CENTER);
        c.drawText(s, x, y - (tx.ascent() + tx.descent()) / 2, tx);
    }

    // ------------------------------------------------------------ pieza
    /** Pieza centrada en (cx,cy): sólida (solid=1) o con trazos de plano (solid=0). */
    private void part(float cx, float cy, float sc, float yaw, float pitch, float solid, int ink, boolean hole) {
        c.save();
        c.translate(cx, cy);
        c.scale(sc, sc);
        float[][] f = projAll(d, 8, yaw, pitch), b = projAll(d, -8, yaw, pitch), hf = projAll(h, 8, yaw, pitch), hb = projAll(h, -8, yaw, pitch);
        int n = d.length;
        boolean[] side = new boolean[n];
        for (int k = 0; k < n; k++) {
            float[] a = d[k], q = d[(k + 1) % n];
            side[k] = proj(q[1] - a[1], a[0] - q[0], 0, yaw, pitch)[2] > 1e-6f;
        }
        if (solid > 0) {
            for (int k = 0; k < n; k++) {
                float[] a = d[k], q = d[(k + 1) % n], nv = proj(q[1] - a[1], a[0] - q[0], 0, yaw, pitch);
                float l = (float) Math.sqrt(nv[0] * nv[0] + nv[1] * nv[1] + nv[2] * nv[2]), front = nv[2] / l, up = nv[1] / l;
                if (front <= 0) continue;
                int m = (k + 1) % n, g = Math.round(95 + 70 * front + 45 * Math.max(0, up));
                Path face = path(new float[][]{f[k], f[m], b[m], b[k]}, true);
                int col = fade(0xFF000000 | g << 16 | Math.min(255, g + 8) << 8 | Math.min(255, g + 12), solid);
                p.setStyle(Paint.Style.FILL_AND_STROKE);
                p.setStrokeWidth(.6f / sc);
                p.setColor(col);
                c.drawPath(face, p);
            }
            boolean front = proj(0, 0, 1, yaw, pitch)[2] > 0;
            float[][] cap = front ? f : b, hc = front ? hf : hb, other = front ? hb : hf;
            Path cp = path(cap, true), hp = path(hc, true);
            if (hole) { cp.addPath(hp); cp.setFillType(Path.FillType.EVEN_ODD); }
            fill(cp, fade(0xFFD9D6CE, solid));
            if (hole) {
                c.save();
                c.clipPath(hp);
                fill(hp, fade(0xFF5D6B76, solid));
                fill(path(other, true), fade(0xFF101A23, solid));
                c.restore();
            }
            stroke(path(cap, true), fade(0xFF0B1319, solid), 1.2f / sc);
            if (hole) stroke(hp, fade(0xFF0B1319, solid), 1.2f / sc);
        }
        if (solid < 1) {
            int col = fade(ink, 1 - solid);
            float w = 1.5f / sc;
            p.setStrokeCap(Paint.Cap.ROUND);
            stroke(path(f, true), col, w);
            for (int k = 0; k < n; k++) {
                int m = (k + 1) % n;
                boolean a = side[(k + n - 1) % n], q = side[k];
                if (q) stroke(path(new float[][]{b[k], b[m]}, false), col, w);
                if ((k == 0 || k == n - 1) ? (a || q) : a != q) stroke(path(new float[][]{f[k], b[k]}, false), col, w);
            }
            if (Math.abs(pitch - Math.PI / 2) < .01)   // silueta del extremo del arco en la planta
                stroke(path(new float[][]{proj(24, 0, 8, yaw, pitch), proj(24, 0, -8, yaw, pitch)}, false), col, w);
            if (hole) {
                Path hp = path(hf, true);
                stroke(hp, col, w);
                if (Math.abs(proj(0, 0, 1, yaw, pitch)[2] - 1) > .05 && Math.abs(yaw - Math.PI / 2) > .05 && Math.abs(pitch - Math.PI / 2) > .05) {
                    c.save();
                    c.clipPath(hp);
                    stroke(path(hb, true), col, w);
                    c.restore();
                }
            }
            p.setStrokeCap(Paint.Cap.BUTT);
        }
        c.restore();
    }

    private void part(float cx, float cy, float sc, float yaw, float pitch) { part(cx, cy, sc, yaw, pitch, 1, Ui.PAPER, true); }

    // ------------------------------------------------------------ hoja, vistas y cotas
    private static final float[] FR = {-62, -70}, TP = {-62, 38}, SD = {40, -70};
    private static final float S = 1.25f;

    private void views(float k) {
        rect(-130, -150, 130, 150, fade(Ui.PAPER, k), 0, true);
        rect(-123, -143, 123, 143, fade(INK, k), 1, false);
        float e = ease(k), yaw0 = .65f + yawDrag * (1 - e);
        int ink = k > .35f ? INK : Ui.PAPER;
        part(mix(0, FR[0], e), mix(0, FR[1], e), mix(2.2f, S, e), mix(yaw0, 0, e), mix(.5f, 0, e), 1 - clamp(k * 2), ink, true);
        if (k >= .04f) {
            part(mix(0, TP[0], e), mix(0, TP[1], e), mix(2.2f, S, e), mix(yaw0, 0, e), mix(.5f, (float) Math.PI / 2, e), 0, ink, true);
            part(mix(0, SD[0], e), mix(0, SD[1], e), mix(2.2f, S, e), mix(yaw0, (float) Math.PI / 2, e), mix(.5f, 0, e), 0, ink, true);
            part(mix(0, 62, e), mix(0, 32, e), mix(2.2f, 1.05f, e), mix(yaw0, .785f, e), mix(.5f, .615f, e), 0, ink, true);
        }
        float a = clamp((k - .75f) * 4);
        if (a <= 0) return;
        int cl = fade(CENTER, a), hid = fade(INK, a);
        float[] cd = {9, 2, 2, 2};
        dashed(FR[0] - 36, FR[1], FR[0] + 36, FR[1], cl, .7f, cd);
        dashed(FR[0] - 2 * S, FR[1] - 13, FR[0] - 2 * S, FR[1] + 13, cl, .7f, cd);
        for (int o = -6; o <= 6; o += 12) {
            dashed(TP[0] + (-2 + o) * S, TP[1] - 8 * S, TP[0] + (-2 + o) * S, TP[1] + 8 * S, hid, .8f, 4, 2);
            dashed(SD[0] - 8 * S, SD[1] + o * S, SD[0] + 8 * S, SD[1] + o * S, hid, .8f, 4, 2);
        }
        dashed(TP[0] - 2 * S, TP[1] - 14, TP[0] - 2 * S, TP[1] + 14, cl, .7f, cd);
        dashed(SD[0] - 14, SD[1], SD[0] + 14, SD[1], cl, .7f, cd);
    }

    private void arrow(float x, float y, double ang, int color) {
        Path q = new Path();
        q.moveTo(x, y);
        q.lineTo(x + (float) (6 * Math.cos(ang + .17)), y + (float) (6 * Math.sin(ang + .17)));
        q.lineTo(x + (float) (6 * Math.cos(ang - .17)), y + (float) (6 * Math.sin(ang - .17)));
        q.close();
        fill(q, color);
    }

    private void dim(float x1, float y1, float x2, float y2, float off, String label, float a) {
        boolean v = Math.abs(x1 - x2) < .1f;
        float s = Math.signum(off), ox = v ? s : 0, oy = v ? 0 : s;
        float ax = v ? x1 + off : x1, ay = v ? y1 : y1 + off, bx = v ? x2 + off : x2, by = v ? y2 : y2 + off;
        int col = fade(DIM, a);
        line(x1 + ox * 2, y1 + oy * 2, ax + ox * 4, ay + oy * 4, col, .8f);
        line(x2 + ox * 2, y2 + oy * 2, bx + ox * 4, by + oy * 4, col, .8f);
        line(ax, ay, bx, by, col, .9f);
        double an = Math.atan2(by - ay, bx - ax);
        arrow(ax, ay, an, col);
        arrow(bx, by, an + Math.PI, col);
        c.save();
        c.translate((ax + bx) / 2, (ay + by) / 2);
        if (v) c.rotate(-90);
        text(label, 0, -7, fade(INK, a), 10, 0, false, 60);
        c.restore();
    }

    private void dims(float k) {
        float x = FR[0], y = FR[1], a = clamp(k), a2 = clamp(k - .8f);
        if (a > 0) {
            dim(x - 24 * S, y + 28 * S, x + 24 * S, y + 28 * S, 28, len(48), a);
            dim(x - 24 * S, y - 28 * S, x - 24 * S, y + 28 * S, -17, len(56), a);
            dim(x - 24 * S, y + 28 * S, x - 2 * S, y + 28 * S, 13, len(22), a);
            dim(SD[0] - 8 * S, SD[1] + 28 * S, SD[0] + 8 * S, SD[1] + 28 * S, 14, len(16), a);
        }
        if (a2 <= 0) return;
        int col = fade(DIM, a2);
        float hx = x - 2 * S, hy = y;
        line(hx + 5.3f, hy - 5.3f, x + 32, y - 48, col, .9f);
        line(x + 32, y - 48, x + 70, y - 48, col, .9f);
        text("Ø" + len(12), x + 52, y - 55, fade(INK, a2), 10, 0, false, 40);
        arrow(hx + 5.3f, hy - 5.3f, Math.atan2(-48 + 5.3, 32 + 2 * S - 5.3), col);
        text("(R" + len(28) + ")", x + 58, y + 28, fade(INK, a2), 10, 0, false, 40);
    }

    /** Cajetín reducido. tol/mat: null = aún no se ha rellenado nada (NO DEFINIDO). */
    private void block(float a, String tol, String mat) {
        if (a <= 0) return;
        rect(-38, 88, 123, 143, fade(INK, a), 1, false);
        line(-38, 106, 123, 106, fade(INK, a), .7f);
        line(-38, 124, 123, 124, fade(INK, a), .7f);
        text(tr("Pieza") + ": D", -34, 97, fade(INK, a), 10, -1, false, 150);
        field(tr("Tolerancia general"), tol, 115, a);
        field(tr("Material"), mat, 133, a);
    }

    private void field(String label, String value, float y, float a) {
        boolean empty = value == null || value.isEmpty();
        text(label, -34, y, fade(INK, a), 9, -1, false, 82);
        text(empty ? tr("NO DEFINIDO") : value, 119, y, fade(empty ? NODEF : INK, a), 9, 1, empty, 68);
    }

    private void logo(float a) {
        c.save();
        c.scale(2.1f, 2.1f);
        c.translate(-50, -50);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        Path q = new Path();
        q.moveTo(28, 14);
        q.lineTo(28, 70);
        q.lineTo(48, 70);
        q.arcTo(24, 14, 76, 70, 90, -180, false);
        q.close();
        stroke(q, fade(Ui.PAPER, a), 7);
        float half = mix(8, 32, ease((t - .6f) / .9f));
        int col = fade(Ui.TEAL, a);
        line(52 - half, 86, 52 + half, 86, col, 3.2f);
        line(52 - half, 80, 52 - half, 92, col, 3.2f);
        line(52 + half, 80, 52 + half, 92, col, 3.2f);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStrokeJoin(Paint.Join.MITER);
        c.restore();
    }

    private void assembly() {
        float k = ease((t - .5f) / 1.3f), yaw = .75f + yawDrag, pitch = .42f, sc = 2.1f;
        part(-28, -48, sc, yaw, pitch);
        // pasador Ø12 que sale del taladro
        float[] a = proj(-2, 0, mix(-8, 26, k), yaw, pitch), b = proj(-2, 0, mix(10, 52, k), yaw, pitch);
        float ax = -28 + a[0] * sc, ay = -48 - a[1] * sc, bx = -28 + b[0] * sc, by = -48 - b[1] * sc;
        line(ax, ay, bx, by, 0xFF8A969F, 12 * sc);
        line(ax, ay, bx, by, 0xFFC3CACF, 8 * sc);
        circle(bx, by, 6 * sc, 0xFFE4E8EA, true, 0);
        circle(bx, by, 6 * sc, INK, false, 1);
        float ba = clamp(t - 1.7f);
        if (ba > 0) {
            balloon("1", -52, -62, -100, -118, ba);
            balloon("2", (ax + bx) / 2, (ay + by) / 2, 88, -110, ba);
        }
        float la = clamp(t - 2.2f);
        if (la <= 0) return;
        int ink = fade(INK, la);
        rect(-115, 62, 115, 128, fade(Ui.PAPER, la), 0, true);
        line(-115, 84, 115, 84, ink, .8f);
        line(-115, 106, 115, 106, ink, .8f);
        line(-78, 62, -78, 128, ink, .8f);
        line(60, 62, 60, 128, ink, .8f);
        String[][] rows = {{tr("N.°"), tr("Pieza"), tr("Cant.")}, {"1", tr("Cuerpo D"), "1"}, {"2", tr("Pasador") + " Ø" + len(12), "1"}};
        for (int i = 0; i < 3; i++) {
            float y = 73 + i * 22;
            text(rows[i][0], -96.5f, y, ink, 11, 0, i == 0, 33);
            text(rows[i][1], -72, y, ink, 11, -1, i == 0, 128);
            text(rows[i][2], 87.5f, y, ink, 11, 0, i == 0, 51);
        }
    }

    private void balloon(String n, float px, float py, float qx, float qy, float a) {
        int col = fade(Ui.PAPER, a);
        line(px, py, qx, qy, col, 1);
        circle(px, py, 2.5f, col, true, 0);
        circle(qx, qy, 12, fade(Ui.BG, a), true, 0);
        circle(qx, qy, 12, col, false, 1);
        text(n, qx, qy, col, 13, 0, false, 20);
    }

    // ------------------------------------------------------------ escenas
    @Override protected void onDraw(Canvas canvas) {
        c = canvas;
        float w = getWidth(), hh = getHeight(), dens = getResources().getDisplayMetrics().density;
        float fit = Math.min(Math.min(w / 280f, hh / 310f), 1.8f * dens);
        c.save();
        c.translate(w / 2, hh / 2);
        c.scale(fit, fit);
        if (scene == 0) {
            float k = ease(t / 1.6f);
            part(0, 0, mix(2.2f, 2.7f, k), mix(0, .65f, k) + yawDrag, mix(0, .5f, k));
        } else if (scene == 1) {
            views(clamp(t / 2));
        } else if (scene == 2) {
            views(1);
            dims(t * 1.8f);
            block(clamp(t * 1.8f - 1.6f), null, null);
        } else if (scene == 3) {
            views(1);
            dims(9);
            String s1 = I18n.imperial() ? "±" + I18n.num(.005).replaceFirst("^0", "") : "ISO 2768-m", s2 = I18n.imperial() ? "AISI 1018" : "S235";
            block(1, t > 1.8f ? s1.substring(0, Math.min(s1.length(), (int) ((t - 1.8f) * 9))) : "",
                    t > 3.2f ? s2.substring(0, Math.min(s2.length(), (int) ((t - 3.2f) * 8))) : "");
            if (t > 1.4f && t < 4.3f) {
                float top = t < 3.1f ? 107 : 125;
                rect(-36, top, 121, top + 16, Ui.TEAL, 2.5f, false);
            }
        } else if (scene == 4) {
            assembly();
        } else {
            float k = ease(t / 1.1f);
            if (k < 1) part(0, -8, mix(2.7f, 2.1f, k), mix(.65f, 0, k), mix(.5f, 0, k), 1 - k, Ui.PAPER, false);
            float a = clamp((t - .7f) * 2);
            if (a > 0) logo(a);
        }
        c.restore();
    }
}
