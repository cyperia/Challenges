package net.cyperia.challenges.plugin.challenges.implementation.challenge.world;

import net.cyperia.challenges.plugin.challenges.type.abstraction.Setting;
import net.cyperia.challenges.plugin.utils.misc.BlockUtils;
import net.cyperia.commons.bukkit.utils.misc.Regions;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.type.Bed;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.block.data.type.TrapDoor;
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
    // A single placed block of a bed, door or tall plant is only one half of it.
    if (isTwoPart(mined.getBlockData())) return;

    for (Block neighbour : BlockUtils.getBlocksAroundBlock(mined)) {
      Regions.at(plugin, neighbour.getLocation(), () -> spreadInto(neighbour, type, mined));
    }
  }

  static void spreadInto(@NotNull Block target, @NotNull Material type, @NotNull Block mined) {
    if (!canReplace(target.getType(), type)) return;
    // Containers would lose their items without dropping them.
    if (target.getState(false) instanceof Container) return;
    Block otherHalf = otherHalf(target);
    // Physics off only skips updates from this change: the mined block's removal right after still updates
    // every neighbour, so unsupported plants and torches drop and sand or gravel above the hole falls.
    target.setType(type, false);
    if (otherHalf == null) return;
    // Without physics the other half would float; when it touches the mined block it is spread into as well.
    otherHalf.setType(touches(otherHalf, mined) ? type : Material.AIR, false);
  }

  static boolean isTwoPart(BlockData data) {
    if (data instanceof Bed) return true;
    // Stairs and trapdoors use the top/bottom half only for their placement.
    return data instanceof Bisected && !(data instanceof Stairs) && !(data instanceof TrapDoor);
  }

  static Block otherHalf(@NotNull Block block) {
    BlockData data = block.getBlockData();
    if (!isTwoPart(data)) return null;
    Block other;
    if (data instanceof Bed bed) {
      other = block.getRelative(bed.getPart() == Bed.Part.HEAD ? bed.getFacing().getOppositeFace() : bed.getFacing());
    } else {
      other = block.getRelative(((Bisected) data).getHalf() == Bisected.Half.TOP ? BlockFace.DOWN : BlockFace.UP);
    }
    return other.getType() == block.getType() ? other : null;
  }

  private static boolean touches(@NotNull Block a, @NotNull Block b) {
    return Math.abs(a.getX() - b.getX()) + Math.abs(a.getY() - b.getY()) + Math.abs(a.getZ() - b.getZ()) == 1;
  }

  static boolean canReplace(@NotNull Material target, @NotNull Material spreading) {
    return target != spreading && !NEVER_REPLACED.contains(target);
  }

}
