package net.cyperia.challenges.plugin.challenges.type.abstraction;

import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import net.cyperia.challenges.plugin.ChallengeAPI;
import net.cyperia.challenges.plugin.Challenges;
import net.cyperia.challenges.plugin.management.scheduler.task.TimerTask;
import net.cyperia.challenges.plugin.management.scheduler.timer.TimerStatus;
import net.cyperia.challenges.plugin.utils.bukkit.misc.ChunkFillQueue;
import net.cyperia.commons.bukkit.utils.misc.Regions;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.jetbrains.annotations.NotNull;

import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * Removes blocks from every loaded chunk of the game worlds, and from each chunk again as it loads. A chunk
 * is searched on a snapshot off the main thread, so the main thread only touches the blocks that go, nearest
 * to a player first.
 */
public abstract class BlockPurgeChallenge extends Setting {

  // Removal runs in what is left of each tick once the server is done with it, keeping a reserve so the
  // next tick starts on time. A tick that ran long still gets the minimum, or a busy server would never
  // purge at all.
  private static final long RESERVE_NANOS = 5_000_000;
  private static final long MIN_DRAIN_NANOS = 3_000_000;
  private static final long MAX_DRAIN_NANOS = 40_000_000;

  // Main thread time per tick for taking the snapshots chunks are searched on, out of the drain time.
  private static final long SNAPSHOT_NANOS = 3_000_000;

  // Chunk searches running at once, counted until their result is handed to the main thread. runAsync
  // starts a thread per task and a search holds a few hundred KB, so without a cap one removal queues every
  // loaded chunk into its own thread at the same time.
  private static final int MAX_SEARCHES = 4;

  // Every chunk is purged to completion, closest first, so each tick touches as few chunks as possible
  // instead of a slice of every queued one.
  private static final int RADIUS = Integer.MAX_VALUE;

  // West, east, north and south, as chunk offsets.
  private static final int[][] SIDES = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

  protected final BlockData air = Material.AIR.createBlockData();

  private final ChunkFillQueue fills = new ChunkFillQueue();
  // Chunks still to be searched. A set, so pausing and resuming or several removals in a row never queue
  // a chunk twice.
  private final Set<Chunk> pending = ConcurrentHashMap.newKeySet();
  // The loaded chunks of the game worlds, kept from the load and unload events: on a regionised server
  // World#getLoadedChunks only sees the calling region's.
  private final Set<Chunk> loaded = ConcurrentHashMap.newKeySet();
  private final AtomicInteger searches = new AtomicInteger();

  // Which blocks a search of this chunk removes, asked on the main thread as the search starts. The filter
  // runs off the main thread on the chunk's snapshot, and on the main thread against the real block right
  // before it is replaced.
  @NotNull
  protected abstract BiPredicate<Material, Supplier<BlockData>> purgeFilter(@NotNull Chunk chunk);

  @NotNull
  protected BlockData replacementFor(@NotNull BlockData data) {
    return air;
  }

  // False while the purge filter would keep every block of the chunk anyway, so it is not searched for nothing.
  protected boolean shouldSearch(@NotNull Chunk chunk) {
    return true;
  }

  // Runs on the main thread once every purged block of the chunk is gone. Not for a chunk that unloads first.
  protected void onChunkPurged(@NotNull Chunk chunk) {
  }

  @Override
  protected void onEnable() {
    if (shouldExecuteEffect()) purgeLoadedChunks();
  }

  @Override
  protected void onDisable() {
    pending.clear();
    fills.clear();
  }

  // Skipped while nothing is queued, so an idle region's tick end costs nothing
  private boolean hasWork() {
    return !pending.isEmpty() || !fills.isEmpty();
  }

  // Chunks that load while the timer is paused are not queued on load, so a resume goes over them all.
  @TimerTask(status = TimerStatus.RUNNING, async = false)
  public void onTimerStart() {
    if (shouldExecuteEffect()) purgeLoadedChunks();
  }

  @EventHandler
  public void onTickEnd(@NotNull ServerTickEndEvent event) {
    if (!shouldExecuteEffect() || !hasWork()) return;
    long start = System.nanoTime();
    long budget = Math.clamp(event.getTimeRemaining() - RESERVE_NANOS, MIN_DRAIN_NANOS, MAX_DRAIN_NANOS);
    ToIntFunction<Chunk> ring = ChunkFillQueue.playerRing();
    searchPending(start + Math.min(SNAPSHOT_NANOS, budget), ring);
    fills.drainUntil(start + budget, ring, RADIUS);
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onChunkLoad(@NotNull ChunkLoadEvent event) {
    if (!ChallengeAPI.getGameWorlds().contains(event.getWorld())) return;
    loaded.add(event.getChunk());
    if (shouldExecuteEffect() && shouldSearch(event.getChunk())) pending.add(event.getChunk());
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onChunkUnload(@NotNull ChunkUnloadEvent event) {
    loaded.remove(event.getChunk());
    pending.remove(event.getChunk());
    fills.forget(event.getChunk());
  }

  protected final void purgeLoadedChunks() {
    for (Chunk chunk : loaded) {
      if (shouldSearch(chunk)) pending.add(chunk);
    }
  }

  // Every region's tick end searches the chunks it owns, so regions never wait for each other's
  private void searchPending(long deadline, @NotNull ToIntFunction<Chunk> ring) {
    List<Chunk> nearestFirst = pending.stream()
      .filter(chunk -> Bukkit.isOwnedByCurrentRegion(chunk.getWorld(), chunk.getX(), chunk.getZ()))
      .sorted(Comparator.comparingInt(ring))
      .toList();

    for (Chunk chunk : nearestFirst) {
      if (System.nanoTime() >= deadline || searches.get() >= MAX_SEARCHES) return;
      if (!pending.remove(chunk)) continue;
      if (chunk.isLoaded() && shouldSearch(chunk)) search(chunk);
    }
  }

  private void search(@NotNull Chunk chunk) {
    Regions.at(Challenges.getInstance(), chunkOrigin(chunk), () -> snapshotAndSearch(chunk));
  }

  @NotNull
  private static Location chunkOrigin(@NotNull Chunk chunk) {
    World world = chunk.getWorld();
    return new Location(world, chunk.getX() << 4, world.getMinHeight(), chunk.getZ() << 4);
  }

  private void snapshotAndSearch(@NotNull Chunk chunk) {
    World world = chunk.getWorld();
    int minHeight = world.getMinHeight();
    int height = world.getMaxHeight() - minHeight;
    ChunkSnapshot snapshot = chunk.getChunkSnapshot(false, false, false);
    List<Location> players = Bukkit.getOnlinePlayers().stream()
      .filter(player -> player.getWorld() == world)
      .map(Player::getLocation)
      .toList();
    BiPredicate<Material, Supplier<BlockData>> filter = purgeFilter(chunk);
    boolean[] loadedSides = new boolean[SIDES.length];
    for (int side = 0; side < SIDES.length; side++) {
      loadedSides[side] = world.isChunkLoaded(chunk.getX() + SIDES[side][0], chunk.getZ() + SIDES[side][1]);
    }

    searches.incrementAndGet();
    Challenges.getInstance().runAsync(() -> {
      Purge purge;
      int[] order;
      try {
        purge = findPurge(snapshot, minHeight, height, loadedSides, filter, BlockPurgeChallenge::reactsToRemoval);
        order = ChunkFillQueue.orderByDistance(purge.cells(), players, snapshot.getX() << 4, snapshot.getZ() << 4, minHeight, height);
      } catch (RuntimeException exception) {
        searches.decrementAndGet();
        throw exception;
      }
      if (!Challenges.getInstance().isEnabled()) return;

      Regions.nextTick(Challenges.getInstance(), chunkOrigin(chunk), () -> {
        searches.decrementAndGet();
        if (!isEnabled()) return;
        if (order.length == 0) {
          onChunkPurged(chunk);
          return;
        }
        BitSet updates = purge.updates();
        fills.submit(chunk, minHeight, minHeight + height - 1,
          block -> filter.test(block.getType(), block::getBlockData) ? replacementFor(block.getBlockData()) : null,
          block -> updates.get(cell(block.getX() & 15, block.getY() - minHeight, block.getZ() & 15, height)),
          () -> order, false, () -> onChunkPurged(chunk));
      });
    });
  }

  // Cells to purge, and the ones among them that are removed with block updates: only those next to a
  // block that stays and reacts to losing that neighbour, so whatever stood on them breaks. Anything else,
  // another purged cell, air or a full block like the stone around a cave wall, has nothing to hear, and
  // that is nearly every cell. Across the chunk edge, an update goes out only if the neighbouring chunk is
  // loaded, since it would load that chunk synchronously otherwise; the neighbour's blocks are not in the
  // snapshot, so they count as reacting.
  @NotNull
  static Purge findPurge(@NotNull ChunkSnapshot snapshot, int minHeight, int height, @NotNull boolean[] loadedSides,
                         @NotNull BiPredicate<Material, Supplier<BlockData>> isPurged,
                         @NotNull BiPredicate<Material, Boolean> reacts) {
    boolean[] purged = new boolean[16 * 16 * height];
    // Whether a block that stays reacts to a neighbour beside or below it going, and to the one it rests on.
    boolean[] reactsBeside = new boolean[purged.length];
    boolean[] reactsOnTop = new boolean[purged.length];
    int count = 0;
    for (int x = 0; x < 16; x++) {
      for (int z = 0; z < 16; z++) {
        for (int y = 0; y < height; y++) {
          int blockX = x, blockY = y + minHeight, blockZ = z;
          Material type = snapshot.getBlockType(blockX, blockY, blockZ);
          // Material#isAir needs the server's registry, which the unit tests of this method do not have
          if (type == Material.AIR || type == Material.CAVE_AIR || type == Material.VOID_AIR) continue;
          int cell = cell(x, y, z, height);
          if (isPurged.test(type, () -> snapshot.getBlockData(blockX, blockY, blockZ))) {
            purged[cell] = true;
            count++;
          } else {
            reactsBeside[cell] = reacts.test(type, false);
            reactsOnTop[cell] = reacts.test(type, true);
          }
        }
      }
    }

    int[] cells = new int[count];
    BitSet updates = new BitSet(purged.length);
    int next = 0;
    for (int x = 0; x < 16; x++) {
      for (int z = 0; z < 16; z++) {
        for (int y = 0; y < height; y++) {
          int cell = cell(x, y, z, height);
          if (!purged[cell]) continue;
          cells[next++] = cell;
          if (needsUpdates(reactsBeside, reactsOnTop, loadedSides, x, y, z, height)) updates.set(cell);
        }
      }
    }
    return new Purge(cells, updates);
  }

  private static boolean needsUpdates(@NotNull boolean[] reactsBeside, @NotNull boolean[] reactsOnTop, @NotNull boolean[] loadedSides,
                                      int x, int y, int z, int height) {
    if (y + 1 < height && reactsOnTop[cell(x, y + 1, z, height)]) return true;
    if (y > 0 && reactsBeside[cell(x, y - 1, z, height)]) return true;
    for (int side = 0; side < SIDES.length; side++) {
      int nx = x + SIDES[side][0], nz = z + SIDES[side][1];
      if (nx < 0 || nx > 15 || nz < 0 || nz > 15) {
        if (loadedSides[side]) return true;
      } else if (reactsBeside[cell(nx, y, nz, height)]) {
        return true;
      }
    }
    return false;
  }

  // A full opaque block ignores a neighbour going, unless it falls once the block under it is gone or it is
  // an observer. Everything else (plants, torches, fences, liquids, redstone) may pop, reshape or flow.
  static boolean reactsToRemoval(@NotNull Material staying, boolean onTop) {
    if (!staying.isOccluding() || staying == Material.OBSERVER) return true;
    return onTop && staying.hasGravity();
  }

  // The same layout as a fill's order.
  private static int cell(int x, int y, int z, int height) {
    return (x * 16 + z) * height + y;
  }

  record Purge(@NotNull int[] cells, @NotNull BitSet updates) {
  }

}
