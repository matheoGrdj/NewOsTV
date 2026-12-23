package fr.newostv.launcher;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.provider.Settings;
import android.widget.Toast;

/** Tout ce qui ouvre un autre écran que le nôtre. */
final class Launch {
    private Launch() {}

    /** @return faux si l'appli n'a pas pu s'ouvrir */
    static boolean app(Activity from, AppEntry app) {
        Intent intent = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(app.component)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        if (start(from, intent)) return true;
        toast(from, from.getString(R.string.appli_erreur, app.label));
        return false;
    }

    /** Ouvre la page de réglage voulue, sinon le menu complet. */
    static void settings(Activity from, String action) {
        if (start(from, new Intent(action))) return;
        if (action.equals(Settings.ACTION_SETTINGS)) {
            toast(from, from.getString(R.string.reglage_erreur));
        } else if (start(from, new Intent(Settings.ACTION_SETTINGS))) {
            toast(from, from.getString(R.string.reglage_general));
        } else {
            toast(from, from.getString(R.string.reglage_erreur));
        }
    }

    static void hdmi(Activity from, TvInputInfo input) {
        Intent intent = new Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(input.getId()));
        if (!start(from, intent)) toast(from, from.getString(R.string.prise_erreur));
    }

    static void store(Activity from) {
        Intent intent = from.getPackageManager().getLeanbackLaunchIntentForPackage("com.android.vending");
        if (intent == null) intent = from.getPackageManager().getLaunchIntentForPackage("com.android.vending");
        if (intent == null || !start(from, intent)) toast(from, from.getString(R.string.store_erreur));
    }

    private static boolean start(Activity from, Intent intent) {
        try {
            from.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    private static void toast(Activity from, String message) {
        Toast.makeText(from, message, Toast.LENGTH_LONG).show();
    }
}
