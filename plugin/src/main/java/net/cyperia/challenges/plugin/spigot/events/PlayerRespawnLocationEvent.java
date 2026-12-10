package net.cyperia.challenges.plugin.spigot.events;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

// Only the location may be changed here, the player is not respawned yet
public class PlayerRespawnLocationEvent extends PlayerEvent {

  private static final HandlerList handlers = new HandlerList();

  private final boolean worldSpawn;
  private final boolean endExit;
  private Location respawnLocation;

  // Bukkit accepts a sync event on a region thread only, and an async one everywhere else
  public PlayerRespawnLocationEvent(@NotNull Player who, @NotNull Location respawnLocation, boolean worldSpawn, boolean endExit) {
    super(who, !Bukkit.isPrimaryThread());
    this.respawnLocation = respawnLocation;
    this.worldSpawn = worldSpawn;
    this.endExit = endExit;
  }

  /**
   * True for a respawn after death that falls back to the world spawn, not to a bed or anchor, and not for leaving the end.
   */
  public boolean isWorldSpawn() {
    return worldSpawn;
  }

  /**
   * True when the player is sent home through the end's exit portal, after the credits or without them.
   */
  public boolean isEndExit() {
    return endExit;
  }

  @NotNull
  public static HandlerList getHandlerList() {
    return handlers;
  }

  @NotNull
  public Location getRespawnLocation() {
    return respawnLocation;
  }

  public void setRespawnLocation(@NotNull Location respawnLocation) {
    this.respawnLocation = respawnLocation;
  }

  @NotNull
  @Override
  public HandlerList getHandlers() {
    return handlers;
  }

}
