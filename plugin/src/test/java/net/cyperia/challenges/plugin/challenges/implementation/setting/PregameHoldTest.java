package net.cyperia.challenges.plugin.challenges.implementation.setting;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PregameHoldTest {

  private final World world = mock(World.class);
  private final World end = mock(World.class);
  private final UUID id = UUID.randomUUID();
  private final Player player = mock(Player.class);
  private AttributeInstance speed;
  private final PregameHold hold = new PregameHold(player -> speed);

  PregameHoldTest() {
    when(player.getUniqueId()).thenReturn(id);
    when(player.getWalkSpeed()).thenReturn(0.3f);
    when(player.getLocation()).thenReturn(new Location(world, 10.5, 64, 10.5));
  }

  @Test
  void holdingStopsTheWalkSpeedOnceAndReleasingRestoresIt() {
    assertTrue(hold.hold(player));
    assertFalse(hold.hold(player));
    verify(player).setWalkSpeed(0);
    assertTrue(hold.isHeld(id));

    assertTrue(hold.release(player));
    verify(player).setWalkSpeed(0.3f);
    assertFalse(hold.isHeld(id));
    assertFalse(hold.release(player));
  }

  @Test
  void trackedHoldsPlayersUntilTheirReleaseIsDone() {
    assertTrue(hold.tracked().isEmpty());
    hold.hold(player);
    assertEquals(Set.of(id), hold.tracked());

    speed = mock(AttributeInstance.class);
    hold.release(player);
    assertEquals(Set.of(id), hold.tracked());
    assertTrue(hold.isReleasing(id));
    hold.release(player);
    assertFalse(hold.isReleasing(id));
    assertTrue(hold.tracked().isEmpty());
  }

  @Test
  void releasingRestoresTheSpeedAttributeOneTickBeforeTheWalkSpeed() {
    speed = mock(AttributeInstance.class);
    hold.hold(player);

    assertTrue(hold.release(player));
    verify(speed).setBaseValue(0.3f / 2);
    verify(player, never()).setWalkSpeed(0.3f);
    assertFalse(hold.isHeld(id));

    assertFalse(hold.release(player));
    verify(player).setWalkSpeed(0.3f);
    assertFalse(hold.release(player));
    verify(player).setWalkSpeed(0.3f);
  }

  @Test
  void holdingAgainWhileReleasingKeepsTheOriginalWalkSpeed() {
    speed = mock(AttributeInstance.class);
    hold.hold(player);
    hold.release(player);
    when(player.getWalkSpeed()).thenReturn(0f);

    assertTrue(hold.hold(player));
    hold.release(player);
    hold.release(player);
    verify(player).setWalkSpeed(0.3f);
  }

  @Test
  void releasingNowRestoresAttributeAndWalkSpeedAtOnce() {
    speed = mock(AttributeInstance.class);
    hold.hold(player);

    assertTrue(hold.releaseNow(player));
    InOrder order = inOrder(speed, player);
    order.verify(speed).setBaseValue(0.3f / 2);
    order.verify(player).setWalkSpeed(0.3f);
    assertFalse(hold.releaseNow(player));
  }

  @Test
  void aPushWithinReachStaysAndOneBeyondIsRefused() {
    hold.hold(player);
    Location from = new Location(world, 10.5, 64, 10.5);
    assertTrue(hold.allows(id, from, new Location(world, 11.0, 64, 10.9)));
    assertFalse(hold.allows(id, from, new Location(world, 11.5, 64, 10.5)));
  }

  @Test
  void fallingAndLookingAroundAreNoMove() {
    hold.hold(player);
    Location from = new Location(world, 10.5, 64, 10.5);
    assertTrue(hold.allows(id, from, new Location(world, 10.5, 20, 10.5, 90, 45)));
  }

  @Test
  void aRiseInPlaceIsNoMoveButItsDriftIs() {
    hold.hold(player);
    Location from = new Location(world, 10.5, 64, 10.5);
    assertTrue(hold.allows(id, from, new Location(world, 10.5, 65.25, 10.5)));
    assertTrue(hold.allows(id, from, new Location(world, 10.9, 65.25, 10.5)));
    assertFalse(hold.allows(id, from, new Location(world, 11.5, 65.25, 10.5)));
  }

  @Test
  void aTeleportMovesTheAnchorToWhereItLands() {
    hold.hold(player);
    Location city = new Location(end, 1200.5, 90, -340.5);
    hold.anchor(id, city);
    assertTrue(hold.allows(id, city, new Location(end, 1200.7, 90, -340.5)));
    assertFalse(hold.allows(id, city, new Location(end, 10.5, 64, 10.5)));
  }

  @Test
  void aWorldChangeWithoutTeleportAnchorsWhereThePlayerIs() {
    hold.hold(player);
    Location there = new Location(end, 50.5, 70, 50.5);
    assertTrue(hold.allows(id, there, new Location(end, 50.6, 70, 50.5)));
  }

  @Test
  void aPlayerThatIsNotHeldGetsNoAnchor() {
    hold.anchor(id, new Location(end, 0, 0, 0));
    hold.hold(player);
    assertFalse(hold.allows(id, new Location(world, 10.5, 64, 10.5), new Location(end, 0, 0, 0)));
  }

  @Test
  void aWalkSpeedLeftAtZeroByACrashIsRecoveredOnlyWhenNotHeld() {
    when(player.getWalkSpeed()).thenReturn(0f);
    hold.recover(player);
    verify(player).setWalkSpeed(PregameHold.DEFAULT_WALK_SPEED);

    Player held = mock(Player.class);
    when(held.getUniqueId()).thenReturn(UUID.randomUUID());
    when(held.getLocation()).thenReturn(new Location(world, 0, 64, 0));
    when(held.getWalkSpeed()).thenReturn(0.2f);
    hold.hold(held);
    when(held.getWalkSpeed()).thenReturn(0f);
    hold.recover(held);
    verify(held, never()).setWalkSpeed(PregameHold.DEFAULT_WALK_SPEED);
  }

}
