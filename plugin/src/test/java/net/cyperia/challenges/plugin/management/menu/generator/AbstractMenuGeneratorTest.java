package net.cyperia.challenges.plugin.management.menu.generator;

import io.papermc.paper.threadedregions.scheduler.EntityScheduler;
import net.cyperia.challenges.plugin.Challenges;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AbstractMenuGeneratorTest {

  @Test
  void aRefreshFromAnotherThreadRendersOnTheViewersThread() {
    try (MockedStatic<Challenges> challenges = mockStatic(Challenges.class, RETURNS_DEEP_STUBS);
         MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
      challenges.when(() -> Challenges.getInstance().isEnabled()).thenReturn(true);
      Player viewer = mock(Player.class, RETURNS_DEEP_STUBS);
      EntityScheduler scheduler = mock(EntityScheduler.class);
      when(viewer.getScheduler()).thenReturn(scheduler);
      when(scheduler.execute(any(), any(), any(), anyLong())).thenReturn(true);
      bukkit.when(() -> Bukkit.isOwnedByCurrentRegion(viewer)).thenReturn(false);
      AbstractMenuGenerator generator = mock(AbstractMenuGenerator.class, CALLS_REAL_METHODS);
      doReturn(List.of(viewer)).when(generator).retrieveViewers();

      generator.updatePages();

      verify(generator, never()).getPageCount(viewer);
      ArgumentCaptor<Runnable> render = ArgumentCaptor.forClass(Runnable.class);
      verify(scheduler).execute(any(), render.capture(), isNull(), eq(1L));
      render.getValue().run();
      verify(generator).getPageCount(viewer);
    }
  }

}
