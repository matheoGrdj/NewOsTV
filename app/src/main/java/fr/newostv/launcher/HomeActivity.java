package fr.newostv.launcher;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** L'écran d'accueil : fond d'écran, horloge, boutons, dock. */
public final class HomeActivity extends Activity
        implements SidePanel.Host, MyAppsScreen.Host, WallpaperScreen.Host, AddPhotosScreen.Host {
    private static final String PREFS = "dock";
    private static final String KEY_ORDER = "ordre";

    /** Quand faire le ménage après le retour à l'accueil ; la 2e fois rattrape ce qui démarre avec la télé. */
    private static final long[] CLEANUP_AFTER_MS = {20_000, 120_000};

    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private Map<String, AppEntry> installed = Collections.emptyMap();
    private DockOrder order;
    private String lastOpened;
    private Wallpapers wallpapers;
    private String shownWallpaper = "";

    private ViewGroup root;
    private ViewGroup home;
    private LinearLayout dock;
    private Overlay overlay;
    private View focusBeforeOverlay;

    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            reload(intent.getData() == null ? null : intent.getData().getSchemeSpecificPart());
        }
    };

    /** Chaque minute, tant que l'accueil est visible : est-il temps de changer d'image ? */
    private final BroadcastReceiver clock = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            wallpaperChanged();
        }
    };

    /** Garde la dernière appli ouverte, pour y revenir vite. */
    private final Runnable cleanup = () -> {
        List<String> targets = Cleanup.targets(installed.values(), lastOpened);
        loader.execute(() -> Cleanup.run(this, targets));
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.accueil);
        root = findViewById(R.id.racine);
        home = findViewById(R.id.accueil);
        dock = findViewById(R.id.dock);
        findViewById(R.id.b_applis).setOnClickListener(v -> openMyApps());
        findViewById(R.id.b_hdmi).setOnClickListener(v -> openHdmi());
        findViewById(R.id.b_reglages).setOnClickListener(v -> openSettings());
        findViewById(R.id.b_fond).setOnClickListener(v -> openWallpapers());
        wallpapers = new Wallpapers(this);

        String saved = prefs().getString(KEY_ORDER, null);
        if (saved != null) order = DockOrder.parse(saved);

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addDataScheme("package");
        registerReceiver(packages, filter);
        reload(null);
    }

    @Override
    protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter(Intent.ACTION_TIME_TICK);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(clock, filter);
        wallpaperChanged();
        for (long delay : CLEANUP_AFTER_MS) root.postDelayed(cleanup, delay);
    }

    @Override
    protected void onStop() {
        unregisterReceiver(clock);
        root.removeCallbacks(cleanup);
        // La télé s'éteint ou une appli s'ouvre : on n'accepte plus de photos.
        if (overlay instanceof AddPhotosScreen) openWallpapers();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (overlay != null) overlay.onClosed();
        unregisterReceiver(packages);
        loader.shutdownNow();
        super.onDestroy();
    }

    /** Le bouton Accueil, alors qu'on y est déjà : retour à la première appli. */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        boolean wasHere = hasWindowFocus();
        closeOverlay();
        if (wasHere) focusDock(0);
    }

    /** Un écran d'accueil ne se quitte pas avec Retour. */
    @Override
    public void onBackPressed() {
        if (overlay == null || overlay.onBack()) return;
        closeOverlay();
    }

    // --- Applis installées -------------------------------------------------

    /** @param changed l'appli installée, mise à jour ou retirée ; les autres gardent leur tuile */
    private void reload(String changed) {
        loader.execute(() -> {
            AppCatalog catalog = new AppCatalog(this);
            Map<String, AppEntry> found = catalog.load();
            runOnUiThread(() -> {
                for (AppEntry e : found.values()) {
                    AppEntry before = installed.get(e.pkg);
                    if (before != null && !e.pkg.equals(changed)) e.tile = before.tile;
                }
                onCatalog(catalog, found);
            });
        });
    }

    private void onCatalog(AppCatalog catalog, Map<String, AppEntry> found) {
        if (isDestroyed()) return;
        if (order == null) {
            Map<String, String> labels = new LinkedHashMap<>();
            for (AppEntry e : found.values()) labels.put(e.pkg, e.label);
            List<String> first = DefaultApps.pick(labels);
            order = new DockOrder(first);
            if (!first.isEmpty()) save();
        }
        installed = found;
        renderAll();
        // Les tuiles du dock d'abord, le reste ensuite.
        List<AppEntry> visible = dockApps();
        List<AppEntry> rest = otherApps();
        loader.execute(() -> {
            drawTiles(catalog, visible);
            drawTiles(catalog, rest);
        });
    }

    private void drawTiles(AppCatalog catalog, List<AppEntry> apps) {
        for (AppEntry e : apps) {
            if (Thread.currentThread().isInterrupted()) return;
            catalog.drawTile(e);
        }
        runOnUiThread(() -> {
            if (!isDestroyed()) renderAll();
        });
    }

    // --- Dock --------------------------------------------------------------

    private void renderAll() {
        renderDock();
        if (overlay != null) overlay.render();
    }

    private void renderDock() {
        List<AppEntry> apps = dockApps();
        boolean firstTime = dock.getChildCount() == 0;
        while (dock.getChildCount() > apps.size()) dock.removeViewAt(dock.getChildCount() - 1);
        while (dock.getChildCount() < apps.size()) {
            TileView tile = new TileView(this);
            tile.setOnClickListener(v -> open(((TileView) v).app()));
            tile.setOnLongClickListener(v -> {
                openMyApps(((TileView) v).app().pkg);
                return true;
            });
            dock.addView(tile, TileView.forDock(this));
        }
        for (int i = 0; i < apps.size(); i++) ((TileView) dock.getChildAt(i)).bind(apps.get(i));
        if (firstTime && overlay == null) focusDock(0);
    }

    private void open(AppEntry app) {
        if (!Launch.app(this, app)) return;
        lastOpened = app.pkg;
        cleanup.run();
    }

    private void focusDock(int index) {
        View target = index < dock.getChildCount() ? dock.getChildAt(index) : findViewById(R.id.b_applis);
        target.requestFocus();
    }

    private SharedPreferences prefs() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    private void save() {
        prefs().edit().putString(KEY_ORDER, order.serialize()).apply();
    }

    @Override
    public List<AppEntry> dockApps() {
        List<AppEntry> out = new ArrayList<>();
        if (order != null) for (String pkg : order.visible(installed.keySet())) out.add(installed.get(pkg));
        return out;
    }

    @Override
    public List<AppEntry> otherApps() {
        List<AppEntry> out = new ArrayList<>(installed.values());
        out.removeAll(dockApps());
        return out;
    }

    @Override
    public boolean move(String pkg, int direction) {
        boolean moved = order.move(pkg, direction, installed.keySet());
        if (moved) changed();
        return moved;
    }

    @Override
    public void add(String pkg) {
        order.add(pkg);
        changed();
    }

    @Override
    public void remove(String pkg) {
        order.remove(pkg);
        changed();
    }

    private void changed() {
        save();
        renderDock();
    }

    // --- Fond d'écran --------------------------------------------------------

    /** Affiche l'image du moment, si ce n'est pas déjà celle qu'on voit. */
    @Override
    public void wallpaperChanged() {
        String id = wallpapers.current();
        if (isDestroyed() || Objects.equals(id, shownWallpaper)) return;
        shownWallpaper = id;
        if (overlay instanceof WallpaperScreen) overlay.render();
        int w = getResources().getDisplayMetrics().widthPixels;
        int h = getResources().getDisplayMetrics().heightPixels;
        loader.execute(() -> {
            Bitmap picture = wallpapers.load(id, w, h);
            runOnUiThread(() -> {
                if (!isDestroyed() && Objects.equals(id, shownWallpaper)) {
                    getWindow().setBackgroundDrawable(new BitmapDrawable(getResources(), picture));
                }
            });
        });
    }

    // --- Écrans par-dessus l'accueil ----------------------------------------

    private void openSettings() {
        show(SidePanel.settings(this, root, this));
    }

    @Override
    public void openHdmi() {
        show(SidePanel.hdmi(this, root, this));
    }

    @Override
    public void openMyApps() {
        openMyApps(null);
    }

    private void openMyApps(String picked) {
        if (order == null) return; // liste des applis pas encore lue
        show(new MyAppsScreen(this, root, this, picked));
    }

    @Override
    public void openWallpapers() {
        show(new WallpaperScreen(this, root, this, wallpapers, loader));
    }

    @Override
    public void openAddPhotos() {
        show(new AddPhotosScreen(this, root, this, wallpapers));
    }

    private void show(Overlay next) {
        if (overlay == null) focusBeforeOverlay = home.findFocus();
        Overlay old = overlay;
        overlay = next;
        root.addView(next.view);
        // L'accueil reste parfois visible derrière, mais la télécommande ne doit plus l'atteindre.
        home.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        next.focusStart();
        home.setVisibility(next.hidesHome() ? View.INVISIBLE : View.VISIBLE);
        if (old != null) discard(old);
    }

    @Override
    public void closeOverlay() {
        if (overlay == null) return;
        Overlay old = overlay;
        overlay = null;
        home.setVisibility(View.VISIBLE);
        home.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        if (focusBeforeOverlay == null || !focusBeforeOverlay.isAttachedToWindow() || !focusBeforeOverlay.requestFocus()) {
            focusDock(0);
        }
        discard(old);
    }

    private void discard(Overlay old) {
        root.removeView(old.view);
        old.onClosed();
    }

    Overlay overlay() {
        return overlay;
    }
}
