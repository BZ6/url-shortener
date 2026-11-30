package shortener.core;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface LinkRepository {
  boolean saveIfAbsent(Link link);
  Optional<Link> find(String code);
  void remove(String code);
  Collection<Link> findByOwner(UUID owner);
  Collection<Link> findAll();
}
