package shortener.client;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class NotificationPoller implements AutoCloseable {
  private final ScheduledExecutorService scheduler =
      Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "notification-poller");
        t.setDaemon(true);
        return t;
      });

  public NotificationPoller(Cli cli, long periodSeconds) {
    scheduler.scheduleWithFixedDelay(() -> {
      try {
        boolean any = false;
        for (String message : cli.fetchNotifications()) {
          System.out.println("\n[NOTIFICATION] " + message);
          any = true;
        }
        if (any) {
          System.out.print("> ");
        }
      } catch (RuntimeException e) {
        // server temporarily unavailable
      }
    }, periodSeconds, periodSeconds, TimeUnit.SECONDS);
  }

  @Override public void close() { scheduler.shutdownNow(); }
}
