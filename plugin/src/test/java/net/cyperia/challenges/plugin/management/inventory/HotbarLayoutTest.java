package net.cyperia.challenges.plugin.management.inventory;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HotbarLayoutTest {

  private static final HotbarLayout DEFAULT = new HotbarLayout(Map.of(3, "timer", 4, "challenges", 5, "start"));
  private static final HotbarLayout START_ONLY = new HotbarLayout(Map.of(4, "start"));
  private static final HotbarLayout SETTINGS_ONLY = new HotbarLayout(Map.of(4, "challenges"));
  private static final List<HotbarLayout> LAYOUTS = List.of(DEFAULT, START_ONLY, SETTINGS_ONLY);

  @Test
  void aPlayerWhoMayOnlyStartGetsStartCentred() {
    assertEquals(START_ONLY, HotbarLayout.select(LAYOUTS, Set.of("start")));
  }

  @Test
  void aPlayerWithEveryItemGetsTheFullLayout() {
    assertEquals(DEFAULT, HotbarLayout.select(LAYOUTS, Set.of("timer", "challenges", "start")));
  }

  @Test
  void nothingAvailableSelectsNoLayout() {
    assertNull(HotbarLayout.select(LAYOUTS, Set.of()));
  }

  @Test
  void theShippedConfigHasAStartOnlyLayoutInSlotFour() throws IOException {
    try (InputStream in = getClass().getResourceAsStream("/hotbar.yml")) {
      String yaml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
      assertTrue(Pattern.compile("^ {2}start-only:\\s+start: 4$", Pattern.MULTILINE).matcher(yaml).find());
    }
  }

}
