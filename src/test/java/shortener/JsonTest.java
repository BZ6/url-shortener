package shortener;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import shortener.common.Json;

class JsonTest {
  @Test void roundTripWithEscapes() {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("text", "a \"quoted\" line\nnew\\slash \u0416");
    m.put("n", 5);
    m.put("flag", true);
    m.put("list", Arrays.asList("x", "y"));
    Object back = Json.parse(Json.write(m));
    assertEquals("a \"quoted\" line\nnew\\slash \u0416", ((Map<?, ?>) back).get("text"));
    assertEquals(5L, ((Map<?, ?>) back).get("n"));
    assertEquals(true, ((Map<?, ?>) back).get("flag"));
    assertEquals(Arrays.asList("x", "y"), ((Map<?, ?>) back).get("list"));
  }

  @Test void parsesEmptyContainers() {
    assertEquals(0, ((List<?>) Json.parse("[]")).size());
    assertEquals(0, ((Map<?, ?>) Json.parse(" { } ")).size());
  }

  @Test void rejectsMalformedJson() {
    for (String bad : new String[] {"", "{", "[1,", "{\"a\" 1}", "{\"a\":1} x", "\"abc"}) {
      assertThrows(IllegalArgumentException.class, () -> Json.parse(bad), bad);
    }
  }
}
