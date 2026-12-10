package net.cyperia.challenges.plugin.management.server;

import net.cyperia.challenges.plugin.ChallengeAPI;
import net.cyperia.challenges.plugin.Challenges;
import net.cyperia.challenges.plugin.challenges.custom.settings.ChallengeExecutionData;
import net.cyperia.challenges.plugin.challenges.custom.settings.action.impl.WinChallengeAction;
import net.cyperia.challenges.plugin.management.scheduler.timer.ChallengeTimer;
import net.cyperia.challenges.plugin.spigot.events.ChallengeEndEvent.Source;
import net.cyperia.commons.bukkit.utils.logging.Logger;
import org.bukkit.Bukkit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

class EndSourceTest {

  private MockedStatic<Challenges> challenges;
  private MockedStatic<Bukkit> bukkit;
  private MockedStatic<Logger> logger;
  private MockedStatic<ChallengeAPI> api;

  @BeforeEach
  void setUp() {
    challenges = mockStatic(Challenges.class, RETURNS_DEEP_STUBS);
    bukkit = mockStatic(Bukkit.class);
    logger = mockStatic(Logger.class);
    api = mockStatic(ChallengeAPI.class);
    bukkit.when(Bukkit::isGlobalTickThread).thenReturn(true);
  }

  @AfterEach
  void tearDown() {
    api.close();
    logger.close();
    bukkit.close();
    challenges.close();
  }

  @Test
  void aCustomWinActionEndsWithTheCustomActionSource() throws ReflectiveOperationException {
    WinChallengeAction action = mock(WinChallengeAction.class, CALLS_REAL_METHODS);
    Field winner = WinChallengeAction.class.getDeclaredField("winner");
    winner.setAccessible(true);
    winner.set(action, new CopyOnWriteArrayList<>());

    action.execute(mock(ChallengeExecutionData.class), Map.of());

    api.verify(() -> ChallengeAPI.endChallenge(
      org.mockito.ArgumentMatchers.eq(ChallengeEndCause.GOAL_REACHED), any(), org.mockito.ArgumentMatchers.eq(Source.CUSTOM_ACTION)));
  }

  @Test
  void aTimerHittingZeroEndsWithTheTimerSource() throws ReflectiveOperationException {
    ChallengeTimer timer = mock(ChallengeTimer.class, CALLS_REAL_METHODS);
    set(timer, "countingUp", false);
    set(timer, "time", 1L);

    timer.incrementTimerSecond();

    api.verify(() -> ChallengeAPI.endChallenge(
      org.mockito.ArgumentMatchers.eq(ChallengeEndCause.TIMER_HIT_ZERO), isNull(), org.mockito.ArgumentMatchers.eq(Source.TIMER)));
  }

  private static void set(ChallengeTimer timer, String name, Object value) throws ReflectiveOperationException {
    Field field = ChallengeTimer.class.getDeclaredField(name);
    field.setAccessible(true);
    field.set(timer, value);
  }

}
