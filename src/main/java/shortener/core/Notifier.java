package shortener.core;

public interface Notifier {
  void notifyOwner(Link link, String message);
}
