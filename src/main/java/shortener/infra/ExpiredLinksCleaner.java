package shortener.infra;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import shortener.core.LinkService;

public class ExpiredLinksCleaner implements AutoCloseable {
  private final ScheduledExecutorService scheduler =
      Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "expired-cleaner");
        t.setDaemon(true);
        return t;
      });

  public ExpiredLinksCleaner(LinkService service, long periodSeconds) {
    scheduler.scheduleAtFixedRate(() -> {
      try {
        service.removeExpired();
      } catch (RuntimeException e) {
        System.err.println("Cleanup error: " + e.getMessage());
      }
    }, periodSeconds, periodSeconds, TimeUnit.SECONDS);
  }

  @Override public void close() { scheduler.shutdownNow(); }
}
