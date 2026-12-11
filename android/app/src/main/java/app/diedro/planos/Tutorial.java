// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) Plegasense
package app.diedro.planos;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Presentación animada del primer arranque (guion: docs/GUION_TUTORIAL.md). */
final class Tutorial extends LinearLayout {
    private static final int N = 6;
    private static final float[] DUR = {3.5f, 3.5f, 4.2f, 4.8f, 4.2f, 0};
    private static final String[][] TXT = {
            {"Tu pieza", "Abre un archivo STEP: una pieza o un conjunto."},
            {"Las vistas, solas", "Diedro elige vistas, escala y formato de hoja."},
            {"Acotado", "Cotas, notas de taladros y cajetín. Revísalo antes de fabricar."},
            {"Nada inventado", "Tolerancias, roscas, rugosidad y material los pones tú. Si faltan, se indica."},
            {"Conjuntos", "Globos, lista de piezas y una hoja por pieza."},
            {"Diedro", "Planos de fabricación desde tu STEP. Tu pieza no sale del dispositivo."}};

    private final TutorialArt art;
    private final View bars;
    private final LinearLayout body, cap;
    private final ScrollView capScroll;
    private final Runnable onOpen, onSample, onClose;
    private final boolean still, talk;
    private TextView skip;
    private int scene = -1;
    private long last;
    private boolean down, dragging, closed;
    private float downX, yaw0;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (closed) return;
            long now = System.nanoTime();
            float dt = Math.min(.05f, (now - last) / 1e9f);
            last = now;
            if (!down && !still && art.t < 8) {
                art.t += dt;
                art.invalidate();
                bars.invalidate();
                if (!talk && scene < N - 1 && art.t > DUR[scene]) go(scene + 1);
            }
            postOnAnimation(this);
        }
    };

    Tutorial(Context c, Runnable onOpen, Runnable onSample, Runnable onClose) {
        super(c);
        this.onOpen = onOpen;
        this.onSample = onSample;
        this.onClose = onClose;
        AccessibilityManager am = (AccessibilityManager) c.getSystemService(Context.ACCESSIBILITY_SERVICE);
        talk = am != null && am.isTouchExplorationEnabled();
        still = !ValueAnimator.areAnimatorsEnabled();
        setOrientation(VERTICAL);
        setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF152532, 0xFF0B1319}));
        setClickable(true);   // nada de lo de debajo recibe toques

        bars = new View(c) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas cv) {
                float gap = dp(5), w = (getWidth() - gap * (N - 1)) / N, h = getHeight();
                for (int i = 0; i < N; i++) {
                    float x = i * (w + gap);
                    float k = i < scene ? 1 : i > scene ? 0 : (i == N - 1 || still || talk) ? 1 : Math.min(1, art.t / DUR[i]);
                    p.setColor(0x22FFFFFF);
                    cv.drawRoundRect(x, 0, x + w, h, h / 2, h / 2, p);
                    p.setColor(Ui.TEAL);
                    if (k > 0) cv.drawRoundRect(x, 0, x + w * k, h, h / 2, h / 2, p);
                }
            }
        };
        bars.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams bl = new LayoutParams(-1, dp(3));
        bl.setMargins(dp(16), dp(12), dp(16), 0);
        addView(bars, bl);
        skip = button(I18n.tr("Saltar"), Ui.MUTED, v -> close(null));
        skip.setPadding(dp(18), dp(8), dp(18), dp(8));
        LayoutParams sl = new LayoutParams(-2, -2);
        sl.gravity = Gravity.END;
        addView(skip, sl);

        body = new LinearLayout(c) {
            @Override protected void onMeasure(int ws, int hs) {   // vertical: dibujo sobre texto; horizontal o poca altura: lado a lado
                int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs);
                boolean side = w > h;
                if (getOrientation() != (side ? HORIZONTAL : VERTICAL)) setOrientation(side ? HORIZONTAL : VERTICAL);
                LayoutParams a = (LayoutParams) art.getLayoutParams(), t = (LayoutParams) capScroll.getLayoutParams();
                a.width = side ? 0 : -1;
                a.height = side ? -1 : 0;
                a.weight = 1;
                t.width = side ? Math.min(dp(420), (int) (w * .48f)) : -1;
                t.height = side ? -1 : -2;
                super.onMeasure(ws, hs);
            }
        };
        art = new TutorialArt(c);
        art.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        body.addView(art, new LayoutParams(-1, 0, 1f));
        capScroll = new ScrollView(c) {
            @Override protected void onMeasure(int ws, int hs) {
                if (body.getOrientation() == VERTICAL)
                    hs = MeasureSpec.makeMeasureSpec((int) (MeasureSpec.getSize(hs) * .68f), MeasureSpec.AT_MOST);
                super.onMeasure(ws, hs);
            }
        };
        capScroll.setFillViewport(true);
        capScroll.setVerticalFadingEdgeEnabled(true);   // si no cabe (apaisado bajo), se ve que hay más
        capScroll.setFadingEdgeLength(dp(28));
        cap = new LinearLayout(c);
        cap.setOrientation(VERTICAL);
        cap.setGravity(Gravity.CENTER);
        cap.setPadding(dp(24), dp(4), dp(24), dp(18));
        capScroll.addView(cap, new FrameLayout.LayoutParams(-1, -2));
        body.addView(capScroll, new LayoutParams(-1, -2));
        addView(body, new LayoutParams(-1, 0, 1f));

        art.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    down = true;
                    dragging = false;
                    downX = e.getX();
                    yaw0 = art.yawDrag;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (Math.abs(e.getX() - downX) > ViewConfiguration.get(c).getScaledTouchSlop()) dragging = true;
                    if (dragging) {
                        art.yawDrag = yaw0 + (e.getX() - downX) / dp(90);
                        art.invalidate();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    down = false;
                    if (!dragging && scene < N - 1) go(scene + 1);
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    down = false;
                    return true;
                default:
                    return true;
            }
        });
        go(0);
        last = System.nanoTime();
        post(tick);
    }

    private int dp(float v) { return Ui.dp(getContext(), v); }

    private TextView button(String s, int color, OnClickListener l) {
        TextView b = Ui.text(getContext(), s, 16, color, false);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(44));
        b.setClickable(true);
        b.setFocusable(true);
        b.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View h, android.view.accessibility.AccessibilityNodeInfo i) {
                super.onInitializeAccessibilityNodeInfo(h, i);
                i.setClassName("android.widget.Button");
            }
        });
        Ui.press(b);
        b.setOnClickListener(l);
        return b;
    }

    private void go(int n) {
        if (n == scene || closed) return;
        boolean first = scene < 0;
        scene = n;
        art.scene = n;
        art.t = !still ? 0 : n == 3 ? 1 : 9;   // quieto: la escena 4 enseña los huecos sin rellenar, que es lo que explica
        skip.setVisibility(n == N - 1 ? INVISIBLE : VISIBLE);
        art.yawDrag = 0;
        art.invalidate();
        bars.invalidate();
        if (first || still) {
            fill(n);
            cap.setAlpha(1);
            cap.setTranslationY(0);
            return;
        }
        cap.animate().cancel();   // el texto anterior desaparece del todo antes de que entre el nuevo
        cap.animate().alpha(0).translationY(dp(8)).setDuration(170).withEndAction(() -> {
            fill(scene);
            cap.animate().alpha(1).translationY(0).setDuration(240).start();
        }).start();
    }

    private void fill(int n) {
        Context c = getContext();
        cap.removeAllViews();
        capScroll.scrollTo(0, 0);
        TextView title = Ui.text(c, I18n.tr(TXT[n][0]), 27, Ui.TEXT, true);
        title.setGravity(Gravity.CENTER);
        title.setAccessibilityHeading(true);
        cap.addView(title, new LayoutParams(-1, -2));
        TextView text = Ui.text(c, I18n.tr(TXT[n][1]), 16, 0xFFB7CACD, false);
        text.setGravity(Gravity.CENTER);
        text.setPadding(0, dp(8), 0, 0);
        cap.addView(text, new LayoutParams(-1, -2));
        if (n < 3) {
            String[] tags = n == 0 ? new String[]{"STEP", "STP"}
                    : n == 1 ? new String[]{"A4–A0", I18n.tr("Primer o tercer diedro")}
                    : new String[]{"PDF", "DXF", "SVG"};
            WrapLayout w = new WrapLayout(c);
            w.center = true;
            for (String s : tags) {
                TextView t = Ui.text(c, s, 12, Ui.TEXT, false);
                t.setBackground(Ui.outline(c, 0x10FFFFFF, 0x18FFFFFF, 20));
                t.setPadding(dp(11), dp(6), dp(11), dp(6));
                w.addView(t);
            }
            LayoutParams wl = new LayoutParams(-1, -2);
            wl.topMargin = dp(14);
            cap.addView(w, wl);
        }
        if (n == N - 1) {
            TextView open = button(I18n.tr("Abrir archivo STEP"), 0xFF06201C, v -> close(onOpen));
            open.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            open.setBackground(Ui.rr(c, Ui.TEAL, 30));
            open.setPadding(dp(18), dp(12), dp(18), dp(12));
            open.setMinHeight(dp(52));
            LayoutParams ol = new LayoutParams(-1, -2);
            ol.topMargin = dp(16);
            cap.addView(open, ol);
            cap.addView(button(I18n.tr("Probar con un ejemplo"), Ui.TEXT, v -> close(onSample)), new LayoutParams(-1, -2));
            cap.addView(button(I18n.tr("Ver otra vez"), Ui.MUTED, v -> go(0)), new LayoutParams(-1, -2));
        } else if (talk || still) {
            LayoutParams nl = new LayoutParams(-1, -2);
            nl.topMargin = dp(12);
            cap.addView(button(I18n.tr("Siguiente"), Ui.TEAL, v -> go(scene + 1)), nl);
        }
        if (talk) {
            announceForAccessibility((n + 1) + "/" + N + ". " + I18n.tr(TXT[n][0]) + ". " + I18n.tr(TXT[n][1]));
        }
    }

    /** Muestra la presentación encima de todo; lo de debajo deja de ser accesible mientras tanto. */
    void show(ViewGroup root) {
        for (int i = 0; i < root.getChildCount(); i++) root.getChildAt(i).setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        root.addView(this, new FrameLayout.LayoutParams(-1, -1));
        setElevation(dp(30));
    }

    void close(Runnable then) {
        if (closed) return;
        closed = true;
        ViewGroup root = (ViewGroup) getParent();
        if (root == null) return;
        for (int i = 0; i < root.getChildCount(); i++) root.getChildAt(i).setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        root.removeView(this);
        onClose.run();
        if (then != null) then.run();
    }
}
