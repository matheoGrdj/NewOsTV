package fr.newostv.launcher;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Les règles du fond d'écran : dans quel ordre, et quand en changer. */
final class WallpaperCycle {
    enum Period { DAY, HOUR, NEVER }

    private WallpaperCycle() {}

    /** Mes photos et les paysages en alternance ; quand une liste est finie, le reste suit. */
    static List<String> mix(List<String> mine, List<String> landscapes) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < Math.max(mine.size(), landscapes.size()); i++) {
            if (i < mine.size()) out.add(mine.get(i));
            if (i < landscapes.size()) out.add(landscapes.get(i));
        }
        return out;
    }

    /** L'image après l'actuelle ; la première si l'actuelle n'existe plus ; null s'il n'y en a aucune. */
    static String next(List<String> all, String current) {
        return all.isEmpty() ? null : all.get((all.indexOf(current) + 1) % all.size());
    }

    /** Numéro du jour ou de l'heure en cours : quand il change, on change d'image. */
    static long slot(Period period, long millis, ZoneId zone) {
        switch (period) {
            case DAY: return Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toEpochDay();
            case HOUR: return Math.floorDiv(millis, 3_600_000L);
            default: return 0;
        }
    }
}
