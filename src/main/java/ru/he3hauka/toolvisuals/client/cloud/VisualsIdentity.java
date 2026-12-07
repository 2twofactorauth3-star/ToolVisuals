package ru.he3hauka.toolvisuals.client.cloud;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.HashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

final class VisualsIdentity {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final KeyPair key;
    private final JsonObject jwtHeader;
    private final String thumbprint;
    private final String runId = AnonymousActivity.runId();
    private volatile String nonce;
    private String sessionId;
    private String gameToken;
    private String grantToken;
    private String refreshToken;
    private volatile HttpServer callbackServer;

    VisualsIdentity() throws Exception {
        var generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        key = generator.generateKeyPair();
        var point = ((ECPublicKey) key.getPublic()).getW();
        var jwk = new JsonObject();
        jwk.addProperty("crv", "P-256");
        jwk.addProperty("kty", "EC");
        jwk.addProperty("x", coordinate(point.getAffineX()));
        jwk.addProperty("y", coordinate(point.getAffineY()));
        thumbprint = digest(jwk.toString());
        jwtHeader = new JsonObject();
        jwtHeader.addProperty("typ", "dpop+jwt");
        jwtHeader.addProperty("alg", "ES256");
        jwtHeader.add("jwk", jwk);
    }

    void authorize(Consumer<URI> browser, String version, String minecraft) throws Exception {
        var callback = new CompletableFuture<String>();
        String state = random(), verifier = random();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 4);
        callbackServer = server;
        String redirect = "http://127.0.0.1:" + server.getAddress().getPort() + "/visuals/callback";
        try {
            server.createContext("/visuals/callback", exchange -> finish(exchange, state, callback));
            server.start();
            browser.accept(URI.create(VisualsHttp.BASE + "/auth/authorize?client_id=toolvisuals&redirect_uri="
                    + URLEncoder.encode(redirect, StandardCharsets.UTF_8) + "&state=" + state
                    + "&code_challenge=" + digest(verifier) + "&code_challenge_method=S256&dpop_jkt=" + thumbprint));
            String code = callback.get(5, TimeUnit.MINUTES);
            var exchange = new JsonObject();
            exchange.addProperty("client_id", "toolvisuals");
            exchange.addProperty("redirect_uri", redirect);
            exchange.addProperty("code", code);
            exchange.addProperty("code_verifier", verifier);
            var tokens = json("POST", "/auth/exchange", exchange, null, null);
            grantToken = tokens.get("access_token").getAsString();
            refreshToken = tokens.get("refresh_token").getAsString();
        } finally {
            server.stop(0);
            callbackServer = null;
        }

        var body = new JsonObject();
        body.addProperty("runId", runId);
        body.addProperty("version", version);
        body.addProperty("minecraft", minecraft);
        JsonObject session;
        try { session = json("POST", "/sessions", body, grantToken, null); }
        catch (IOException uncertain) {
            var recover = new JsonObject();
            recover.addProperty("runId", runId);
            session = json("POST", "/sessions/recover", recover, null, null);
        }
        sessionId = session.get("sessionId").getAsString();
        gameToken = session.get("access_token").getAsString();
    }

    private static void finish(HttpExchange exchange, String expected, CompletableFuture<String> result) throws IOException {
        String code = null;
        boolean denied = false;
        try (exchange) {
            var uri = exchange.getRequestURI();
            String query = uri.getRawQuery();
            if (exchange.getRequestMethod().equals("GET") && uri.getPath().equals("/visuals/callback")
                    && query != null && query.length() < 2048) {
                var values = new HashMap<String, String>();
                for (String part : query.split("&")) {
                    var fields = part.split("=", 2);
                    if (fields.length == 2) values.put(fields[0], URLDecoder.decode(fields[1], StandardCharsets.UTF_8));
                }
                if (expected.equals(values.get("state"))) {
                    String value = values.get("code");
                    if (value != null && value.matches("[0-9a-f]{64}")) code = value;
                    denied = "access_denied".equals(values.get("error"));
                }
            }
            byte[] body = (code == null ? "ToolVisuals authorization was not completed."
                    : "ToolVisuals received your authorization. You can close this tab.").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.getResponseHeaders().set("Referrer-Policy", "no-referrer");
            exchange.sendResponseHeaders(code != null || denied ? 200 : 400, body.length);
            exchange.getResponseBody().write(body);
        }
        if (code != null) result.complete(code);
        else if (denied) result.completeExceptionally(new IOException("Authorization denied"));
    }

    JsonObject gameJson(String method, String path, JsonObject body) throws Exception {
        return json(method, path, body, gameToken, sessionId);
    }

    void upload(String path, byte[] body) throws Exception {
        require(call("PUT", path, body, "application/octet-stream", gameToken, sessionId));
    }

    void signOut() throws Exception {
        var refresh = new JsonObject();
        refresh.addProperty("refresh_token", refreshToken);
        var tokens = json("POST", "/auth/refresh", refresh, null, null);
        json("POST", "/auth/revoke", null, tokens.get("access_token").getAsString(), null);
    }

    CompletableFuture<WebSocket> stream(WebSocket.Listener listener) throws Exception {
        String path = "/stream";
        return VisualsHttp.CLIENT.newWebSocketBuilder().connectTimeout(java.time.Duration.ofSeconds(8))
                .header("Authorization", "DPoP " + gameToken).header("X-Visuals-Session", sessionId)
                .header("DPoP", proof("GET", path, gameToken))
                .buildAsync(URI.create("wss" + VisualsHttp.BASE.substring(5) + path), listener);
    }

    void acceptNonce(String value) { if (value != null) nonce = value; }
    String sessionId() { return sessionId; }
    void closeCallback() { var server = callbackServer; if (server != null) server.stop(0); }

    private JsonObject json(String method, String path, JsonObject body, String token, String session) throws Exception {
        return require(call(method, path, body == null ? null : body.toString().getBytes(StandardCharsets.UTF_8),
                "application/json", token, session));
    }

    private VisualsHttp.Reply call(String method, String path, byte[] body, String type, String token, String session) throws Exception {
        for (int attempt = 0; attempt < 2; attempt++) {
            var request = VisualsHttp.request(path).header("DPoP", proof(method, path, token));
            if (token != null) request.header("Authorization", "DPoP " + token);
            if (session != null) request.header("X-Visuals-Session", session);
            if (body != null) request.header("Content-Type", type);
            var response = VisualsHttp.send(request.method(method, body == null
                    ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(body)).build(),
                    path.equals("/friends") || path.equals("/friends/active") ? 524288 : 16384);
            acceptNonce(response.nonce());
            if (attempt != 0 || response.status() != 401 || response.nonce() == null
                    || !"USE_DPOP_NONCE".equals(response.json().get("code").getAsString())) return response;
        }
        throw new IllegalStateException();
    }

    private static JsonObject require(VisualsHttp.Reply result) throws IOException {
        if (result.status() != 200) throw new IOException("Visuals request failed: HTTP " + result.status());
        return result.json();
    }

    String proof(String method, String path, String token) throws Exception {
        var claims = new JsonObject();
        claims.addProperty("jti", random());
        claims.addProperty("htm", method);
        claims.addProperty("htu", VisualsHttp.BASE + path);
        claims.addProperty("iat", System.currentTimeMillis() / 1000);
        if (nonce != null) claims.addProperty("nonce", nonce);
        if (token != null) claims.addProperty("ath", digest(token));
        String data = encode(jwtHeader.toString().getBytes(StandardCharsets.UTF_8)) + "." + encode(claims.toString().getBytes(StandardCharsets.UTF_8));
        var signer = Signature.getInstance("SHA256withECDSAinP1363Format");
        signer.initSign(key.getPrivate());
        signer.update(data.getBytes(StandardCharsets.US_ASCII));
        return data + "." + encode(signer.sign());
    }

    static String random() { var bytes = new byte[32]; RANDOM.nextBytes(bytes); return encode(bytes); }
    private static String coordinate(BigInteger value) {
        byte[] source = value.toByteArray();
        byte[] result = new byte[32];
        int length = Math.min(source.length, 32);
        System.arraycopy(source, source.length - length, result, result.length - length, length);
        return encode(result);
    }
    private static String digest(String value) throws Exception {
        return encode(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    }
    private static String encode(byte[] bytes) { return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes); }
}
