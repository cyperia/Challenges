package net.cyperia.challenges.plugin.spigot.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;

import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

class CollectionFindEventTest {

  @Test
  void aComponentTargetReadsTheSameForEveryViewer() {
    Component title = Component.text("We Need to Go Deeper");
    CollectionFindEvent event = new CollectionFindEvent(CollectionFindEvent.Type.ADVANCEMENT,
      "minecraft:story/enter_the_nether", title, mock(ItemStack.class), null);

    assertEquals(title, event.getTarget(null));
    assertEquals("minecraft:story/enter_the_nether", event.getId());
    assertNull(event.getFinder());
  }

  @Test
  void anyOtherTargetReadsAsText() {
    CollectionFindEvent event = new CollectionFindEvent(CollectionFindEvent.Type.MOB, "minecraft:warden", "Warden",
      mock(ItemStack.class), null);

    assertEquals(Component.text("Warden"), event.getTarget(null));
  }
}
