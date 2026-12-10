package net.cyperia.commons.bukkit.utils.chat;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.event.EventHandler;
import org.junit.jupiter.api.Test;

class ChatInputListenerTest {

  @Test
  void aChatMessageCancelledEarlierIsNotTakenAsInput() throws NoSuchMethodException {
    EventHandler handler = ChatInputListener.class.getMethod("onChat", AsyncChatEvent.class)
      .getAnnotation(EventHandler.class);

    assertTrue(handler.ignoreCancelled());
  }
}
