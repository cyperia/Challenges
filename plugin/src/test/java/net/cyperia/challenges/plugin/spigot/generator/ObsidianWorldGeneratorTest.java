package net.cyperia.challenges.plugin.spigot.generator;

import org.bukkit.ChunkSnapshot;
import org.bukkit.Material;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ObsidianWorldGeneratorTest {

  @Test
  void turnsEverySolidBlockIntoObsidian() {
    assertTrue(ObsidianWorldGenerator.becomesObsidian(Material.STONE));
    assertTrue(ObsidianWorldGenerator.becomesObsidian(Material.BEDROCK));
    assertTrue(ObsidianWorldGenerator.becomesObsidian(Material.OAK_LOG));
    assertTrue(ObsidianWorldGenerator.becomesObsidian(Material.CHEST));
  }

  @Test
  void keepsLiquidsPortalsAndSpawners() {
    assertFalse(ObsidianWorldGenerator.becomesObsidian(Material.WATER));
    assertFalse(ObsidianWorldGenerator.becomesObsidian(Material.LAVA));
    assertFalse(ObsidianWorldGenerator.becomesObsidian(Material.SPAWNER));
    assertFalse(ObsidianWorldGenerator.becomesObsidian(Material.TRIAL_SPAWNER));
    assertFalse(ObsidianWorldGenerator.becomesObsidian(Material.END_PORTAL_FRAME));
    assertFalse(ObsidianWorldGenerator.becomesObsidian(Material.NETHER_PORTAL));
  }

  @Test
  void leavesAirAlone() {
    assertFalse(ObsidianWorldGenerator.becomesObsidian(Material.AIR));
    assertFalse(ObsidianWorldGenerator.becomesObsidian(Material.CAVE_AIR));
  }

  @Test
  void findsTheLeftoversOfAChunkAndSkipsEmptySections() {
    ChunkSnapshot snapshot = mock(ChunkSnapshot.class);
    when(snapshot.getBlockType(anyInt(), anyInt(), anyInt())).thenReturn(Material.OBSIDIAN);
    when(snapshot.getBlockType(3, -63, 5)).thenReturn(Material.OAK_LEAVES);
    when(snapshot.getBlockType(15, -33, 15)).thenReturn(Material.WATER);
    when(snapshot.isSectionEmpty(1)).thenReturn(true);

    assertArrayEquals(new int[] {1 << 8 | 5 << 4 | 3}, new ObsidianWorldGenerator().leftovers(snapshot, -64, -16));
    verify(snapshot, never()).getBlockType(anyInt(), eq(-48), anyInt());
  }

  @Test
  void convertsOnlyTheBlocksOfItsOwnChunk() {
    WorldInfo worldInfo = mock(WorldInfo.class);
    when(worldInfo.getMinHeight()).thenReturn(0);
    when(worldInfo.getMaxHeight()).thenReturn(2);
    LimitedRegion region = mock(LimitedRegion.class);
    when(region.getType(anyInt(), anyInt(), anyInt())).thenReturn(Material.AIR);
    when(region.getType(17, 1, -3)).thenReturn(Material.STONE);
    when(region.getType(18, 0, -3)).thenReturn(Material.WATER);

    new ObsidianWorldGenerator().convert(worldInfo, 1, -1, region);

    verify(region).setType(17, 1, -3, Material.OBSIDIAN);
    verify(region, never()).setType(18, 0, -3, Material.OBSIDIAN);
    // chunk 1 -1 spans x 16 to 31 and z -16 to -1
    verify(region, never()).getType(eq(15), anyInt(), anyInt());
    verify(region, never()).getType(eq(32), anyInt(), anyInt());
    verify(region, never()).getType(anyInt(), anyInt(), eq(0));
    verify(region, never()).getType(anyInt(), eq(2), anyInt());
  }

}
