package net.cyperia.challenges.plugin.challenges.implementation.challenge.world;

import org.junit.jupiter.api.Test;

import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AnvilRainChallengeTest {

  @Test
  void anvilsSpawnFiftyBlocksAbovePlayer() {
    assertEquals(OptionalInt.of(114), AnvilRainChallenge.anvilHeight(64, -64, 320));
  }

  @Test
  void anvilsStayInsideTheWorldNearTheBuildLimit() {
    assertEquals(OptionalInt.of(319), AnvilRainChallenge.anvilHeight(300, -64, 320));
  }

  @Test
  void anvilsSpawnAtTheBottomForAPlayerJustBelowIt() {
    assertEquals(OptionalInt.of(-64), AnvilRainChallenge.anvilHeight(-114, -64, 320));
  }

  @Test
  void noAnvilsForAPlayerDeepInTheVoid() {
    assertEquals(OptionalInt.empty(), AnvilRainChallenge.anvilHeight(-145, -64, 320));
    assertEquals(OptionalInt.empty(), AnvilRainChallenge.anvilHeight(-189, -64, 320));
  }
}
