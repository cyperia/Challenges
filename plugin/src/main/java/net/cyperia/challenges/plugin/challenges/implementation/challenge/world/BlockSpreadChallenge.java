package net.cyperia.challenges.plugin.challenges.implementation.challenge.world;

import net.cyperia.challenges.plugin.challenges.type.abstraction.Setting;
import net.cyperia.challenges.plugin.utils.misc.BlockUtils;
import net.cyperia.commons.bukkit.utils.misc.Regions;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.jetbrains.annotations.NotNull;

import java.util.EnumSet;
import java.util.Set;

public class BlockSpreadChallenge extends Setting {

  // Air and fluids are not blocks a player mined; the rest is unbreakable in survival.
  private static final Set<Material> NEVER_REPLACED = EnumSet.of(
    Material.AIR, Material.CAVE_AIR, Material.VOID_AIR,
    Material.WATER, Material.LAVA, Material.BUBBLE_COLUMN,
    Material.BEDROCK, Material.BARRIER, Material.LIGHT, Material.STRUCTURE_VOID,
    Material.END_PORTAL, Material.END_PORTAL_FRAME, Material.END_GATEWAY, Material.NETHER_PORTAL,
    Material.REINFORCED_DEEPSLATE,
    Material.COMMAND_BLOCK, Material.CHAIN_COMMAND_BLOCK, Material.REPEATING_COMMAND_BLOCK,
    Material.STRUCTURE_BLOCK, Material.JIGSAW, Material.TEST_BLOCK, Material.TEST_INSTANCE_BLOCK
  );

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onBreak(@NotNull BlockBreakEvent event) {
    if (!shouldExecuteEffect(event.getPlayer())) return;
    Block mined = event.getBlock();
    Material type = mined.getType();
    if (NEVER_REPLACED.contains(type)) return;

    for (Block neighbour : BlockUtils.getBlocksAroundBlock(mined)) {
      Regions.at(plugin, neighbour.getLocation(), () -> spreadInto(neighbour, type));
    }
  }

  static void spreadInto(@NotNull Block target, @NotNull Material type) {
    if (!canReplace(target.getType(), type)) return;
    // Containers would lose their items without dropping them.
    if (target.getState(false) instanceof Container) return;
    // Without physics, plants, torches and falling blocks stay where they spread to.
    target.setType(type, false);
  }

  static boolean canReplace(@NotNull Material target, @NotNull Material spreading) {
    return target != spreading && !NEVER_REPLACED.contains(target);
  }

}
