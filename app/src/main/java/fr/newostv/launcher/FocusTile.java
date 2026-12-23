package fr.newostv.launcher;

import android.content.Context;
import android.graphics.Rect;
import android.view.View;
import android.widget.ImageView;

/** Une image que la télécommande peut choisir : elle grossit et se borde de blanc. */
class FocusTile extends ImageView {
    private final float grow;
    private final float lift;

    FocusTile(Context context, float grow, int liftDp) {
        super(context);
        this.grow = grow;
        this.lift = -liftDp * context.getResources().getDisplayMetrics().density;
        setFocusable(true);
        setClickable(true);
        setScaleType(ScaleType.FIT_XY);
        setForeground(context.getDrawable(R.drawable.tuile_contour));
    }

    @Override
    protected void onFocusChanged(boolean focused, int direction, Rect previous) {
        super.onFocusChanged(focused, direction, previous);
        // La voisine se dessine par-dessus sinon.
        setTranslationZ(focused ? 1 : 0);
        float scale = focused ? grow : 1f;
        animate().scaleX(scale).scaleY(scale).translationY(focused ? lift : 0).setDuration(110).start();
    }

    /** Gauche et droite restent dans la rangée, au lieu de sauter vers un bouton éloigné. */
    @Override
    public View focusSearch(int direction) {
        View next = super.focusSearch(direction);
        boolean sideways = direction == FOCUS_LEFT || direction == FOCUS_RIGHT;
        return sideways && next != null && next.getParent() != getParent() ? this : next;
    }
}
