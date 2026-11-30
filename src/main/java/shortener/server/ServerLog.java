package shortener.server;

import java.time.Instant;

public final class ServerLog {
  private ServerLog() { }

  public static void info(String message) {
    System.out.println(Instant.now() + " [INFO] " + message);
  }

  public static void error(String message) {
    System.err.println(Instant.now() + " [ERROR] " + message);
  }
}
