package net.cyperia.challenges.plugin.utils.bukkit.misc;

import net.cyperia.commons.common.config.Document;
import net.cyperia.commons.common.config.document.GsonDocument;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SavedBiomesTest {

  private static final NamespacedKey TAIGA = NamespacedKey.minecraft("taiga");

  @ParameterizedTest
  @ValueSource(strings = {
    "minecraft:taiga",
    "taiga",
    "TAIGA",
    "{\"ordinal\":57,\"name\":\"taiga\"}",
    "{\"namespace\":\"minecraft\",\"key\":\"taiga\"}",
  })
  void readsEverySavedForm(String saved) {
    assertEquals(TAIGA, SavedBiomes.key(saved));
  }

  @Test
  void readsGsonBiomeAsMap() {
    assertEquals(TAIGA, SavedBiomes.key(Map.of("ordinal", 57.0, "name", "taiga")));
  }

  @Test
  void readsKeyAsMap() {
    assertEquals(TAIGA, SavedBiomes.key(Map.of("namespace", "minecraft", "key", "taiga")));
  }

  @Test
  void keepsForeignNamespace() {
    assertEquals(new NamespacedKey("terralith", "moonlight_grove"), SavedBiomes.key("terralith:moonlight_grove"));
  }

  @Test
  void readsGamestateWithGsonBiome() {
    Document gamestate = new GsonDocument("{\"target\":{\"ordinal\":57,\"name\":\"taiga\"}}");
    assertEquals(TAIGA, SavedBiomes.key(gamestate.getObject("target")));
  }

  @Test
  void writtenKeyReadsBack() {
    GsonDocument gamestate = new GsonDocument();
    gamestate.set("target", TAIGA.toString());
    assertEquals(TAIGA, SavedBiomes.key(new GsonDocument(gamestate.toJson()).getObject("target")));
  }

  @Test
  void rejectsMapWithoutKey() {
    assertThrows(IllegalArgumentException.class, () -> SavedBiomes.key(Map.of("ordinal", 57.0)));
  }
}
