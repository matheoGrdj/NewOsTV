package fr.newostv.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;

public class WallpaperTest extends TvTest {

    @Test public void screen_is_reachable_and_a_landscape_can_be_removed_and_restored() throws Exception {
        start();
        shot("accueil_photo");
        Wallpapers w = new Wallpapers(activity);
        int total = w.landscapes().size();
        assertTrue(total >= 8);
        String first = w.current();

        activity.findViewById(R.id.b_fond).requestFocus();
        key(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals("Ajouter mes photos", focused());
        shot("fond_ecran");
        key(KeyEvent.KEYCODE_DPAD_DOWN);
        assertEquals("Un paysage", focused());
        key(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals("Afficher maintenant", focused());
        shot("fond_choix");
        key(KeyEvent.KEYCODE_BACK);
        assertEquals("Un paysage", focused());

        key(KeyEvent.KEYCODE_DPAD_CENTER);
        key(KeyEvent.KEYCODE_DPAD_RIGHT);
        assertEquals("Retirer ce paysage", focused());
        key(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals("Un paysage", focused());
        assertEquals(total - 1, w.landscapes().size());
        assertNotEquals(first, w.current());

        activity.findViewById(R.id.b_remettre).performClick();
        idle();
        assertEquals(total, w.landscapes().size());
        key(KeyEvent.KEYCODE_BACK);
        assertEquals("Fond d’écran", focused());
    }

    @Test public void changing_the_rhythm_keeps_the_picture() {
        start();
        Wallpapers w = new Wallpapers(activity);
        String shown = w.current();
        for (int i = 0; i < 3; i++) {
            w.nextPeriod();
            assertEquals(shown, w.current());
        }
    }

    @Test public void phone_can_send_and_remove_photos_only_while_the_code_is_shown() throws Exception {
        start();
        activity.openAddPhotos();
        idle();
        PhotoServer server = ((AddPhotosScreen) activity.overlay()).server();
        String base = "http://127.0.0.1:" + server.port();
        String mine = base + server.path();
        Wallpapers w = new Wallpapers(activity);

        assertTrue(text(open(mine, "GET", null)).contains("Choisir des photos"));
        assertEquals("[]", text(open(mine + "/photos", "GET", null)));
        assertEquals(201, open(mine + "/photos", "POST", photo("08-falaises-vertes", 1920)).getResponseCode());
        assertEquals(201, open(mine + "/photos", "POST", photo("10-plage-aux-rochers", 640)).getResponseCode());
        idle();
        assertEquals(2, w.mine().size());
        assertEquals("la dernière photo reçue est affichée", w.mine().get(0), w.current());
        shot("ajouter_photos_sans_reseau");
        key(KeyEvent.KEYCODE_BACK);
        shot("fond_mes_photos");
        activity.openAddPhotos();
        idle();
        server = ((AddPhotosScreen) activity.overlay()).server();
        assertNotEquals("le code change à chaque fois", mine, base + server.path());
        base = "http://127.0.0.1:" + server.port();
        mine = base + server.path();

        // Ce qui n'est pas une photo, ou vient sans le code, est refusé.
        assertEquals(415, open(mine + "/photos", "POST", "pas une image".getBytes()).getResponseCode());
        assertEquals(404, open(base + "/photos", "GET", null).getResponseCode());
        assertEquals(404, open(base + "/", "GET", null).getResponseCode());
        assertEquals(404, open(mine + "/photos/..%2Fdock.xml", "GET", null).getResponseCode());
        assertEquals(404, open(mine + "/photos/../../shared_prefs/dock.xml", "GET", null).getResponseCode());
        assertEquals(2, w.mine().size());

        // La photo en hauteur est entière au centre, sur un fond tiré d'elle-même.
        String name = w.mine().get(0).substring("perso/".length());
        Bitmap stored = BitmapFactory.decodeStream(open(mine + "/photos/" + name, "GET", null).getInputStream());
        assertEquals(1920, stored.getWidth());
        assertEquals(1080, stored.getHeight());

        assertEquals(200, open(mine + "/photos/" + name, "DELETE", null).getResponseCode());
        idle();
        assertEquals(1, w.mine().size());

        key(KeyEvent.KEYCODE_BACK);
        assertTrue(activity.overlay() instanceof WallpaperScreen);
        assertEquals(1, ((ViewGroup) activity.findViewById(R.id.grille_photos)).getChildCount());
        try {
            open(mine, "GET", null).getResponseCode();
            throw new AssertionError("le serveur répond encore");
        } catch (ConnectException expected) {
            // Fermé avec l'écran.
        }
    }

    @Test public void the_code_on_screen_leads_to_the_address() throws Exception {
        String url = "http://192.168.1.25:8080/ab2c3d";
        start();
        activity.openAddPhotos();
        ((AddPhotosScreen) activity.overlay()).view.findViewById(R.id.qr).setVisibility(View.VISIBLE);
        activity.findViewById(R.id.adresse).setVisibility(View.VISIBLE);
        activity.findViewById(R.id.recues).setVisibility(View.VISIBLE);
        ((TextView) activity.findViewById(R.id.etapes)).setText(R.string.etapes);
        ((AddPhotosScreen) activity.overlay()).showAddress(url);
        idle();
        shot("ajouter_photos");
        Bitmap small = AddPhotosScreen.qrCode(url);
        Bitmap b = Bitmap.createScaledBitmap(small, small.getWidth() * 8, small.getHeight() * 8, false);
        int[] px = new int[b.getWidth() * b.getHeight()];
        b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
        assertEquals(url, new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(
                new RGBLuminanceSource(b.getWidth(), b.getHeight(), px)))).getText());
    }

    @Test public void without_any_picture_the_drawing_is_shown() {
        start();
        Wallpapers w = new Wallpapers(activity);
        List<String> all = w.landscapes();
        for (String id : all) w.remove(id);
        assertEquals(null, w.current());
        assertFalse(w.load(null, 192, 108).isRecycled());
        activity.wallpaperChanged();
        idle();
        assertTrue(activity.getWindow().getDecorView().getBackground() instanceof BitmapDrawable);
    }

    private static HttpURLConnection open(String url, String method, byte[] body) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection(java.net.Proxy.NO_PROXY);
        c.setRequestMethod(method);
        c.setConnectTimeout(3000);
        c.setReadTimeout(10000);
        if (body != null) {
            c.setDoOutput(true);
            c.setFixedLengthStreamingMode(body.length);
            c.getOutputStream().write(body);
        }
        return c;
    }

    private static String text(HttpURLConnection c) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (InputStream in = c.getInputStream()) {
            for (int b; (b = in.read()) >= 0; ) out.write(b);
        }
        return out.toString("UTF-8");
    }

    /** Une vraie photo, coupée à la largeur voulue : étroite, elle est en hauteur. */
    private byte[] photo(String landscape, int width) throws IOException {
        try (InputStream in = activity.getAssets().open("paysages/" + landscape + ".jpg")) {
            Bitmap b = BitmapFactory.decodeStream(in);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Bitmap.createBitmap(b, b.getWidth() - width, 0, width, b.getHeight()).compress(Bitmap.CompressFormat.JPEG, 90, out);
            return out.toByteArray();
        }
    }
}
