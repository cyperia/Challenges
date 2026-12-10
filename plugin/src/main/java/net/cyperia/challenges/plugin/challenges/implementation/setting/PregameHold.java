package net.cyperia.challenges.plugin.challenges.implementation.setting;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

final class PregameHold {

  static final float DEFAULT_WALK_SPEED = 0.2f;
  // Players standing in one spot push each other apart; this much stays uncorrected, so they settle instead of jittering
  static final double REACH = 0.75;

  private final Map<UUID, Float> walkSpeeds = new ConcurrentHashMap<>();
  private final Map<UUID, Float> releasing = new ConcurrentHashMap<>();
  private final Map<UUID, Location> anchors = new ConcurrentHashMap<>();
  private final Function<Player, AttributeInstance> speedAttribute;

  PregameHold(@NotNull Function<Player, AttributeInstance> speedAttribute) {
    this.speedAttribute = speedAttribute;
  }

  static boolean holds(boolean movementAllowed, boolean heldUntilStart, boolean started, @NotNull GameMode mode) {
    return (!movementAllowed || heldUntilStart) && !started && (mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE);
  }

  // While everybody is held, a held player stays held until the start or a game mode change, and a player who is
  // free (creative, spectator) stays free until one; only a hold that is still letting go needs a look every tick
  static boolean needsLook(boolean held, boolean releasing, boolean lookedAt) {
    return releasing || (!held && !lookedAt);
  }

  // Everyone held or about to be released: nobody else needs a look once the hold can only let go
  @NotNull
  Set<UUID> tracked() {
    Set<UUID> tracked = new HashSet<>(walkSpeeds.keySet());
    tracked.addAll(releasing.keySet());
    return tracked;
  }

  boolean isReleasing(@NotNull UUID id) {
    return releasing.containsKey(id);
  }

  boolean isHeld(@NotNull UUID id) {
    return walkSpeeds.containsKey(id);
  }

  // A walk speed of 0 stops the client itself, so nothing has to be corrected, and unlike a speed attribute it leaves the field of view alone
  boolean hold(@NotNull Player player) {
    UUID id = player.getUniqueId();
    if (walkSpeeds.containsKey(id)) return false;
    Float pending = releasing.remove(id);
    walkSpeeds.put(id, pending != null ? pending : player.getWalkSpeed());
    player.setWalkSpeed(0);
    anchors.putIfAbsent(id, player.getLocation());
    return true;
  }

  // The client scales its field of view by speed attribute / walk speed and skips that while the walk speed is 0.
  // setWalkSpeed sends the walk speed at once but the attribute only with the next entity sync, so restoring both
  // in one tick zooms the view in for a moment: the attribute goes first, the walk speed follows a tick later
  boolean release(@NotNull Player player) {
    UUID id = player.getUniqueId();
    Float settling = releasing.remove(id);
    if (settling != null) {
      player.setWalkSpeed(settling);
      return false;
    }
    anchors.remove(id);
    Float previous = walkSpeeds.remove(id);
    if (previous == null) return false;
    float speed = previous == 0 ? DEFAULT_WALK_SPEED : previous;
    AttributeInstance attribute = speedAttribute.apply(player);
    if (attribute == null) {
      player.setWalkSpeed(speed);
    } else {
      // Bukkit's walk speed is twice the vanilla ability value the attribute base mirrors
      attribute.setBaseValue(speed / 2);
      releasing.put(id, speed);
    }
    return true;
  }

  boolean releaseNow(@NotNull Player player) {
    boolean released = release(player);
    release(player);
    return released;
  }

  // The walk speed is saved with the player, so one that left while held on a server that crashed comes back frozen
  void recover(@NotNull Player player) {
    UUID id = player.getUniqueId();
    if (!walkSpeeds.containsKey(id) && !releasing.containsKey(id) && player.getWalkSpeed() == 0) {
      player.setWalkSpeed(DEFAULT_WALK_SPEED);
    }
  }

  void anchor(@NotNull UUID id, @NotNull Location at) {
    if (walkSpeeds.containsKey(id)) anchors.put(id, at.clone());
  }

  boolean allows(@NotNull UUID id, @NotNull Location from, @NotNull Location to) {
    Location anchor = anchors.get(id);
    if (anchor == null || anchor.getWorld() != from.getWorld()) {
      anchor = from.clone();
      anchors.put(id, anchor);
    }
    return withinReach(anchor, to);
  }

  static boolean withinReach(@NotNull Location anchor, @NotNull Location to) {
    if (anchor.getWorld() != to.getWorld()) return false;
    double x = to.getX() - anchor.getX();
    double z = to.getZ() - anchor.getZ();
    return x * x + z * z <= REACH * REACH;
  }

}
