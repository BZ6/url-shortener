package shortener.core;

import java.time.Instant;
import java.util.UUID;

public class Link {
  private final String code;
  private final String originalUrl;
  private final UUID ownerId;
  private final Instant expiresAt;
  private int maxClicks;
  private int clicks;

  public Link(String code, String url, UUID owner, Instant expiresAt, int maxClicks) {
    this(code, url, owner, expiresAt, maxClicks, 0);
  }

  public Link(String code, String url, UUID owner, Instant expiresAt, int maxClicks, int clicks) {
    this.code = code;
    this.originalUrl = url;
    this.ownerId = owner;
    this.expiresAt = expiresAt;
    this.maxClicks = maxClicks;
    this.clicks = clicks;
  }

  public String getCode() { return code; }
  public String getOriginalUrl() { return originalUrl; }
  public UUID getOwnerId() { return ownerId; }
  public Instant getExpiresAt() { return expiresAt; }
  public synchronized int getMaxClicks() { return maxClicks; }
  public synchronized int getClicks() { return clicks; }
  public synchronized void setMaxClicks(int max) { this.maxClicks = max; }

  public boolean isExpired(Instant now) { return !now.isBefore(expiresAt); }

  public synchronized boolean isExhausted() { return clicks >= maxClicks; }

  public synchronized boolean registerClick() {
    if (clicks >= maxClicks) {
      return false;
    }
    clicks++;
    return true;
  }
}
