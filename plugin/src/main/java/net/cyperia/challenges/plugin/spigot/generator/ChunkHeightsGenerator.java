package net.cyperia.challenges.plugin.spigot.generator;

import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.block.BlockState;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;
import org.bukkit.loot.Lootable;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class ChunkHeightsGenerator extends ChunkGenerator {

  // only upward, since a lowered chunk would lose its bedrock below the world; the overworld is about 164 blocks
  // from bedrock to surface, so neighbours can end up stacked above each other (see cap for the top)
  static final int MIN_OFFSET = 0, MAX_OFFSET = 224;
  public static final int SPAWN_X = 8, SPAWN_Z = 8;
  private static final NamespacedKey ENTITY_OFFSET = new NamespacedKey("challenges", "chunk_heights_offset");

  @Override
  public boolean shouldGenerateNoise(@NotNull WorldInfo worldInfo, @NotNull Random random, int chunkX, int chunkZ) {
    return true;
  }

  @Override
  public boolean shouldGenerateSurface(@NotNull WorldInfo worldInfo, @NotNull Random random, int chunkX, int chunkZ) {
    return true;
  }

  @Override
  public boolean shouldGenerateCaves(@NotNull WorldInfo worldInfo, @NotNull Random random, int chunkX, int chunkZ) {
    return true;
  }

  @Override
  public boolean shouldGenerateDecorations(@NotNull WorldInfo worldInfo, @NotNull Random random, int chunkX, int chunkZ) {
    return true;
  }

  @Override
  public boolean shouldGenerateMobs(@NotNull WorldInfo worldInfo, @NotNull Random random, int chunkX, int chunkZ) {
    return true;
  }

  @Override
  public boolean shouldGenerateStructures(@NotNull WorldInfo worldInfo, @NotNull Random random, int chunkX, int chunkZ) {
    return true;
  }

  // a populator and not ChunkData, so trees, ores and structures move with their chunk; passive mobs spawn
  // in the step after this one and land on the moved surface, structure mobs are moved by moveEntities
  @NotNull
  @Override
  public List<BlockPopulator> getDefaultPopulators(@NotNull World world) {
    return List.of(new BlockPopulator() {
      @Override
      public void populate(@NotNull WorldInfo worldInfo, @NotNull Random random, int chunkX, int chunkZ, @NotNull LimitedRegion region) {
        shift(worldInfo, chunkX, chunkZ, region);
      }
    });
  }

  @Nullable
  @Override
  public Location getFixedSpawnLocation(@NotNull World world, @NotNull Random random) {
    if (world.getEnvironment() != Environment.NORMAL) return null;
    return new Location(world, SPAWN_X + 0.5, world.getSeaLevel(), SPAWN_Z + 0.5);
  }

  static int offset(long seed, int chunkX, int chunkZ) {
    Random random = new Random(seed ^ (chunkX * 341873128712L + chunkZ * 132897987541L));
    return MIN_OFFSET + random.nextInt(MAX_OFFSET - MIN_OFFSET + 1);
  }

  // a chunk only rises as far as its highest block stays inside the world, so mountains move less than plains
  static int cap(int offset, int top, int maxHeight) {
    return Math.max(0, Math.min(offset, maxHeight - 1 - top));
  }

  private static void shift(@NotNull WorldInfo worldInfo, int chunkX, int chunkZ, @NotNull LimitedRegion region) {
    int minY = worldInfo.getMinHeight(), height = worldInfo.getMaxHeight() - minY;
    int minX = chunkX << 4, minZ = chunkZ << 4;
    int top = minY;
    for (int x = minX; x < minX + 16; x++) {
      for (int z = minZ; z < minZ + 16; z++) top = Math.max(top, region.getHighestBlockYAt(x, z));
    }
    int offset = cap(offset(worldInfo.getSeed(), chunkX, chunkZ), top, worldInfo.getMaxHeight());
    if (offset == 0) return;

    List<BlockState> blockEntities = new ArrayList<>();
    for (BlockState state : region.getTileEntities()) {
      if (state.getX() >> 4 == chunkX && state.getZ() >> 4 == chunkZ) blockEntities.add(state);
    }

    BlockData air = Material.AIR.createBlockData();
    BlockData[] column = new BlockData[height];
    for (int x = minX; x < minX + 16; x++) {
      for (int z = minZ; z < minZ + 16; z++) {
        for (int y = 0; y < height; y++) column[y] = region.getBlockData(x, minY + y, z);
        BlockData[] shifted = shiftColumn(column, offset, air);
        for (int y = 0; y < height; y++) {
          if (!shifted[y].equals(column[y])) region.setBlockData(x, minY + y, z, shifted[y]);
        }
      }
    }

    for (BlockState old : blockEntities) {
      int y = old.getY() + offset;
      if (y < minY || y >= minY + height) continue;
      restore(old, region.getBlockState(old.getX(), y, old.getZ()));
    }

    tagEntities(region, chunkX, chunkZ, offset);
  }

  // Paper refuses to teleport an entity during generation, so the structure mobs placed so far are only
  // marked here and moved by moveEntities once the chunk is loaded
  static void tagEntities(@NotNull LimitedRegion region, int chunkX, int chunkZ, int offset) {
    for (Entity entity : region.getEntities()) {
      Location at = entity.getLocation();
      if (at.getBlockX() >> 4 == chunkX && at.getBlockZ() >> 4 == chunkZ) {
        entity.getPersistentDataContainer().set(ENTITY_OFFSET, PersistentDataType.INTEGER, offset);
      }
    }
  }

  // Runs on the chunk's first load, when its generated entities are in the world
  public static void moveEntities(@NotNull Chunk chunk) {
    for (Entity entity : chunk.getEntities()) {
      PersistentDataContainer data = entity.getPersistentDataContainer();
      Integer offset = data.get(ENTITY_OFFSET, PersistentDataType.INTEGER);
      if (offset == null) continue;
      data.remove(ENTITY_OFFSET);
      entity.teleportAsync(entity.getLocation().add(0, offset, 0));
    }
  }

  // Moving a block moves its block data only; this carries over what generation put into the block entity
  // ponytail: loot tables and spawner mobs only; vault, trial spawner and sign contents fall back to their defaults
  private static void restore(@NotNull BlockState old, @NotNull BlockState moved) {
    if (old instanceof Lootable from && moved instanceof Lootable to && from.getLootTable() != null) {
      to.setLootTable(from.getLootTable(), from.getSeed());
      moved.update(true, false);
    } else if (old instanceof CreatureSpawner from && moved instanceof CreatureSpawner to && from.getSpawnedType() != null) {
      to.setSpawnedType(from.getSpawnedType());
      moved.update(true, false);
    }
  }

  // index 0 is the bottom of the world; what moves out of the column is lost and what opens up stays empty,
  // so a raised column floats on its own bedrock and a lowered one has no bottom left
  static <T> T @NotNull [] shiftColumn(T @NotNull [] column, int offset, @NotNull T empty) {
    T[] shifted = column.clone();
    for (int y = 0; y < column.length; y++) {
      int from = y - offset;
      shifted[y] = from < 0 || from >= column.length ? empty : column[from];
    }
    return shifted;
  }

}
