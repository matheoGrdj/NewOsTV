package fr.newostv.launcher;

import android.content.ComponentName;
import android.graphics.Bitmap;

final class AppEntry {
    final String pkg;
    final String label;
    final ComponentName component;
    /** Fait partie de la télé (antenne, réglages…) : à ne jamais fermer. */
    final boolean essential;
    /** La tuile déjà dessinée ; null tant qu'elle n'est pas prête. */
    volatile Bitmap tile;

    AppEntry(String pkg, String label, ComponentName component, boolean essential) {
        this.pkg = pkg;
        this.label = label;
        this.component = component;
        this.essential = essential;
    }
}
