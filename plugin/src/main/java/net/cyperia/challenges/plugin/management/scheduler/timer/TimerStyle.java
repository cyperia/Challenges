package net.cyperia.challenges.plugin.management.scheduler.timer;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * How one player sees the timer in the action bar.
 *
 * @param units  the time in units ({@code 1h 2m 3s}) instead of the configured format
 * @param colors MiniMessage gradient arguments for the running timer, null keeps the configured gradient
 */
public record TimerStyle(boolean dots, boolean label, boolean units, @Nullable String colors) {

  public static final TimerStyle DEFAULT = new TimerStyle(true, false, false, null);

  @NotNull
  static String gradient(@NotNull String colors, float phase, @Nullable String label, @NotNull String content) {
    // the gradient tag needs two colors, so a single color is its own gradient
    if (colors.indexOf(':') < 0) colors += ":" + colors;
    // Float.toString writes small phases in scientific notation, which the gradient tag cannot parse
    return "<gradient:" + colors + ":" + String.format(Locale.ROOT, "%.3f", phase) + ">"
      + (label == null ? "" : label + " ") + "<b>" + content + "</b></gradient>";
  }

}
