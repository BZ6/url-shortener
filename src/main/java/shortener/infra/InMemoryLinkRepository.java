package shortener.infra;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import shortener.core.Link;
import shortener.core.LinkRepository;

public class InMemoryLinkRepository implements LinkRepository {
  private final Map<String, Link> links = new ConcurrentHashMap<>();

  @Override public boolean saveIfAbsent(Link link) {
    return links.putIfAbsent(link.getCode(), link) == null;
  }

  @Override public Optional<Link> find(String code) { return Optional.ofNullable(links.get(code)); }

  @Override public void remove(String code) { links.remove(code); }

  @Override public Collection<Link> findByOwner(UUID owner) {
    return links.values().stream()
        .filter(l -> l.getOwnerId().equals(owner))
        .collect(Collectors.toList());
  }

  @Override public Collection<Link> findAll() { return links.values(); }
}
