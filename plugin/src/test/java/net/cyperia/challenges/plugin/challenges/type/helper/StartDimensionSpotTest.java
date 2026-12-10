package net.cyperia.challenges.plugin.challenges.type.helper;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StartDimensionSpotTest {

  private static final Predicate<Block> NOT_MAGMA = ground -> ground.isSolid() && ground.getType() != Material.MAGMA_BLOCK;

  private final Map<List<Integer>, Material> types = new HashMap<>();
  private final World world = mock(World.class);

  StartDimensionSpotTest() {
    when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenAnswer(call -> {
      Material type = types.getOrDefault(List.of(call.<Integer>getArgument(0), call.<Integer>getArgument(1), call.<Integer>getArgument(2)), Material.NETHERRACK);
      Block block = mock(Block.class);
      when(block.getType()).thenReturn(type);
      when(block.isSolid()).thenReturn(type == Material.NETHERRACK || type == Material.MAGMA_BLOCK || type == Material.END_STONE);
      when(block.isEmpty()).thenReturn(type == Material.AIR);
      return block;
    });
  }

  @Test
  void solidRock_hasNoSpot() {
    assertNull(spot(0, 0, NOT_MAGMA));
  }

  @Test
  void cave_spotStandsOnItsFloor() {
    air(3, 70, 3);
    assertEquals(List.of(3, 70, 3), blocks(spot(0, 0, NOT_MAGMA)));
  }

  @Test
  void nearerTheMiddle_wins() {
    air(1, 50, 1);
    air(9, 90, 8);
    assertEquals(List.of(9, 90, 8), blocks(spot(0, 0, NOT_MAGMA)));
  }

  @Test
  void oneBlockHigh_orOverLavaOrMagma_isNoSpot() {
    types.put(List.of(8, 60, 8), Material.AIR);
    air(8, 80, 8);
    types.put(List.of(8, 79, 8), Material.LAVA);
    air(7, 100, 7);
    types.put(List.of(7, 99, 7), Material.MAGMA_BLOCK);
    assertNull(spot(0, 0, NOT_MAGMA));
  }

  @Test
  void otherChunk_searchesItsOwnBlocks() {
    air(-30, 70, 40);
    types.put(List.of(-30, 69, 40), Material.END_STONE);
    assertEquals(List.of(-30, 70, 40), blocks(spot(-2, 2, ground -> ground.getType() == Material.END_STONE)));
  }

  private Location spot(int chunkX, int chunkZ, Predicate<Block> ground) {
    return StartDimensionHelper.findStandingSpot(world, chunkX, chunkZ, 32, 120, ground);
  }

  private void air(int x, int y, int z) {
    types.put(List.of(x, y, z), Material.AIR);
    types.put(List.of(x, y + 1, z), Material.AIR);
  }

  private static List<Integer> blocks(Location location) {
    return List.of(location.getBlockX(), location.getBlockY(), location.getBlockZ());
  }

}
