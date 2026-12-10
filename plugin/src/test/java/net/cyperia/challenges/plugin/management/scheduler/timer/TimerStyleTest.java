package net.cyperia.challenges.plugin.management.scheduler.timer;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TimerStyleTest {

  @Test
  void colorsTheLabelAndTheContentInOneGradient() {
    assertEquals("<gradient:#111111:#222222:0.500><b>Challenge</b> | <b>01:02</b></gradient>",
      TimerStyle.gradient("#111111:#222222", .5f, "<b>Challenge</b> |", "01:02"));
  }

  @Test
  void leavesTheLabelOut() {
    assertEquals("<gradient:gold:red:-1.000><b>01:02</b></gradient>", TimerStyle.gradient("gold:red", -1, null, "01:02"));
  }

  @Test
  void colorsASingleColorEvenly() {
    assertEquals("<gradient:#FF8800:#FF8800:0.000><b>1s</b></gradient>", TimerStyle.gradient("#FF8800", 0, null, "1s"));
  }

  @Test
  void writesSmallPhasesWithoutExponent() {
    assertEquals("<gradient:gold:red:0.000><b>1s</b></gradient>", TimerStyle.gradient("gold:red", 1e-5f, null, "1s"));
  }

  @Test
  void formatsTimeInUnits() {
    TimerFormat units = new TimerFormat(Map.of("seconds", "{s}s", "minutes", "{m}m {s}s", "hours", "{h}h {m}m {s}s",
      "day", "{d}d {h}h {m}m {s}s", "days", "{d}d {h}h {m}m {s}s")::get);
    assertEquals("5s", units.format(5));
    assertEquals("1m 1s", units.format(61));
    assertEquals("1d 1h 1m 1s", units.format(90_061));
  }

}
