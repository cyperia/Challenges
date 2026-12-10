package net.cyperia.challenges.plugin.management.server.scoreboard;

import io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler;
import net.cyperia.challenges.plugin.ChallengeAPI;
import net.cyperia.challenges.plugin.Challenges;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ChallengeBossBarTest {

  private MockedStatic<Challenges> challenges;
  private MockedStatic<Bukkit> bukkit;
  private MockedStatic<ChallengeAPI> api;
  private final GlobalRegionScheduler global = mock(GlobalRegionScheduler.class);
  private final ChallengeBossBar bossbar = new ChallengeBossBar();

  @BeforeEach
  void setUp() {
    challenges = mockStatic(Challenges.class, RETURNS_DEEP_STUBS);
    bukkit = mockStatic(Bukkit.class);
    api = mockStatic(ChallengeAPI.class);
    bukkit.when(Bukkit::getGlobalRegionScheduler).thenReturn(global);
    when(Challenges.getInstance().isEnabled()).thenReturn(true);
    when(Challenges.getInstance().getScoreboardManager().isShown(bossbar)).thenReturn(true);
    bossbar.setContent((bar, _) -> bar.setTitle(Component.text("bar")));
  }

  @AfterEach
  void tearDown() {
    api.close();
    bukkit.close();
    challenges.close();
  }

  @Test
  void aPlayerWhoLeftIsForgotten() {
    Player player = player();

    bossbar.update(player);
    assertEquals(1, bossbar.countTracked());

    bossbar.applyHide(player);
    assertEquals(0, bossbar.countTracked());
  }

  @Test
  void rejoiningNeverPilesUpBars() {
    UUID id = UUID.randomUUID();
    for (int i = 0; i < 5; i++) {
      Player session = player();
      when(session.getUniqueId()).thenReturn(id);
      bossbar.update(session);
      bossbar.applyHide(session);
    }

    assertEquals(0, bossbar.countTracked());
  }

  @Test
  void anUpdateQueuedBeforeTheQuitDoesNotTrackThePlayerAgain() {
    Player player = player();
    when(player.isOnline()).thenReturn(false);

    bossbar.update(player);

    assertEquals(0, bossbar.countTracked());
  }

  @Test
  void updatesWithinOneTickAreOnePass() {
    bossbar.update();
    bossbar.update();
    bossbar.update();

    verify(global, times(1)).run(any(), any(Consumer.class));
  }

  private static Player player() {
    Player player = mock(Player.class);
    when(player.getUniqueId()).thenReturn(UUID.randomUUID());
    when(player.isOnline()).thenReturn(true);
    when(player.getName()).thenReturn("player");
    return player;
  }

}
