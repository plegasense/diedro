// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) Plegasense
package app.diedro.planos;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Tarjetas pequeñas que señalan un control la primera vez que se usa una pantalla. */
final class Pistas {
    static final class Paso {
        final Supplier<View> target;
        final String titulo, texto;
        Paso(Supplier<View> target, String titulo, String texto) { this.target = target; this.titulo = titulo; this.texto = texto; }
    }

    private final FrameLayout root;
    private final Supplier<View> drawer;
    private List<Paso> pasos;
    private int i;
    private Runnable done;
    private LinearLayout card;
    private View ring;
    private final ViewTreeObserver.OnPreDrawListener place = () -> { colocar(); return true; };

    Pistas(FrameLayout root, Supplier<View> drawer) { this.root = root; this.drawer = drawer; }

    boolean visibles() { return card != null; }

    /** done se llama solo si el usuario termina o salta; si la pantalla cambia, vuelven a salir otro día. */
    void mostrar(List<Paso> todos, Runnable done) {
        ArrayList<Paso> l = new ArrayList<>();
        for (Paso p : todos) { View v = p.target.get(); if (v != null && v.isShown() && v.getWidth() > 0) l.add(p); }
        if (l.isEmpty()) return;
        pasos = l;
        this.done = done;
        i = 0;
        ring = new View(root.getContext());
        ring.setBackground(Ui.outline(root.getContext(), Color.TRANSPARENT, Ui.TEAL, 22));
        ((android.graphics.drawable.GradientDrawable) ring.getBackground()).setStroke(dp(3), Ui.TEAL);
        ring.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        ring.setElevation(dp(19));
        ring.setOutlineProvider(null);
        root.addView(ring, new FrameLayout.LayoutParams(1, 1, Gravity.TOP | Gravity.LEFT));
        card = new LinearLayout(root.getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.outline(root.getContext(), Ui.SURFACE, Ui.TEAL, 18));
        card.setPadding(dp(16), dp(12), dp(12), dp(8));
        card.setClickable(true);
        card.setElevation(dp(20));
        root.addView(card, new FrameLayout.LayoutParams(dp(300), -2, Gravity.TOP | Gravity.LEFT));
        root.getViewTreeObserver().addOnPreDrawListener(place);
        pintar();
    }

    void cerrar(boolean visto) {
        if (card == null) return;
        root.getViewTreeObserver().removeOnPreDrawListener(place);
        root.removeView(card);
        root.removeView(ring);
        card = null;
        ring = null;
        if (visto && done != null) done.run();
    }

    private void pintar() {
        Context c = root.getContext();
        Paso p = pasos.get(i);
        card.removeAllViews();
        card.addView(Ui.text(c, (i + 1) + "/" + pasos.size(), 12, Ui.TEAL, true));
        TextView t = Ui.text(c, p.titulo, 16, Ui.TEXT, true);
        t.setPadding(0, dp(2), 0, dp(4));
        t.setAccessibilityHeading(true);
        card.addView(t);
        card.addView(Ui.text(c, p.texto, 14, 0xFFB7CACD, false));
        boolean last = i == pasos.size() - 1;
        WrapLayout row = new WrapLayout(c);
        if (!last) row.addView(boton(I18n.tr("Saltar"), Ui.MUTED, false, v -> cerrar(true)));
        row.addView(boton(I18n.tr(last ? "Entendido" : "Siguiente"), 0xFF06201C, true, v -> {
            if (i == pasos.size() - 1) cerrar(true); else { i++; pintar(); }
        }));
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
        rl.topMargin = dp(8);
        card.addView(row, rl);
        View v = p.target.get();
        if (v != null) v.requestRectangleOnScreen(new Rect(0, 0, v.getWidth(), v.getHeight()), true);   // fila de edición desplazable
        card.announceForAccessibility((i + 1) + "/" + pasos.size() + ". " + p.titulo + ". " + p.texto);
    }

    private TextView boton(String s, int color, boolean lleno, View.OnClickListener l) {
        TextView b = Ui.text(root.getContext(), s, 14, color, true);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(40));
        b.setPadding(dp(10), dp(6), dp(10), dp(6));
        if (lleno) b.setBackground(Ui.rr(root.getContext(), Ui.TEAL, 20));
        b.setClickable(true);
        b.setFocusable(true);
        Ui.press(b);
        b.setOnClickListener(l);
        return b;
    }

    private Rect rect(View v) {
        int[] a = new int[2], b = new int[2];
        v.getLocationInWindow(a);
        root.getLocationInWindow(b);
        return new Rect(a[0] - b[0], a[1] - b[1], a[0] - b[0] + v.getWidth(), a[1] - b[1] + v.getHeight());
    }

    private void colocar() {
        if (card == null) return;
        View v = pasos.get(i).target.get();
        if (v == null || !v.isShown()) { root.post(() -> { View w = card == null ? null : pasos.get(i).target.get(); if (card != null && (w == null || !w.isShown())) cerrar(false); }); return; }
        int W = root.getWidth(), H = root.getHeight() - root.getPaddingBottom(), top = root.getPaddingTop();
        int m = dp(H < dp(420) ? 6 : 12);   // apaisado bajo: sin márgenes estrechos la tarjeta tapaba lo que señala
        int right = W, bottom = H;
        View d = drawer.get();
        Rect r = rect(v);
        if (d != null && d.isShown()) {   // la tarjeta nunca tapa el cajón «Datos»
            Rect q = rect(d);
            if (q.width() < W * 0.7f) right = q.left; else bottom = q.top;
        }
        FrameLayout.LayoutParams cl = (FrameLayout.LayoutParams) card.getLayoutParams();
        boolean lado = r.height() > H * 0.4f && r.width() < W * 0.35f;   // miniaturas de hojas: al lado
        int cw = Math.max(dp(200), Math.min(dp(340), right - (lado ? r.right : 0) - 2 * m));
        if (cl.width != cw) { cl.width = cw; card.requestLayout(); }
        int ch = card.getHeight();
        int x, y;
        if (lado) {
            x = r.right + m;
            y = r.top + m;
        } else {
            x = Math.max(m, Math.min(r.centerX() - cw / 2, right - cw - m));
            if (r.height() > dp(240) && r.width() >= cw + 2 * m) y = Math.min(r.bottom, bottom) - ch - m;   // paneles grandes (3D): dentro, abajo, sin salirse sobre el plano
            else if (r.bottom + m + ch <= bottom - m) y = r.bottom + m;
            else if (r.top - m - ch >= top) y = r.top - m - ch;
            else y = Math.max(top + m, bottom - ch - m);
        }
        card.setX(x);
        card.setY(y);
        FrameLayout.LayoutParams gl = (FrameLayout.LayoutParams) ring.getLayoutParams();
        int g = dp(3);
        if (gl.width != r.width() + 2 * g || gl.height != r.height() + 2 * g) { gl.width = r.width() + 2 * g; gl.height = r.height() + 2 * g; ring.requestLayout(); }
        ring.setX(r.left - g);
        ring.setY(r.top - g);
    }

    private int dp(float v) { return Ui.dp(root.getContext(), v); }
}
