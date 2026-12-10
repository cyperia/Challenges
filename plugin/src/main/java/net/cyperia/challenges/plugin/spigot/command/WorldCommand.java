package net.cyperia.challenges.plugin.spigot.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.cyperia.challenges.plugin.ChallengeAPI;
import net.cyperia.challenges.plugin.Challenges;
import net.cyperia.challenges.plugin.challenges.implementation.setting.PositionSetting;
import net.cyperia.challenges.plugin.content.i18n.MessageKey;
import net.cyperia.challenges.plugin.content.i18n.Prefix;
import net.cyperia.challenges.plugin.management.command.ChallengeCommand;
import net.cyperia.challenges.plugin.management.command.CommandInfo;
import net.cyperia.challenges.plugin.management.command.CommandNodes;
import net.cyperia.challenges.plugin.permission.ChallengesPermissions;
import net.cyperia.challenges.plugin.utils.misc.BlockUtils;
import net.cyperia.commons.bukkit.utils.misc.Regions;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;


public class WorldCommand implements ChallengeCommand {

  @NotNull
  @Override
  public CommandInfo info() {
    return CommandInfo.command("world", ChallengesPermissions.COMMAND_WORLD);
  }

  @Override
  public <S> void define(@NotNull LiteralArgumentBuilder<S> root, @NotNull CommandNodes<S> nodes) {
    for (String name : new String[]{"overworld", "nether", "end"}) {
      root.then(nodes.literal(name).executes(nodes.runAsPlayer((player, context) -> {
        Environment environment = PositionSetting.getWorldEnvironment(name);
        World world = environment != null ? ChallengeAPI.getGameWorld(environment) : null;
        if (world == null) {
          MessageKey.of("command.world.not-loaded").send(player, Prefix.CHALLENGES);
          return;
        }

        getSpawn(world, player).thenAccept(location -> Regions.entity(Challenges.getInstance(), player, () -> {
          MessageKey.of("command.world.done").send(player, Prefix.CHALLENGES, getWorldName(location));
          player.teleportAsync(location);
        }));
      })));
    }
  }

  // the end's island is only read on its own region, which the player usually is not on
  @NotNull
  public CompletableFuture<Location> getSpawn(@NotNull World world, @NotNull Player player) {
    Location bedSpawnLocation = player.getBedSpawnLocation();
    if (bedSpawnLocation != null && bedSpawnLocation.getWorld() == world) return CompletableFuture.completedFuture(bedSpawnLocation);
    if (world.getEnvironment() != Environment.THE_END) return CompletableFuture.completedFuture(BlockUtils.getCenteredSpawn(world));

    Location island = new Location(world, 0, 0, 0);
    CompletableFuture<Location> spawn = new CompletableFuture<>();
    world.getChunkAtAsync(island).thenAccept(chunk -> Regions.at(Challenges.getInstance(), island, () ->
      spawn.complete(BlockUtils.getNearestSafeSurface(island))));
    return spawn;
  }

  public String getWorldName(@NotNull Location location) {
    if (location.getWorld() == null) return "?";
    switch (location.getWorld().getEnvironment()) {
      default:
        return "Overworld";
      case NETHER:
        return "Nether";
      case THE_END:
        return "End";
    }
  }


}
