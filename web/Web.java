import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

/** Sert les fichiers de langue et les cartes au client, sur ce PC uniquement. */
public class Web {
    public static void main(String[] a) throws Exception {
        Path root = Paths.get(a[1]).toRealPath();
        ZipFile maps = new ZipFile(root.resolve("maps.zip").toFile());
        TreeMap<String, String> first = new TreeMap<>();
        for (Enumeration<? extends ZipEntry> e = maps.entries(); e.hasMoreElements(); ) {
            String n = e.nextElement().getName();
            int u = n.indexOf('_');
            if (u > 0) first.merge(n.substring(0, u), n, (x, y) -> x.compareTo(y) <= 0 ? x : y);
        }
        Pattern map = Pattern.compile("/data/maps/(([0-9]+)_[0-9]+X?\\.swf)");
        HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", Integer.parseInt(a[0])), 0);
        s.createContext("/", x -> {
            String p = x.getRequestURI().getPath();
            byte[] b = null;
            Matcher m = map.matcher(p);
            if (m.matches()) {
                ZipEntry z = maps.getEntry(m.group(1));
                if (z == null && first.containsKey(m.group(2))) z = maps.getEntry(first.get(m.group(2)));
                if (z != null) try (InputStream i = maps.getInputStream(z)) { b = i.readAllBytes(); }
            } else if (p.startsWith("/lang/") || p.equals("/crossdomain.xml")) {
                Path f = root.resolve(p.substring(1)).normalize();
                if (f.startsWith(root) && Files.isRegularFile(f)) b = Files.readAllBytes(f);
            }
            System.out.println((b == null ? "404 " : "200 ") + p);
            x.getResponseHeaders().set("Content-Type", p.endsWith(".swf") ? "application/x-shockwave-flash" : p.endsWith(".xml") ? "text/xml" : "text/plain; charset=utf-8");
            if (x.getRequestMethod().equals("HEAD")) x.sendResponseHeaders(b == null ? 404 : 200, -1);
            else if (b == null) x.sendResponseHeaders(404, -1);
            else {
                x.sendResponseHeaders(200, b.length);
                x.getResponseBody().write(b);
                // Lu a chaque ouverture du jeu : le serveur de jeu sait ainsi quels textes ajoutes ce client connait (module pnj).
                if (p.equals("/lang/versions_fr.txt")) try { Files.write(root.resolve("lang/vu_fr.txt"), b); } catch (IOException e) { System.out.println("vu_fr.txt : " + e); }
            }
            x.close();
        });
        s.setExecutor(java.util.concurrent.Executors.newFixedThreadPool(8));
        s.start();
        System.out.println("Fichiers du jeu servis sur http://127.0.0.1:" + a[0] + " (" + first.size() + " cartes)");
    }
}
