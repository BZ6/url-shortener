package shortener.core;

import java.net.URI;
import java.net.URISyntaxException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Collection;
import java.util.UUID;

public class LinkService {
  private static final String ALPHABET =
      "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
  private static final String BAD_URL = "Invalid URL. Example: https://example.com/page";

  private final LinkRepository repo;
  private final Notifier notifier;
  private final Clock clock;
  private final Duration ttl;
  private final int defaultMaxClicks;
  private final int maxClicksLimit;
  private final int codeLength;
  private final SecureRandom random = new SecureRandom();

  public LinkService(LinkRepository repo, Notifier notifier, Clock clock, Duration ttl,
      int defaultMaxClicks, int maxClicksLimit, int codeLength) {
    this.repo = repo;
    this.notifier = notifier;
    this.clock = clock;
    this.ttl = ttl;
    this.defaultMaxClicks = defaultMaxClicks;
    this.maxClicksLimit = maxClicksLimit;
    this.codeLength = codeLength;
  }

  public Link create(UUID owner, String url, Integer maxClicks) {
    validateUrl(url);
    int limit = maxClicks == null ? defaultMaxClicks : maxClicks;
    validateLimit(limit);
    while (true) {
      Link link = new Link(randomCode(), url, owner, clock.instant().plus(ttl), limit);
      if (repo.saveIfAbsent(link)) {
        return link;
      }
    }
  }

  public String resolve(String code) {
    Link link = repo.find(code).orElseThrow(() -> new LinkException("Link not found: " + code));
    if (link.isExpired(clock.instant())) {
      expire(link);
      throw new LinkException("The link has expired and was deleted.");
    }
    if (!link.registerClick()) {
      notifier.notifyOwner(link, "Click limit reached for link " + code);
      throw new LinkException("Click limit reached, the link is no longer available.");
    }
    if (link.isExhausted()) {
      notifier.notifyOwner(link, "Click limit reached for link " + code);
    }
    return link.getOriginalUrl();
  }

  public void updateLimit(UUID user, String code, int newLimit) {
    Link link = owned(user, code);
    validateLimit(newLimit);
    link.setMaxClicks(newLimit);
  }

  public void delete(UUID user, String code) {
    repo.remove(owned(user, code).getCode());
  }

  public Collection<Link> list(UUID user) { return repo.findByOwner(user); }

  public int removeExpired() {
    int n = 0;
    for (Link l : repo.findAll()) {
      if (l.isExpired(clock.instant())) {
        expire(l);
        n++;
      }
    }
    return n;
  }

  private void expire(Link link) {
    repo.remove(link.getCode());
    notifier.notifyOwner(link, "Link " + link.getCode() + " has expired and was deleted");
  }

  private Link owned(UUID user, String code) {
    Link link = repo.find(code).orElseThrow(() -> new LinkException("Link not found: " + code));
    if (!link.getOwnerId().equals(user)) {
      throw new LinkException("Access denied: the link belongs to another user.");
    }
    return link;
  }

  private void validateLimit(int limit) {
    if (limit < 1 || limit > maxClicksLimit) {
      throw new LinkException("Limit must be between 1 and " + maxClicksLimit);
    }
  }

  private void validateUrl(String url) {
    if (url == null) {
      throw new LinkException(BAD_URL);
    }
    try {
      URI uri = new URI(url);
      String s = uri.getScheme();
      if (s == null || !(s.equals("http") || s.equals("https")) || uri.getHost() == null) {
        throw new LinkException(BAD_URL);
      }
    } catch (URISyntaxException e) {
      throw new LinkException(BAD_URL);
    }
  }

  private String randomCode() {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < codeLength; i++) {
      sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
    }
    return sb.toString();
  }
}
