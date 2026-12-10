package net.cyperia.challenges.plugin.challenges.implementation.challenge.world;

import net.cyperia.challenges.plugin.ChallengeAPI;
import net.cyperia.challenges.plugin.challenges.type.StartDimension;
import net.cyperia.challenges.plugin.challenges.type.abstraction.Setting;
import net.cyperia.challenges.plugin.challenges.type.helper.StartDimensionHelper;
import net.cyperia.challenges.plugin.management.scheduler.policy.FreshnessPolicy;
import net.cyperia.challenges.plugin.management.scheduler.task.TimerTask;
import net.cyperia.challenges.plugin.management.scheduler.timer.TimerStatus;
import net.cyperia.challenges.plugin.spigot.events.PlayerRespawnLocationEvent;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerJoinEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

public class NetherStartChallenge extends Setting implements StartDimension {

  @Override
  public void setEnabled(boolean enabled) {
    if (isEnabled() == enabled) return;
    super.setEnabled(enabled);
    if (ChallengeAPI.isFresh()) StartDimensionHelper.moveToStart(plugin.getPlayerManager().getPlayers());
  }

  @Override
  @Nullable
  public CompletableFuture<Location> prepareStart() {
    World nether = ChallengeAPI.getGameWorld(Environment.NETHER);
    return nether == null ? null : StartDimensionHelper.prepareNetherSpawn(nether);
  }

  @EventHandler
  public void onJoin(@NotNull PlayerJoinEvent event) {
    if (isEnabled() && ChallengeAPI.isFresh()) StartDimensionHelper.moveToStart(List.of(event.getPlayer()));
  }

  // Catches whoever is not there yet, a resumed round stays where it was paused
  @TimerTask(status = TimerStatus.RUNNING, async = false, freshnessPolicy = FreshnessPolicy.FRESH)
  public void onStart() {
    StartDimensionHelper.moveToStart(plugin.getPlayerManager().getPlayers());
  }

  @EventHandler(priority = EventPriority.HIGH)
  public void onRespawn(@NotNull PlayerRespawnLocationEvent event) {
    if (!isEnabled()) return;
    Location respawn = StartDimensionHelper.respawnLocation(event, Set.of(Environment.NETHER));
    if (respawn != null) event.setRespawnLocation(respawn);
  }

}
