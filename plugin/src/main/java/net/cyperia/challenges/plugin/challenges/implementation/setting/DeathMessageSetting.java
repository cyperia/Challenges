package net.cyperia.challenges.plugin.challenges.implementation.setting;

import io.papermc.paper.event.entity.TameableDeathMessageEvent;
import net.cyperia.challenges.plugin.challenges.type.ValueUnit;
import net.cyperia.challenges.plugin.challenges.type.abstraction.Modifier;
import net.cyperia.challenges.plugin.challenges.type.helper.ChallengeHelper;
import net.cyperia.challenges.plugin.content.i18n.ArgumentFormat;
import net.cyperia.challenges.plugin.content.i18n.Prefix;
import net.cyperia.challenges.plugin.content.i18n.impl.format.rewrite.ComponentPlayerNames;
import net.cyperia.challenges.plugin.content.i18n.impl.format.rewrite.ComponentRewriter;
import net.cyperia.challenges.plugin.utils.item.DefaultItems;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class DeathMessageSetting extends Modifier {

  public static final int
    ENABLED = 2,
    VANILLA = 3;

  // Players whose next death message is not shown; a set, since kills in several regions overlap
  private final Set<UUID> hidden = ConcurrentHashMap.newKeySet();

  public DeathMessageSetting() {
    super(1, 3, VANILLA);
    setValueUnit(ValueUnit.named(value -> switch (value) {
      case VANILLA -> getChallengeMessageKey("vanilla");
      case ENABLED -> ChallengeHelper.getChallengeEnabledName();
      default -> ChallengeHelper.getChallengeDisabledName();
    }));
  }

  @NotNull
  @Override
  public ItemStack getSettingsItemPreset() {
    return switch (getValue()) {
      case VANILLA -> new ItemStack(Material.YELLOW_DYE);
      case ENABLED -> DefaultItems.createEnabledPreset();
      default -> DefaultItems.createDisabledPreset();
    };
  }

  @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
  public void onDeath(@NotNull PlayerDeathEvent event) {
    if (hidden.contains(event.getEntity().getUniqueId())) {
      event.deathMessage(null);
      return;
    }

    announce(event.getEntity(), event.getEntity(), event.deathMessage());
    event.deathMessage(null);
  }

  // Vanilla tells only the owner, without the prefix; a pet's death goes out like a player's instead.
  @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
  public void onPetDeath(@NotNull TameableDeathMessageEvent event) {
    announce(event.getEntity(), event.getEntity().name(), event.deathMessage());
    event.setCancelled(true);
  }

  private void announce(@NotNull LivingEntity entity, @NotNull Object name, @Nullable Component vanillaMessage) {
    switch (getValue()) {
      case ENABLED -> {
        EntityDamageEvent cause = entity.getLastDamageCause();
        if (cause != null && cause.getCause() != DamageCause.CUSTOM) {
          getChallengeMessageKey("message-cause").broadcast(Prefix.CHALLENGES, name, ArgumentFormat.DAMAGE_CAUSE.apply(cause));
        } else {
          getChallengeMessageKey("message").broadcast(Prefix.CHALLENGES, name);
        }
      }
      case VANILLA -> {
        if (vanillaMessage != null) {
          // the message is client side translated, so the same component goes out to everyone
          Component message = ComponentRewriter.rewrite(vanillaMessage, ComponentPlayerNames.REWRITE).colorIfAbsent(NamedTextColor.GRAY);
          broadcastAudience(target -> target.sendMessage(Prefix.CHALLENGES.asComponent(target).append(message)));
        }
      }
    }
  }

  public void hideMessagesOf(@NotNull Collection<UUID> players) {
    hidden.addAll(players);
  }

  public void showMessagesOf(@NotNull Collection<UUID> players) {
    hidden.removeAll(players);
  }

}
