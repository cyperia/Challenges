package net.cyperia.challenges.plugin.utils.misc;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BlockUtilsSafeLocationTest {

  private static BlockUtils.SpotTest only(int[]... spots) {
    Set<String> safe = new java.util.HashSet<>();
    for (int[] spot : spots) safe.add(spot[0] + "," + spot[1] + "," + spot[2]);
    return (x, y, z) -> safe.contains(x + "," + y + "," + z);
  }

  @Test
  void theSpotItselfWinsWhenItIsSafe() {
    assertArrayEquals(new int[]{3, 10, 3}, BlockUtils.nearestMatching(3, 10, 3, 8, 0, 100, only(new int[]{3, 10, 3}, new int[]{4, 10, 3})));
  }

  @Test
  void theNearestSpotWinsOverOneInTheSameShell() {
    // both lie on the shell two blocks out, the straight one is nearer than the diagonal one
    int[] found = BlockUtils.nearestMatching(0, 50, 0, 8, 0, 100, only(new int[]{2, 52, 2}, new int[]{0, 52, 0}));
    assertArrayEquals(new int[]{0, 52, 0}, found);
  }

  @Test
  void aNearerSpotInTheNextShellBeatsADiagonalOne() {
    // the corner of shell three is about 5.2 away, the face of shell four only 4
    int[] found = BlockUtils.nearestMatching(0, 50, 0, 8, 0, 100, only(new int[]{3, 53, 3}, new int[]{4, 50, 0}));
    assertArrayEquals(new int[]{4, 50, 0}, found);
  }

  @Test
  void nothingBeyondTheRadiusOrOutsideTheWorld() {
    assertNull(BlockUtils.nearestMatching(0, 50, 0, 5, 0, 100, only(new int[]{6, 50, 0})));
    assertNull(BlockUtils.nearestMatching(0, 2, 0, 5, 0, 100, only(new int[]{0, -1, 0})));
  }

}
