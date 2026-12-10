package net.cyperia.challenges.plugin.challenges.type.abstraction;

import net.cyperia.challenges.plugin.challenges.type.abstraction.BlockPurgeChallenge.Purge;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BlockPurgeFindTest {

  private static final int HEIGHT = 6;
  private static final boolean[] NO_NEIGHBOURS = new boolean[4];

  private final Map<List<Integer>, Material> blocks = new HashMap<>();
  private final ChunkSnapshot snapshot = mock(ChunkSnapshot.class);

  BlockPurgeFindTest() {
    when(snapshot.getBlockType(anyInt(), anyInt(), anyInt())).thenAnswer(call ->
      blocks.getOrDefault(List.of(call.<Integer>getArgument(0), call.<Integer>getArgument(1), call.<Integer>getArgument(2)), Material.AIR));
  }

  @Test
  void onlyCellsTouchingAStayingBlockGetUpdates() {
    // A water column on stone with a lily pad on top.
    blocks.put(List.of(5, 0, 5), Material.STONE);
    for (int y = 1; y <= 3; y++) blocks.put(List.of(5, y, 5), Material.WATER);
    blocks.put(List.of(5, 4, 5), Material.LILY_PAD);

    Purge purge = find(NO_NEIGHBOURS);

    assertEquals(3, purge.cells().length);
    assertFalse(updates(purge, 5, 1, 5), "the stone below does not care");
    assertFalse(updates(purge, 5, 2, 5), "water above and below, air around");
    assertTrue(updates(purge, 5, 3, 5), "carries the lily pad");
  }

  @Test
  void fallingBlockOnTop_getsAnUpdate_butNotOneBeside() {
    blocks.put(List.of(5, 2, 5), Material.WATER);
    blocks.put(List.of(5, 3, 5), Material.SAND);
    blocks.put(List.of(8, 2, 8), Material.WATER);
    blocks.put(List.of(9, 2, 8), Material.SAND);

    Purge purge = find(NO_NEIGHBOURS);

    assertTrue(updates(purge, 5, 2, 5));
    assertFalse(updates(purge, 8, 2, 8));
  }

  @Test
  void chunkEdge_updatesOnlyIntoALoadedNeighbour() {
    blocks.put(List.of(0, 2, 5), Material.WATER);

    assertFalse(updates(find(NO_NEIGHBOURS), 0, 2, 5));
    assertTrue(updates(find(new boolean[]{true, false, false, false}), 0, 2, 5));
  }

  private Purge find(boolean[] loadedSides) {
    return BlockPurgeChallenge.findPurge(snapshot, 0, HEIGHT, loadedSides, (type, data) -> type == Material.WATER,
      (staying, onTop) -> staying == Material.LILY_PAD || (onTop && staying == Material.SAND));
  }

  private static boolean updates(Purge purge, int x, int y, int z) {
    return purge.updates().get((x * 16 + z) * HEIGHT + y);
  }

}
