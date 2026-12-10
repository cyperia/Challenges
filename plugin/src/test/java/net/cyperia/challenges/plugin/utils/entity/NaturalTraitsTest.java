package net.cyperia.challenges.plugin.utils.entity;

import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.EquipmentSlot;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NaturalTraitsTest {

  @Test
  void aSnapshotReadsBackAsWritten() {
    Map<EquipmentSlot, Material> items = Map.of(EquipmentSlot.HAND, Material.IRON_SWORD, EquipmentSlot.HEAD, Material.GOLDEN_HELMET);
    assertEquals(items, NaturalTraits.decode(NaturalTraits.encode(items)));
    assertTrue(NaturalTraits.decode(NaturalTraits.encode(Map.of())).isEmpty());
  }

  @Test
  void unknownEntriesAreSkipped() {
    assertEquals(Map.of(EquipmentSlot.FEET, Material.IRON_BOOTS), NaturalTraits.decode("FEET=IRON_BOOTS;HAND=NOT_AN_ITEM;BODY=SADDLE;junk"));
  }

  @Test
  void onlyItemsInTheSlotTheySpawnedInAreNatural() {
    Map<EquipmentSlot, Material> spawn = Map.of(EquipmentSlot.HEAD, Material.IRON_HELMET, EquipmentSlot.HAND, Material.IRON_SHOVEL);
    Map<EquipmentSlot, Material> now = Map.of(
      EquipmentSlot.HEAD, Material.IRON_HELMET,
      EquipmentSlot.HAND, Material.DIAMOND_SWORD,
      EquipmentSlot.CHEST, Material.IRON_CHESTPLATE);
    assertEquals(Map.of(EquipmentSlot.HEAD, Material.IRON_HELMET), NaturalTraits.unchanged(now, spawn));
  }

  @Test
  void aMobThatSpawnedEmptyHandedHasNothingNatural() {
    assertTrue(NaturalTraits.unchanged(Map.of(EquipmentSlot.HAND, Material.TRIDENT), Map.of()).isEmpty());
  }


  @Test
  void aSheepDyedIntoANaturalColourDoesNotCountForIt() {
    assertTrue(NaturalTraits.madeByHand(traits(EntityType.SHEEP, "adult,color=white"), Set.of("color"), false));
    assertTrue(NaturalTraits.madeByHand(traits(EntityType.SHEEP, "adult,color=pink"), Set.of("color"), false));
    assertFalse(NaturalTraits.madeByHand(traits(EntityType.SHEEP, "adult,color=white"), Set.of(), false));
  }

  @Test
  void aSheepDyedIntoAColourThatNeverSpawnsCountsForIt() {
    assertFalse(NaturalTraits.madeByHand(traits(EntityType.SHEEP, "adult,color=blue"), Set.of("color"), false));
    assertFalse(NaturalTraits.madeByHand(traits(EntityType.SHEEP, "baby,color=blue"), Set.of(NaturalTraits.BRED), false));
  }

  @Test
  void aBredBabyOnlyCountsWhereBabiesNeverSpawn() {
    assertTrue(NaturalTraits.madeByHand(traits(EntityType.SHEEP, "baby,color=white"), Set.of(NaturalTraits.BRED), false));
    assertTrue(NaturalTraits.madeByHand(traits(EntityType.COW, "baby,climate=warm"), Set.of(NaturalTraits.BRED), false));
    assertFalse(NaturalTraits.madeByHand(traits(EntityType.SNIFFER, "baby"), Set.of(NaturalTraits.BRED), false));
    assertFalse(NaturalTraits.madeByHand(traits(EntityType.BEE, "baby"), Set.of(NaturalTraits.BRED), false));
    assertFalse(NaturalTraits.madeByHand(traits(EntityType.WOLF, "baby,wolf=pale"), Set.of(NaturalTraits.BRED), false));
    assertFalse(NaturalTraits.madeByHand(traits(EntityType.CAT, "baby,cat=tabby"), Set.of(NaturalTraits.BRED), false));
    assertFalse(NaturalTraits.madeByHand(traits(EntityType.NAUTILUS, "baby"), Set.of(NaturalTraits.BRED), false));
    assertTrue(NaturalTraits.madeByHand(traits(EntityType.VILLAGER, "baby,biome=plains"), Set.of(NaturalTraits.BRED), false));
  }

  @Test
  void withBreedingAllowedEveryBredMobCounts() {
    assertFalse(NaturalTraits.madeByHand(traits(EntityType.SHEEP, "baby,color=white"), Set.of(NaturalTraits.BRED), true));
    assertFalse(NaturalTraits.madeByHand(traits(EntityType.HORSE, "baby,horse-color=white,horse-marking=none"), Set.of(NaturalTraits.BRED), true));
    assertFalse(NaturalTraits.madeByHand(traits(EntityType.VILLAGER, "adult,profession=farmer,biome=plains"), Set.of(NaturalTraits.BRED), true));
    // what a player did besides breeding still does not count
    assertTrue(NaturalTraits.madeByHand(traits(EntityType.SHEEP, "baby,color=white"), Set.of(NaturalTraits.BRED, "color"), true));
  }

  @Test
  void aBredMobGrownUpStillCountsForWhatItDidNotInherit() {
    assertTrue(NaturalTraits.madeByHand(traits(EntityType.SHEEP, "adult,color=black"), Set.of(NaturalTraits.BRED), false));
    assertFalse(NaturalTraits.madeByHand(traits(EntityType.GOAT, "adult,screaming"), Set.of(NaturalTraits.BRED), false));
  }

  @Test
  void aVillagerFromABiomeWithoutVillagesCountsWhenBred() {
    assertFalse(NaturalTraits.madeByHand(traits(EntityType.VILLAGER, "adult,profession=farmer,biome=jungle"), Set.of(NaturalTraits.BRED), false));
    assertFalse(NaturalTraits.madeByHand(traits(EntityType.VILLAGER, "baby,biome=swamp"), Set.of(NaturalTraits.BRED), false));
    assertTrue(NaturalTraits.madeByHand(traits(EntityType.VILLAGER, "adult,profession=farmer,biome=plains"), Set.of(NaturalTraits.BRED), false));
    assertTrue(NaturalTraits.madeByHand(traits(EntityType.ZOMBIE_VILLAGER, "baby,biome=jungle"), Set.of(NaturalTraits.BRED), false));
  }

  @Test
  void aCaptainByAThrownBannerDoesNotCount() {
    assertTrue(NaturalTraits.madeByHand(traits(EntityType.PILLAGER, "raid-captain"), Set.of("raid-captain"), false));
    assertFalse(NaturalTraits.madeByHand(traits(EntityType.PILLAGER, "left-handed"), Set.of("raid-captain"), false));
  }

  @Test
  void aSwordPickedUpIsNotNaturalButTheHelmetItSpawnedWithIs() {
    Map<EquipmentSlot, Material> spawn = Map.of(EquipmentSlot.HEAD, Material.IRON_HELMET);
    Map<EquipmentSlot, Material> now = Map.of(EquipmentSlot.HEAD, Material.IRON_HELMET, EquipmentSlot.HAND, Material.IRON_SWORD);
    assertEquals(Map.of(EquipmentSlot.HEAD, Material.IRON_HELMET), NaturalTraits.unchanged(now, spawn));
  }

  private static List<MobTrait> traits(EntityType type, String parts) {
    String id = type.getKey() + "[" + parts + "]";
    return MobVariants.load().get(type).stream().filter(mob -> mob.id().equals(id)).findFirst().orElseThrow(() -> new AssertionError(id)).traits();
  }

}
