package net.cyperia.challenges.plugin.challenges.implementation.goal.forcebattle.targets;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.cyperia.challenges.plugin.challenges.implementation.goal.forcebattle.ExtremeForceBattleGoal;
import net.cyperia.challenges.plugin.utils.bukkit.misc.SavedBiomes;
import org.bukkit.block.Biome;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class BiomeTarget extends ForceTarget<Biome> {

  public BiomeTarget(Biome target) {
    super(target);
  }

  @Override
  public boolean check(Player player) {
    return player.getLocation().getBlock().getBiome() == target;
  }

  public static List<Biome> getPossibleBiomes() {
    return Arrays.stream(Biome.values())
      .filter(biome -> !biome.name().contains("VOID"))
      .filter(biome -> !biome.name().equals("CUSTOM"))
      .collect(Collectors.toList());
  }

  @Override
  public ExtremeForceBattleGoal.TargetType getType() {
    return ExtremeForceBattleGoal.TargetType.BIOME;
  }

  @Override
  public Object getTargetSaveObject() {
    return target.getKey().toString();
  }

  @NotNull
  public static BiomeTarget fromSaved(@NotNull Object saved) {
    return new BiomeTarget(RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME).getOrThrow(SavedBiomes.key(saved)));
  }
}
