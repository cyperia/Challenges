package net.cyperia.challenges.plugin.challenges.implementation.setting;

import org.bukkit.GameMode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PregameHoldRuleTest {

  @Test
  void movementOffHoldsEveryPlayerBeforeTheStart() {
    assertTrue(PregameHold.holds(false, false, false, GameMode.SURVIVAL));
  }

  @Test
  void movementOnHoldsOnlyPlayersHeldUntilTheStart() {
    assertFalse(PregameHold.holds(true, false, false, GameMode.SURVIVAL));
    assertTrue(PregameHold.holds(true, true, false, GameMode.ADVENTURE));
  }

  @Test
  void theStartReleasesEveryone() {
    assertFalse(PregameHold.holds(false, true, true, GameMode.SURVIVAL));
  }

  @Test
  void creativeAndSpectatorAreNeverHeld() {
    assertFalse(PregameHold.holds(false, true, false, GameMode.CREATIVE));
    assertFalse(PregameHold.holds(false, true, false, GameMode.SPECTATOR));
  }
}
