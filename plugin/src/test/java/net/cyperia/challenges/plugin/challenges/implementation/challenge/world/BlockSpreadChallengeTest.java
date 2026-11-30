package net.cyperia.challenges.plugin.challenges.implementation.challenge.world;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.type.Bed;
import org.bukkit.block.data.type.Door;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.block.data.type.TrapDoor;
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

    BlockSpreadChallenge.spreadInto(dirt, Material.CRAFTING_TABLE, mock(Block.class));

    verify(dirt).setType(Material.CRAFTING_TABLE, false);
  }

  @Test
  void containersKeepTheirItems() {
    Block chest = block(Material.CHEST, mock(Chest.class));

    BlockSpreadChallenge.spreadInto(chest, Material.CRAFTING_TABLE, mock(Block.class));

    verify(chest, never()).setType(any(Material.class), anyBoolean());
  }

  @Test
  void bedsDoorsAndTallPlantsAreTwoPart() {
    assertTrue(BlockSpreadChallenge.isTwoPart(mock(Bed.class)));
    assertTrue(BlockSpreadChallenge.isTwoPart(mock(Door.class)));
    assertTrue(BlockSpreadChallenge.isTwoPart(mock(Bisected.class)));
  }

  @Test
  void stairsTrapdoorsAndPlainBlocksAreNot() {
    assertFalse(BlockSpreadChallenge.isTwoPart(mock(Stairs.class)));
    assertFalse(BlockSpreadChallenge.isTwoPart(mock(TrapDoor.class)));
    assertFalse(BlockSpreadChallenge.isTwoPart(mock(BlockData.class)));
  }

  @Test
  void theOtherHalfOfADoorIsCleared() {
    Door bottomData = mock(Door.class);
    when(bottomData.getHalf()).thenReturn(Bisected.Half.BOTTOM);
    Block bottom = block(Material.OAK_DOOR, mock(BlockState.class), bottomData, 0, 0, 1);
    Block top = block(Material.OAK_DOOR, mock(BlockState.class), mock(Door.class), 0, 1, 1);
    when(bottom.getRelative(BlockFace.UP)).thenReturn(top);

    BlockSpreadChallenge.spreadInto(bottom, Material.DIRT, at(0, 0, 0));

    verify(bottom).setType(Material.DIRT, false);
    verify(top).setType(Material.AIR, false);
  }

  @Test
  void theOtherHalfOfABedTouchingTheMinedBlockIsSpreadInto() {
    Bed headData = mock(Bed.class);
    when(headData.getPart()).thenReturn(Bed.Part.HEAD);
    when(headData.getFacing()).thenReturn(BlockFace.EAST);
    Block head = block(Material.RED_BED, mock(BlockState.class), headData, 1, 0, 0);
    Block foot = block(Material.RED_BED, mock(BlockState.class), mock(Bed.class), 0, 0, 0);
    when(head.getRelative(BlockFace.WEST)).thenReturn(foot);

    BlockSpreadChallenge.spreadInto(head, Material.DIRT, at(0, 1, 0));

    verify(head).setType(Material.DIRT, false);
    verify(foot).setType(Material.DIRT, false);
  }

  private static Block block(Material type, BlockState state, BlockData data, int x, int y, int z) {
    Block block = block(type, state);
    when(block.getBlockData()).thenReturn(data);
    when(block.getX()).thenReturn(x);
    when(block.getY()).thenReturn(y);
    when(block.getZ()).thenReturn(z);
    return block;
  }

  private static Block at(int x, int y, int z) {
    return block(Material.STONE, mock(BlockState.class), mock(BlockData.class), x, y, z);
  }

  private static Block block(Material type, BlockState state) {
    Block block = mock(Block.class);
    when(block.getType()).thenReturn(type);
    when(block.getState(false)).thenReturn(state);
    return block;
  }

}
