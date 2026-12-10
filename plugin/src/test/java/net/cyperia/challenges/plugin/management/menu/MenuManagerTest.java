package net.cyperia.challenges.plugin.management.menu;

import net.cyperia.challenges.plugin.permission.ChallengesPermissions;
import org.bukkit.permissions.Permissible;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MenuManagerTest {

  @Test
  void everyoneMayChangeSettingsWhenNoPermissionIsRequired() {
    assertTrue(MenuManager.maySettingsChange(false, mock(Permissible.class)));
  }

  @Test
  void requiredPermissionGatesSettingsChanges() {
    Permissible without = mock(Permissible.class);
    Permissible with = mock(Permissible.class);
    when(with.hasPermission(ChallengesPermissions.MANAGE)).thenReturn(true);

    assertFalse(MenuManager.maySettingsChange(true, without));
    assertTrue(MenuManager.maySettingsChange(true, with));
  }


  @Test
  void lockedMenusAreMatchedByLowercaseKey() {
    assertEquals(Set.of("challenges", "goal"), MenuManager.lockedMenus(List.of(" Challenges ", "GOAL", "goal")));
  }

  @Test
  void noLockedMenusLockNothing() {
    assertEquals(Set.of(), MenuManager.lockedMenus(List.of()));
  }
}
