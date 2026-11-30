package shortener.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class Cli {
  private static final String HELP = String.join("\n",
      "Commands:",
      "  create <url> [limit]    create a short link (example: create https://example.com 5)",
      "  open <code|link>        follow a short link (opens the browser)",
      "  list                    my links",
      "  edit <code> <limit>     change the click limit (owner only)",
      "  delete <code>           delete a link (owner only)",
      "  whoami                  show my UUID",
      "  login <uuid>            log in with an existing UUID",
      "  help                    this help",
      "  exit                    quit");

  private final ApiClient api;
  private final UrlOpener opener;
  private final String baseUrl;
  private volatile String user;

  public Cli(ApiClient api, UrlOpener opener, String baseUrl) {
    this.api = api;
    this.opener = opener;
    this.baseUrl = baseUrl;
  }

  public void run() throws IOException {
    System.out.println("URL shortener client. Type help for the list of commands.");
    BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
    String line;
    System.out.print("> ");
    while ((line = in.readLine()) != null) {
      if (line.trim().equals("exit")) {
        return;
      }
      System.out.println(execute(line));
      System.out.print("> ");
    }
  }

  public String execute(String line) {
    String[] a = line.trim().split("\\s+");
    try {
      switch (a[0]) {
        case "":
          return "";
        case "help":
          return HELP;
        case "whoami":
          return user == null
              ? "No UUID yet: it is generated on the first create" : user;
        case "login":
          need(a, 2, "login <uuid>");
          user = UUID.fromString(a[1]).toString();
          return "Logged in as " + user;
        case "create":
          return create(a);
        case "open":
          return open(a);
        case "list":
          return list();
        case "edit":
          need(a, 3, "edit <code> <limit>");
          api.call("/edit", ApiClient.body("user", requireUser(), "code", a[1], "limit", parseInt(a[2])));
          return "Limit updated";
        case "delete":
          need(a, 2, "delete <code>");
          api.call("/delete", ApiClient.body("user", requireUser(), "code", a[1]));
          return "Link deleted";
        default:
          return "Unknown command '" + a[0] + "'. Type help.";
      }
    } catch (ApiException | IllegalArgumentException e) {
      return "Error: " + e.getMessage();
    }
  }

  public List<String> fetchNotifications() {
    String u = user;
    if (u == null) {
      return Collections.emptyList();
    }
    Map<String, Object> r = api.call("/notifications", ApiClient.body("user", u));
    List<String> out = new ArrayList<>();
    for (Object o : (List<?>) r.get("messages")) {
      out.add(String.valueOf(o));
    }
    return out;
  }

  private String create(String[] a) {
    need(a, 2, "create <url> [limit]");
    Map<String, Object> req = ApiClient.body("url", a[1]);
    if (user != null) {
      req.put("user", user);
    }
    if (a.length > 2) {
      req.put("limit", parseInt(a[2]));
    }
    Map<String, Object> r = api.call("/create", req);
    user = (String) r.get("user");
    return (Boolean.TRUE.equals(r.get("newUser")) ? "Your UUID: " + user + " (save it)\n" : "")
        + "Short link: " + baseUrl + r.get("code")
        + " (limit " + r.get("maxClicks") + ", valid until " + r.get("expiresAt") + ")";
  }

  private String open(String[] a) {
    need(a, 2, "open <code|link>");
    String code = a[1].startsWith(baseUrl) ? a[1].substring(baseUrl.length()) : a[1];
    Map<String, Object> r = api.call("/open", ApiClient.body("code", code));
    String url = (String) r.get("url");
    opener.open(url);
    return "Opening " + url;
  }

  private String list() {
    Map<String, Object> r = api.call("/list", ApiClient.body("user", requireUser()));
    List<?> links = (List<?>) r.get("links");
    if (links.isEmpty()) {
      return "No links";
    }
    StringBuilder sb = new StringBuilder();
    for (Object o : links) {
      Map<?, ?> m = (Map<?, ?>) o;
      sb.append(baseUrl).append(m.get("code")).append(" -> ").append(m.get("url"))
          .append(" [").append(m.get("clicks")).append('/').append(m.get("maxClicks"))
          .append("], until ").append(m.get("expiresAt")).append('\n');
    }
    return sb.toString().trim();
  }

  private void need(String[] a, int n, String usage) {
    if (a.length < n) {
      throw new IllegalArgumentException("Usage: " + usage);
    }
  }

  private String requireUser() {
    String u = user;
    if (u == null) {
      throw new IllegalArgumentException("Create a link first (create) or run login <uuid>");
    }
    return u;
  }

  private int parseInt(String s) {
    try {
      return Integer.parseInt(s);
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException("Limit must be an integer");
    }
  }
}
