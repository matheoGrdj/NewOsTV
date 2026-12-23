package fr.newostv.launcher;

import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.widget.HorizontalScrollView;

/** Garde une marge autour de l'appli choisie, pour laisser deviner la suivante. */
public final class DockScroll extends HorizontalScrollView {
    public DockScroll(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected int computeScrollDeltaToGetChildRectOnScreen(Rect rect) {
        Rect wider = new Rect(rect);
        wider.inset(-2 * getResources().getDimensionPixelSize(R.dimen.marge), 0);
        return super.computeScrollDeltaToGetChildRectOnScreen(wider);
    }
}
