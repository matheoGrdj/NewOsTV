package fr.newostv.launcher;

import android.app.Activity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.TextView;

import java.util.List;

/** L'écran « Mes applis » : déplacer, retirer, ajouter. */
final class MyAppsScreen {
    interface Host {
        List<AppEntry> dockApps();
        List<AppEntry> otherApps();
        boolean move(String pkg, int direction);
        void add(String pkg);
        void remove(String pkg);
        void closeOverlay();
    }

    final View view;
    private final Activity activity;
    private final Host host;
    private final GridLayout onHome;
    private final GridLayout others;
    private final View actions;
    private final TextView help;
    private final View install;
    private String picked;

    MyAppsScreen(Activity activity, ViewGroup parent, Host host, String picked) {
        this.activity = activity;
        this.host = host;
        this.picked = picked;
        view = LayoutInflater.from(activity).inflate(R.layout.mes_applis, parent, false);
        onHome = view.findViewById(R.id.grille_accueil);
        others = view.findViewById(R.id.grille_ajout);
        actions = view.findViewById(R.id.actions);
        help = view.findViewById(R.id.aide);
        install = installButton();
        view.findViewById(R.id.b_termine).setOnClickListener(v -> host.closeOverlay());
        view.findViewById(R.id.b_gauche).setOnClickListener(v -> move(-1, false));
        view.findViewById(R.id.b_droite).setOnClickListener(v -> move(1, false));
        view.findViewById(R.id.b_poser).setOnClickListener(v -> drop());
        view.findViewById(R.id.b_retirer).setOnClickListener(v -> removePicked());
        render();
    }

    /** @return vrai si Retour a servi à poser l'appli en main */
    boolean onBack() {
        if (picked == null) return false;
        drop();
        return true;
    }

    void focusStart() {
        int i = Math.max(0, indexOf(picked));
        View target = onHome.getChildCount() > 0 ? onHome.getChildAt(i) : others.getChildAt(0);
        target.requestFocus();
    }

    void render() {
        List<AppEntry> dock = host.dockApps();
        if (picked != null && indexOf(picked) < 0) picked = null;
        fill(onHome, dock, true);
        for (int i = 0; i < dock.size(); i++) onHome.getChildAt(i).setActivated(dock.get(i).pkg.equals(picked));

        others.removeView(install);
        fill(others, host.otherApps(), false);
        others.addView(install);

        actions.setVisibility(picked != null ? View.VISIBLE : View.INVISIBLE);
        help.setText(picked != null
                ? activity.getString(R.string.aide_deplacer, dock.get(indexOf(picked)).label)
                : activity.getString(R.string.aide_choisir));
    }

    /** Réutilise les tuiles déjà en place : l'affichage reste fluide et la sélection ne saute pas. */
    private void fill(GridLayout grid, List<AppEntry> apps, boolean home) {
        while (grid.getChildCount() > apps.size()) grid.removeViewAt(grid.getChildCount() - 1);
        while (grid.getChildCount() < apps.size()) {
            TileView tile = new TileView(activity);
            tile.setOnClickListener(v -> onTile((TileView) v, home));
            if (home) tile.setOnKeyListener((v, code, event) -> onTileKey((TileView) v, code, event));
            grid.addView(tile, TileView.forGrid(activity));
        }
        for (int i = 0; i < apps.size(); i++) ((TileView) grid.getChildAt(i)).bind(apps.get(i));
    }

    private void onTile(TileView tile, boolean home) {
        String pkg = tile.app().pkg;
        if (home) {
            picked = pkg.equals(picked) ? null : pkg;
            render();
        } else {
            // La nouvelle appli arrive « en main » : on peut la placer tout de suite.
            host.add(pkg);
            picked = pkg;
            render();
            focusStart();
        }
    }

    private boolean onTileKey(TileView tile, int code, KeyEvent event) {
        boolean left = code == KeyEvent.KEYCODE_DPAD_LEFT;
        if (!left && code != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
        if (!tile.app().pkg.equals(picked)) return false;
        if (event.getAction() == KeyEvent.ACTION_DOWN) move(left ? -1 : 1, true);
        return true;
    }

    private void move(int direction, boolean followFocus) {
        if (picked == null || !host.move(picked, direction)) return;
        render();
        if (followFocus) focusStart();
    }

    private void drop() {
        int i = indexOf(picked);
        // Avant de masquer les boutons, sinon la sélection part n'importe où.
        if (i >= 0) onHome.getChildAt(i).requestFocus();
        picked = null;
        render();
    }

    private void removePicked() {
        String pkg = picked;
        int i = indexOf(pkg);
        if (i < 0) return;
        onHome.getChildAt(Math.max(0, i - 1)).requestFocus();
        picked = null;
        host.remove(pkg);
        render();
        if (onHome.getChildCount() == 0) others.getChildAt(0).requestFocus();
    }

    private int indexOf(String pkg) {
        List<AppEntry> dock = host.dockApps();
        for (int i = 0; i < dock.size(); i++) if (dock.get(i).pkg.equals(pkg)) return i;
        return -1;
    }

    private View installButton() {
        TextView b = new TextView(activity, null, 0, R.style.Bouton);
        b.setText(R.string.installer);
        b.setTextSize(13);
        b.setBackgroundResource(R.drawable.tuile_installer);
        int pad = activity.getResources().getDimensionPixelSize(R.dimen.tuile_ecart);
        b.setPadding(pad, 0, pad, 0);
        b.setLayoutParams(TileView.forGrid(activity));
        b.setOnClickListener(v -> Launch.store(activity));
        return b;
    }
}
