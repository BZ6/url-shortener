package shortener.server;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import shortener.common.Json;
import shortener.core.Link;
import shortener.core.LinkException;
import shortener.core.LinkService;

public class HttpApi {
  private final LinkService service;
  private final NotificationBox notifications;
  private final HttpServer server;
  private final ExecutorService executor = Executors.newFixedThreadPool(8);

  public HttpApi(LinkService service, NotificationBox notifications, int port) throws IOException {
    this.service = service;
    this.notifications = notifications;
    this.server = HttpServer.create(new InetSocketAddress(port), 0);
    this.server.createContext("/", this::handle);
    this.server.setExecutor(executor);
  }

  public void start() { server.start(); }

  public int port() { return server.getAddress().getPort(); }

  public void stop() {
    server.stop(0);
    executor.shutdownNow();
  }

  private void handle(HttpExchange ex) throws IOException {
    String path = ex.getRequestURI().getPath();
    int status = 200;
    Object result;
    try {
      if (!"POST".equals(ex.getRequestMethod())) {
        throw new LinkException("Only POST is supported");
      }
      String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
      result = dispatch(path, body.trim().isEmpty() ? new HashMap<String, Object>() : parseBody(body));
      ServerLog.info(path + " -> 200");
    } catch (LinkException | IllegalArgumentException e) {
      status = 400;
      result = error(e.getMessage());
      ServerLog.info(path + " -> 400 " + e.getMessage());
    } catch (RuntimeException e) {
      status = 500;
      result = error("Internal server error");
      ServerLog.error(path + " -> 500 " + e);
    }
    byte[] out = Json.write(result).getBytes(StandardCharsets.UTF_8);
    ex.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
    ex.sendResponseHeaders(status, out.length);
    try (OutputStream os = ex.getResponseBody()) {
      os.write(out);
    }
  }

  private Object dispatch(String path, Map<?, ?> req) {
    switch (path) {
      case "/create":
        return create(req);
      case "/open":
        return single("url", service.resolve(required(req, "code")));
      case "/list":
        return list(req);
      case "/edit":
        service.updateLimit(user(req), required(req, "code"), integer(req.get("limit")));
        return single("status", "ok");
      case "/delete":
        service.delete(user(req), required(req, "code"));
        return single("status", "ok");
      case "/notifications":
        return single("messages", notifications.drain(user(req)));
      default:
        throw new LinkException("Unknown endpoint: " + path);
    }
  }

  private Object create(Map<?, ?> req) {
    boolean isNew = req.get("user") == null;
    UUID user = isNew ? UUID.randomUUID() : user(req);
    Integer limit = req.get("limit") == null ? null : integer(req.get("limit"));
    Object url = req.get("url");
    Link link = service.create(user, url == null ? null : url.toString(), limit);
    Map<String, Object> r = view(link);
    r.put("user", user.toString());
    r.put("newUser", isNew);
    return r;
  }

  private Object list(Map<?, ?> req) {
    List<Object> links = new ArrayList<>();
    for (Link l : service.list(user(req))) {
      links.add(view(l));
    }
    return single("links", links);
  }

  private static Map<String, Object> view(Link l) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("code", l.getCode());
    m.put("url", l.getOriginalUrl());
    m.put("clicks", l.getClicks());
    m.put("maxClicks", l.getMaxClicks());
    m.put("expiresAt", l.getExpiresAt().toString());
    return m;
  }

  private static Map<String, Object> single(String key, Object value) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put(key, value);
    return m;
  }

  private static Map<String, Object> error(String message) {
    return single("error", message);
  }

  private static Map<?, ?> parseBody(String body) {
    Object parsed = Json.parse(body);
    if (!(parsed instanceof Map)) {
      throw new IllegalArgumentException("Request body must be a JSON object");
    }
    return (Map<?, ?>) parsed;
  }

  private static String required(Map<?, ?> req, String key) {
    Object v = req.get(key);
    if (v == null) {
      throw new LinkException("Missing field: " + key);
    }
    return v.toString();
  }

  private static UUID user(Map<?, ?> req) {
    String raw = required(req, "user");
    try {
      return UUID.fromString(raw);
    } catch (IllegalArgumentException e) {
      throw new LinkException("Invalid UUID: " + raw);
    }
  }

  private static int integer(Object v) {
    if (v instanceof Long && (Long) v >= Integer.MIN_VALUE && (Long) v <= Integer.MAX_VALUE) {
      return ((Long) v).intValue();
    }
    throw new LinkException("Limit must be an integer");
  }
}
