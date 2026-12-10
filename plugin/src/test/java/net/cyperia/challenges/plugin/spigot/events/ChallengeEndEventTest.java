package net.cyperia.challenges.plugin.spigot.events;

import net.cyperia.challenges.plugin.management.server.ChallengeEndCause;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class ChallengeEndEventTest {

  @Test
  void carriesCauseWinnersAndSource() {
    Player winner = mock(Player.class);

    ChallengeEndEvent event = new ChallengeEndEvent(ChallengeEndCause.GOAL_REACHED, List.of(winner), ChallengeEndEvent.Source.GOAL);

    assertEquals(ChallengeEndCause.GOAL_REACHED, event.getCause());
    assertEquals(List.of(winner), event.getWinners());
    assertEquals(ChallengeEndEvent.Source.GOAL, event.getSource());
  }

  @Test
  void winnersAreACopyNobodyCanChange() {
    List<Player> winners = new ArrayList<>();
    ChallengeEndEvent event = new ChallengeEndEvent(ChallengeEndCause.TIMER_HIT_ZERO, winners, ChallengeEndEvent.Source.TIMER);

    winners.add(mock(Player.class));

    assertEquals(List.of(), event.getWinners());
    assertThrows(UnsupportedOperationException.class, () -> event.getWinners().add(null));
  }

}
