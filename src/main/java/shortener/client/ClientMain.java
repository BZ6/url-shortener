package shortener.client;

import shortener.infra.AppConfig;

public class ClientMain {
  public static void main(String[] args) throws Exception {
    AppConfig c = AppConfig.load();
    String server = args.length > 0 ? args[0] : c.serverUrl();
    Cli cli = new Cli(new ApiClient(server), new DesktopUrlOpener(), c.baseUrl());
    try (NotificationPoller poller = new NotificationPoller(cli, c.clientPollSeconds())) {
      cli.run();
    }
  }
}
