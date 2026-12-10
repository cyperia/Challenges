package net.cyperia.challenges.plugin.challenges.implementation.setting;

import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Turns collision off for players and gives each one back the value they had. A player is only ever put
 * back to what they had when this hold took them over, never to a fixed {@code true}.
 */
final class CollisionHold {

  private final Map<UUID, Boolean> before = new ConcurrentHashMap<>();

  boolean holds(@NotNull UUID player) {
    return before.containsKey(player);
  }

  // A vanished player's collision belongs to vanish, which remembers and restores its own value; the hold
  // waits until they are visible again
  void update(@NotNull UUID player, boolean hold, boolean vanished, boolean collidable, @NotNull Consumer<Boolean> setCollidable) {
    if (vanished) return;
    if (hold) {
      if (before.putIfAbsent(player, collidable) == null || collidable) setCollidable.accept(false);
    } else {
      Boolean previous = before.remove(player);
      if (previous != null) setCollidable.accept(previous);
    }
  }

  void forget(@NotNull UUID player) {
    before.remove(player);
  }

}
