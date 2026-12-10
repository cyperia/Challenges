package net.cyperia.challenges.plugin.challenges.implementation.challenge.world;

import net.cyperia.challenges.plugin.challenges.type.abstraction.WorldGeneratorChallenge;
import net.cyperia.challenges.plugin.spigot.generator.ObsidianWorldGenerator;
import org.bukkit.World.Environment;
import org.bukkit.generator.ChunkGenerator;
import org.jetbrains.annotations.NotNull;

public class ObsidianWorldChallenge extends WorldGeneratorChallenge {

  @NotNull
  @Override
  protected ChunkGenerator createGenerator(@NotNull Environment environment) {
    return new ObsidianWorldGenerator();
  }

}
