package net.cyperia.challenges.plugin.challenges.implementation.setting;

import net.cyperia.challenges.plugin.ChallengeAPI;
import net.cyperia.challenges.plugin.challenges.type.abstraction.Setting;
import net.cyperia.challenges.plugin.management.scheduler.policy.ChallengeStatusPolicy;
import net.cyperia.challenges.plugin.management.scheduler.policy.ExtraWorldPolicy;
import net.cyperia.challenges.plugin.management.scheduler.policy.PlayerCountPolicy;
import net.cyperia.challenges.plugin.management.scheduler.policy.TimerPolicy;
import net.cyperia.challenges.plugin.management.scheduler.task.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class NoPausedCollisionSetting extends Setting {

  private final CollisionHold hold = new CollisionHold();

  // Polled instead of driven by timer events, so a join while paused, a timer start or pause and a toggle all
  // converge within a quarter second
  @ScheduledTask(ticks = 5, async = false, timerPolicy = TimerPolicy.ALWAYS, challengePolicy = ChallengeStatusPolicy.ALWAYS,
    playerPolicy = PlayerCountPolicy.ALWAYS, worldPolicy = ExtraWorldPolicy.ALWAYS)
  public void syncCollision() {
    boolean active = shouldHold(isEnabled(), ChallengeAPI.isStarted());
    Collection<? extends Player> online = Bukkit.getOnlinePlayers();
    List<Player> due = new ArrayList<>(online.size());
    for (Player player : online) {
      if (active || hold.holds(player.getUniqueId())) due.add(player);
    }
    if (due.isEmpty()) return;
    plugin.getPlayerManager().forEachOnOwnThread(due, player -> hold.update(player.getUniqueId(), shouldHold(isEnabled(), ChallengeAPI.isStarted()),
      plugin.getPlayerManager().isVanished(player), player.isCollidable(), player::setCollidable));
  }

  static boolean shouldHold(boolean enabled, boolean timerStarted) {
    return enabled && !timerStarted;
  }

  @EventHandler
  public void onQuit(@NotNull PlayerQuitEvent event) {
    hold.forget(event.getPlayer().getUniqueId());
  }

}
