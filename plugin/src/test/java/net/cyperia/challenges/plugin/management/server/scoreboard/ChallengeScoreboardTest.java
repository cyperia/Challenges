package net.cyperia.challenges.plugin.management.server.scoreboard;

import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChallengeScoreboardTest {

  private static final Component A = Component.text("a");
  private static final Component B = Component.text("b");
  private static final Component C = Component.text("c");

  @Test
  void onlyLinesThatChangedAreSentAgain() {
    assertEquals(List.of(1), ChallengeScoreboard.changedLines(List.of(A, B, C), List.of(A, C, C)));
  }

  @Test
  void anUnchangedBoardSendsNothing() {
    assertEquals(List.of(), ChallengeScoreboard.changedLines(List.of(A, B), List.of(A, B)));
  }

  @Test
  void linesTheBoardDidNotHaveAreNew() {
    assertEquals(List.of(2, 3), ChallengeScoreboard.changedLines(List.of(A, B), List.of(A, B, C, A)));
  }

  @Test
  void aShorterBoardSendsNoLineOfItsOwn() {
    assertEquals(List.of(), ChallengeScoreboard.changedLines(List.of(A, B, C), List.of(A)));
  }

  @Test
  void aPassRunsAtOnceWhenTheLastOneIsLongEnoughAgo() {
    assertEquals(0, ChallengeScoreboard.delayTicks(1_000, 1_000 + ChallengeScoreboard.MIN_INTERVAL_MILLIS));
    assertEquals(0, ChallengeScoreboard.delayTicks(0, 60_000));
  }

  @Test
  void aPassRightAfterAnotherWaitsForTheRestOfTheInterval() {
    assertEquals(10, ChallengeScoreboard.delayTicks(1_000, 1_000));
    assertEquals(1, ChallengeScoreboard.delayTicks(1_000, 1_000 + ChallengeScoreboard.MIN_INTERVAL_MILLIS - 1));
  }

}
