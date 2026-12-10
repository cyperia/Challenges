package net.cyperia.challenges.plugin.challenges.implementation.setting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class CollisionHoldTest {

  private final CollisionHold hold = new CollisionHold();
  private final UUID id = UUID.randomUUID();
  private Boolean set;

  private void update(boolean on, boolean vanished, boolean collidable) {
    set = null;
    hold.update(id, on, vanished, collidable, v -> set = v);
  }

  @Test
  void holdingSwitchesCollisionOff() {
    update(true, false, true);
    assertEquals(false, set);
    assertTrue(hold.holds(id));
  }

  @Test
  void releasingRestoresWhatThePlayerHad() {
    update(true, false, true);
    update(false, false, false);
    assertEquals(true, set);
    assertFalse(hold.holds(id));
  }

  @Test
  void aPlayerWhoAlreadyHadCollisionOffKeepsItAfterRelease() {
    update(true, false, false);
    update(false, false, false);
    assertEquals(false, set);
  }

  @Test
  void releasingAPlayerNeverHeldTouchesNothing() {
    update(false, false, true);
    assertNull(set);
  }

  @Test
  void aSecondUpdateDoesNotRewriteTheRememberedValue() {
    update(true, false, true);
    update(true, false, false);
    assertNull(set);
    update(false, false, false);
    assertEquals(true, set);
  }

  @Test
  void collisionSwitchedBackOnBySomeoneElseIsTurnedOffAgain() {
    update(true, false, true);
    update(true, false, true);
    assertEquals(false, set);
  }

  @Test
  void aVanishedPlayerIsLeftToVanishUntilVisibleAgain() {
    update(true, true, true);
    assertNull(set);
    assertFalse(hold.holds(id));
    update(true, false, true);
    assertEquals(false, set);
  }

  @Test
  void aHeldPlayerWhoVanishesIsRestoredOnlyAfterUnvanishing() {
    update(true, false, true);
    update(false, true, false);
    assertNull(set);
    assertTrue(hold.holds(id));
    update(false, false, false);
    assertEquals(true, set);
  }

  @Test
  void forgetDropsTheRememberedValue() {
    update(true, false, true);
    hold.forget(id);
    assertFalse(hold.holds(id));
  }

  @Test
  void holdsOnlyWhileEnabledAndTheTimerIsNotRunning() {
    assertTrue(NoPausedCollisionSetting.shouldHold(true, false));
    assertFalse(NoPausedCollisionSetting.shouldHold(true, true));
    assertFalse(NoPausedCollisionSetting.shouldHold(false, false));
  }
}
