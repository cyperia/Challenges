package net.cyperia.challenges.plugin.challenges.implementation.setting;

import net.cyperia.challenges.plugin.ChallengeAPI;
import net.cyperia.challenges.plugin.challenges.type.abstraction.Setting;
import net.cyperia.challenges.plugin.management.scheduler.policy.ChallengeStatusPolicy;
import net.cyperia.challenges.plugin.management.scheduler.policy.ExtraWorldPolicy;
import net.cyperia.challenges.plugin.management.scheduler.policy.PlayerCountPolicy;
import net.cyperia.challenges.plugin.management.scheduler.policy.TimerPolicy;
import net.cyperia.challenges.plugin.management.scheduler.task.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PregameMovementSetting extends Setting {

  private static final NamespacedKey NO_JUMP = new NamespacedKey(plugin, "pregame_no_jump");

  private final PregameHold hold = new PregameHold(player -> player.getAttribute(Attribute.MOVEMENT_SPEED));
  private final Set<UUID> heldUntilStart = ConcurrentHashMap.newKeySet();
  // Players found free while everybody is held
  private final Set<UUID> lookedAt = ConcurrentHashMap.newKeySet();
  // Owned by the global region
  private boolean holdingAll;

  public PregameMovementSetting() {
    super(true);
  }

  @ScheduledTask(ticks = 1, async = false, timerPolicy = TimerPolicy.ALWAYS, challengePolicy = ChallengeStatusPolicy.ALWAYS,
    playerPolicy = PlayerCountPolicy.ALWAYS, worldPolicy = ExtraWorldPolicy.ALWAYS)
  public void updateHolds() {
    // Only players whose hold is about to change get a task, so a full server held through a long countdown costs
    // no task per player and tick
    boolean started = ChallengeAPI.isStarted();
    boolean holdAll = !isEnabled() && !started;
    if (holdAll != holdingAll) {
      holdingAll = holdAll;
      lookedAt.clear();
    }
    if (holdAll) {
      List<Player> players = new ArrayList<>();
      for (Player player : Bukkit.getOnlinePlayers()) {
        UUID id = player.getUniqueId();
        if (PregameHold.needsLook(hold.isHeld(id), hold.isReleasing(id), lookedAt.contains(id))) players.add(player);
      }
      plugin.getPlayerManager().forEachOnOwnThread(players, this::update);
      return;
    }
    if (started) heldUntilStart.clear();
    Set<UUID> due = new HashSet<>();
    for (UUID id : hold.tracked()) {
      if (started || !heldUntilStart.contains(id) || hold.isReleasing(id)) due.add(id);
    }
    for (UUID id : heldUntilStart) {
      if (!hold.isHeld(id)) due.add(id);
    }
    if (due.isEmpty()) return;
    List<Player> players = new ArrayList<>(due.size());
    for (UUID id : due) {
      Player player = Bukkit.getPlayer(id);
      if (player != null) players.add(player);
    }
    plugin.getPlayerManager().forEachOnOwnThread(players, this::update);
  }

  private void update(@NotNull Player player) {
    if (holds(player)) {
      if (hold.hold(player)) setJumping(player, false);
    } else {
      if (hold.release(player)) setJumping(player, true);
      lookedAt.add(player.getUniqueId());
    }
  }

  /**
   * Holds this player in place until the timer starts, even while the setting lets everybody else move.
   */
  public void holdUntilStart(@NotNull UUID player) {
    heldUntilStart.add(player);
  }

  public void releaseAllHeldUntilStart() {
    heldUntilStart.clear();
  }

  private boolean holds(@NotNull Player player) {
    return PregameHold.holds(isEnabled(), heldUntilStart.contains(player.getUniqueId()), ChallengeAPI.isStarted(), player.getGameMode());
  }

  // Sprinting turns a jump into a step forward even at walk speed 0
  private static void setJumping(@NotNull Player player, boolean allowed) {
    AttributeInstance jump = player.getAttribute(Attribute.JUMP_STRENGTH);
    if (jump == null) return;
    jump.removeModifier(NO_JUMP);
    if (!allowed) jump.addTransientModifier(new AttributeModifier(NO_JUMP, -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
  }

  // The mode is still the old one during the event, so the hold looks again a tick later
  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onGameModeChange(@NotNull PlayerGameModeChangeEvent event) {
    Player player = event.getPlayer();
    lookedAt.remove(player.getUniqueId());
    player.getScheduler().run(plugin, task -> update(player), null);
  }

  @EventHandler
  public void onJoin(@NotNull PlayerJoinEvent event) {
    hold.recover(event.getPlayer());
  }

  @EventHandler
  public void onQuit(@NotNull PlayerQuitEvent event) {
    lookedAt.remove(event.getPlayer().getUniqueId());
    if (hold.releaseNow(event.getPlayer())) setJumping(event.getPlayer(), true);
  }

  // A teleport is never undone: the hold moves to wherever it lands, a start in another dimension included
  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onTeleport(@NotNull PlayerTeleportEvent event) {
    hold.anchor(event.getPlayer().getUniqueId(), event.getTo());
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onRespawn(@NotNull PlayerRespawnEvent event) {
    hold.anchor(event.getPlayer().getUniqueId(), event.getRespawnLocation());
  }

  // The walk speed already stops walking, so only a push or a knockback gets here; looking around and falling stay free
  @EventHandler(ignoreCancelled = true)
  public void onMove(@NotNull PlayerMoveEvent event) {
    Player player = event.getPlayer();
    if (!hold.isHeld(player.getUniqueId()) || !holds(player)) return;
    Location to = event.getTo();
    if (hold.allows(player.getUniqueId(), event.getFrom(), to)) return;

    Location back = event.getFrom().clone();
    back.setYaw(to.getYaw());
    back.setPitch(to.getPitch());
    event.setTo(back);
  }

  @EventHandler
  public void onInput(@NotNull PlayerInputEvent event) {
    Player player = event.getPlayer();
    if (!hold.isHeld(player.getUniqueId()) || !holds(player)) return;
    Input input = event.getInput();
    if (!input.isForward() && !input.isBackward() && !input.isLeft() && !input.isRight() && !input.isJump()) return;

    if (ChallengeAPI.isCountdown()) {
      getChallengeMessageKey("title_countdown").sendTitleInstantly(player, ChallengeAPI.formatTime(ChallengeAPI.getCountdownSecondsLeft()));
    } else {
      getChallengeMessageKey("title").sendTitleInstantly(player);
    }
  }

}
