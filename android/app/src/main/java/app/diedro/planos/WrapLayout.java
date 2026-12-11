// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) Plegasense
package app.diedro.planos;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/** Reparte los hijos en filas (chips). */
public class WrapLayout extends ViewGroup {
    private final int gap;
    boolean center;   // filas centradas (presentación)

    public WrapLayout(Context c) { super(c); gap = Ui.dp(c, 8); }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        int maxW = MeasureSpec.getSize(wSpec), x = 0, y = 0, rowH = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            v.measure(MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.AT_MOST), MeasureSpec.UNSPECIFIED);
            if (x > 0 && x + v.getMeasuredWidth() > maxW) { x = 0; y += rowH + gap; rowH = 0; }
            x += v.getMeasuredWidth() + gap;
            rowH = Math.max(rowH, v.getMeasuredHeight());
        }
        setMeasuredDimension(maxW, y + rowH);
    }

    @Override protected void onLayout(boolean ch, int l, int t, int r, int b) {
        int maxW = r - l, y = 0, i = 0, n = getChildCount();
        while (i < n) {
            int j = i, x = 0, rowH = 0;
            for (; j < n; j++) {
                View v = getChildAt(j);
                if (x > 0 && x + v.getMeasuredWidth() > maxW) break;
                x += v.getMeasuredWidth() + gap;
                rowH = Math.max(rowH, v.getMeasuredHeight());
            }
            x = center ? Math.max(0, (maxW - (x - gap)) / 2) : 0;
            for (; i < j; i++) {
                View v = getChildAt(i);
                v.layout(x, y, x + v.getMeasuredWidth(), y + v.getMeasuredHeight());
                x += v.getMeasuredWidth() + gap;
            }
            y += rowH + gap;
        }
    }
}
