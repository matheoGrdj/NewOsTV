package fr.newostv.launcher;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Le dock du premier démarrage : YouTube, Disney+, Prime Video, Canal+, Netflix, Spotify, Deezer. */
final class DefaultApps {
    /** Nom affiché, puis nom de paquet connu (null : on se fie au nom affiché). */
    private static final String[][] WANTED = {
            {"youtube", "com.google.android.youtube.tv"},
            {"disney+", "com.disney.disneyplus"},
            {"prime video", "com.amazon.amazonvideo.livingroom"},
            {"canal+", null},
            {"netflix", "com.netflix.ninja"},
            {"spotify", "com.spotify.tv.android"},
            {"deezer", null},
    };

    private DefaultApps() {}

    /** @param labels nom affiché de chaque appli installée, par nom de paquet */
    static List<String> pick(Map<String, String> labels) {
        List<String> out = new ArrayList<>();
        for (String[] want : WANTED) {
            String found = want[1] != null && labels.containsKey(want[1]) ? want[1] : byLabel(labels, want[0]);
            if (found != null && !out.contains(found)) out.add(found);
        }
        return out;
    }

    private static String byLabel(Map<String, String> labels, String name) {
        String wanted = normalize(name);
        String prefix = null;
        for (Map.Entry<String, String> e : labels.entrySet()) {
            String label = normalize(e.getValue());
            if (label.equals(wanted)) return e.getKey();
            if (prefix == null && label.startsWith(wanted)) prefix = e.getKey();
        }
        return prefix;
    }

    /** « CANAL + », « myCANAL » et « Canal+ » désignent la même appli. */
    private static String normalize(String s) {
        String n = s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        return n.startsWith("mycanal") ? n.substring(2) : n;
    }
}
