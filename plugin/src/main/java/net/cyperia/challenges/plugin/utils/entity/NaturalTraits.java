package net.cyperia.challenges.plugin.utils.entity;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Raider;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.SheepDyeWoolEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Tells what a mob has naturally from what a player gave it. A variant that also occurs naturally only counts when the
 * mob has it naturally: a sheep dyed white, a bred lamb or a zombie holding a sword it picked up counts only for what
 * it is without it. A variant that never occurs naturally, like a blue sheep, counts however it came about.
 */
public final class NaturalTraits implements Listener {

  private static final NamespacedKey SPAWN_EQUIPMENT = NamespacedKey.fromString("challenges:spawn_equipment");
  private static final NamespacedKey HAND_MADE = NamespacedKey.fromString("challenges:hand_made");
  private static final EquipmentSlot[] SLOTS = {
    EquipmentSlot.HAND, EquipmentSlot.OFF_HAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
  };

  // Marks a mob that a player bred, hatched or let out of a bucket: being a baby and what it inherits are made by hand
  static final String BRED = "bred";
  private static final Set<SpawnReason> BRED_REASONS = EnumSet.of(SpawnReason.BREEDING, SpawnReason.EGG, SpawnReason.SPAWNER_EGG,
    SpawnReason.DISPENSE_EGG, SpawnReason.OCELOT_BABY, SpawnReason.BUCKET, SpawnReason.METAMORPHOSIS);
  private static final Set<EntityPotionEffectEvent.Cause> HAND_MADE_EFFECTS = EnumSet.of(EntityPotionEffectEvent.Cause.POTION_SPLASH,
    EntityPotionEffectEvent.Cause.AREA_EFFECT_CLOUD, EntityPotionEffectEvent.Cause.ARROW, EntityPotionEffectEvent.Cause.COMMAND);

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onSpawn(@NotNull CreatureSpawnEvent event) {
    LivingEntity entity = event.getEntity();
    if (BRED_REASONS.contains(event.getSpawnReason())) mark(entity, BRED);
    // A converted mob keeps the snapshot of the mob it was, see onTransform
    if (entity.getPersistentDataContainer().has(SPAWN_EQUIPMENT)) return;
    entity.getPersistentDataContainer().set(SPAWN_EQUIPMENT, PersistentDataType.STRING, encode(current(entity)));
  }

  // Vanilla carries the equipment over on a conversion like zombie to drowned, so what counted as natural still does
  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onTransform(@NotNull EntityTransformEvent event) {
    PersistentDataContainer source = event.getEntity().getPersistentDataContainer();
    String spawn = source.get(SPAWN_EQUIPMENT, PersistentDataType.STRING);
    Set<String> handMade = marks(event.getEntity());
    for (Entity converted : event.getTransformedEntities()) {
      if (spawn != null) converted.getPersistentDataContainer().set(SPAWN_EQUIPMENT, PersistentDataType.STRING, spawn);
      handMade.forEach(group -> mark(converted, group));
    }
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onDye(@NotNull SheepDyeWoolEvent event) {
    mark(event.getEntity(), "color");
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onEffect(@NotNull EntityPotionEffectEvent event) {
    if (event.getNewEffect() == null || !(event.getEntity() instanceof Mob)) return;
    if (HAND_MADE_EFFECTS.contains(event.getCause())) mark(event.getEntity(), "effect");
  }

  // A raider picking up an ominous banner becomes the captain
  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onPickup(@NotNull EntityPickupItemEvent event) {
    if (event.getEntity() instanceof Raider && event.getItem().getThrower() != null
      && event.getItem().getItemStack().getType() == Material.WHITE_BANNER) {
      mark(event.getEntity(), MobTrait.RAID_CAPTAIN.group());
    }
  }

  // Whether the mob only matches the variant thanks to a player, while the variant also occurs naturally
  static boolean madeByHand(@NotNull Entity entity, @NotNull List<MobTrait> traits, boolean bredCounts) {
    return !traits.isEmpty() && madeByHand(traits, marks(entity), bredCounts);
  }

  static boolean madeByHand(@NotNull List<MobTrait> traits, @NotNull Set<String> marks, boolean bredCounts) {
    if (!occursNaturally(traits)) return false;
    boolean bred = marks.contains(BRED) && !bredCounts;
    return traits.stream().anyMatch(trait -> marks.contains(trait.group()) || bred && trait.inherited());
  }

  private static boolean occursNaturally(@NotNull List<MobTrait> traits) {
    return traits.stream().allMatch(MobTrait::natural);
  }

  private static void mark(@NotNull Entity entity, @NotNull String group) {
    Set<String> marks = marks(entity);
    if (marks.add(group)) entity.getPersistentDataContainer().set(HAND_MADE, PersistentDataType.STRING, String.join(",", marks));
  }

  @NotNull
  private static Set<String> marks(@NotNull Entity entity) {
    String marks = entity.getPersistentDataContainer().get(HAND_MADE, PersistentDataType.STRING);
    if (marks == null || marks.isEmpty()) return new LinkedHashSet<>();
    return new LinkedHashSet<>(Arrays.asList(marks.split(",")));
  }

  // Everything it has for a mob that spawned before snapshots were taken
  @NotNull
  static Map<EquipmentSlot, Material> naturalEquipment(@NotNull LivingEntity entity) {
    Map<EquipmentSlot, Material> current = current(entity);
    String spawn = entity.getPersistentDataContainer().get(SPAWN_EQUIPMENT, PersistentDataType.STRING);
    return spawn == null ? current : unchanged(current, decode(spawn));
  }

  @NotNull
  static Map<EquipmentSlot, Material> unchanged(@NotNull Map<EquipmentSlot, Material> current, @NotNull Map<EquipmentSlot, Material> spawn) {
    Map<EquipmentSlot, Material> unchanged = new EnumMap<>(EquipmentSlot.class);
    current.forEach((slot, item) -> {
      if (item == spawn.get(slot)) unchanged.put(slot, item);
    });
    return unchanged;
  }

  @NotNull
  private static Map<EquipmentSlot, Material> current(@NotNull LivingEntity entity) {
    Map<EquipmentSlot, Material> items = new EnumMap<>(EquipmentSlot.class);
    EntityEquipment equipment = entity.getEquipment();
    if (equipment == null) return items;
    for (EquipmentSlot slot : SLOTS) {
      ItemStack item = equipment.getItem(slot);
      if (!item.getType().isAir()) items.put(slot, item.getType());
    }
    return items;
  }

  @NotNull
  static String encode(@NotNull Map<EquipmentSlot, Material> items) {
    return items.entrySet().stream().map(entry -> entry.getKey().name() + "=" + entry.getValue().name()).collect(Collectors.joining(";"));
  }

  @NotNull
  static Map<EquipmentSlot, Material> decode(@NotNull String encoded) {
    Map<EquipmentSlot, Material> items = new EnumMap<>(EquipmentSlot.class);
    for (String entry : encoded.split(";")) {
      String[] parts = entry.split("=", 2);
      if (parts.length != 2) continue;
      Material item = Material.getMaterial(parts[1]);
      EquipmentSlot slot = slot(parts[0]);
      if (item != null && slot != null) items.put(slot, item);
    }
    return items;
  }

  @Nullable
  private static EquipmentSlot slot(@NotNull String name) {
    for (EquipmentSlot slot : SLOTS) {
      if (slot.name().equals(name)) return slot;
    }
    return null;
  }

}
