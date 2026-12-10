package net.cyperia.challenges.plugin.challenges.type.abstraction;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class NetherPortalSpawnSettingTest {

  private final World overworldWorld = mock(World.class);
  private final World netherWorld = mock(World.class);

  @Test
  void portalWithoutStructureGround_isNotRemembered() {
    Map<Location, Location> pairs = new HashMap<>();
    assertNull(NetherPortalSpawnSetting.rememberPortal(pairs, new Location(overworldWorld, 10, 70, 10), null));
    assertTrue(pairs.isEmpty());
    assertNull(NetherPortalSpawnSetting.overworldPortalNear(pairs, new Location(netherWorld, 0, 64, 0)));
  }

  @Test
  void netherPortalNearStructure_leadsBackToItsOverworldPortal() {
    Map<Location, Location> pairs = new HashMap<>();
    Location overworld = new Location(overworldWorld, 10, 70, 10);
    Location nether = new Location(netherWorld, 200, 60, -40);
    assertEquals(nether, NetherPortalSpawnSetting.rememberPortal(pairs, overworld, nether));
    assertEquals(overworld, NetherPortalSpawnSetting.overworldPortalNear(pairs, new Location(netherWorld, 230, 60, -40)));
    assertNull(NetherPortalSpawnSetting.overworldPortalNear(pairs, new Location(netherWorld, 400, 60, -40)));
  }

}
