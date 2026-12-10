package net.cyperia.challenges.plugin.spigot.generator;

import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChunkHeightsGeneratorTest {

  private static final String[] COLUMN = {"bedrock", "stone", "dirt", "grass", "air"};

  @Test
  void raisingAColumnLeavesItFloatingOnItsBedrock() {
    assertArrayEquals(new String[] {"empty", "empty", "bedrock", "stone", "dirt"},
      ChunkHeightsGenerator.shiftColumn(COLUMN, 2, "empty"));
  }

  @Test
  void loweringAColumnCutsTheBottomAndOpensTheTop() {
    assertArrayEquals(new String[] {"dirt", "grass", "air", "empty", "empty"},
      ChunkHeightsGenerator.shiftColumn(COLUMN, -2, "empty"));
  }

  @Test
  void anUnmovedColumnStaysAsItIs() {
    assertArrayEquals(COLUMN, ChunkHeightsGenerator.shiftColumn(COLUMN, 0, "empty"));
  }

  @Test
  void aChunkKeepsItsOffsetAndNeighboursDiffer() {
    assertEquals(ChunkHeightsGenerator.offset(42, 3, -7), ChunkHeightsGenerator.offset(42, 3, -7));

    Set<Integer> offsets = new HashSet<>();
    for (int x = -10; x < 10; x++) {
      for (int z = -10; z < 10; z++) {
        int offset = ChunkHeightsGenerator.offset(42, x, z);
        assertTrue(offset >= ChunkHeightsGenerator.MIN_OFFSET && offset <= ChunkHeightsGenerator.MAX_OFFSET);
        offsets.add(offset);
      }
    }
    assertTrue(offsets.size() > 50);
  }

  @Test
  void structureMobsInTheChunkFollowItsOffset() {
    Entity inside = entity(new Location(null, 37.5, 70, -100.5));
    Entity neighbour = entity(new Location(null, 48.5, 70, -100.5));
    LimitedRegion region = mock(LimitedRegion.class);
    when(region.getEntities()).thenReturn(List.of(inside, neighbour));

    ChunkHeightsGenerator.tagEntities(region, 2, -7, 25);

    Chunk chunk = mock(Chunk.class);
    when(chunk.getEntities()).thenReturn(new Entity[] {inside, neighbour});
    ChunkHeightsGenerator.moveEntities(chunk);
    ChunkHeightsGenerator.moveEntities(chunk);

    verify(inside).teleportAsync(new Location(null, 37.5, 95, -100.5));
    verify(neighbour, never()).teleportAsync(any());
  }

  private static Entity entity(Location location) {
    Entity entity = mock(Entity.class);
    when(entity.getLocation()).thenAnswer(invocation -> location.clone());
    Map<Object, Object> values = new HashMap<>();
    PersistentDataContainer data = mock(PersistentDataContainer.class);
    when(entity.getPersistentDataContainer()).thenReturn(data);
    doAnswer(invocation -> values.put(invocation.getArgument(0), invocation.getArgument(2))).when(data).set(any(), eq(PersistentDataType.INTEGER), any());
    doAnswer(invocation -> values.remove(invocation.getArgument(0))).when(data).remove(any(NamespacedKey.class));
    when(data.get(any(), eq(PersistentDataType.INTEGER))).thenAnswer(invocation -> values.get(invocation.getArgument(0)));
    return entity;
  }

  @Test
  void aChunkNeverRisesOutOfTheWorld() {
    assertEquals(200, ChunkHeightsGenerator.cap(200, 70, 320));
    assertEquals(69, ChunkHeightsGenerator.cap(200, 250, 320));
    assertEquals(0, ChunkHeightsGenerator.cap(200, 319, 320));
  }

}
