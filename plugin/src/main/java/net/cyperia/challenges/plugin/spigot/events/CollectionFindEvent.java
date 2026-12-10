package net.cyperia.challenges.plugin.spigot.events;

import net.cyperia.challenges.plugin.content.i18n.LocalizableMessage;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Called when a collection goal counts something as found for the first time, right after it was announced.
 */
public class CollectionFindEvent extends Event {

  public enum Type {
    ITEM, MOB, ADVANCEMENT
  }

  private static final HandlerList handlers = new HandlerList();

  private final Type type;
  private final String id;
  private final Object target;
  private final ItemStack icon;
  private final Player finder;

  public CollectionFindEvent(@NotNull Type type, @NotNull String id, @NotNull Object target, @NotNull ItemStack icon,
                             @Nullable Player finder) {
    this.type = type;
    this.id = id;
    this.target = target;
    this.icon = icon;
    this.finder = finder;
  }

  @NotNull
  public static HandlerList getHandlerList() {
    return handlers;
  }

  @NotNull
  public Type getType() {
    return type;
  }

  /**
   * The id the goal tracks: a namespaced key, with variant parts in brackets for item and mob variants, like
   * {@code minecraft:zombie[baby,holding=iron_sword]}.
   */
  @NotNull
  public String getId() {
    return id;
  }

  @NotNull
  public Component getTarget(@NotNull Player viewer) {
    if (target instanceof LocalizableMessage message) return message.asComponent(viewer);
    if (target instanceof Component component) return component;
    return Component.text(String.valueOf(target));
  }

  // The item the goal shows the find with: the item itself, a mob's spawn egg, an advancement's icon
  @NotNull
  public ItemStack getIcon() {
    return icon.clone();
  }

  // Null for a mob that died without a killer, like a boss to an explosion nobody caused
  @Nullable
  public Player getFinder() {
    return finder;
  }

  @NotNull
  @Override
  public HandlerList getHandlers() {
    return handlers;
  }

}
