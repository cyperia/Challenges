package net.cyperia.challenges.plugin.management.scheduler.timer;

import net.cyperia.challenges.plugin.ChallengeAPI;
import net.cyperia.challenges.plugin.Challenges;
import net.cyperia.challenges.plugin.content.i18n.MessageKey;
import org.bukkit.Bukkit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class ChallengeTimerResumeTest {

  private MockedStatic<Challenges> challenges;
  private MockedStatic<Bukkit> bukkit;
  private MockedStatic<ChallengeAPI> api;
  private MockedStatic<MessageKey> messages;
  private ChallengeTimer timer;

  @BeforeEach
  void setUp() throws ReflectiveOperationException {
    challenges = mockStatic(Challenges.class, RETURNS_DEEP_STUBS);
    bukkit = mockStatic(Bukkit.class);
    api = mockStatic(ChallengeAPI.class, RETURNS_DEEP_STUBS);
    messages = mockStatic(MessageKey.class, RETURNS_DEEP_STUBS);
    bukkit.when(Bukkit::isGlobalTickThread).thenReturn(true);
    // Built without its constructor, which reads the whole plugin config
    timer = mock(ChallengeTimer.class, CALLS_REAL_METHODS);
    doNothing().when(timer).updateActionbar();
    Field paused = ChallengeTimer.class.getDeclaredField("paused");
    paused.setAccessible(true);
    paused.set(timer, true);
  }

  @AfterEach
  void tearDown() {
    messages.close();
    api.close();
    bukkit.close();
    challenges.close();
  }

  @Test
  void aQuietResumeStartsTheTimerWithoutTellingAnyone() {
    timer.resume(false);

    assertFalse(timer.isPaused());
    messages.verify(() -> MessageKey.of(anyString()), never());
    verify(Challenges.getInstance().getScheduler()).fireTimerStatusChange();
  }

  @Test
  void aResumeAnnouncesTheStart() {
    timer.resume();

    assertFalse(timer.isPaused());
    messages.verify(() -> MessageKey.of("timer.messages.started"));
    verify(Challenges.getInstance().getTitleManager()).sendTimerStatusTitle(any());
  }

}
