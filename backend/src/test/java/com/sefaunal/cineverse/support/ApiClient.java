package com.sefaunal.cineverse.support;

import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/** One browser: its own cookie jar, and the CSRF handling a single page app does. */
public final class ApiClient {

    public static final String API = "/api/v1";
    private static final String CSRF_COOKIE = "XSRF-TOKEN";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private static final JsonMapper JSON = JsonMapper.shared();

    private static final AtomicInteger VISITORS = new AtomicInteger();

    private final URI base;
    /** The app sees what the frontend proxy reports; separate addresses keep the login limits of the tests apart. */
    private final String ip;
    private String acceptLanguage = "en-US,en;q=0.9";
    private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);

    public ApiClient(TestApp app) {
        this(app, nextIp());
    }

    public ApiClient(TestApp app, String ip) {
        this.base = URI.create(app.baseUrl());
        this.ip = ip;
    }

    /** Value of Accept-Language for the following requests; null sends no header at all. */
    public ApiClient speaking(String acceptLanguage) {
        this.acceptLanguage = acceptLanguage;
        return this;
    }

    /** An address no other client of this run uses. */
    public static String nextIp() {
        int n = VISITORS.incrementAndGet();
        return "198.18." + n / 250 + "." + (n % 250 + 1);
    }

    public Response get(String path) {
        return send("GET", path, null, null, null);
    }

    public Response head(String path) {
        return send("HEAD", path, null, null, null);
    }

    public Response post(String path) {
        return sendJson("POST", path, null, csrfToken());
    }

    public Response post(String path, Object json) {
        return sendJson("POST", path, json, csrfToken());
    }

    public Response put(String path, Object json) {
        return sendJson("PUT", path, json, csrfToken());
    }

    public Response delete(String path) {
        return sendJson("DELETE", path, null, csrfToken());
    }

    public Response post(String path, Multipart form) {
        return send("POST", path, form.contentType(), form.toBytes(), csrfToken());
    }

    public Response put(String path, Multipart form) {
        return send("PUT", path, form.contentType(), form.toBytes(), csrfToken());
    }

    public Response sendJson(String method, String path, Object json, String csrf) {
        return json == null
                ? send(method, path, null, null, csrf)
                : send(method, path, "application/json", JSON.writeValueAsBytes(json), csrf);
    }

    /** Lowest level call; a null csrf sends no X-XSRF-TOKEN header. */
    public Response send(String method, String path, String contentType, byte[] body, String csrf) {
        URI uri = URI.create(base + (path.startsWith("/media") || path.startsWith("/actuator") ? "" : API) + path);
        HttpRequest.Builder request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(60))
                .method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofByteArray(body))
                .header("X-Forwarded-For", ip);
        if (acceptLanguage != null) {
            request.header("Accept-Language", acceptLanguage);
        }
        if (contentType != null) {
            request.header("Content-Type", contentType);
        }
        if (csrf != null) {
            request.header("X-XSRF-TOKEN", csrf);
        }
        try {
            String cookieHeader = cookies.getCookieStore().get(uri).stream()
                    .map(c -> c.getName() + "=" + c.getValue())
                    .collect(Collectors.joining("; "));
            if (!cookieHeader.isEmpty()) {
                request.header("Cookie", cookieHeader);
            }
            HttpResponse<byte[]> raw = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
            cookies.put(uri, raw.headers().map());
            Response response = new Response(method + " " + path, raw.statusCode(), raw.headers(), raw.body());
            response.assertNoPasswordData();
            return response;
        } catch (IOException e) {
            throw new UncheckedIOException(method + " " + path, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    public String csrfToken() {
        if (cookie(CSRF_COOKIE).isEmpty()) {
            get("/auth/csrf").expect(204);
        }
        return cookie(CSRF_COOKIE).orElseThrow(() -> new AssertionError("no XSRF-TOKEN cookie")).getValue();
    }

    public Response login(String username, String password, boolean rememberMe) {
        return post("/auth/login", Map.of("username", username, "password", password, "rememberMe", rememberMe));
    }

    public Response login(String username, String password) {
        return login(username, password, false);
    }

    public boolean isLoggedIn() {
        return get("/auth/me").expect(200).json().path("user").isObject();
    }

    public Optional<HttpCookie> cookie(String name) {
        return cookies.getCookieStore().getCookies().stream().filter(c -> c.getName().equals(name)).findFirst();
    }

    /** What a browser does when it is closed: cookies without an expiry disappear. */
    public void dropSessionCookies() {
        for (HttpCookie cookie : List.copyOf(cookies.getCookieStore().getCookies())) {
            if (cookie.getMaxAge() < 0) {
                cookies.getCookieStore().remove(base, cookie);
            }
        }
    }

    public void plantCookie(String name, String value) {
        HttpCookie cookie = new HttpCookie(name, value);
        cookie.setPath("/");
        cookie.setVersion(0);
        cookies.getCookieStore().add(base, cookie);
    }
}
