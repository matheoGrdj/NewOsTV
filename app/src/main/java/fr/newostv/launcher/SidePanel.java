package fr.newostv.launcher;

import android.app.Activity;
import android.content.Context;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

/** Le panneau de droite : les réglages, ou la liste des prises HDMI. */
final class SidePanel extends Overlay {
    interface Host {
        void closeOverlay();
        void openHdmi();
        void openMyApps();
        void openWallpapers();
    }

    private final Activity activity;
    private final ViewGroup rows;

    private SidePanel(Activity activity, ViewGroup parent, Host host, int title) {
        super(parent, R.layout.panneau);
        this.activity = activity;
        rows = view.findViewById(R.id.lignes);
        ((TextView) view.findViewById(R.id.titre)).setText(title);
        onClick(R.id.b_fermer, host::closeOverlay);
    }

    static SidePanel settings(Activity a, ViewGroup parent, Host host) {
        SidePanel p = new SidePanel(a, parent, host, R.string.reglages);
        p.page(R.drawable.ic_wifi, R.string.wifi, R.string.wifi_d, Settings.ACTION_WIFI_SETTINGS);
        p.page(R.drawable.ic_image, R.string.image, R.string.image_d, Settings.ACTION_DISPLAY_SETTINGS);
        p.page(R.drawable.ic_son, R.string.son, R.string.son_d, Settings.ACTION_SOUND_SETTINGS);
        p.page(R.drawable.ic_bluetooth, R.string.bluetooth, R.string.bluetooth_d, Settings.ACTION_BLUETOOTH_SETTINGS);
        p.row(R.drawable.ic_hdmi, a.getString(R.string.prises_hdmi), a.getString(R.string.prises_hdmi_d), v -> host.openHdmi());
        p.row(R.drawable.ic_applis, a.getString(R.string.mes_applis), a.getString(R.string.mes_applis_d), v -> host.openMyApps());
        p.row(R.drawable.ic_paysage, a.getString(R.string.fond_ecran), a.getString(R.string.fond_ecran_d), v -> host.openWallpapers());
        p.page(R.drawable.ic_tous, R.string.tous_reglages, R.string.tous_reglages_d, Settings.ACTION_SETTINGS);
        return p;
    }

    static SidePanel hdmi(Activity a, ViewGroup parent, Host host) {
        SidePanel p = new SidePanel(a, parent, host, R.string.prises_hdmi);
        TvInputManager tv = (TvInputManager) a.getSystemService(Context.TV_INPUT_SERVICE);
        if (tv != null) {
            for (TvInputInfo input : tv.getTvInputList()) {
                // Un appareil CEC apparaît en double, rattaché à sa prise : on ne garde que la prise.
                if (input.getType() != TvInputInfo.TYPE_HDMI || input.getParentId() != null || input.isHidden(a)) continue;
                CharSequence name = input.loadCustomLabel(a);
                if (name == null || name.length() == 0) name = input.loadLabel(a);
                p.row(R.drawable.ic_hdmi, name, a.getString(state(tv, input)), v -> Launch.hdmi(a, input));
            }
        }
        if (p.rows.getChildCount() == 0) p.message(R.string.aucune_prise);
        return p;
    }

    private static int state(TvInputManager tv, TvInputInfo input) {
        switch (tv.getInputState(input.getId())) {
            case TvInputManager.INPUT_STATE_CONNECTED: return R.string.prise_branchee;
            case TvInputManager.INPUT_STATE_CONNECTED_STANDBY: return R.string.prise_veille;
            default: return R.string.prise_vide;
        }
    }

    @Override
    boolean hidesHome() {
        return false;
    }

    @Override
    void focusStart() {
        View first = rows.getChildAt(0);
        if (!first.requestFocus()) view.findViewById(R.id.b_fermer).requestFocus();
    }

    private void page(int icon, int name, int detail, String action) {
        row(icon, activity.getString(name), activity.getString(detail), v -> Launch.settings(activity, action));
    }

    private void row(int icon, CharSequence name, CharSequence detail, View.OnClickListener onClick) {
        View row = LayoutInflater.from(activity).inflate(R.layout.ligne, rows, false);
        ((ImageView) row.findViewById(R.id.icone)).setImageResource(icon);
        ((TextView) row.findViewById(R.id.nom)).setText(name);
        ((TextView) row.findViewById(R.id.detail)).setText(detail);
        row.setOnClickListener(onClick);
        rows.addView(row);
    }

    private void message(int text) {
        TextView t = new TextView(activity, null, 0, R.style.Texte);
        int pad = activity.getResources().getDimensionPixelSize(R.dimen.tuile_ecart);
        t.setPadding(pad * 3, pad, pad * 3, pad);
        t.setTextSize(17);
        t.setLineSpacing(0, 1.3f);
        t.setText(text);
        rows.addView(t);
    }
}
