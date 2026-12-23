package fr.newostv.launcher;

import android.content.Context;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Reçoit les photos du téléphone, par le Wi-Fi de la maison.
 * Il ne tourne que pendant que l'écran du QR code est affiché, et seule l'adresse
 * complète, avec son code tiré au hasard à chaque fois, donne accès aux photos.
 */
final class PhotoServer {
    interface Listener {
        /** Appelé hors du fil d'affichage. {@code added} est null après une suppression. */
        void onPhotosChanged(String added);
    }

    private static final int PORT = 8080;
    private static final long MAX_PHOTO = 25L * 1024 * 1024;
    private static final int MAX_HEADERS = 16 * 1024;
    private static final String LETTERS = "abcdefghjkmnpqrstuvwxyz23456789"; // sans 0/o, 1/l/i

    private final Context context;
    private final Wallpapers wallpapers;
    private final Listener listener;
    private final String code = randomCode();
    private final ExecutorService workers = Executors.newFixedThreadPool(8);
    private final ServerSocket socket;

    PhotoServer(Context context, Wallpapers wallpapers, Listener listener) throws IOException {
        this.context = context;
        this.wallpapers = wallpapers;
        this.listener = listener;
        ServerSocket s;
        try {
            s = new ServerSocket(PORT);
        } catch (IOException busy) {
            s = new ServerSocket(0);
        }
        socket = s;
        new Thread(this::acceptLoop, "photos").start();
    }

    void stop() {
        try {
            socket.close();
        } catch (IOException e) {
            // Déjà fermé.
        }
        workers.shutdownNow();
    }

    String path() {
        return "/" + code;
    }

    int port() {
        return socket.getLocalPort();
    }

    /** L'adresse à ouvrir sur le téléphone, ou null si la télé n'est pas sur un réseau. */
    String url() {
        String ip = localAddress();
        return ip == null ? null : "http://" + ip + ":" + port() + path();
    }

    private static String localAddress() {
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || n.isLoopback() || n.isVirtual()) continue;
                // Le Wi-Fi Direct (p2p) a sa propre adresse, inutile pour le téléphone.
                if (n.getName().startsWith("p2p") || n.getName().startsWith("tun")) continue;
                for (InetAddress a : Collections.list(n.getInetAddresses())) {
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
                }
            }
        } catch (SocketException e) {
            // Pas de réseau.
        }
        return null;
    }

    private static String randomCode() {
        SecureRandom random = new SecureRandom();
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 6; i++) b.append(LETTERS.charAt(random.nextInt(LETTERS.length())));
        return b.toString();
    }

    private void acceptLoop() {
        while (!socket.isClosed()) {
            try {
                Socket client = socket.accept();
                workers.execute(() -> serve(client));
            } catch (IOException | java.util.concurrent.RejectedExecutionException e) {
                return; // arrêt demandé
            }
        }
    }

    private void serve(Socket client) {
        try (Socket s = client) {
            s.setSoTimeout(20_000);
            InputStream in = new BufferedInputStream(s.getInputStream());
            OutputStream out = s.getOutputStream();
            String head = readHead(in);
            if (head == null) return;
            String[] lines = head.split("\r\n");
            String[] request = lines[0].split(" ");
            if (request.length < 2) {
                reply(out, 400, "text/plain", "Demande illisible");
                return;
            }
            route(request[0], request[1], length(lines), in, out);
            out.flush();
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            // Connexion coupée ou photo impossible à traiter : le téléphone le signale et
            // peut recommencer. L'écran d'accueil, lui, ne doit jamais s'arrêter pour ça.
        }
    }

    private void route(String method, String path, long length, InputStream in, OutputStream out) throws IOException {
        String base = path();
        if (path.equals(base) && method.equals("GET")) {
            try (InputStream page = context.getAssets().open("telephone.html")) {
                reply(out, 200, "text/html; charset=utf-8", readAll(page));
            }
        } else if (path.equals(base + "/photos") && method.equals("GET")) {
            reply(out, 200, "application/json", json(wallpapers.mine()));
        } else if (path.equals(base + "/photos") && method.equals("POST")) {
            receive(length, in, out);
        } else if (path.startsWith(base + "/photos/") && Wallpapers.isPhotoName(path.substring(base.length() + 8))) {
            photo(method, path.substring(base.length() + 8), out);
        } else {
            reply(out, 404, "text/plain; charset=utf-8", "Cette adresse n'est plus valable. Scanne de nouveau le QR code de la télé.");
        }
    }

    private void receive(long length, InputStream in, OutputStream out) throws IOException {
        if (length <= 0 || length > MAX_PHOTO) {
            reply(out, 413, "text/plain; charset=utf-8", "Photo trop lourde");
            return;
        }
        if (!wallpapers.hasRoom()) {
            // On lit l'envoi jusqu'au bout, sinon le téléphone ne reçoit pas la réponse.
            for (long left = length; left > 0 && in.read() >= 0; ) left -= 1 + in.skip(left - 1);
            reply(out, 507, "text/plain; charset=utf-8", "La télé n'a plus assez de place");
            return;
        }
        File temp = File.createTempFile("recu", null, context.getCacheDir());
        try {
            try (FileOutputStream file = new FileOutputStream(temp)) {
                byte[] buffer = new byte[64 * 1024];
                long left = length;
                while (left > 0) {
                    int n = in.read(buffer, 0, (int) Math.min(buffer.length, left));
                    if (n < 0) throw new IOException("envoi interrompu");
                    file.write(buffer, 0, n);
                    left -= n;
                }
            }
            String id = wallpapers.add(temp);
            if (id == null) {
                reply(out, 415, "text/plain; charset=utf-8", "Ce fichier n'est pas une photo lisible");
                return;
            }
            reply(out, 201, "text/plain", "ok");
            listener.onPhotosChanged(id);
        } finally {
            temp.delete();
        }
    }

    private void photo(String method, String name, OutputStream out) throws IOException {
        File file = wallpapers.fileOf(name);
        if (!file.exists()) {
            reply(out, 404, "text/plain; charset=utf-8", "Photo déjà retirée");
        } else if (method.equals("GET")) {
            try (InputStream in = new FileInputStream(file)) {
                reply(out, 200, "image/jpeg", readAll(in));
            }
        } else if (method.equals("DELETE")) {
            wallpapers.remove("perso/" + name);
            reply(out, 200, "text/plain", "ok");
            listener.onPhotosChanged(null);
        } else {
            reply(out, 405, "text/plain", "Non");
        }
    }

    // --- Le strict nécessaire de HTTP --------------------------------------------

    private static String readHead(InputStream in) throws IOException {
        ByteArrayOutputStream head = new ByteArrayOutputStream();
        int matched = 0;
        while (matched < 4) {
            int b = in.read();
            if (b < 0 || head.size() > MAX_HEADERS) return null;
            head.write(b);
            matched = b == "\r\n\r\n".charAt(matched) ? matched + 1 : (b == '\r' ? 1 : 0);
        }
        return new String(head.toByteArray(), StandardCharsets.ISO_8859_1);
    }

    private static long length(String[] lines) {
        for (String line : lines) {
            if (line.regionMatches(true, 0, "Content-Length:", 0, 15)) {
                try {
                    return Long.parseLong(line.substring(15).trim());
                } catch (NumberFormatException e) {
                    return -1;
                }
            }
        }
        return -1;
    }

    private static String json(List<String> ids) {
        StringBuilder b = new StringBuilder("[");
        for (String id : ids) {
            if (b.length() > 1) b.append(',');
            b.append('"').append(id.substring(id.indexOf('/') + 1)).append('"'); // des chiffres et .jpg
        }
        return b.append(']').toString();
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[16 * 1024];
        for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
        return out.toByteArray();
    }

    private static void reply(OutputStream out, int status, String type, String body) throws IOException {
        reply(out, status, type, body.getBytes(StandardCharsets.UTF_8));
    }

    private static void reply(OutputStream out, int status, String type, byte[] body) throws IOException {
        String head = "HTTP/1.1 " + status + " -\r\nContent-Type: " + type + "\r\nContent-Length: " + body.length
                + "\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nConnection: close\r\n\r\n";
        out.write(head.getBytes(StandardCharsets.ISO_8859_1));
        out.write(body);
        out.flush();
    }
}
