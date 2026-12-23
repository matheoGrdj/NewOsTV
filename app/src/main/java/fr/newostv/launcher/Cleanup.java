package fr.newostv.launcher;

import android.app.ActivityManager;
import android.content.Context;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Ferme les applis restées ouvertes en arrière-plan : la télé n'a pas assez de mémoire pour
 * plusieurs, et passe sinon son temps à la vider et la remplir. Rien n'est effacé, et Android
 * épargne de lui-même ce qui est à l'écran ou joue de la musique.
 */
final class Cleanup {
    private Cleanup() {}

    /** @param keep l'appli à laisser ouverte, ou null */
    static List<String> targets(Collection<AppEntry> apps, String keep) {
        List<String> out = new ArrayList<>();
        for (AppEntry e : apps) if (!e.essential && !e.pkg.equals(keep)) out.add(e.pkg);
        return out;
    }

    /** À appeler hors du fil d'affichage. */
    static void run(Context context, List<String> packages) {
        ActivityManager manager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        for (String pkg : packages) manager.killBackgroundProcesses(pkg);
    }
}
