package net.cyperia.challenges.plugin.challenges.implementation.setting;

import static net.cyperia.challenges.plugin.challenges.implementation.setting.NoLavaNearPlayersSetting.distanceSquaredToBody;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class NoLavaNearPlayersSettingTest {

  private static final double WIDTH = 0.6;
  private static final double HEIGHT = 1.8;

  @Test
  void lavaInsideThePlayerIsAtDistanceZero() {
    assertEquals(0, distanceSquaredToBody(0.2, 1.0, -0.1, WIDTH, HEIGHT), 1e-9);
  }

  @Test
  void sidewaysDistanceStartsAtTheHitboxEdge() {
    assertEquals(4, distanceSquaredToBody(2.3, 0.5, 0, WIDTH, HEIGHT), 1e-9);
    assertEquals(4, distanceSquaredToBody(0, 0.5, -2.3, WIDTH, HEIGHT), 1e-9);
  }

  @Test
  void lavaAboveTheHeadCountsFromTheTopOfTheHitbox() {
    assertEquals(1, distanceSquaredToBody(0, HEIGHT + 1, 0, WIDTH, HEIGHT), 1e-9);
  }

  @Test
  void lavaBelowTheFeetCountsFromTheFeet() {
    assertEquals(2.25, distanceSquaredToBody(0, -1.5, 0, WIDTH, HEIGHT), 1e-9);
  }
}
