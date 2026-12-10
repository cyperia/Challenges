package net.cyperia.commons.bukkit.utils.animation;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class SoundSampleTest {

  @Test
  void aBroadcastPlaysOnEveryPlayerWithoutReadingWhereTheyAre() {
    Player near = mock(Player.class);
    Player far = mock(Player.class);
    Sound sound = mock(Sound.class);
    SoundSample sample = new SoundSample().addSound(sound, 0.5f, 2);

    try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
      bukkit.when(Bukkit::getOnlinePlayers).thenReturn(List.of(near, far));
      sample.broadcast();
    }

    for (Player player : List.of(near, far)) {
      verify(player).playSound(player, sound, 0.5f, 2f);
      verify(player, never()).getLocation();
      verify(player, never()).playSound(any(Location.class), eq(sound), anyFloat(), anyFloat());
    }
  }

}
