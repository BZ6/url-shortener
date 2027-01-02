package shortener;

import static org.junit.jupiter.api.Assertions.*;
import static shortener.client.ApiClient.body;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import shortener.client.ApiClient;

// Run explicitly with -Dtest=LinkListE2E -De2e.url=http://127.0.0.1:8080
class LinkListE2E {
  @Test
  void listReturnsExactlyTheOwnersLinks() {
    String baseUrl = System.getProperty("e2e.url");
    assertNotNull(baseUrl, "Set -De2e.url to the isolated test server");
    ApiClient api = new ApiClient(baseUrl);
    String firstUrl = "https://example.com/first";
    String secondUrl = "https://example.com/second";

    var first = api.call("/create", body("url", firstUrl));
    var owner = first.get("user");
    assertNotNull(owner);
    var second = api.call("/create", body("user", owner, "url", secondUrl));
    var other = api.call("/create", body("url", "https://example.com/other"));
    assertNotEquals(owner, other.get("user"));

    var links = assertInstanceOf(List.class, api.call("/list", body("user", owner)).get("links"));
    assertEquals(2, links.size());
    var expected = Map.of(first.get("code"), firstUrl, second.get("code"), secondUrl);
    var actual = new java.util.HashMap<Object, Object>();
    for (Object item : links) {
      var link = assertInstanceOf(Map.class, item);
      actual.put(link.get("code"), link.get("url"));
    }
    assertEquals(expected, actual);
  }
}
