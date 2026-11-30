package shortener.server;

import java.nio.file.Path;
import java.time.Clock;
import shortener.core.Link;
import shortener.core.LinkRepository;
import shortener.core.LinkService;
import shortener.infra.AppConfig;
import shortener.infra.ExpiredLinksCleaner;
import shortener.infra.InMemoryLinkRepository;
import shortener.infra.JsonLinkStorage;

public class ServerMain {
  public static void main(String[] args) throws Exception {
    AppConfig c = AppConfig.load();
    LinkRepository repo = new InMemoryLinkRepository();
    JsonLinkStorage storage = new JsonLinkStorage(Path.of(c.dataFile()));
    int loaded = 0;
    for (Link l : storage.load()) {
      repo.saveIfAbsent(l);
      loaded++;
    }
    ServerLog.info("Loaded " + loaded + " link(s) from " + c.dataFile());

    NotificationBox box = new NotificationBox();
    LinkService service = new LinkService(repo, box, Clock.systemUTC(), c.ttl(),
        c.defaultMaxClicks(), c.maxClicksLimit(), c.codeLength());
    ExpiredLinksCleaner cleaner = new ExpiredLinksCleaner(service, c.cleanupIntervalSeconds());
    HttpApi api = new HttpApi(service, box, c.serverPort());

    Runtime.getRuntime().addShutdownHook(new Thread(() -> {
      ServerLog.info("Shutting down...");
      api.stop();
      cleaner.close();
      try {
        storage.save(repo.findAll());
        ServerLog.info("Saved " + repo.findAll().size() + " link(s) to " + c.dataFile());
      } catch (Exception e) {
        ServerLog.error("Failed to save links: " + e);
      }
    }));

    api.start();
    ServerLog.info("Server started on port " + api.port() + ". Press Ctrl+C to stop.");
  }
}
