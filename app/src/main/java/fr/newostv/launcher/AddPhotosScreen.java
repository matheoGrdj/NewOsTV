package fr.newostv.launcher;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.io.IOException;
import java.util.Collections;

/** L'écran du QR code. Le téléphone peut envoyer des photos tant qu'il est affiché, pas après. */
final class AddPhotosScreen extends Overlay {
    interface Host {
        void openWallpapers();
        void wallpaperChanged();
    }

    private final Activity activity;
    private final Host host;
    private final Wallpapers wallpapers;
    private final TextView received;
    private PhotoServer server;
    private int count;

    AddPhotosScreen(Activity activity, ViewGroup parent, Host host, Wallpapers wallpapers) {
        super(parent, R.layout.ajouter_photos);
        this.activity = activity;
        this.host = host;
        this.wallpapers = wallpapers;
        received = view.findViewById(R.id.recues);
        onClick(R.id.b_termine, host::openWallpapers);
        view.setKeepScreenOn(true);

        String url = null;
        try {
            server = new PhotoServer(activity, wallpapers, this::onPhotosChanged);
            url = server.url();
        } catch (IOException e) {
            // Même message que sans réseau : la marche à suivre est la même.
        }
        showAddress(url);
    }

    /** @param url null si la télé n'a pas de réseau */
    void showAddress(String url) {
        TextView address = view.findViewById(R.id.adresse);
        if (url == null) {
            view.findViewById(R.id.qr).setVisibility(View.GONE);
            ((TextView) view.findViewById(R.id.etapes)).setText(R.string.pas_de_reseau);
            address.setVisibility(View.GONE);
            received.setVisibility(View.GONE);
        } else {
            BitmapDrawable qr = new BitmapDrawable(activity.getResources(), qrCode(url));
            qr.setFilterBitmap(false); // des carrés nets, faciles à lire
            ((ImageView) view.findViewById(R.id.qr)).setImageDrawable(qr);
            address.setText(activity.getString(R.string.adresse, url.substring("http://".length())));
        }
    }

    PhotoServer server() {
        return server;
    }

    @Override
    void focusStart() {
        view.findViewById(R.id.b_termine).requestFocus();
    }

    @Override
    boolean onBack() {
        host.openWallpapers();
        return true;
    }

    @Override
    void onClosed() {
        if (server != null) server.stop();
    }

    private void onPhotosChanged(String added) {
        if (added != null) wallpapers.show(added); // on la voit tout de suite en revenant à l'accueil
        activity.runOnUiThread(() -> {
            if (added != null) {
                count++;
                received.setText(activity.getResources().getQuantityString(R.plurals.photos_recues, count, count));
            }
            host.wallpaperChanged();
        });
    }

    static Bitmap qrCode(String text) {
        try {
            BitMatrix m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0,
                    Collections.singletonMap(EncodeHintType.MARGIN, 3));
            Bitmap b = Bitmap.createBitmap(m.getWidth(), m.getHeight(), Bitmap.Config.ARGB_8888);
            for (int y = 0; y < m.getHeight(); y++) {
                for (int x = 0; x < m.getWidth(); x++) b.setPixel(x, y, m.get(x, y) ? 0xFF0A2C36 : 0xFFFFFFFF);
            }
            return b;
        } catch (WriterException e) {
            throw new IllegalStateException(e); // une adresse tient toujours dans un QR code
        }
    }
}
