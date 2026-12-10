package net.cyperia.challenges.plugin.challenges.implementation.setting;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PregameHoldLookTest {

  @Test
  void aHeldPlayerNeedsNoLookWhileEverybodyIsHeld() {
    assertFalse(PregameHold.needsLook(true, false, false));
  }

  @Test
  void aNewPlayerIsLookedAtOnce() {
    assertTrue(PregameHold.needsLook(false, false, false));
    assertFalse(PregameHold.needsLook(false, false, true));
  }

  @Test
  void aHoldThatIsLettingGoIsLookedAtEveryTick() {
    assertTrue(PregameHold.needsLook(false, true, true));
  }

}
