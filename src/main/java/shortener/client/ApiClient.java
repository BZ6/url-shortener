package shortener.client;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import shortener.common.Json;

public class ApiClient {
  private final HttpClient http = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(5)).build();
  private final String baseUrl;

  public ApiClient(String baseUrl) {
    this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
  }

  public static Map<String, Object> body(Object... keyValues) {
    Map<String, Object> m = new LinkedHashMap<>();
    for (int i = 0; i + 1 < keyValues.length; i += 2) {
      m.put((String) keyValues[i], keyValues[i + 1]);
    }
    return m;
  }

  @SuppressWarnings("unchecked")
  public Map<String, Object> call(String path, Map<String, Object> body) {
    HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
        .timeout(Duration.ofSeconds(10))
        .header("Content-Type", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString(Json.write(body), StandardCharsets.UTF_8))
        .build();
    HttpResponse<String> response;
    try {
      response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    } catch (IOException e) {
      throw new ApiException("Cannot reach the server at " + baseUrl);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new ApiException("Request interrupted");
    }
    Map<String, Object> parsed;
    try {
      parsed = (Map<String, Object>) Json.parse(response.body());
    } catch (RuntimeException e) {
      throw new ApiException("Unexpected response from the server");
    }
    if (response.statusCode() != 200) {
      Object msg = parsed.get("error");
      throw new ApiException(msg == null ? "Server error " + response.statusCode() : msg.toString());
    }
    return parsed;
  }
}
