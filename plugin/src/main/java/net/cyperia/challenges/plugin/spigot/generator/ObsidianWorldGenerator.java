package net.cyperia.challenges.plugin.spigot.generator;

import net.cyperia.challenges.plugin.utils.misc.Utils;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

import java.util.EnumSet;
import java.util.Set;

public class ObsidianWorldGenerator extends ConvertingWorldGenerator {

  // spawners stay so the nether fortress still has the blazes the eyes of ender need
  private static final Set<Material> KEPT = keptMaterials();

  public ObsidianWorldGenerator() {
    super(Material.OBSIDIAN);
  }

  @Override
  protected boolean replaces(int x, int y, int z, @NotNull Material type) {
    return becomesObsidian(type);
  }

  static boolean becomesObsidian(@NotNull Material type) {
    return !KEPT.contains(type);
  }

  @NotNull
  private static Set<Material> keptMaterials() {
    Set<Material> materials = EnumSet.of(Material.AIR, Material.CAVE_AIR, Material.VOID_AIR, Material.OBSIDIAN,
      Material.WATER, Material.LAVA, Material.BUBBLE_COLUMN, Material.SPAWNER,
      Material.NETHER_PORTAL, Material.END_PORTAL, Material.END_PORTAL_FRAME, Material.END_GATEWAY);

    Material trialSpawner = Utils.getMaterial("TRIAL_SPAWNER");
    if (trialSpawner != null) materials.add(trialSpawner);

    return materials;
  }

}
