package net.cyperia.challenges.plugin.spigot.events;

import net.cyperia.challenges.plugin.management.server.ChallengeEndCause;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Fired on the global region once the timer is paused for the end of a challenge.
 */
public class ChallengeEndEvent extends Event {

  /**
   * What ended the challenge. Only {@link #GOAL} is the current goal being reached or failed.
   */
  public enum Source {
    GOAL,
    CUSTOM_ACTION,
    TIMER,
    OTHER
  }

  private static final HandlerList handlers = new HandlerList();

  private final ChallengeEndCause cause;
  private final List<Player> winners;
  private final Source source;

  public ChallengeEndEvent(@NotNull ChallengeEndCause cause, @NotNull List<Player> winners, @NotNull Source source) {
    this.cause = cause;
    this.winners = List.copyOf(winners);
    this.source = source;
  }

  @NotNull
  public static HandlerList getHandlerList() {
    return handlers;
  }

  @NotNull
  public ChallengeEndCause getCause() {
    return cause;
  }

  @NotNull
  public List<Player> getWinners() {
    return winners;
  }

  @NotNull
  public Source getSource() {
    return source;
  }

  @NotNull
  @Override
  public HandlerList getHandlers() {
    return handlers;
  }

}
