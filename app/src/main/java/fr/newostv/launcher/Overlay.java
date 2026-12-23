package fr.newostv.launcher;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

/** Un écran posé sur l'accueil. */
abstract class Overlay {
    final View view;

    Overlay(ViewGroup parent, int layout) {
        view = LayoutInflater.from(parent.getContext()).inflate(layout, parent, false);
    }

    /** Place la sélection au bon endroit à l'ouverture. */
    abstract void focusStart();

    /** Les applis ou les images ont changé. */
    void render() {}

    /** @return vrai si l'écran a lui-même traité Retour */
    boolean onBack() {
        return false;
    }

    void onClosed() {}

    /** Vrai si l'accueil est entièrement caché : inutile alors de le dessiner. */
    boolean hidesHome() {
        return true;
    }

    final void onClick(int id, Runnable action) {
        view.findViewById(id).setOnClickListener(v -> action.run());
    }
}
