package net.cyperia.challenges.plugin.spigot.listener;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class JoinQuitMessagesTest {

  @Test
  void parsesTheThreeModes() {
    assertEquals(JoinQuitMessages.VANILLA, JoinQuitMessages.parse("vanilla"));
    assertEquals(JoinQuitMessages.NONE, JoinQuitMessages.parse("NONE"));
    assertEquals(JoinQuitMessages.CHALLENGES, JoinQuitMessages.parse("challenges"));
  }

  @Test
  void oldBooleansKeepTheirBehaviour() {
    assertEquals(JoinQuitMessages.CHALLENGES, JoinQuitMessages.parse("true"));
    assertEquals(JoinQuitMessages.VANILLA, JoinQuitMessages.parse("false"));
  }

  @Test
  void missingOrUnknownIsTheDefault() {
    assertEquals(JoinQuitMessages.CHALLENGES, JoinQuitMessages.parse(null));
    assertEquals(JoinQuitMessages.CHALLENGES, JoinQuitMessages.parse("whatever"));
  }
}
