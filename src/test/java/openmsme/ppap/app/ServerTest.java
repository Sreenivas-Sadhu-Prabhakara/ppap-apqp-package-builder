package openmsme.ppap.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ServerTest {

    @TempDir
    Path dir;

    private Server server;
    private String base;
    private final HttpClient client = HttpClient.newHttpClient();

    @BeforeEach
    void start() throws IOException {
        Clock clock = Clock.fixed(Instant.parse("2026-12-08T06:00:00Z"), ZoneOffset.UTC);
        server = new Server(Store.open(dir.resolve("data.json")), clock, new InetSocketAddress("127.0.0.1", 0));
        server.start();
        base = "http://127.0.0.1:" + server.address().getPort();
    }

    @AfterEach
    void stop() {
        server.stop();
    }

    private HttpResponse<String> call(String method, String path, String body) throws Exception {
        HttpRequest.Builder r = HttpRequest.newBuilder(URI.create(base + path));
        r.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        return client.send(r.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void servesTheInterface() throws Exception {
        HttpResponse<String> r = call("GET", "/", null);
        assertEquals(200, r.statusCode());
        assertTrue(r.body().contains("<title>PPAP/APQP Package Builder"));
        assertEquals(200, call("GET", "/assets/app.js", null).statusCode());
        assertEquals(404, call("GET", "/../pom.xml", null).statusCode());
        assertEquals(404, call("GET", "/nothing.html", null).statusCode());
    }

    @Test
    void buildsChecksAndSubmitsAPackageEndToEnd() throws Exception {
        HttpResponse<String> created = call("POST", "/api/package",
                "{\"customer\":\"Acme\",\"partNumber\":\"AM-1\",\"changeLevel\":\"C\",\"level\":1}");
        assertEquals(200, created.statusCode(), created.body());
        Map<String, Object> v = Json.parseObject(created.body());
        assertEquals("P1", v.get("id"));
        assertEquals(false, v.get("ready"));

        // Level 1: the AAR is not applicable to this part; everything else needs a record.
        assertEquals(200, call("PUT", "/api/element?id=P1&element=13",
                "{\"notApplicable\":true,\"naReason\":\"not an appearance item\"}").statusCode());
        for (int n = 1; n <= 18; n++) {
            if (n == 13) {
                continue;
            }
            String date = n == 18 ? "2026-12-01" : "2026-11-20";
            HttpResponse<String> r = call("POST", "/api/revision?id=P1&element=" + n,
                    "{\"rev\":\"A\",\"date\":\"" + date + "\",\"changeLevel\":\"C\",\"reference\":\"QA\",\"released\":true}");
            assertEquals(200, r.statusCode(), r.body());
        }
        v = Json.parseObject(call("GET", "/api/package?id=P1", null).body());
        assertEquals(true, v.get("ready"), String.valueOf(v.get("findings")));

        HttpResponse<String> idx = call("GET", "/api/index.html?id=P1", null);
        assertTrue(idx.body().contains("PPAP submission index"));
        HttpResponse<String> csv = call("GET", "/api/index.csv?id=P1", null);
        assertTrue(csv.headers().firstValue("Content-Disposition").orElse("").contains("ppap-index-P1.csv"));

        assertEquals(200, call("POST", "/api/submission?id=P1", "{\"date\":\"2026-12-02\"}").statusCode());
        HttpResponse<String> again = call("POST", "/api/submission?id=P1", "{\"date\":\"2026-12-03\"}");
        assertEquals(409, again.statusCode());
        assertTrue(again.body().contains("awaiting the customer"));
        HttpResponse<String> decided = call("PUT", "/api/disposition?id=P1&n=1",
                "{\"disposition\":\"APPROVED\",\"date\":\"2026-12-06\",\"note\":\"ok\"}");
        assertEquals(200, decided.statusCode(), decided.body());

        Map<String, Object> state = Json.parseObject(call("GET", "/api/state", null).body());
        List<?> pkgs = (List<?>) state.get("packages");
        assertEquals(1, pkgs.size());
        assertTrue(String.valueOf(pkgs.get(0)).contains("Approved"));
        assertEquals("2026-12-08", state.get("today"));
    }

    @Test
    void reportsRuleViolationsAsClientErrors() throws Exception {
        call("POST", "/api/package", "{\"customer\":\"Acme\",\"partNumber\":\"AM-1\",\"changeLevel\":\"C\"}");
        HttpResponse<String> na = call("PUT", "/api/element?id=P1&element=6", "{\"notApplicable\":true,\"naReason\":\"x\"}");
        assertEquals(400, na.statusCode());
        assertTrue(na.body().contains("cannot be marked not applicable"));
        assertEquals(409, call("POST", "/api/submission?id=P1", "{\"date\":\"2026-12-02\"}").statusCode());
        assertEquals(400, call("GET", "/api/package?id=P9", null).statusCode());
        assertEquals(400, call("POST", "/api/revision?id=P1&element=x", "{}").statusCode());
        assertEquals(400, call("POST", "/api/package", "{not json").statusCode());
        assertEquals(404, call("GET", "/api/nothing", null).statusCode());
    }

    @Test
    void refusesCrossOriginWrites() throws Exception {
        HttpRequest r = HttpRequest.newBuilder(URI.create(base + "/api/package"))
                .header("Origin", "https://evil.example")
                .POST(HttpRequest.BodyPublishers.ofString("{\"customer\":\"x\",\"partNumber\":\"y\"}")).build();
        assertEquals(403, client.send(r, HttpResponse.BodyHandlers.ofString()).statusCode());
    }
}
