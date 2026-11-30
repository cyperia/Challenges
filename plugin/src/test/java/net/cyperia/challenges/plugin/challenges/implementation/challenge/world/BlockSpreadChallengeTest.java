package net.cyperia.challenges.plugin.challenges.implementation.challenge.world;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BlockSpreadChallengeTest {

  @Test
  void solidAndInstaBreakBlocksAreReplaced() {
    assertTrue(BlockSpreadChallenge.canReplace(Material.DIRT, Material.CRAFTING_TABLE));
    assertTrue(BlockSpreadChallenge.canReplace(Material.STONE, Material.SHORT_GRASS));
    assertTrue(BlockSpreadChallenge.canReplace(Material.TORCH, Material.OAK_LOG));
  }

  @Test
  void airFluidsAndUnbreakableBlocksStay() {
    assertFalse(BlockSpreadChallenge.canReplace(Material.AIR, Material.CRAFTING_TABLE));
    assertFalse(BlockSpreadChallenge.canReplace(Material.CAVE_AIR, Material.CRAFTING_TABLE));
    assertFalse(BlockSpreadChallenge.canReplace(Material.WATER, Material.CRAFTING_TABLE));
    assertFalse(BlockSpreadChallenge.canReplace(Material.BEDROCK, Material.CRAFTING_TABLE));
    assertFalse(BlockSpreadChallenge.canReplace(Material.END_PORTAL_FRAME, Material.CRAFTING_TABLE));
  }

  @Test
  void sameTypeIsLeftAlone() {
    assertFalse(BlockSpreadChallenge.canReplace(Material.DIRT, Material.DIRT));
  }

  @Test
  void spreadSetsTheTypeWithoutPhysics() {
    Block dirt = block(Material.DIRT, mock(BlockState.class));

    BlockSpreadChallenge.spreadInto(dirt, Material.CRAFTING_TABLE);

    verify(dirt).setType(Material.CRAFTING_TABLE, false);
  }

  @Test
  void containersKeepTheirItems() {
    Block chest = block(Material.CHEST, mock(Chest.class));

    BlockSpreadChallenge.spreadInto(chest, Material.CRAFTING_TABLE);

    verify(chest, never()).setType(any(Material.class), anyBoolean());
  }

  private static Block block(Material type, BlockState state) {
    Block block = mock(Block.class);
    when(block.getType()).thenReturn(type);
    when(block.getState(false)).thenReturn(state);
    return block;
  }

}
