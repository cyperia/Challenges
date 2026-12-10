package net.cyperia.challenges.plugin.management.server.scoreboard;

import lombok.RequiredArgsConstructor;
import net.cyperia.challenges.plugin.ChallengeAPI;
import net.cyperia.challenges.plugin.Challenges;
import net.cyperia.challenges.plugin.content.i18n.LocalizableMessage;
import net.cyperia.challenges.plugin.content.i18n.MessageKey;
import net.cyperia.challenges.plugin.content.i18n.TranslationManager;
import net.cyperia.commons.bukkit.utils.logging.Logger;
import net.cyperia.commons.bukkit.utils.misc.Regions;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;

public final class ChallengeBossBar {

  // By id: every rejoin is a new Player object, and the one of a session that ended must not stay reachable
  private final Map<UUID, BossBar> bossbars = new ConcurrentHashMap<>();
  private final AtomicBoolean updateQueued = new AtomicBoolean();
  private BiConsumer<BossBarInstance, Player> content = (_, _) -> {
  };

  @NotNull
  private BossBar createBossbar(@NotNull BossBarInstance instance) {
    return BossBar.bossBar(instance.title, instance.progress, instance.color, instance.style);
  }

  private void apply(@NotNull BossBar bossbar, @NotNull BossBarInstance instance, @NotNull Player player) {
    bossbar.color(instance.color);
    bossbar.overlay(instance.style);
    bossbar.progress(instance.progress);
    bossbar.name(instance.title);

    if (instance.visible) {
      player.showBossBar(bossbar);
    } else {
      player.hideBossBar(bossbar);
    }
  }

  public void setContent(@NotNull BiConsumer<BossBarInstance, Player> content) {
    this.content = content;
  }

  public void applyHide() {
    Challenges.getInstance().getPlayerManager().forEachAudience(this::applyHide);
  }

  public void applyHide(@NotNull Player player) {
    BossBar bossbar = bossbars.remove(player.getUniqueId());
    if (bossbar == null) return;
    player.hideBossBar(bossbar);
  }

  int countTracked() {
    return bossbars.size();
  }

  // Updates asked for before the queued one runs are folded into it, it reads the state of when it runs.
  // Players of one locale see the same title as long as the content gives them the same key and arguments,
  // so one update translates each title once per locale instead of once per player
  public void update() {
    Challenges plugin = Challenges.getInstance();
    if (!plugin.isEnabled() || !updateQueued.compareAndSet(false, true)) return;
    Regions.nextTick(plugin, () -> {
      updateQueued.set(false);
      if (!isShown()) return;
      Map<Title, Component> titles = new ConcurrentHashMap<>();
      plugin.getPlayerManager().forEachAudience(player -> update(player, titles));
    });
  }

  public void update(@NotNull Player player) {
    if (!isShown()) {
      Logger.warn("Tried to update bossbar which is not shown");
      return;
    }
    update(player, null);
  }

  private void update(@NotNull Player player, @Nullable Map<Title, Component> titles) {
    // A task queued before the quit would otherwise track the player again after applyHide forgot them
    if (!isShown() || !player.isOnline()) return;

    try {
      BossBarInstance instance = new BossBarInstance(player, titles);

      if (ChallengeAPI.isPaused()) {
        instance.setColor(BossBar.Color.RED);
        instance.setTitle(MessageKey.of("bossbar.timer-paused"));

        if (ChallengeAPI.isCountdown()) {
          instance.setProgress(ChallengeAPI.getCountdownProgress());
        }
      } else {
        content.accept(instance, player);
      }

      BossBar bossbar = bossbars.computeIfAbsent(player.getUniqueId(), _ -> createBossbar(instance));
      apply(bossbar, instance, player);
    } catch (Exception ex) {
      Logger.error("Unable to update bossbar for player '{}'", player.getName(), ex);
    }
  }

  public void show() {
    Challenges.getInstance().getScoreboardManager().showBossBar(this);
  }

  public void hide() {
    Challenges.getInstance().getScoreboardManager().hideBossBar(this);
  }

  public boolean isShown() {
    return Challenges.getInstance().getScoreboardManager().isShown(this);
  }

  private record Title(@NotNull Locale locale, @NotNull MessageKey key, @NotNull List<Object> args) {
  }

  @RequiredArgsConstructor
  public static final class BossBarInstance {

    private final Player player;
    @Nullable
    private final Map<Title, Component> titles;

    private Component title;
    private float progress = 1;
    private BossBar.Color color = BossBar.Color.WHITE;
    private BossBar.Overlay style = BossBar.Overlay.PROGRESS;
    private boolean visible = true;

    @NotNull
    public BossBarInstance setTitle(@NotNull MessageKey title, @NotNull Object... args) {
      if (titles == null) {
        this.title = title.asComponent(player, args);
        return this;
      }
      Locale locale = TranslationManager.getLocaleOf(player);
      this.title = titles.computeIfAbsent(new Title(locale, title, Arrays.asList(args)), _ -> title.asComponent(locale, args));
      return this;
    }

    @NotNull
    public BossBarInstance setTitle(@NotNull LocalizableMessage title) {
      this.title = title.asComponent(player);
      return this;
    }

    @NotNull
    public BossBarInstance setTitle(Component title) {
      this.title = title;
      return this;
    }

    @NotNull
    public BossBarInstance setProgress(float progress) {
      this.progress = Math.clamp(progress, 0, 1);
      return this;
    }

    @NotNull
    public BossBarInstance setColor(BossBar.Color color) {
      this.color = color;
      return this;
    }

    @NotNull
    public BossBarInstance setStyle(BossBar.Overlay style) {
      this.style = style;
      return this;
    }

    @NotNull
    public BossBarInstance setVisible(boolean visible) {
      this.visible = visible;
      return this;
    }

  }

}
