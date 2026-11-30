package shortener;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import shortener.core.Link;
import shortener.core.LinkException;
import shortener.core.LinkService;
import shortener.infra.InMemoryLinkRepository;

class LinkServiceTest {
  static class MutableClock extends Clock {
    Instant now = Instant.parse("2025-01-01T00:00:00Z");
    @Override public ZoneId getZone() { return ZoneOffset.UTC; }
    @Override public Clock withZone(ZoneId z) { return this; }
    @Override public Instant instant() { return now; }
    void advance(Duration d) { now = now.plus(d); }
  }

  MutableClock clock;
  List<String> notes;
  InMemoryLinkRepository repo;
  LinkService service;
  UUID alice = UUID.randomUUID();
  UUID bob = UUID.randomUUID();
  static final String URL = "https://www.baeldung.com/java-9-http-client";

  @BeforeEach
  void setUp() {
    clock = new MutableClock();
    notes = Collections.synchronizedList(new ArrayList<>());
    repo = new InMemoryLinkRepository();
    service = new LinkService(repo, (l, m) -> notes.add(m), clock, Duration.ofHours(24), 10, 100, 6);
  }

  // ---- unit ----
  @Test void createsLinkWithDefaultLimit() {
    Link l = service.create(alice, URL, null);
    assertEquals(6, l.getCode().length());
    assertEquals(10, l.getMaxClicks());
  }

  @Test void sameUrlDifferentUsersGetDifferentCodes() {
    assertNotEquals(service.create(alice, URL, null).getCode(), service.create(bob, URL, null).getCode());
  }

  @Test void manyLinksAreUnique() {
    Set<String> codes = new HashSet<>();
    for (int i = 0; i < 2000; i++) {
      assertTrue(codes.add(service.create(alice, URL, 1).getCode()));
    }
  }

  @Test void rejectsInvalidUrls() {
    for (String bad : new String[] {"", "abc", "ftp://x.com", "http://", "javascript:alert(1)", "not a url"}) {
      assertThrows(LinkException.class, () -> service.create(alice, bad, 1), bad);
    }
    assertThrows(LinkException.class, () -> service.create(alice, null, 1));
  }

  @Test void rejectsInvalidLimits() {
    assertThrows(LinkException.class, () -> service.create(alice, URL, 0));
    assertThrows(LinkException.class, () -> service.create(alice, URL, -5));
    assertThrows(LinkException.class, () -> service.create(alice, URL, 101));
  }

  @Test void resolveReturnsOriginalAndCounts() {
    Link l = service.create(alice, URL, 3);
    assertEquals(URL, service.resolve(l.getCode()));
    assertEquals(1, l.getClicks());
  }

  @Test void unknownCodeFails() {
    assertThrows(LinkException.class, () -> service.resolve("nope"));
  }

  // ---- click limit ----
  @Test void blocksAfterLimitAndNotifies() {
    Link l = service.create(alice, URL, 2);
    service.resolve(l.getCode());
    service.resolve(l.getCode());
    assertEquals(1, notes.size());
    assertThrows(LinkException.class, () -> service.resolve(l.getCode()));
    assertEquals(2, l.getClicks());
    assertTrue(notes.get(0).contains("limit"));
  }

  @Test void limitIsExactUnderConcurrency() throws Exception {
    Link l = service.create(alice, URL, 50);
    AtomicInteger ok = new AtomicInteger();
    ExecutorService ex = Executors.newFixedThreadPool(16);
    for (int i = 0; i < 500; i++) {
      ex.submit(() -> {
        try {
          service.resolve(l.getCode());
          ok.incrementAndGet();
        } catch (LinkException ignored) {
          // expected once the limit is exhausted
        }
      });
    }
    ex.shutdown();
    ex.awaitTermination(10, TimeUnit.SECONDS);
    assertEquals(50, ok.get());
  }

  // ---- TTL ----
  @Test void expiredLinkIsRemovedAndNotified() {
    Link l = service.create(alice, URL, 5);
    clock.advance(Duration.ofHours(24));
    assertEquals(1, service.removeExpired());
    assertTrue(repo.find(l.getCode()).isEmpty());
    assertTrue(notes.get(0).contains("expired"));
  }

  @Test void notExpiredLinkSurvivesCleanup() {
    service.create(alice, URL, 5);
    clock.advance(Duration.ofHours(23));
    assertEquals(0, service.removeExpired());
  }

  @Test void resolveOfExpiredLinkFailsAndDeletes() {
    Link l = service.create(alice, URL, 5);
    clock.advance(Duration.ofDays(2));
    assertThrows(LinkException.class, () -> service.resolve(l.getCode()));
    assertTrue(repo.find(l.getCode()).isEmpty());
  }

  @Test void differentTtlIntervalsWork() {
    for (Duration ttl : new Duration[] {Duration.ofHours(1), Duration.ofDays(1)}) {
      LinkService s = new LinkService(new InMemoryLinkRepository(), (x, m) -> { }, clock, ttl, 5, 10, 6);
      Link l = s.create(alice, URL, 1);
      clock.advance(ttl.minusSeconds(1));
      assertEquals(0, s.removeExpired());
      clock.advance(Duration.ofSeconds(1));
      assertEquals(1, s.removeExpired());
      assertNotNull(l);
    }
  }

  // ---- ownership ----
  @Test void onlyOwnerCanEditOrDelete() {
    Link l = service.create(alice, URL, 5);
    assertThrows(LinkException.class, () -> service.updateLimit(bob, l.getCode(), 9));
    assertThrows(LinkException.class, () -> service.delete(bob, l.getCode()));
    service.updateLimit(alice, l.getCode(), 9);
    assertEquals(9, l.getMaxClicks());
    service.delete(alice, l.getCode());
    assertTrue(repo.find(l.getCode()).isEmpty());
  }

  @Test void editValidatesLimit() {
    Link l = service.create(alice, URL, 5);
    assertThrows(LinkException.class, () -> service.updateLimit(alice, l.getCode(), 0));
  }

  @Test void multiUserIsolationAndMultipleLinks() {
    service.create(alice, URL, 1);
    service.create(alice, "https://ru.stackoverflow.com", 1);
    service.create(bob, URL, 1);
    assertEquals(2, service.list(alice).size());
    assertEquals(1, service.list(bob).size());
  }
}
