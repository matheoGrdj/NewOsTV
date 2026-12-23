package fr.newostv.launcher;

import android.content.Context;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.LinearLayout;

/** La tuile d'une appli. */
final class TileView extends FocusTile {
    private AppEntry app;

    TileView(Context context) {
        super(context, 1.1f, 5);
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
