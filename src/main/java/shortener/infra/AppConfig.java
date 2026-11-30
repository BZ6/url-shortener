package shortener.infra;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;

public final class AppConfig {
  private final Properties props;

  private AppConfig(Properties props) {
    this.props = props;
  }

  public static AppConfig load() {
    Properties p = new Properties();
    Path external = Path.of("config.properties");
    try (InputStream in = Files.exists(external)
        ? Files.newInputStream(external)
        : AppConfig.class.getResourceAsStream("/config.properties")) {
      if (in == null) {
        throw new IllegalStateException("config.properties not found");
      }
      p.load(in);
    } catch (IOException e) {
      throw new IllegalStateException("Failed to read configuration", e);
    }
    return new AppConfig(p);
  }

  public Duration ttl() { return Duration.ofSeconds(longOf("ttl.seconds")); }
  public int defaultMaxClicks() { return (int) longOf("default.max.clicks"); }
  public int maxClicksLimit() { return (int) longOf("max.clicks.limit"); }
  public int codeLength() { return (int) longOf("code.length"); }
  public String baseUrl() { return text("base.url"); }
  public long cleanupIntervalSeconds() { return longOf("cleanup.interval.seconds"); }
  public int serverPort() { return (int) longOf("server.port"); }
  public String dataFile() { return text("data.file"); }
  public String serverUrl() { return text("server.url"); }
  public long clientPollSeconds() { return longOf("client.poll.seconds"); }

  private String text(String key) {
    String v = props.getProperty(key);
    if (v == null) {
      throw new IllegalStateException("Missing config key: " + key);
    }
    return v.trim();
  }

  private long longOf(String key) {
    try {
      return Long.parseLong(text(key));
    } catch (NumberFormatException e) {
      throw new IllegalStateException("Config key " + key + " must be a number");
    }
  }
}
