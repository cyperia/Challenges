package net.cyperia.challenges.plugin.management.menu;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/**
 * An item that a module adds to a menu, opening what the module shows.
 */
public interface MenuEntry {

  @NotNull
  ItemStack createDisplayItem(@NotNull Locale locale);

  void open(@NotNull Player player);

}
