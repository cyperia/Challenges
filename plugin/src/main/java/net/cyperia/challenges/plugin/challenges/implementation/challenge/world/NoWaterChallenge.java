package net.cyperia.challenges.plugin.challenges.implementation.challenge.world;

import net.cyperia.challenges.plugin.challenges.type.abstraction.BlockPurgeChallenge;
import net.cyperia.challenges.plugin.utils.bukkit.misc.ChunkSet;
import net.cyperia.commons.bukkit.utils.misc.Regions;
import net.cyperia.commons.common.config.Document;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.jetbrains.annotations.NotNull;

import java.util.EnumSet;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Supplier;

public class NoWaterChallenge extends BlockPurgeChallenge {

  // Water plants are water blocks of their own: a player swims in them just the same.
  private static final Set<Material> WATER = EnumSet.of(
    Material.WATER, Material.BUBBLE_COLUMN, Material.KELP, Material.KELP_PLANT, Material.SEAGRASS, Material.TALL_SEAGRASS
  );

  // Chunks whose generated water is gone. Any water in them since then was put there by a player and stays.
  private final ChunkSet purged = new ChunkSet();

  @NotNull
  @Override
  protected BiPredicate<Material, Supplier<BlockData>> purgeFilter(@NotNull Chunk chunk) {
    return NoWaterChallenge::isWater;
  }

  private static boolean isWater(@NotNull Material type, @NotNull Supplier<BlockData> data) {
    if (WATER.contains(type)) return true;
    // No full opaque block is waterloggable, so they are skipped before the block data lookup.
    if (type.isAir() || type.isOccluding()) return false;
    return data.get() instanceof Waterlogged waterlogged && waterlogged.isWaterlogged();
  }

  @NotNull
  @Override
  protected BlockData replacementFor(@NotNull BlockData data) {
    if (!(data instanceof Waterlogged waterlogged)) return air;
    waterlogged.setWaterlogged(false);
    return waterlogged;
  }

  @Override
  protected boolean shouldSearch(@NotNull Chunk chunk) {
    return !purged.contains(chunk);
  }

  @Override
  protected void onChunkPurged(@NotNull Chunk chunk) {
    purged.add(chunk);
  }

  // Keyed on the source, since the block it would flow into is still empty when this fires: generated
  // water that is not removed yet must not spread meanwhile, a player's water flows as usual.
  @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
  public void onFlow(@NotNull BlockFromToEvent event) {
    if (!shouldExecuteEffect()) return;
    Block source = event.getBlock();
    if (isWater(source.getType(), source::getBlockData) && !purged.contains(source.getChunk())) event.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
  public void onMelt(@NotNull BlockFadeEvent event) {
    if (!shouldExecuteEffect()) return;
    if (event.getNewState().getType() != Material.WATER) return;
    event.setCancelled(true);
    event.getBlock().setType(Material.AIR);
  }

  // Breaking ice above a solid block leaves water behind, which happens after the event and fires none of its own.
  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onBreakIce(@NotNull BlockBreakEvent event) {
    if (!shouldExecuteEffect()) return;
    if (event.getBlock().getType() != Material.ICE) return;
    Block block = event.getBlock();
    Regions.nextTick(plugin, block.getLocation(), () -> {
      if (block.getType() == Material.WATER) block.setType(Material.AIR);
    });
  }

  @Override
  public void writeGameState(@NotNull Document document) {
    super.writeGameState(document);
    purged.writeGameState(document, "purged");
  }

  @Override
  public void loadGameState(@NotNull Document document) {
    super.loadGameState(document);
    purged.loadGameState(document, "purged");
  }

}
