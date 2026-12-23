package fr.newostv.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Les fonds d'écran : les paysages livrés avec l'appli et les photos envoyées par téléphone.
 * Une image est désignée par « paysage/nom.jpg » ou « perso/123.jpg ».
 */
final class Wallpapers {
    static final int WIDTH = 1920;
    static final int HEIGHT = 1080;
    private static final String LANDSCAPE = "paysage/";
    private static final String MINE = "perso/";
    private static final long KEEP_FREE = 300L * 1024 * 1024;

    private final Context context;
    private final SharedPreferences prefs;
    private final File folder;

    Wallpapers(Context context) {
        this.context = context.getApplicationContext();
        prefs = context.getSharedPreferences("fond", Context.MODE_PRIVATE);
        folder = new File(context.getFilesDir(), "photos");
        folder.mkdirs();
    }

    // --- Quelles images ------------------------------------------------------

    /** Mes photos, la plus récente d'abord. */
    List<String> mine() {
        String[] names = folder.list((dir, name) -> isPhotoName(name));
        List<String> out = new ArrayList<>();
        if (names == null) return out;
        Arrays.sort(names, Collections.reverseOrder());
        for (String n : names) out.add(MINE + n);
        return out;
    }

    List<String> landscapes() {
        List<String> out = new ArrayList<>();
        Set<String> removed = removed();
        try {
            for (String n : context.getAssets().list("paysages")) {
                if (n.endsWith(".jpg") && !removed.contains(LANDSCAPE + n)) out.add(LANDSCAPE + n);
            }
        } catch (IOException e) {
            // Sans la liste, il reste les photos personnelles et le dessin.
        }
        return out;
    }

    static boolean isPhotoName(String name) {
        return name.matches("[0-9]{1,18}\\.jpg");
    }

    static boolean isMine(String id) {
        return id.startsWith(MINE);
    }

    File fileOf(String photoName) {
        return new File(folder, photoName);
    }

    // --- Ajouter, retirer ----------------------------------------------------

    /** @return l'identifiant de la photo ajoutée, ou null si le fichier n'est pas une image */
    synchronized String add(File received) throws IOException {
        Bitmap raw = Pictures.decode(() -> new FileInputStream(received), WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        if (raw == null) return null;
        Bitmap ready = Pictures.forTv(raw, WIDTH, HEIGHT);
        raw.recycle();
        long stamp = System.currentTimeMillis();
        while (fileOf(stamp + ".jpg").exists()) stamp++;
        File partial = new File(folder, "en-cours.tmp");
        try (FileOutputStream out = new FileOutputStream(partial)) {
            ready.compress(Bitmap.CompressFormat.JPEG, 88, out);
        }
        ready.recycle();
        if (!partial.renameTo(fileOf(stamp + ".jpg"))) throw new IOException("photo non enregistrée");
        return MINE + stamp + ".jpg";
    }

    boolean hasRoom() {
        return folder.getUsableSpace() > KEEP_FREE;
    }

    /** Une photo personnelle est effacée de la télé ; un paysage est seulement mis de côté. */
    void remove(String id) {
        if (isMine(id)) {
            fileOf(id.substring(MINE.length())).delete();
        } else {
            Set<String> removed = removed();
            removed.add(id);
            prefs.edit().putStringSet("retires", removed).apply();
        }
        if (id.equals(prefs.getString("actuel", null))) show(WallpaperCycle.next(all(), id));
    }

    boolean hasRemoved() {
        return !removed().isEmpty();
    }

    void restoreLandscapes() {
        prefs.edit().remove("retires").apply();
    }

    private Set<String> removed() {
        return new HashSet<>(prefs.getStringSet("retires", Collections.emptySet()));
    }

    // --- Laquelle afficher -----------------------------------------------------

    WallpaperCycle.Period period() {
        return WallpaperCycle.Period.valueOf(prefs.getString("rythme", WallpaperCycle.Period.DAY.name()));
    }

    void nextPeriod() {
        WallpaperCycle.Period[] p = WallpaperCycle.Period.values();
        prefs.edit().putString("rythme", p[(period().ordinal() + 1) % p.length].name()).apply();
        prefs.edit().putLong("moment", slot()).apply(); // l'image reste, le compte repart de maintenant
    }

    void show(String id) {
        prefs.edit().putString("actuel", id).putLong("moment", slot()).apply();
    }

    /** L'image du moment, en passant à la suivante si l'heure est venue. Null : aucune image. */
    String current() {
        List<String> all = all();
        String id = prefs.getString("actuel", null);
        boolean due = prefs.getLong("moment", -1) != slot();
        if (id == null || due || !all.contains(id)) {
            id = WallpaperCycle.next(all, id);
            show(id);
        }
        return id;
    }

    private List<String> all() {
        return WallpaperCycle.mix(mine(), landscapes());
    }

    private long slot() {
        return WallpaperCycle.slot(period(), System.currentTimeMillis(), ZoneId.systemDefault());
    }

    // --- Lecture (hors du fil d'affichage) ---------------------------------------

    /** Prête à afficher derrière l'accueil. Sans image, ou si elle est abîmée : le paysage dessiné. */
    Bitmap load(String id, int w, int h) {
        Bitmap raw = id == null ? null : read(id, w, h, Bitmap.Config.ARGB_8888);
        boolean drawing = raw == null;
        if (drawing) raw = BitmapFactory.decodeResource(context.getResources(), R.drawable.paysage);
        Bitmap out = Pictures.cover(raw, w, h, Bitmap.Config.ARGB_8888);
        raw.recycle();
        if (!drawing) Pictures.shade(out);
        return out;
    }

    Bitmap thumbnail(String id, int w, int h) {
        Bitmap raw = read(id, w, h, Bitmap.Config.RGB_565);
        if (raw == null) return null;
        Bitmap out = Pictures.cover(raw, w, h, Bitmap.Config.RGB_565);
        raw.recycle();
        return out;
    }

    private Bitmap read(String id, int w, int h, Bitmap.Config config) {
        Pictures.Source source = isMine(id)
                ? () -> new FileInputStream(fileOf(id.substring(MINE.length())))
                : () -> context.getAssets().open("paysages/" + id.substring(LANDSCAPE.length()));
        try {
            return Pictures.decode(source, w, h, config);
        } catch (IOException e) {
            return null;
        }
    }
}
