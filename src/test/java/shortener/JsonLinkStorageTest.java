package shortener;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import shortener.core.Link;
import shortener.infra.JsonLinkStorage;

class JsonLinkStorageTest {
  @TempDir Path dir;

  @Test void saveAndLoadKeepsAllFields() throws Exception {
    JsonLinkStorage storage = new JsonLinkStorage(dir.resolve("sub/links.json"));
    UUID owner = UUID.randomUUID();
    Instant exp = Instant.parse("2030-01-01T00:00:00Z");
    Link a = new Link("abc123", "https://example.com/?a=1&b=\"2\"", owner, exp, 5, 2);
    Link b = new Link("zzz999", "https://ru.stackoverflow.com", UUID.randomUUID(), exp, 1);
    storage.save(Arrays.asList(a, b));

    List<Link> loaded = storage.load();
    assertEquals(2, loaded.size());
    Link first = loaded.get(0);
    assertEquals("abc123", first.getCode());
    assertEquals(a.getOriginalUrl(), first.getOriginalUrl());
    assertEquals(owner, first.getOwnerId());
    assertEquals(exp, first.getExpiresAt());
    assertEquals(5, first.getMaxClicks());
    assertEquals(2, first.getClicks());
  }

  @Test void missingFileGivesEmptyList() throws Exception {
    assertTrue(new JsonLinkStorage(dir.resolve("none.json")).load().isEmpty());
  }

  @Test void corruptedFileFailsClearly() throws Exception {
    Path f = dir.resolve("bad.json");
    Files.write(f, "{not json".getBytes(StandardCharsets.UTF_8));
    assertThrows(java.io.IOException.class, () -> new JsonLinkStorage(f).load());
  }
}
