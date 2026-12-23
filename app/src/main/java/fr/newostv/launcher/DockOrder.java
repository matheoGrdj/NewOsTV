package fr.newostv.launcher;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * L'ordre des applis du dock, par nom de paquet.
 * Une appli désinstallée (ou en cours de mise à jour) garde sa place : elle est seulement masquée.
 */
final class DockOrder {
    private final List<String> packages = new ArrayList<>();

    DockOrder(Collection<String> initial) {
        for (String p : initial) add(p);
    }

    static DockOrder parse(String saved) {
        List<String> list = new ArrayList<>();
        for (String p : saved.split("\n")) if (!p.isEmpty()) list.add(p);
        return new DockOrder(list);
    }

    String serialize() {
        return String.join("\n", packages);
    }

    List<String> visible(Collection<String> installed) {
        List<String> out = new ArrayList<>();
        for (String p : packages) if (installed.contains(p)) out.add(p);
        return out;
    }

    void add(String pkg) {
        if (!packages.contains(pkg)) packages.add(pkg);
    }

    void remove(String pkg) {
        packages.remove(pkg);
    }

    /** Échange l'appli avec sa voisine visible, à gauche (-1) ou à droite (+1). */
    boolean move(String pkg, int direction, Collection<String> installed) {
        List<String> shown = visible(installed);
        int from = shown.indexOf(pkg);
        int to = from + direction;
        if (from < 0 || to < 0 || to >= shown.size()) return false;
        int a = packages.indexOf(pkg);
        int b = packages.indexOf(shown.get(to));
        packages.set(a, shown.get(to));
        packages.set(b, pkg);
        return true;
    }
}
