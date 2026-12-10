package net.cyperia.challenges.plugin.spigot.listener;

import java.util.Locale;
import org.jetbrains.annotations.Nullable;

public enum JoinQuitMessages {

  // Leaves the message alone, for the vanilla one or another plugin's
  VANILLA,
  NONE,
  CHALLENGES;

  // true and false are the values of configs from before the three modes; false kept the vanilla message
  public static JoinQuitMessages parse(@Nullable String value) {
    if (value == null) return CHALLENGES;
    return switch (value.trim().toLowerCase(Locale.ROOT)) {
      case "false", "vanilla" -> VANILLA;
      case "none" -> NONE;
      default -> CHALLENGES;
    };
  }
}
