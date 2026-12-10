package net.cyperia.challenges.plugin.challenges.implementation.setting;

import net.cyperia.challenges.plugin.challenges.type.ValueUnit;
import net.cyperia.challenges.plugin.challenges.type.abstraction.SettingModifier;
import net.cyperia.challenges.plugin.content.i18n.Prefix;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class NoLavaNearPlayersSetting extends SettingModifier {

  public NoLavaNearPlayersSetting() {
    super(1, 10, 2);
    setValueUnit(ValueUnit.BLOCKS);
  }

  @NotNull
  @Override
  public ItemStack getSettingsItemPreset() {
    return new ItemStack(Material.LAVA_BUCKET);
  }

  @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
  public void onBucketEmpty(@NotNull PlayerBucketEmptyEvent event) {
    if (!isEnabled()) return;
    if (event.getBucket() != Material.LAVA_BUCKET) return;
    if (!isNearOtherPlayer(event.getBlock(), event.getPlayer())) return;

    event.setCancelled(true);
    getChallengeMessageKey("denied").send(event.getPlayer(), Prefix.CHALLENGES);
  }

  @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
  public void onDispense(@NotNull BlockDispenseEvent event) {
    if (!isEnabled()) return;
    if (event.getItem().getType() != Material.LAVA_BUCKET) return;
    if (!(event.getBlock().getBlockData() instanceof Directional directional)) return;
    if (!isNearOtherPlayer(event.getBlock().getRelative(directional.getFacing()), null)) return;

    event.setCancelled(true);
  }

  private boolean isNearOtherPlayer(@NotNull Block target, @Nullable Player placer) {
    Location center = target.getLocation().add(0.5, 0.5, 0.5);
    double radius = getValue();
    for (Player player : target.getWorld().getPlayers()) {
      if (player.equals(placer)) continue;
      if (player.getGameMode() == GameMode.SPECTATOR) continue;
      if (isWithin(center, player, radius)) return true;
    }
    return false;
  }

  private static boolean isWithin(@NotNull Location center, @NotNull Player player, double radius) {
    Location feet = player.getLocation();
    return distanceSquaredToBody(center.getX() - feet.getX(), center.getY() - feet.getY(), center.getZ() - feet.getZ(),
      player.getWidth(), player.getHeight()) <= radius * radius;
  }

  // Measured to the player's hitbox, not their feet, so lava poured onto someone's head counts as near.
  static double distanceSquaredToBody(double dx, double dy, double dz, double width, double height) {
    double x = Math.max(Math.abs(dx) - width / 2, 0);
    double z = Math.max(Math.abs(dz) - width / 2, 0);
    double y = dy < 0 ? -dy : Math.max(dy - height, 0);
    return x * x + y * y + z * z;
  }
}
