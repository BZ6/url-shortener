package shortener.server;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import shortener.core.Link;
import shortener.core.Notifier;

public class NotificationBox implements Notifier {
  private final Map<UUID, Queue<String>> messages = new ConcurrentHashMap<>();

  @Override public void notifyOwner(Link link, String message) {
    ServerLog.info("Notification for " + link.getOwnerId() + ": " + message);
    messages.computeIfAbsent(link.getOwnerId(), k -> new ConcurrentLinkedQueue<>()).add(message);
  }

  public List<String> drain(UUID user) {
    List<String> out = new ArrayList<>();
    Queue<String> q = messages.get(user);
    if (q != null) {
      String m;
      while ((m = q.poll()) != null) {
        out.add(m);
      }
    }
    return out;
  }
}
