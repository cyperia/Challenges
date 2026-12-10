package net.cyperia.challenges.plugin.management.scheduler.timer;

import net.cyperia.commons.common.config.Document;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The gradients of the timer in the action bar per timer state, as the config sets them.
 */
public final class TimerColors {

  // timer bar state -> config key
  private static final Map<String, String> SETTINGS = Map.of(
    "up", "counting-up",
    "down", "counting-down",
    "paused", "paused",
    "countdown", "countdown"
  );

  private static final Map<String, List<String>> DEFAULTS = Map.of(
    "up", List.of("#5B3FE4", "#8A3FCF"),
    "down", List.of("#55FFFF", "#0088CC"),
    "paused", List.of("#FF5555", "#AA0000"),
    "countdown", List.of("#FF5555", "#AA0000")
  );

  private TimerColors() {
  }

  /** The gradient of every state, joined as MiniMessage gradient arguments ({@code #111111:gold}). */
  @NotNull
  static Map<String, String> gradients(@NotNull Document colors, @NotNull Consumer<String> warn) {
    Map<String, String> gradients = new HashMap<>();
    DEFAULTS.forEach((state, fallback) -> {
      String setting = SETTINGS.get(state);
      List<String> gradient = colors.getStringList(setting);
      if (!gradient.isEmpty() && !isColors(gradient)) {
        warn.accept("Ignoring timer-colors." + setting + " " + gradient + ": needs one or more colors, as hex (#9B8CFF) or names (gold)");
        gradient = List.of();
      }
      gradients.put(state, String.join(":", gradient.isEmpty() ? fallback : gradient));
    });
    return gradients;
  }

  /** Every state in the first color of its gradient, for a timer without a gradient. */
  @NotNull
  static Map<String, String> solid(@NotNull Map<String, String> gradients) {
    Map<String, String> solid = new HashMap<>();
    gradients.forEach((state, gradient) -> solid.put(state, gradient.split(":", 2)[0]));
    return solid;
  }

  public static boolean isColors(@NotNull List<String> colors) {
    return !colors.isEmpty() && colors.stream().allMatch(TimerColors::isColor);
  }

  private static boolean isColor(@NotNull String color) {
    return TextColor.fromHexString(color) != null || NamedTextColor.NAMES.value(color) != null;
  }

}
