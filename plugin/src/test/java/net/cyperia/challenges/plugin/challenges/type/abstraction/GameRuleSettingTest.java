package net.cyperia.challenges.plugin.challenges.type.abstraction;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class GameRuleSettingTest {

  private final World world = mock(World.class);
  private MockedStatic<Bukkit> bukkit;

  @BeforeEach
  void mockServer() {
    bukkit = mockStatic(Bukkit.class);
    bukkit.when(Bukkit::getWorlds).thenReturn(List.of(world));
  }

  @AfterEach
  void closeServer() {
    bukkit.close();
  }

  @Test
  void shutdownOnTheGlobalThreadRestoresTheRule() {
    bukkit.when(Bukkit::isGlobalTickThread).thenReturn(true);
    GameRuleSetting setting = enabledKeepInventory();

    setting.handleShutdown();

    verify(world).setGameRule(isNull(), eq(false));
  }

  @Test
  void shutdownOffTheGlobalThreadLeavesTheRule() {
    bukkit.when(Bukkit::isGlobalTickThread).thenReturn(false);
    bukkit.when(Bukkit::isPrimaryThread).thenReturn(true);
    bukkit.when(Bukkit::isStopping).thenReturn(true);
    GameRuleSetting setting = enabledKeepInventory();

    setting.handleShutdown();

    verify(world, never()).setGameRule(any(), anyBoolean());
  }

  @Test
  void enablingSetsTheEnabledValue() {
    bukkit.when(Bukkit::isGlobalTickThread).thenReturn(true);
    GameRuleSetting setting = new GameRuleSetting(null, false) {
    };

    setting.onEnable();

    verify(world).setGameRule(isNull(), eq(false));
  }

  private GameRuleSetting enabledKeepInventory() {
    GameRuleSetting setting = new GameRuleSetting(null, true) {
    };
    setting.enabled = true;
    return setting;
  }

}
