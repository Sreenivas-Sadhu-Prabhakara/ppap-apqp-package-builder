package openmsme.ppap.app;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import openmsme.ppap.domain.Book;
import openmsme.ppap.domain.Element;
import openmsme.ppap.domain.Finding;
import openmsme.ppap.domain.IndexRenderer;
import openmsme.ppap.domain.PackageIndex;
import openmsme.ppap.domain.PpapPackage;
import openmsme.ppap.domain.Requirement;
import openmsme.ppap.domain.Revision;
import openmsme.ppap.domain.Submission;
import openmsme.ppap.domain.SubmissionLevel;
import openmsme.ppap.domain.SubmissionReason;

/**
 * The local web interface and its JSON API, on the JDK's built-in HTTP server.
 * Same-origin only: the interface is served from the jar's resources and talks
 * to /api on the same loopback address. No outbound request of any kind.
 */
final class Server {

    private static final int MAX_BODY = 1 << 20;

    private final Store store;
    private final Clock clock;
    private final HttpServer http;

    Server(Store store, Clock clock, InetSocketAddress addr) throws IOException {
        this.store = store;
        this.clock = clock;
        this.http = HttpServer.create(addr, 0);
        http.createContext("/api/", this::api);
        http.createContext("/", this::asset);
    }

    void start() {
        http.start();
    }

    void stop() {
        http.stop(0);
    }

    InetSocketAddress address() {
        return http.getAddress();
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    // ---------- static files ----------

    private static final Map<String, String> TYPES = Map.of(
            "html", "text/html; charset=utf-8", "css", "text/css; charset=utf-8",
            "js", "text/javascript; charset=utf-8", "svg", "image/svg+xml");

    private void asset(HttpExchange ex) throws IOException {
        try (ex) {
            if (!"GET".equals(ex.getRequestMethod()) && !"HEAD".equals(ex.getRequestMethod())) {
                send(ex, 405, "text/plain; charset=utf-8", "method not allowed");
                return;
            }
            String p = ex.getRequestURI().getPath();
            if (p.equals("/")) {
                p = "/index.html";
            }
            // Only plain names under web/ are served; nothing with .. or a backslash.
            if (p.contains("..") || p.contains("\\") || !p.matches("/[A-Za-z0-9_./-]+")) {
                send(ex, 404, "text/plain; charset=utf-8", "not found");
                return;
            }
            String ext = p.substring(p.lastIndexOf('.') + 1);
            String type = TYPES.get(ext);
            try (InputStream in = Server.class.getResourceAsStream("/web" + p)) {
                if (in == null || type == null) {
                    send(ex, 404, "text/plain; charset=utf-8", "not found");
                    return;
                }
                send(ex, 200, type, in.readAllBytes());
            }
        }
    }

    // ---------- API ----------

    private void api(HttpExchange ex) throws IOException {
        try (ex) {
            String method = ex.getRequestMethod();
            String path = ex.getRequestURI().getPath();
            Map<String, String> q = query(ex.getRequestURI().getRawQuery());
            try {
                if (!"GET".equals(method) && !sameOrigin(ex)) {
                    sendError(ex, 403, "cross-origin request refused");
                    return;
                }
                route(ex, method, path, q);
            } catch (IllegalArgumentException e) {
                sendError(ex, 400, e.getMessage());
            } catch (IllegalStateException e) {
                sendError(ex, 409, e.getMessage());
            }
        }
    }

    private void route(HttpExchange ex, String method, String path, Map<String, String> q) throws IOException {
        String key = method + " " + path;
        switch (key) {
            case "GET /api/state" -> sendJson(ex, 200, state());
            case "GET /api/package" -> sendJson(ex, 200, view(q.get("id")));
            case "POST /api/package" -> {
                Map<String, Object> b = body(ex);
                String id = store.write(book -> book.create(Codec.str(b, "customer"), Codec.str(b, "partNumber"),
                        Codec.str(b, "partName"), Codec.str(b, "drawingNumber"), Codec.str(b, "changeLevel"),
                        SubmissionLevel.of(Codec.integer(b, "level", 3)), SubmissionReason.parse(Codec.str(b, "reason")),
                        Codec.str(b, "notes")).id());
                sendJson(ex, 200, view(id));
            }
            case "PUT /api/package" -> {
                Map<String, Object> b = body(ex);
                String id = q.get("id");
                store.update(book -> book.updateHeader(id, Codec.str(b, "customer"), Codec.str(b, "partNumber"),
                        Codec.str(b, "partName"), Codec.str(b, "drawingNumber"), Codec.str(b, "changeLevel"),
                        SubmissionLevel.of(Codec.integer(b, "level", 3)), SubmissionReason.parse(Codec.str(b, "reason")),
                        Codec.str(b, "notes")));
                sendJson(ex, 200, view(id));
            }
            case "DELETE /api/package" -> {
                String id = q.get("id");
                store.update(book -> book.delete(id));
                sendJson(ex, 200, Map.of("deleted", id));
            }
            case "POST /api/revision" -> {
                Map<String, Object> b = body(ex);
                Revision r = Codec.revision(b);
                store.update(book -> book.addRevision(q.get("id"), element(q), r));
                sendJson(ex, 200, view(q.get("id")));
            }
            case "POST /api/release" -> {
                store.update(book -> book.release(q.get("id"), element(q), q.getOrDefault("rev", "")));
                sendJson(ex, 200, view(q.get("id")));
            }
            case "DELETE /api/revision" -> {
                store.update(book -> book.discardDraft(q.get("id"), element(q), q.getOrDefault("rev", "")));
                sendJson(ex, 200, view(q.get("id")));
            }
            case "PUT /api/element" -> {
                Map<String, Object> b = body(ex);
                store.update(book -> book.setElement(q.get("id"), element(q), Codec.bool(b, "notApplicable"),
                        Codec.str(b, "naReason"), Requirement.parse(Codec.str(b, "override"))));
                sendJson(ex, 200, view(q.get("id")));
            }
            case "POST /api/submission" -> {
                Map<String, Object> b = body(ex);
                LocalDate on = Codec.date(b, "date");
                store.update(book -> book.recordSubmission(q.get("id"), on, today()));
                sendJson(ex, 200, view(q.get("id")));
            }
            case "PUT /api/disposition" -> {
                Map<String, Object> b = body(ex);
                int n = Codec.integer(new HashMap<>(q), "n", 0);
                store.update(book -> book.decide(q.get("id"), n, Submission.Disposition.parse(Codec.str(b, "disposition")),
                        Codec.date(b, "date"), Codec.str(b, "note")));
                sendJson(ex, 200, view(q.get("id")));
            }
            case "GET /api/index.html" -> {
                String html = store.read(book -> IndexRenderer.html(PackageIndex.compile(book.get(q.get("id")), today())));
                send(ex, 200, "text/html; charset=utf-8", html);
            }
            case "GET /api/index.csv" -> {
                String id = q.get("id");
                String csv = store.read(book -> IndexRenderer.csv(PackageIndex.compile(book.get(id), today())));
                ex.getResponseHeaders().set("Content-Disposition",
                        "attachment; filename=\"ppap-index-" + id.replaceAll("[^A-Za-z0-9]", "") + ".csv\"");
                send(ex, 200, "text/csv; charset=utf-8", csv);
            }
            default -> sendError(ex, 404, "no such endpoint: " + key);
        }
    }

    private Map<String, Object> state() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("today", today().toString());
        m.put("dataFile", store.path().toString());
        List<Object> elements = new ArrayList<>();
        for (Element e : Element.values()) {
            Map<String, Object> em = new LinkedHashMap<>();
            em.put("number", e.number());
            em.put("title", e.title());
            em.put("conditional", e.conditional());
            em.put("condition", e.condition());
            List<Object> byLevel = new ArrayList<>();
            for (SubmissionLevel l : SubmissionLevel.values()) {
                byLevel.add(e.defaultFor(l).code());
            }
            em.put("byLevel", byLevel);
            elements.add(em);
        }
        m.put("elements", elements);
        List<Object> levels = new ArrayList<>();
        for (SubmissionLevel l : SubmissionLevel.values()) {
            levels.add(Map.of("number", l.number(), "description", l.description()));
        }
        m.put("levels", levels);
        List<Object> reasons = new ArrayList<>();
        for (SubmissionReason r : SubmissionReason.values()) {
            reasons.add(Map.of("code", r.name(), "label", r.label()));
        }
        m.put("reasons", reasons);
        m.put("packages", store.read(book -> {
            List<Object> list = new ArrayList<>();
            for (PpapPackage p : book.packages()) {
                PackageIndex idx = PackageIndex.compile(p, today());
                Map<String, Object> pm = Codec.header(p);
                pm.put("ready", idx.ready());
                pm.put("blockers", idx.count(Finding.Severity.BLOCKER));
                Submission last = p.lastSubmission();
                pm.put("lastSubmission", last == null ? "" : "#" + last.number() + " " + last.date() + " "
                        + last.disposition().label());
                list.add(pm);
            }
            return list;
        }));
        return m;
    }

    private Map<String, Object> view(String id) {
        return store.read((Book book) -> Codec.view(PackageIndex.compile(book.get(id), today())));
    }

    private static Element element(Map<String, String> q) {
        String raw = q.getOrDefault("element", "");
        try {
            return Element.of(Integer.parseInt(raw.trim()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("element must be a number from 1 to 18");
        }
    }

    // A page on another site could otherwise POST to this loopback port from the owner's browser.
    private static boolean sameOrigin(HttpExchange ex) {
        String origin = ex.getRequestHeaders().getFirst("Origin");
        String host = ex.getRequestHeaders().getFirst("Host");
        if (origin == null) {
            return true;
        }
        return host != null && (origin.equals("http://" + host) || origin.equals("https://" + host));
    }

    private static Map<String, Object> body(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > MAX_BODY) {
                    throw new IllegalArgumentException("request body too large");
                }
            }
            String s = out.toString(StandardCharsets.UTF_8);
            return s.isBlank() ? new HashMap<>() : Json.parseObject(s);
        }
    }

    static Map<String, String> query(String raw) {
        Map<String, String> q = new HashMap<>();
        if (raw == null || raw.isEmpty()) {
            return q;
        }
        for (String part : raw.split("&")) {
            int eq = part.indexOf('=');
            String k = eq < 0 ? part : part.substring(0, eq);
            String v = eq < 0 ? "" : part.substring(eq + 1);
            q.put(URLDecoder.decode(k, StandardCharsets.UTF_8), URLDecoder.decode(v, StandardCharsets.UTF_8));
        }
        return q;
    }

    private static void sendJson(HttpExchange ex, int status, Object body) throws IOException {
        send(ex, status, "application/json; charset=utf-8", Json.write(body));
    }

    private static void sendError(HttpExchange ex, int status, String message) throws IOException {
        sendJson(ex, status, Map.of("error", message == null ? "error" : message));
    }

    private static void send(HttpExchange ex, int status, String type, String body) throws IOException {
        send(ex, status, type, body.getBytes(StandardCharsets.UTF_8));
    }

    private static void send(HttpExchange ex, int status, String type, byte[] body) throws IOException {
        var h = ex.getResponseHeaders();
        h.set("Content-Type", type);
        h.set("X-Content-Type-Options", "nosniff");
        h.set("Referrer-Policy", "no-referrer");
        h.set("Cache-Control", "no-store");
        h.set("X-Frame-Options", "DENY");
        boolean head = "HEAD".equals(ex.getRequestMethod());
        ex.sendResponseHeaders(status, head ? -1 : body.length);
        if (!head) {
            try (OutputStream out = ex.getResponseBody()) {
                out.write(body);
            }
        }
    }
}
