package net.cyperia.challenges.plugin.challenges.type.helper;

import net.cyperia.challenges.plugin.ChallengeAPI;
import net.cyperia.challenges.plugin.Challenges;
import net.cyperia.challenges.plugin.challenges.type.IChallenge;
import net.cyperia.challenges.plugin.challenges.type.IGoal;
import net.cyperia.challenges.plugin.challenges.type.StartDimension;
import net.cyperia.challenges.plugin.management.challenges.ChallengeManager;
import net.cyperia.challenges.plugin.spigot.events.PlayerRespawnLocationEvent;
import net.cyperia.challenges.plugin.utils.misc.BlockUtils;
import net.cyperia.commons.bukkit.utils.misc.Regions;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;

// For challenges and goals that start a round in another dimension than the overworld
public final class StartDimensionHelper {

  // Above the lava sea at 31 and below the bedrock roof
  private static final int NETHER_MIN_Y = 32, NETHER_MAX_Y = 120, FALLBACK_Y = 64;

  private StartDimensionHelper() {
  }

  // Before the first start everybody waits where the round starts, so turning a start dimension on or off moves them along
  public static void moveToStart(@NotNull Collection<? extends Player> players) {
    Challenges plugin = Challenges.getInstance();
    Regions.global(plugin, () -> {
      CompletableFuture<Location> spawn = startSpawn();
      if (spawn == null) return;
      spawn.thenAccept(location -> plugin.getPlayerManager().forEachOnOwnThread(players, player -> {
        if (player.getWorld() != location.getWorld()) player.teleportAsync(location);
      }));
    });
  }

  @Nullable
  private static CompletableFuture<Location> startSpawn() {
    ChallengeManager challenges = Challenges.getInstance().getChallengeManager();
    if (challenges.getCurrentGoal() instanceof StartDimension goal && goal.isEnabled()) return goal.prepareStart();
    for (IChallenge challenge : challenges.getChallenges()) {
      if (challenge instanceof StartDimension start && !(challenge instanceof IGoal) && start.isEnabled()) return start.prepareStart();
    }
    Location overworld = spawnOf(Environment.NORMAL);
    return overworld == null ? null : CompletableFuture.completedFuture(overworld);
  }

  // The player is still in the world they died in, so a death respawns in that dimension when it is one of these
  @Nullable
  public static Location respawnLocation(@NotNull PlayerRespawnLocationEvent event, @NotNull Set<Environment> respawnsIn) {
    if (ChallengeAPI.isFresh() || !event.isWorldSpawn()) return null;
    Environment diedIn = event.getPlayer().getWorld().getEnvironment();
    return respawnsIn.contains(diedIn) ? spawnOf(diedIn) : null;
  }

  @Nullable
  public static Location spawnOf(@NotNull Environment environment) {
    World world = ChallengeAPI.getGameWorld(environment);
    return world == null ? null : BlockUtils.getCenteredSpawn(world);
  }

  // Chunk 0,0 only, a regionised server owns no neighbouring chunk on the same thread for sure.
  // The world spawn moves onto the spot, so respawns and a growing border follow it.
  @NotNull
  public static CompletableFuture<Location> prepareNetherSpawn(@NotNull World nether) {
    CompletableFuture<Location> spawn = new CompletableFuture<>();
    Regions.at(Challenges.getInstance(), new Location(nether, 8, FALLBACK_Y, 8), () -> {
      Location spot = findStandingSpot(nether, 0, 0, NETHER_MIN_Y, NETHER_MAX_Y, ground -> ground.isSolid() && ground.getType() != Material.MAGMA_BLOCK);
      if (spot == null) spot = buildPlatform(nether, 8, FALLBACK_Y, 8, Material.OBSIDIAN);
      nether.setSpawnLocation(spot);
      spawn.complete(BlockUtils.getCenteredSpawn(nether));
    });
    return spawn;
  }

  // Nearest column to the middle of the chunk with matching ground and two free blocks above it
  @Nullable
  public static Location findStandingSpot(@NotNull World world, int chunkX, int chunkZ, int minY, int maxY, @NotNull Predicate<Block> ground) {
    Location best = null;
    int bestDistance = Integer.MAX_VALUE;
    for (int x = 0; x < 16; x++) {
      for (int z = 0; z < 16; z++) {
        int distance = (x - 8) * (x - 8) + (z - 8) * (z - 8);
        if (distance >= bestDistance) continue;
        int blockX = (chunkX << 4) + x, blockZ = (chunkZ << 4) + z;
        for (int y = minY; y <= maxY; y++) {
          if (!ground.test(world.getBlockAt(blockX, y, blockZ))
            || !world.getBlockAt(blockX, y + 1, blockZ).isEmpty() || !world.getBlockAt(blockX, y + 2, blockZ).isEmpty()) continue;
          best = new Location(world, blockX, y + 1, blockZ);
          bestDistance = distance;
          break;
        }
      }
    }
    return best;
  }

  // What vanilla does when a portal finds no room either: a floor with air carved above it
  @NotNull
  public static Location buildPlatform(@NotNull World world, int x, int y, int z, @NotNull Material floor) {
    for (int dx = -1; dx <= 1; dx++) {
      for (int dz = -1; dz <= 1; dz++) {
        world.getBlockAt(x + dx, y - 1, z + dz).setType(floor, false);
        for (int dy = 0; dy <= 2; dy++) world.getBlockAt(x + dx, y + dy, z + dz).setType(Material.AIR, false);
      }
    }
    return new Location(world, x, y, z);
  }

}
