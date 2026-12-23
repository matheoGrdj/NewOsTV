package fr.newostv.launcher;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** L'écran d'accueil : horloge, trois boutons, dock. */
public final class HomeActivity extends Activity implements SidePanel.Host, MyAppsScreen.Host {
    private static final String PREFS = "dock";
    private static final String KEY_ORDER = "ordre";

    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private Map<String, AppEntry> installed = Collections.emptyMap();
    private DockOrder order;

    private ViewGroup root;
    private ViewGroup home;
    private LinearLayout dock;
    private View overlay;
    private MyAppsScreen myApps;
    private View focusBeforeOverlay;

    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            reload(intent.getData() == null ? null : intent.getData().getSchemeSpecificPart());
        }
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
    protected void onDestroy() {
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
        if (myApps != null && myApps.onBack()) return;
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
        if (myApps != null) myApps.render();
    }

    private void renderDock() {
        List<AppEntry> apps = dockApps();
        boolean firstTime = dock.getChildCount() == 0;
        while (dock.getChildCount() > apps.size()) dock.removeViewAt(dock.getChildCount() - 1);
        while (dock.getChildCount() < apps.size()) {
            TileView tile = new TileView(this);
            tile.setOnClickListener(v -> Launch.app(this, ((TileView) v).app()));
            tile.setOnLongClickListener(v -> {
                openMyApps(((TileView) v).app().pkg);
                return true;
            });
            dock.addView(tile, TileView.forDock(this));
        }
        for (int i = 0; i < apps.size(); i++) ((TileView) dock.getChildAt(i)).bind(apps.get(i));
        if (firstTime && overlay == null) focusDock(0);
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

    // --- Écrans par-dessus l'accueil ----------------------------------------

    private void openSettings() {
        SidePanel panel = SidePanel.settings(this, root, this);
        show(panel.view);
        panel.focusFirst();
    }

    @Override
    public void openHdmi() {
        SidePanel panel = SidePanel.hdmi(this, root, this);
        show(panel.view);
        panel.focusFirst();
    }

    @Override
    public void openMyApps() {
        openMyApps(null);
    }

    private void openMyApps(String picked) {
        if (order == null) return; // liste des applis pas encore lue
        MyAppsScreen screen = new MyAppsScreen(this, root, this, picked);
        show(screen.view);
        myApps = screen;
        home.setVisibility(View.INVISIBLE);
        screen.focusStart();
    }

    private void show(View next) {
        if (overlay == null) focusBeforeOverlay = home.findFocus();
        View old = overlay;
        overlay = next;
        root.addView(next);
        // L'accueil reste visible derrière, mais la télécommande ne doit plus l'atteindre.
        home.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        if (old != null) root.removeView(old);
    }

    @Override
    public void closeOverlay() {
        if (overlay == null) return;
        View old = overlay;
        overlay = null;
        myApps = null;
        home.setVisibility(View.VISIBLE);
        home.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        if (focusBeforeOverlay == null || !focusBeforeOverlay.isAttachedToWindow() || !focusBeforeOverlay.requestFocus()) {
            focusDock(0);
        }
        root.removeView(old);
    }
}
