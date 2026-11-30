package shortener.client;

import java.awt.Desktop;
import java.net.URI;

public class DesktopUrlOpener implements UrlOpener {
  @Override public void open(String url) {
    try {
      if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
        Desktop.getDesktop().browse(new URI(url));
      } else {
        System.out.println("Browser is not available, open manually: " + url);
      }
    } catch (Exception e) {
      throw new ApiException("Failed to open the browser: " + e.getMessage());
    }
  }
}
