package net.cyperia.challenges.plugin.management.server.scoreboard;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import lombok.Getter;
import lombok.ToString;
import net.cyperia.challenges.plugin.Challenges;
import net.cyperia.challenges.plugin.content.i18n.LocalizableMessage;
import net.cyperia.challenges.plugin.content.i18n.MessageKey;
import net.cyperia.challenges.plugin.content.i18n.hook.LanguageProvider;
import net.cyperia.challenges.plugin.content.i18n.impl.format.ComponentArguments;
import net.cyperia.commons.bukkit.utils.logging.Logger;
import net.cyperia.commons.bukkit.utils.misc.Regions;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.function.BiConsumer;

public final class ChallengeScoreboard {

  public static final int MAX_LINES = 15;
  // Finds can ask for an update every tick; a sidebar that changes twice a second still reads as live
  static final long MIN_INTERVAL_MILLIS = 500;

  // Owned by the global region, applyHide only removes from it
  private final Map<UUID, Shown> shown = new ConcurrentHashMap<>();
  private final AtomicBoolean updateQueued = new AtomicBoolean();
  private volatile long lastPass;
  private BiConsumer<ScoreboardInstance, Player> content = (_, _) -> {
  };

  // What a player's objective shows, so the next pass only sends what changed
  private record Shown(@NotNull Objective objective, @NotNull Component title, @NotNull List<Component> lines) {
  }

  public void setContent(@NotNull BiConsumer<ScoreboardInstance, Player> content) {
    this.content = content;
  }

  public void applyHide(@NotNull Player player) {
    Shown previous = shown.remove(player.getUniqueId());
    if (previous == null) return;
    Regions.global(Challenges.getInstance(), () -> unregister(previous.objective()));
  }

  // Updates asked for before the queued one runs are folded into it, it reads the state of when it runs.
  // The content of every player is built in one pass, which lets them share what does not depend on the viewer.
  public void update() {
    if (!updateQueued.compareAndSet(false, true)) return;
    Challenges plugin = Challenges.getInstance();
    Runnable pass = () -> {
      updateQueued.set(false);
      lastPass = System.currentTimeMillis();
      Map<Object, Object> shared = new HashMap<>();
      for (Player player : List.copyOf(plugin.getPlayerManager().getAudience())) {
        updateOnGlobal(player, shared);
      }
    };
    long delay = delayTicks(lastPass, System.currentTimeMillis());
    if (delay == 0 || !plugin.isEnabled()) {
      Regions.global(plugin, pass);
    } else {
      Regions.later(plugin, pass, delay);
    }
  }

  // Ticks until a pass may run again, 0 for at once
  static long delayTicks(long lastPass, long now) {
    long wait = lastPass + MIN_INTERVAL_MILLIS - now;
    return wait <= 0 ? 0 : Math.ceilDiv(wait, 50);
  }

  // Runs on the global region, so two updates of one player never overlap: the objective name is
  // constant and sending it twice at once crashes the client ("An objective with the name 'xxx' already exists!")
  public void update(@NotNull Player player) {
    Regions.global(Challenges.getInstance(), () -> updateOnGlobal(player, new HashMap<>()));
  }

  private void updateOnGlobal(@NotNull Player player, @NotNull Map<Object, Object> shared) {
    if (!isShown()) return;

    try {
      ScoreboardInstance instance = new ScoreboardInstance(shared);
      content.accept(instance, player);

      LanguageProvider languageProvider = Challenges.getInstance().getTranslationManager().getLanguageProvider();
      Locale locale = languageProvider.getPlayerLanguage(player);

      ArrayList<Component> lines = instance.getLines(locale);
      if (lines.isEmpty()) {
        Shown previous = shown.remove(player.getUniqueId());
        if (previous != null) unregister(previous.objective());
        return;
      }
      // Empty unless a server's resource pack hangs a footer from the title; {0} is the line count
      Component titleFooter = MessageKey.of("scoreboard.title-footer").asComponent(locale, lines.size());
      Component title = isBlank(titleFooter)
        ? instance.getTitle().asComponent(locale)
        : instance.getTitle().asComponent(locale).append(titleFooter);

      PlayerScoreboards.use(player, scoreboard -> show(scoreboard, player, title, lines));

    } catch (Exception ex) {
      Logger.error("Unable to update scoreboard for player '{}'", player.getName(), ex);
    }
  }

  private void show(@NotNull Scoreboard scoreboard, @NotNull Player player, @NotNull Component title, @NotNull List<Component> lines) {
    UUID id = player.getUniqueId();
    String name = String.valueOf(id.hashCode());
    Shown previous = shown.get(id);
    Objective objective = scoreboard.getObjective(name);

    // Another board was put on the player since, or something else took the objective's name
    if (previous == null || objective == null || !objective.equals(previous.objective())) {
      if (previous != null) unregister(previous.objective());
      if (objective != null) unregister(objective);
      objective = registerDummyObjective(scoreboard, name, title);
      for (int i = 0; i < lines.size(); i++) {
        addLine(objective, i, lines.get(i));
      }
      objective.setDisplaySlot(DisplaySlot.SIDEBAR);
      shown.put(id, new Shown(objective, title, List.copyOf(lines)));
      return;
    }

    if (!title.equals(previous.title())) objective.displayName(title);
    List<Component> before = previous.lines();
    for (int i : changedLines(before, lines)) {
      if (i >= before.size()) {
        addLine(objective, i, lines.get(i));
      } else {
        objective.getScore(String.valueOf(i)).customName(lines.get(i));
      }
    }
    for (int i = lines.size(); i < before.size(); i++) {
      objective.getScore(String.valueOf(i)).resetScore();
    }
    shown.put(id, new Shown(objective, title, List.copyOf(lines)));
  }

  // The indexes of the new lines that differ from the old ones, lines the old board did not have included
  @NotNull
  static List<Integer> changedLines(@NotNull List<Component> before, @NotNull List<Component> after) {
    List<Integer> changed = new ArrayList<>();
    for (int i = 0; i < after.size(); i++) {
      if (i >= before.size() || !after.get(i).equals(before.get(i))) changed.add(i);
    }
    return changed;
  }

  private static void addLine(@NotNull Objective objective, int index, @NotNull Component line) {
    Score entry = objective.getScore(String.valueOf(index));
    entry.customName(line);
    entry.setScore(MAX_LINES - index);
    entry.numberFormat(NumberFormat.blank());
  }

  private static boolean isBlank(@NotNull Component line) {
    return PlainTextComponentSerializer.plainText().serialize(line).isBlank();
  }

  public void show() {
    Challenges.getInstance().getScoreboardManager().setCurrentScoreboard(this);
  }

  public void hide() {
    if (Challenges.getInstance().getScoreboardManager().getCurrentScoreboard() != this) return;
    Challenges.getInstance().getScoreboardManager().setCurrentScoreboard(null);
  }

  public boolean isShown() {
    return Challenges.getInstance().getScoreboardManager().isShown(this);
  }

  private void unregister(@Nullable Objective objective) {
    try {
      if (objective == null) return;
      objective.unregister();
    } catch (IllegalStateException ex) {
      // already gone with the board it was on
    }
  }

  @NotNull
  private Objective registerDummyObjective(@NotNull Scoreboard scoreboard, @NotNull String name, @NotNull Component displayName) {
    return scoreboard.registerNewObjective(name, Criteria.DUMMY, displayName);
  }

  @ToString
  public static final class ScoreboardInstance {

    private final Object[] lines = new Object[MAX_LINES]; // either LocalizableMessage or Component
    @Getter
    private LocalizableMessage title = MessageKey.of("scoreboard.title");
    private int linesIndex = 0;
    private final Map<Object, Object> shared;

    ScoreboardInstance(@NotNull Map<Object, Object> shared) {
      this.shared = shared;
    }

    /** Computed by the first board of an update and handed to the other boards of it, keyed by e.g. its supplier. */
    @NotNull
    @SuppressWarnings("unchecked")
    public <T> T shared(@NotNull Object key, @NotNull Supplier<T> compute) {
      return (T) shared.computeIfAbsent(key, _ -> compute.get());
    }

    @NotNull
    public ScoreboardInstance addEmptyLine() {
      return addLine(Component.empty());
    }

    public ScoreboardInstance addLine(@NotNull Component text) {
      addLine((Object) text);
      return this;
    }

    @NotNull
    public ScoreboardInstance addLine(@NotNull LocalizableMessage line) {
      addLine((Object) line);
      return this;
    }

    @NotNull
    public ScoreboardInstance addLine(@NotNull MessageKey line, @NotNull Object... args) {
      if (args.length == 0) {
        addLine((Object) line);
      } else {
        addLine((Object) line.withArgs(args));
      }
      return this;
    }

    private void addLine(@NotNull Object lineObj) {
      if (linesIndex >= lines.length)
        throw new IllegalStateException("All lines are already used! (" + lines.length + ")");
      lines[linesIndex++] = lineObj;
    }

    @NotNull
    public ArrayList<Component> getLines(@NotNull Locale locale) {
      ArrayList<Component> list = new ArrayList<>(lines.length);
      for (Object line : lines) {
        if (line == null) continue;

        Component component = line instanceof LocalizableMessage message
          ? message.asComponent(locale)
          : ComponentArguments.convertToComponent(line);
        // the title plate leaves room above the first line, so a board never opens with a blank one
        if (list.isEmpty() && isBlank(component)) continue;
        list.add(component);
      }
      return list;
    }

    @NotNull
    public ScoreboardInstance setTitle(@NotNull LocalizableMessage title) {
      this.title = title;
      return this;
    }

    public int getRemainingLines() {
      return MAX_LINES - linesIndex;
    }
  }

}
