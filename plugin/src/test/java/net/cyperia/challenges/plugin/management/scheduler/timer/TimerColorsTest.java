package net.cyperia.challenges.plugin.management.scheduler.timer;

import net.cyperia.commons.common.config.document.GsonDocument;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TimerColorsTest {

  @Test
  void buildsAGradientFromHexAndNamedColors() {
    Map<String, String> gradients = TimerColors.gradients(new GsonDocument("{\"counting-up\": [\"#111111\", \"gold\", \"#222222\"]}"), warning -> {});
    assertEquals("#111111:gold:#222222", gradients.get("up"));
  }

  @Test
  void fallsBackToTheDefaultForInvalidGradientsWithAWarning() {
    List<String> warnings = new ArrayList<>();
    Map<String, String> gradients = TimerColors.gradients(new GsonDocument("{\"paused\": [\"nope\", \"#000000\"], \"countdown\": [\"orang\"]}"), warnings::add);
    assertEquals("#FF5555:#AA0000", gradients.get("paused"));
    assertEquals("#FF5555:#AA0000", gradients.get("countdown"));
    assertEquals(2, warnings.size());
  }

  @Test
  void givesEveryStateAGradient() {
    assertEquals(4, TimerColors.gradients(new GsonDocument("{}"), warning -> {}).size());
  }

  @Test
  void withoutAGradientEveryStateShowsItsFirstColor() {
    Map<String, String> solid = TimerColors.solid(Map.of("up", "#55FF55:#00AA00", "paused", "gold"));

    assertEquals(Map.of("up", "#55FF55", "paused", "gold"), solid);
  }

  @Test
  void needsOneOrMoreValidColors() {
    assertTrue(TimerColors.isColors(List.of("#FF8800", "gold")));
    assertTrue(TimerColors.isColors(List.of("#FF8800")));
    assertFalse(TimerColors.isColors(List.of()));
    assertFalse(TimerColors.isColors(List.of("#FF8800", "orang")));
  }

}
