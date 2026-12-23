package fr.newostv.launcher;

import android.app.Activity;
import android.graphics.Bitmap;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/** L'écran « Fond d'écran » : voir, afficher, ajouter et retirer des images. */
final class WallpaperScreen extends Overlay {
    interface Host {
        void closeOverlay();
        void openAddPhotos();
        /** L'image affichée derrière l'accueil a peut-être changé. */
        void wallpaperChanged();
    }

    private final Activity activity;
    private final Host host;
    private final Wallpapers wallpapers;
    private final Executor loader;
    private final GridLayout mine;
    private final GridLayout landscapes;
    private final View idle;
    private final View actions;
    private final TextView help;
    private final TextView remove;
    private String picked;

    WallpaperScreen(Activity activity, ViewGroup parent, Host host, Wallpapers wallpapers, Executor loader) {
        super(parent, R.layout.fond_ecran);
        this.activity = activity;
        this.host = host;
        this.wallpapers = wallpapers;
        this.loader = loader;
        mine = view.findViewById(R.id.grille_photos);
        landscapes = view.findViewById(R.id.grille_paysages);
        idle = view.findViewById(R.id.boutons);
        actions = view.findViewById(R.id.actions);
        help = view.findViewById(R.id.aide);
        remove = view.findViewById(R.id.b_retirer);
        onClick(R.id.b_termine, host::closeOverlay);
        onClick(R.id.b_ajouter, host::openAddPhotos);
        onClick(R.id.b_rythme, () -> {
            wallpapers.nextPeriod();
            renderButtons();
        });
        onClick(R.id.b_remettre, () -> {
            view.findViewById(R.id.b_ajouter).requestFocus();
            wallpapers.restoreLandscapes();
            render();
        });
        onClick(R.id.b_afficher, () -> {
            wallpapers.show(picked);
            host.wallpaperChanged();
            host.closeOverlay();
        });
        onClick(R.id.b_annuler, this::unpick);
        remove.setOnClickListener(v -> removePicked());
        render();
    }

    @Override
    void focusStart() {
        view.findViewById(R.id.b_ajouter).requestFocus();
    }

    @Override
    boolean onBack() {
        if (picked == null) return false;
        unpick();
        return true;
    }

    @Override
    void render() {
        List<String> photos = wallpapers.mine();
        String current = wallpapers.current();
        fill(mine, photos, current);
        fill(landscapes, wallpapers.landscapes(), current);
        view.findViewById(R.id.aucune_photo).setVisibility(photos.isEmpty() ? View.VISIBLE : View.GONE);
        renderButtons();
    }

    private void renderButtons() {
        actions.setVisibility(picked != null ? View.VISIBLE : View.GONE);
        idle.setVisibility(picked == null ? View.VISIBLE : View.GONE);
        view.findViewById(R.id.b_remettre).setVisibility(wallpapers.hasRemoved() ? View.VISIBLE : View.GONE);
        int[] labels = {R.string.rythme_jour, R.string.rythme_heure, R.string.rythme_jamais};
        ((TextView) view.findViewById(R.id.b_rythme)).setText(labels[wallpapers.period().ordinal()]);
        help.setText(picked == null ? R.string.aide_fond
                : Wallpapers.isMine(picked) ? R.string.aide_photo : R.string.aide_paysage);
        remove.setText(picked != null && Wallpapers.isMine(picked) ? R.string.effacer_photo : R.string.retirer_paysage);
    }

    /** Garde les vignettes déjà chargées et n'ajoute que les nouvelles. */
    private void fill(GridLayout grid, List<String> ids, String current) {
        for (int i = grid.getChildCount() - 1; i >= 0; i--) {
            if (!ids.contains((String) grid.getChildAt(i).getTag())) grid.removeViewAt(i);
        }
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            if (i >= grid.getChildCount() || !id.equals(grid.getChildAt(i).getTag())) grid.addView(thumbnail(id), i);
            grid.getChildAt(i).setActivated(id.equals(current));
        }
    }

    private View thumbnail(String id) {
        FocusTile tile = new FocusTile(activity, 1.05f, 0);
        int w = activity.getResources().getDimensionPixelSize(R.dimen.vignette_l);
        int h = activity.getResources().getDimensionPixelSize(R.dimen.vignette_h);
        int gap = activity.getResources().getDimensionPixelSize(R.dimen.tuile_ecart);
        GridLayout.LayoutParams p = new GridLayout.LayoutParams();
        p.width = w;
        p.height = h;
        p.setMargins(gap, gap, gap, gap);
        tile.setLayoutParams(p);
        tile.setTag(id);
        tile.setContentDescription(activity.getString(Wallpapers.isMine(id) ? R.string.une_photo : R.string.un_paysage));
        tile.setBackgroundResource(R.drawable.tuile_attente);
        tile.setClipToOutline(true);
        tile.setOnClickListener(v -> pick(id));
        loader.execute(() -> {
            Bitmap b = wallpapers.thumbnail(id, w, h);
            activity.runOnUiThread(() -> tile.setImageBitmap(b));
        });
        return tile;
    }

    private void pick(String id) {
        picked = id;
        renderButtons();
        view.findViewById(R.id.b_afficher).requestFocus();
    }

    private void unpick() {
        View tile = view.findViewWithTag(picked);
        if (tile != null) tile.requestFocus();
        picked = null;
        renderButtons();
    }

    private void removePicked() {
        String id = picked;
        List<View> tiles = new ArrayList<>();
        for (int i = 0; i < mine.getChildCount(); i++) tiles.add(mine.getChildAt(i));
        for (int i = 0; i < landscapes.getChildCount(); i++) tiles.add(landscapes.getChildAt(i));
        View gone = view.findViewWithTag(id);
        int at = tiles.indexOf(gone);
        View neighbour = at + 1 < tiles.size() ? tiles.get(at + 1) : at > 0 ? tiles.get(at - 1) : null;
        picked = null;
        wallpapers.remove(id);
        renderButtons();
        if (neighbour != null) neighbour.requestFocus();
        else focusStart();
        render();
        host.wallpaperChanged();
    }
}
