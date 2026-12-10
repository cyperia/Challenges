package net.cyperia.challenges.plugin.challenges.type;

import org.bukkit.Location;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.CompletableFuture;

// A goal or challenge that starts the round somewhere else than the overworld spawn; an enabled goal wins over challenges
public interface StartDimension extends IChallenge {

  // Null while the dimension it starts in has no world yet
  @Nullable
  CompletableFuture<Location> prepareStart();

}
