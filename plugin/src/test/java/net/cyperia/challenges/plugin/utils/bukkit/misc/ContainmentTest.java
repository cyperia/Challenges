package net.cyperia.challenges.plugin.utils.bukkit.misc;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ContainmentTest {

  private final World world = mock(World.class, RETURNS_DEEP_STUBS);
  private final Entity entity = mock(Entity.class);
  private final UUID id = UUID.randomUUID();
  private final Containment containment = new Containment();
  private final Vector velocity = new Vector(0.5, -0.2, 0.5);

  ContainmentTest() {
    when(entity.getVelocity()).thenAnswer(_ -> velocity.clone());
    when(entity.teleportAsync(any(Location.class))).thenReturn(CompletableFuture.completedFuture(true));
  }

  @Test
  void pushSpeedIsCappedAndCarriesNoFurtherThanTheDepthPlusMargin() {
    assertEquals(-0.25, Containment.pushSpeed(-3), 1e-9);
    assertEquals(0.15, Containment.pushSpeed(0.1), 1e-9);
  }

  @Test
  void aPushSetsOnlyTheAxesItCarries() {
    containment.push(entity, id, new Vector(0.1, 0, 0));

    verify(entity).setVelocity(new Vector(0.15, -0.2, 0.5));
  }

  @Test
  void releasingBrakesOnlyWhatWasPushed() {
    containment.release(entity, id);
    verify(entity, never()).setVelocity(any());

    containment.push(entity, id, new Vector(0.1, 0, 0));
    containment.release(entity, id);
    verify(entity).setVelocity(new Vector(0, -0.2, 0));

    containment.release(entity, id);
    verify(entity, times(2)).setVelocity(any());
  }

  @Test
  void aStepOutsidePushesBackTowardsTheLastSpotInside() {
    containment.inside(id, new Location(world, 0.5, 64, 0.5));

    containment.bringBack(entity, id, new Location(world, 1.5, 64, 0.5), () -> new Location(world, 9, 64, 9));

    verify(entity).setVelocity(new Vector(-0.25, -0.2, 0.5));
    verify(entity, never()).teleportAsync(any(Location.class));
  }

  @Test
  void standingOutsideForTooLongTeleportsBack() {
    containment.inside(id, new Location(world, 0.5, 64, 0.5));
    Location outside = new Location(world, 1.5, 64, 0.5);

    for (int tick = 0; tick < 11; tick++) containment.bringBack(entity, id, outside, () -> outside);

    verify(entity).teleportAsync(any(Location.class));
    verify(entity).setVelocity(new Vector());
  }

  @Test
  void aJumpFurtherThanPushRangeTeleportsAtOnce() {
    containment.inside(id, new Location(world, 0.5, 64, 0.5));

    containment.bringBack(entity, id, new Location(world, 5.5, 64, 0.5), () -> new Location(world, 9, 64, 9));

    verify(entity).teleportAsync(any(Location.class));
  }

  @Test
  void aPlayerNeverReportedInsideUsesTheFallback() {
    Location fallback = new Location(world, 0.5, 64, 0.5);

    containment.bringBack(entity, id, new Location(world, 1.5, 64, 0.5), () -> fallback);

    verify(entity).setVelocity(new Vector(-0.25, -0.2, 0.5));
  }

  @Test
  void aSpotInAnotherWorldIsNotReturnedTo() {
    containment.inside(id, new Location(mock(World.class), 100.5, 64, 0.5));
    Location fallback = new Location(world, 0.5, 64, 0.5);

    containment.bringBack(entity, id, new Location(world, 1.5, 64, 0.5), () -> fallback);

    verify(entity).setVelocity(new Vector(-0.25, -0.2, 0.5));
    verify(entity, never()).teleportAsync(any(Location.class));
  }

  @Test
  void forgettingDropsTheSpotAndThePushState() {
    containment.inside(id, new Location(world, 100.5, 64, 0.5));
    containment.push(entity, id, new Vector(0.1, 0, 0));
    containment.forget(id);
    Location fallback = new Location(world, 0.5, 64, 0.5);

    containment.release(entity, id);
    containment.bringBack(entity, id, new Location(world, 1.5, 64, 0.5), () -> fallback);

    verify(entity, never()).teleportAsync(any(Location.class));
    verify(entity, times(2)).setVelocity(any());
  }

}
