package net.cyperia.challenges.plugin.utils.bukkit.misc;

import com.google.gson.JsonParser;
import net.cyperia.commons.common.misc.GsonUtils;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Map;

public final class SavedBiomes {

  private SavedBiomes() {}

  // Gamestates may hold the key text, the bare enum name, the key as a {namespace, key} object or Gson's
  // {ordinal, name} form of the biome itself, each object as a map or as its JSON text
  @NotNull
  public static NamespacedKey key(@NotNull Object saved) {
    if (saved instanceof Map<?, ?> map) {
      String name = part(map, "name");
      if (name != null) return key(name);
      String key = part(map, "key");
      String namespace = part(map, "namespace");
      if (key == null || namespace == null) throw new IllegalArgumentException("Not a biome key: " + map);
      return new NamespacedKey(namespace, key);
    }
    String text = saved.toString().trim();
    if (text.startsWith("{")) {
      return key(GsonUtils.convertJsonObjectToMap(JsonParser.parseString(text).getAsJsonObject()));
    }
    NamespacedKey key = NamespacedKey.fromString(text.toLowerCase(Locale.ROOT));
    if (key == null) throw new IllegalArgumentException("Not a biome key: " + saved);
    return key;
  }

  @Nullable
  private static String part(@NotNull Map<?, ?> map, @NotNull String name) {
    for (Map.Entry<?, ?> entry : map.entrySet()) {
      if (name.equalsIgnoreCase(String.valueOf(entry.getKey())) && entry.getValue() != null) {
        return String.valueOf(entry.getValue()).toLowerCase(Locale.ROOT);
      }
    }
    return null;
  }
}
