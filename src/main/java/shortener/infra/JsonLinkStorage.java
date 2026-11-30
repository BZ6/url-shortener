package shortener.infra;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import shortener.common.Json;
import shortener.core.Link;

public class JsonLinkStorage {
  private final Path file;

  public JsonLinkStorage(Path file) {
    this.file = file;
  }

  public void save(Collection<Link> links) throws IOException {
    List<Object> array = new ArrayList<>();
    for (Link l : links) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("code", l.getCode());
      m.put("url", l.getOriginalUrl());
      m.put("owner", l.getOwnerId().toString());
      m.put("expiresAt", l.getExpiresAt().toString());
      m.put("maxClicks", l.getMaxClicks());
      m.put("clicks", l.getClicks());
      array.add(m);
    }
    Path abs = file.toAbsolutePath();
    Files.createDirectories(abs.getParent());
    Path tmp = abs.resolveSibling(abs.getFileName() + ".tmp");
    Files.write(tmp, Json.write(array).getBytes(StandardCharsets.UTF_8));
    Files.move(tmp, abs, StandardCopyOption.REPLACE_EXISTING);
  }

  public List<Link> load() throws IOException {
    List<Link> result = new ArrayList<>();
    if (!Files.exists(file)) {
      return result;
    }
    try {
      Object parsed = Json.parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
      for (Object o : (List<?>) parsed) {
        Map<?, ?> m = (Map<?, ?>) o;
        result.add(new Link(
            (String) m.get("code"),
            (String) m.get("url"),
            UUID.fromString((String) m.get("owner")),
            Instant.parse((String) m.get("expiresAt")),
            ((Number) m.get("maxClicks")).intValue(),
            ((Number) m.get("clicks")).intValue()));
      }
    } catch (RuntimeException e) {
      throw new IOException("Data file " + file + " is corrupted: " + e.getMessage(), e);
    }
    return result;
  }
}
