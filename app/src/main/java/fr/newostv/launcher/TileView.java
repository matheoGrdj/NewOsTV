package fr.newostv.launcher;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

/** Une tuile : elle grossit et se borde de blanc quand la télécommande est dessus. */
final class TileView extends ImageView {
    private AppEntry app;

    TileView(Context context) {
        super(context);
        setFocusable(true);
        setClickable(true);
        setScaleType(ScaleType.FIT_XY);
        setForeground(context.getDrawable(R.drawable.tuile_contour));
    }

    void bind(AppEntry entry) {
        app = entry;
        setContentDescription(entry.label);
        if (entry.tile != null) {
            setImageBitmap(entry.tile);
            setBackground(null);
        } else {
            setImageDrawable(null);
            setBackgroundResource(R.drawable.tuile_attente);
        }
    }

    AppEntry app() {
        return app;
    }

    @Override
    protected void onFocusChanged(boolean focused, int direction, android.graphics.Rect previous) {
        super.onFocusChanged(focused, direction, previous);
        float scale = focused ? 1.1f : 1f;
        float lift = focused ? -5 * getResources().getDisplayMetrics().density : 0;
        // La voisine se dessine par-dessus sinon.
        setTranslationZ(focused ? 1 : 0);
        animate().scaleX(scale).scaleY(scale).translationY(lift).setDuration(110).start();
    }

    /** Gauche et droite restent dans la rangée, au lieu de sauter vers un bouton éloigné. */
    @Override
    public View focusSearch(int direction) {
        View next = super.focusSearch(direction);
        boolean sideways = direction == FOCUS_LEFT || direction == FOCUS_RIGHT;
        return sideways && next != null && next.getParent() != getParent() ? this : next;
    }

    /** Taille et écarts communs au dock et aux grilles. */
    static <T extends ViewGroup.MarginLayoutParams> T size(Context c, T params, boolean verticalGap) {
        int gap = c.getResources().getDimensionPixelSize(R.dimen.tuile_ecart);
        params.width = c.getResources().getDimensionPixelSize(R.dimen.tuile_l);
        params.height = c.getResources().getDimensionPixelSize(R.dimen.tuile_h);
        params.setMargins(gap, verticalGap ? gap : 0, gap, verticalGap ? gap : 0);
        return params;
    }

    static LinearLayout.LayoutParams forDock(Context c) {
        return size(c, new LinearLayout.LayoutParams(0, 0), false);
    }

    static GridLayout.LayoutParams forGrid(Context c) {
        return size(c, new GridLayout.LayoutParams(), true);
    }
}
