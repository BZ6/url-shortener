package shortener;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import shortener.client.ApiClient;
import shortener.client.Cli;
import shortener.core.LinkService;
import shortener.infra.InMemoryLinkRepository;
import shortener.server.HttpApi;
import shortener.server.NotificationBox;

class ClientServerIntegrationTest {
  static final String URL = "https://www.baeldung.com/java-9-http-client";
  HttpApi api;
  List<String> opened = new ArrayList<>();

  @BeforeEach
  void start() throws Exception {
    NotificationBox box = new NotificationBox();
    LinkService service = new LinkService(new InMemoryLinkRepository(), box,
        Clock.systemUTC(), Duration.ofHours(1), 10, 100, 6);
    api = new HttpApi(service, box, 0);
    api.start();
  }

  @AfterEach
  void stop() {
    api.stop();
  }

  Cli newClient() {
    return new Cli(new ApiClient("http://localhost:" + api.port()), opened::add, "clck.ru/");
  }

  static String codeOf(String out) {
    return out.split("clck.ru/")[1].split(" ")[0];
  }

  static String uuidOf(String out) {
    return out.split("Your UUID: ")[1].split(" ")[0];
  }

  @Test void sameUrlFromDifferentClientsGivesDifferentLinksAndUsers() {
    String a = newClient().execute("create " + URL);
    String b = newClient().execute("create " + URL);
    assertNotEquals(codeOf(a), codeOf(b));
    assertNotEquals(uuidOf(a), uuidOf(b));
  }

  @Test void otherUserCannotEditOrDelete() {
    Cli alice = newClient();
    Cli bob = newClient();
    String code = codeOf(alice.execute("create " + URL));
    bob.execute("create https://example.com");
    assertTrue(bob.execute("delete " + code).startsWith("Error"));
    assertTrue(bob.execute("edit " + code + " 50").startsWith("Error"));
    assertEquals("Limit updated", alice.execute("edit " + code + " 50"));
    assertEquals("Link deleted", alice.execute("delete " + code));
  }

  @Test void listShowsOnlyOwnLinks() {
    Cli alice = newClient();
    Cli bob = newClient();
    alice.execute("create " + URL);
    alice.execute("create https://ru.stackoverflow.com");
    bob.execute("create " + URL);
    assertEquals(2, alice.execute("list").split("\n").length);
    assertEquals(1, bob.execute("list").split("\n").length);
  }

  @Test void limitBlocksOpenAndOwnerIsNotified() {
    Cli alice = newClient();
    Cli bob = newClient();
    String code = codeOf(alice.execute("create " + URL + " 1"));
    assertTrue(bob.execute("open clck.ru/" + code).contains("Opening"));
    assertEquals(1, opened.size());
    assertTrue(bob.execute("open " + code).contains("Click limit reached"));
    assertEquals(1, opened.size());
    List<String> notes = alice.fetchNotifications();
    assertFalse(notes.isEmpty());
    assertTrue(notes.get(0).contains("limit"));
    assertTrue(alice.fetchNotifications().isEmpty());
  }

  @Test void invalidInputGivesFriendlyErrors() {
    Cli c = newClient();
    assertTrue(c.execute("create bad-url").startsWith("Error"));
    assertTrue(c.execute("create").startsWith("Error: Usage"));
    assertTrue(c.execute("open nope").startsWith("Error"));
    assertTrue(c.execute("list").startsWith("Error"));
    assertTrue(c.execute("login not-a-uuid").startsWith("Error"));
    assertTrue(c.execute("create " + URL + " abc").startsWith("Error"));
    assertTrue(c.execute("unknown").contains("help"));
  }

  @Test void unreachableServerDoesNotCrashClient() {
    Cli c = new Cli(new ApiClient("http://localhost:1"), opened::add, "clck.ru/");
    assertTrue(c.execute("create " + URL).startsWith("Error: Cannot reach"));
  }
}
