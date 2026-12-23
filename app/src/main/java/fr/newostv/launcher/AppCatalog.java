package fr.newostv.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import java.text.Collator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Les applis installées que l'on peut ouvrir. À appeler hors du fil d'affichage. */
final class AppCatalog {
    private final Context context;
    private final PackageManager pm;

    AppCatalog(Context context) {
        this.context = context;
        this.pm = context.getPackageManager();
    }

    /** Triées par nom, sans leurs tuiles. */
    Map<String, AppEntry> load() {
        Map<String, AppEntry> found = new LinkedHashMap<>();
        collect(found, Intent.CATEGORY_LEANBACK_LAUNCHER, true);
        // Applis de téléphone installées à la main : utiles aussi. Celles du système : du bruit.
        collect(found, Intent.CATEGORY_LAUNCHER, false);

        List<AppEntry> sorted = new ArrayList<>(found.values());
        Collator collator = Collator.getInstance();
        sorted.sort((a, b) -> collator.compare(a.label, b.label));
        Map<String, AppEntry> out = new LinkedHashMap<>();
        for (AppEntry e : sorted) out.put(e.pkg, e);
        return out;
    }

    private void collect(Map<String, AppEntry> into, String category, boolean includeSystem) {
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(category);
        for (ResolveInfo info : pm.queryIntentActivities(query, 0)) {
            ActivityInfo activity = info.activityInfo;
            boolean system = (activity.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            if (activity.packageName.equals(context.getPackageName())) continue;
            if (into.containsKey(activity.packageName) || (system && !includeSystem)) continue;
            // YouTube ou Netflix sont livrés avec la télé mais mis à jour depuis : ce sont des applis comme
            // les autres. Le Play Store, lui, peut être en train d'installer quelque chose.
            boolean updated = (activity.applicationInfo.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
            boolean essential = (system && !updated) || activity.packageName.equals("com.android.vending");
            String label = String.valueOf(info.loadLabel(pm)).trim();
            into.put(activity.packageName, new AppEntry(activity.packageName, label,
                    new ComponentName(activity.packageName, activity.name), essential));
        }
    }

    void drawTile(AppEntry e) {
        if (e.tile != null) return;
        Drawable banner = null;
        Drawable icon = null;
        try {
            banner = pm.getActivityBanner(e.component);
            if (banner == null) banner = pm.getApplicationBanner(e.pkg);
            if (banner == null) icon = pm.getActivityIcon(e.component);
        } catch (PackageManager.NameNotFoundException | RuntimeException ex) {
            // Appli désinstallée entre-temps ou image illisible : la tuile portera juste son nom.
        }
        e.tile = TileArt.draw(context, banner, icon, e.label);
    }
}
