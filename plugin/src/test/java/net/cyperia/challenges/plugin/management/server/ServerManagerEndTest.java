package net.cyperia.challenges.plugin.management.server;

import net.cyperia.challenges.plugin.ChallengeAPI;
import net.cyperia.challenges.plugin.Challenges;
import net.cyperia.challenges.plugin.spigot.events.ChallengeEndEvent;
import net.cyperia.challenges.plugin.spigot.events.ChallengeEndEvent.Source;
import net.cyperia.commons.bukkit.utils.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ServerManagerEndTest {

  private final PluginManager pluginManager = mock(PluginManager.class);
  private MockedStatic<Challenges> challenges;
  private MockedStatic<Bukkit> bukkit;
  private MockedStatic<Logger> logger;
  private MockedStatic<ChallengeAPI> api;
  private ServerManager manager;

  @BeforeEach
  void setUp() {
    challenges = mockStatic(Challenges.class, RETURNS_DEEP_STUBS);
    bukkit = mockStatic(Bukkit.class);
    logger = mockStatic(Logger.class);
    api = mockStatic(ChallengeAPI.class, RETURNS_DEEP_STUBS);
    bukkit.when(Bukkit::isGlobalTickThread).thenReturn(true);
    bukkit.when(Bukkit::getPluginManager).thenReturn(pluginManager);
    manager = new ServerManager();
  }

  @AfterEach
  void tearDown() {
    api.close();
    logger.close();
    bukkit.close();
    challenges.close();
  }

  @Test
  void aGoalEndFiresTheEventWithTheGoalSource() {
    Player winner = mock(Player.class);

    manager.endChallenge(ChallengeEndCause.GOAL_REACHED, () -> List.of(winner));

    ChallengeEndEvent event = fired(ChallengeEndEvent.class, 1);
    assertEquals(ChallengeEndCause.GOAL_REACHED, event.getCause());
    assertEquals(Source.GOAL, event.getSource());
    assertEquals(List.of(winner), event.getWinners());
  }

  @Test
  void anExplicitSourceReachesTheEvent() {
    manager.endChallenge(ChallengeEndCause.GOAL_REACHED, List::of, Source.CUSTOM_ACTION);
    manager.endChallenge(ChallengeEndCause.TIMER_HIT_ZERO, null, Source.TIMER);

    List<Source> sources = fireds(ChallengeEndEvent.class, 2).stream().map(ChallengeEndEvent::getSource).toList();
    assertEquals(List.of(Source.CUSTOM_ACTION, Source.TIMER), sources);
  }

  @Test
  void theEventFiresAfterTheTimerPause() {
    manager.endChallenge(ChallengeEndCause.GOAL_FAILED, null);

    org.mockito.InOrder order = org.mockito.Mockito.inOrder(
      Challenges.getInstance().getChallengeTimer(), pluginManager);
    order.verify(Challenges.getInstance().getChallengeTimer()).pause(false);
    order.verify(pluginManager).callEvent(any(ChallengeEndEvent.class));
  }

  @Test
  void noEventFiresWhileThePausedTimerRefusesTheEnd() {
    api.when(ChallengeAPI::isPaused).thenReturn(true);

    manager.endChallenge(ChallengeEndCause.GOAL_REACHED, null);

    verify(pluginManager, times(0)).callEvent(any());
  }

  private <T extends Event> T fired(Class<T> type, int times) {
    return fireds(type, times).getLast();
  }

  private <T extends Event> List<T> fireds(Class<T> type, int times) {
    ArgumentCaptor<T> captor = ArgumentCaptor.forClass(type);
    verify(pluginManager, times(times)).callEvent(captor.capture());
    return captor.getAllValues();
  }

}
