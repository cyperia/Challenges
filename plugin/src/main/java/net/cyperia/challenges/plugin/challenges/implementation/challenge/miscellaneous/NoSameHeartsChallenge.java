package net.cyperia.challenges.plugin.challenges.implementation.challenge.miscellaneous;

import net.cyperia.challenges.plugin.ChallengeAPI;
import net.cyperia.challenges.plugin.challenges.type.abstraction.Setting;
import net.cyperia.challenges.plugin.challenges.type.helper.ChallengeHelper;
import net.cyperia.challenges.plugin.content.i18n.Prefix;
import net.cyperia.challenges.plugin.management.scheduler.task.ScheduledTask;
import net.cyperia.challenges.plugin.management.scheduler.task.TimerTask;
import net.cyperia.challenges.plugin.management.scheduler.timer.TimerStatus;
import net.cyperia.commons.bukkit.utils.misc.Regions;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class NoSameHeartsChallenge extends Setting {

  // The half hearts of every living player as their own thread last saw them: another player's health may only
  // be read on the region that player is in
  private final Map<UUID, Integer> hearts = new ConcurrentHashMap<>();

  public NoSameHeartsChallenge() {
    setUsesGlobalPunish(true);
  }

  // What the health bar shows: a heart that is not empty counts as half
  static int halfHearts(double health) {
    return (int) Math.ceil(health);
  }

  // Players start two hearts apart, since everyone joins with full health
  static double startHealth(double maxHealth, int index) {
    return Math.max(1, maxHealth - 4 * index);
  }

  // Another player with these half hearts, null for none
  @Nullable
  static UUID sameHearts(@NotNull UUID self, int halfHearts, @NotNull Map<UUID, Integer> hearts) {
    for (Map.Entry<UUID, Integer> entry : hearts.entrySet()) {
      if (!entry.getKey().equals(self) && entry.getValue() == halfHearts) return entry.getKey();
    }
    return null;
  }

  @Override
  protected void onEnable() {
    if (ChallengeAPI.isStarted()) spreadHealth();
  }

  @Override
  protected void onDisable() {
    hearts.clear();
  }

  @TimerTask(status = TimerStatus.RUNNING, async = false)
  public void onTimerStart() {
    if (!isEnabled()) return;
    spreadHealth();
  }

  // Catches deaths, respawns and health another plugin set
  @ScheduledTask(ticks = 20, async = false)
  public void onSecond() {
    if (!shouldExecuteEffect()) return;
    broadcastFiltered(this::record);
    broadcastIgnored(player -> hearts.remove(player.getUniqueId()));
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onDamage(@NotNull EntityDamageEvent event) {
    checkLater(event);
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onRegain(@NotNull EntityRegainHealthEvent event) {
    checkLater(event);
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onDeath(@NotNull PlayerDeathEvent event) {
    hearts.remove(event.getPlayer().getUniqueId());
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onQuit(@NotNull PlayerQuitEvent event) {
    hearts.remove(event.getPlayer().getUniqueId());
  }

  private void checkLater(@NotNull EntityEvent event) {
    if (!(event.getEntity() instanceof Player player)) return;
    if (!shouldExecuteEffect(player)) return;
    // The new health is only set once the event has passed
    Regions.nextTick(plugin, player, () -> check(player));
  }

  private void check(@NotNull Player player) {
    if (!record(player)) return;
    UUID other = sameHearts(player.getUniqueId(), halfHearts(player.getHealth()), hearts);
    Player otherPlayer = other == null ? null : Bukkit.getPlayer(other);
    if (otherPlayer == null) return;
    getChallengeMessageKey("failed").broadcast(Prefix.CHALLENGES, player, otherPlayer);
    ChallengeHelper.punish(player);
  }

  // On the player's thread; whether they take part
  private boolean record(@NotNull Player player) {
    if (!player.isOnline() || player.isDead() || !shouldExecuteEffect(player)) {
      hearts.remove(player.getUniqueId());
      return false;
    }
    hearts.put(player.getUniqueId(), halfHearts(player.getHealth()));
    return true;
  }

  private void spreadHealth() {
    List<Player> players = plugin.getPlayerManager().getChallengePlayers();
    for (int i = 0; i < players.size(); i++) {
      Player player = players.get(i);
      int index = i;
      Regions.entity(plugin, player, () -> {
        if (player.isDead()) return;
        // Without saturation the first heals come slowly, so nobody catches up within the first seconds
        player.setSaturation(0);
        player.setHealth(Math.min(player.getHealth(), startHealth(player.getMaxHealth(), index)));
        record(player);
      });
    }
  }

}
