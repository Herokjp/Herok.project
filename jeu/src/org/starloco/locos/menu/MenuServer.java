package org.starloco.locos.menu;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.starloco.locos.kernel.Main;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Menu de confort du proprietaire du serveur : une page web servie uniquement sur 127.0.0.1.
 *
 * Un site ouvert dans le meme navigateur ne doit rien pouvoir declencher : l'en-tete Host est
 * verifie (rebinding DNS), les origines etrangeres sont refusees, et toute l'API exige un jeton
 * tire au demarrage que seule la page servie ici connait. Aucun en-tete CORS n'est envoye.
 */
public final class MenuServer {
    static final int PORT = 8097;
    private static final int MAX_BODY = 4096;
    private static final Set<String> HOSTS = Set.of("127.0.0.1:" + PORT, "localhost:" + PORT);
    private static final Set<String> ORIGINS = Set.of("http://127.0.0.1:" + PORT, "http://localhost:" + PORT);
    private static final Map<String, String[]> FILES = Map.ofEntries(
            Map.entry("/", new String[]{"index.html", "text/html; charset=utf-8"}),
            Map.entry("/menu.css", new String[]{"menu.css", "text/css; charset=utf-8"}),
            Map.entry("/menu.js", new String[]{"menu.js", "text/javascript; charset=utf-8"}),
            Map.entry("/modules.js", new String[]{"modules.js", "text/javascript; charset=utf-8"}),
            Map.entry("/encyclo.js", new String[]{"encyclo.js", "text/javascript; charset=utf-8"}),
            Map.entry("/creation.js", new String[]{"creation.js", "text/javascript; charset=utf-8"}),
            Map.entry("/pnj.css", new String[]{"pnj.css", "text/css; charset=utf-8"}),
            Map.entry("/pnj.js", new String[]{"pnj.js", "text/javascript; charset=utf-8"}),
            Map.entry("/objets.css", new String[]{"objets.css", "text/css; charset=utf-8"}),
            Map.entry("/objets.js", new String[]{"objets.js", "text/javascript; charset=utf-8"}),
            Map.entry("/fusion.css", new String[]{"fusion.css", "text/css; charset=utf-8"}),
            Map.entry("/fusion.js", new String[]{"fusion.js", "text/javascript; charset=utf-8"}));
    private static final Pattern PERSO = Pattern.compile("/img/perso/([0-9]{1,2})-([01])-([0-9a-f]{6}|x)-([0-9a-f]{6}|x)-([0-9a-f]{6}|x)\\.svg");
    private static final Pattern IMAGE = Pattern.compile("/img/(objet|monstre|classe|pnj)/([0-9]{1,9})\\.svg");
    private static final ObjectMapper JSON = new ObjectMapper();

    private final String token;
    private final Map<String, byte[]> contents = new HashMap<>();
    private final MenuActions actions;

    private MenuServer() throws IOException {
        byte[] random = new byte[32];
        new SecureRandom().nextBytes(random);
        this.token = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        for (Map.Entry<String, String[]> file : FILES.entrySet()) {
            try (InputStream in = MenuServer.class.getResourceAsStream("/menu/" + file.getValue()[0])) {
                if (in == null) throw new IOException("ressource absente : " + file.getValue()[0]);
                contents.put(file.getKey(), in.readAllBytes());
            }
        }
        contents.computeIfPresent("/", (path, html) -> new String(html, StandardCharsets.UTF_8)
                .replace("@@JETON@@", token).getBytes(StandardCharsets.UTF_8));
        this.actions = new MenuActions(MenuCatalog.get());
    }

    /** Ne lance jamais d'exception : le jeu doit tourner meme si le menu ne peut pas s'ouvrir. */
    public static void start() {
        try {
            // Une requete jamais terminee ne doit pas garder un fil occupe pour toujours.
            System.setProperty("sun.net.httpserver.maxReqTime", "15");
            HttpServer http = HttpServer.create(new InetSocketAddress(
                    InetAddress.getByAddress("127.0.0.1", new byte[]{127, 0, 0, 1}), PORT), 0);
            try {
                MenuServer server = new MenuServer();
                http.createContext("/", server::handle);
                http.setExecutor(Executors.newFixedThreadPool(6, run -> {
                    Thread thread = new Thread(run, "Menu");
                    thread.setDaemon(true);
                    return thread;
                }));
                http.start();
                Encyclopedie.get();
            } catch (Exception | LinkageError e) {
                http.stop(0);
                throw e;
            }
            Main.logger.info("Menu ouvert sur http://127.0.0.1:" + PORT + "/");
        } catch (java.net.BindException e) {
            Main.logger.error("Le port " + PORT + " est deja utilise : le menu n'est pas disponible, le jeu continue sans lui.");
        } catch (Exception | LinkageError e) {
            Main.logger.error("Le menu n'a pas pu demarrer, le jeu continue sans lui.", e);
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            Headers out = exchange.getResponseHeaders();
            out.set("X-Frame-Options", "DENY");
            out.set("Content-Security-Policy", "default-src 'none'; script-src 'self'; style-src 'self'; "
                    + "connect-src 'self'; img-src 'self' data:; base-uri 'none'; form-action 'none'; frame-ancestors 'none'");
            out.set("X-Content-Type-Options", "nosniff");
            out.set("Referrer-Policy", "no-referrer");
            out.set("Cross-Origin-Resource-Policy", "same-origin");
            out.set("Cross-Origin-Opener-Policy", "same-origin");
            out.set("Cache-Control", "no-store");
            try {
                this.route(exchange);
            } catch (MenuException e) {
                sendJson(exchange, e.status, Map.of("ok", false, "message", e.getMessage()));
            } catch (IOException e) {
                throw e;
            } catch (Exception | StackOverflowError e) {
                Main.logger.error("Menu : erreur sur " + exchange.getRequestURI().getPath(), e);
                sendJson(exchange, 500, Map.of("ok", false, "message",
                        "Le serveur a rencontré une erreur. Vérifie en jeu avant de recommencer."));
            }
        }
    }

    private void route(HttpExchange exchange) throws IOException {
        Headers in = exchange.getRequestHeaders();
        List<String> host = in.get("Host");
        if (host == null || host.size() != 1 || !HOSTS.contains(host.get(0).toLowerCase()))
            throw new MenuException(403, "Adresse refusée. Ouvre http://127.0.0.1:" + PORT + "/");
        List<String> origin = in.get("Origin");
        if (origin != null && (origin.size() != 1 || !ORIGINS.contains(origin.get(0))))
            throw new MenuException(403, "Origine refusée.");

        String method = exchange.getRequestMethod(), path = exchange.getRequestURI().getPath();
        String[] file = FILES.get(path);
        if (file != null) {
            if (!method.equals("GET")) throw new MenuException(405, "Méthode refusée.");
            send(exchange, 200, file[1], contents.get(path));
            return;
        }
        if (path.startsWith("/img/")) {
            image(exchange, method, path);
            return;
        }
        if (!path.startsWith("/api/")) throw new MenuException(404, "Page introuvable.");

        String site = in.getFirst("Sec-Fetch-Site");
        if (site != null && !site.equals("same-origin")) throw new MenuException(403, "Origine refusée.");
        boolean reading = MenuActions.READS.contains(path);
        if (!reading && !MenuActions.ACTIONS.contains(path)) throw new MenuException(404, "Action inconnue.");
        if (!method.equals(reading ? "GET" : "POST")) throw new MenuException(405, "Méthode refusée.");
        String given = in.getFirst("X-Menu-Jeton");
        if (given == null || !MessageDigest.isEqual(given.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8)))
            throw new MenuException(401, "Le serveur a redémarré : recharge cette page.");

        if (reading) {
            sendJson(exchange, 200, actions.read(path, query(exchange.getRequestURI().getRawQuery())));
        } else {
            String type = in.getFirst("Content-Type");
            if (type == null || !type.toLowerCase().startsWith("application/json"))
                throw new MenuException(415, "Format refusé.");
            byte[] body = exchange.getRequestBody().readNBytes(MAX_BODY + 1);
            if (body.length > MAX_BODY) throw new MenuException(413, "Demande trop longue.");
            JsonNode node;
            try {
                node = JSON.readTree(body);
            } catch (JsonProcessingException e) {
                throw new MenuException(400, "Demande illisible.");
            }
            if (node == null || !node.isObject()) throw new MenuException(400, "Demande illisible.");
            Object answer = actions.act(path, node);
            sendJson(exchange, 200, answer instanceof Map ? answer : Map.of("ok", true, "message", answer));
        }
    }

    /** Image du client : /img/objet|monstre|classe/<id>.svg ou /img/perso/<classe>-<sexe>-<3 couleurs>.svg, rien d'autre. */
    private static void image(HttpExchange exchange, String method, String path) throws IOException {
        String site = exchange.getRequestHeaders().getFirst("Sec-Fetch-Site");
        if (site != null && !site.equals("same-origin") && !site.equals("none")) throw new MenuException(403, "Origine refusée.");
        if (!method.equals("GET")) throw new MenuException(405, "Méthode refusée.");
        Matcher demande = IMAGE.matcher(path);
        Matcher perso = PERSO.matcher(path);
        byte[] svg = null;
        if (perso.matches()) {
            int[] couleurs = new int[3];
            for (int i = 0; i < 3; i++) couleurs[i] = perso.group(3 + i).equals("x") ? -1 : Integer.parseInt(perso.group(3 + i), 16);
            svg = ImagesClient.get().perso(Integer.parseInt(perso.group(1)), Integer.parseInt(perso.group(2)), couleurs);
        } else if (demande.matches()) {
            int id = Integer.parseInt(demande.group(2));
            svg = demande.group(1).equals("pnj") ? ImagesClient.get().pnj(id) : demande.group(1).equals("classe") ? ImagesClient.get().classe(id) : ImagesClient.get().svg(demande.group(1).equals("monstre"), id);
        }
        if (svg == null) throw new MenuException(404, "Pas d'image.");
        Headers out = exchange.getResponseHeaders();
        out.set("Cache-Control", "private, max-age=86400");
        out.set("Content-Security-Policy", "default-src 'none'; img-src data:; style-src 'unsafe-inline'; sandbox; frame-ancestors 'none'");
        send(exchange, 200, "image/svg+xml", svg);
    }

    private static Map<String, String> query(String raw) {
        Map<String, String> values = new HashMap<>();
        if (raw == null) return values;
        try {
            for (String part : raw.split("&")) {
                int equals = part.indexOf('=');
                if (equals > 0) values.put(part.substring(0, equals),
                        URLDecoder.decode(part.substring(equals + 1), StandardCharsets.UTF_8));
            }
        } catch (IllegalArgumentException e) {
            throw new MenuException(400, "Demande illisible.");
        }
        return values;
    }

    private static void sendJson(HttpExchange exchange, int status, Object value) throws IOException {
        send(exchange, status, "application/json; charset=utf-8", JSON.writeValueAsBytes(value));
    }

    private static void send(HttpExchange exchange, int status, String type, byte[] content) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(status, content.length == 0 ? -1 : content.length);
        exchange.getResponseBody().write(content);
    }
}
