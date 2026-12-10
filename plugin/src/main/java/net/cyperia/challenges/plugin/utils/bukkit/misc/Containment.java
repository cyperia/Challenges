package net.cyperia.challenges.plugin.utils.bukkit.misc;

import net.cyperia.challenges.plugin.utils.misc.BlockUtils;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Keeps players inside an area by velocity instead of cancelling their moves. The caller decides what is
 * inside, reports it through {@link #inside}, and hands everything else to {@link #bringBack}.
 */
public final class Containment {

  // A push carries the player only as far out as they reached in, plus PUSH_MARGIN, and never faster
  // than this. A fixed shove throws them across a one block wide gap into the opposite edge, which then
  // throws them back.
  private static final double PUSH_STRENGTH = 0.25;
  private static final double PUSH_MARGIN = 0.05;

  // Ticks a player may stand outside before being put back. Only knockback or a sprint jump
  // gets them that deep, and the push usually has them out again long before.
  private static final int TICKS_OUTSIDE = 10;

  // Further than this from the last spot inside is a teleport or a respawn, not a step, so pushing
  // would never bring them back.
  private static final double PUSH_RANGE = 2;

  private final Map<UUID, Location> lastInside = new ConcurrentHashMap<>();
  private final Map<UUID, Integer> ticksOutside = new ConcurrentHashMap<>();
  private final Set<UUID> pushed = ConcurrentHashMap.newKeySet();

  public static double pushSpeed(double distance) {
    return Math.signum(distance) * Math.min(PUSH_STRENGTH, Math.abs(distance) + PUSH_MARGIN);
  }

  /**
   * Records a spot the player may stand on, which is where they are put back to.
   */
  public void inside(@NotNull UUID id, @NotNull Location location) {
    lastInside.put(id, location);
    ticksOutside.remove(id);
  }

  /**
   * Moves the entity by the given horizontal distance. Only the horizontal axes are set: a velocity packet
   * always carries all three, and zeroing Y would reset the fall.
   */
  public void push(@NotNull Entity entity, @NotNull UUID id, @NotNull Vector distance) {
    Vector velocity = entity.getVelocity();
    if (distance.getX() != 0) velocity.setX(pushSpeed(distance.getX()));
    if (distance.getZ() != 0) velocity.setZ(pushSpeed(distance.getZ()));
    entity.setVelocity(velocity);
    pushed.add(id);
  }

  /**
   * Ends a push once the player is back inside. Air barely slows a player down, so a push that is not
   * stopped keeps carrying them on into the opposite edge.
   */
  public void release(@NotNull Entity entity, @NotNull UUID id) {
    if (!pushed.remove(id)) return;
    entity.setVelocity(entity.getVelocity().setX(0).setZ(0));
  }

  /**
   * Pushes an entity standing outside back to the last spot inside, or teleports it there when it has
   * been out for too long or too far to push.
   *
   * @param fallback the spot to return to for a player who was never reported inside, or last was in another world
   */
  public void bringBack(@NotNull Entity entity, @NotNull UUID id, @NotNull Location location, @NotNull Supplier<Location> fallback) {
    Location inside = lastInside.get(id);
    if (inside == null || inside.getWorld() != location.getWorld()) inside = fallback.get();

    int ticks = ticksOutside.merge(id, 1, Integer::sum);
    Vector back = inside.toVector().subtract(location.toVector()).setY(0);
    if (ticks > TICKS_OUTSIDE || back.lengthSquared() > PUSH_RANGE * PUSH_RANGE) {
      entity.teleportAsync(BlockUtils.freeSpot(inside.clone())).thenAccept(success -> entity.setVelocity(new Vector()));
      ticksOutside.remove(id);
      return;
    }

    push(entity, id, back);
  }

  public void forget(@NotNull UUID id) {
    lastInside.remove(id);
    ticksOutside.remove(id);
    pushed.remove(id);
  }

  public void clear() {
    lastInside.clear();
    ticksOutside.clear();
    pushed.clear();
  }

}
