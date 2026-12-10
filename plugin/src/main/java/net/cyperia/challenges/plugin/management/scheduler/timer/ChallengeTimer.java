package net.cyperia.challenges.plugin.management.scheduler.timer;

import lombok.Getter;
import lombok.Setter;
import net.cyperia.challenges.plugin.ChallengeAPI;
import net.cyperia.challenges.plugin.Challenges;
import net.cyperia.challenges.plugin.challenges.type.IGoal;
import net.cyperia.challenges.plugin.content.i18n.ArgumentFormat;
import net.cyperia.challenges.plugin.content.i18n.LocalizableMessage;
import net.cyperia.challenges.plugin.content.i18n.MessageKey;
import net.cyperia.challenges.plugin.content.i18n.Prefix;
import net.cyperia.challenges.plugin.content.i18n.TranslationManager;
import net.cyperia.challenges.plugin.content.i18n.impl.format.ComponentFormatter;
import net.cyperia.challenges.plugin.content.loader.LanguageLoader;
import net.cyperia.challenges.plugin.management.files.ConfigManager;
import net.cyperia.challenges.plugin.management.scheduler.policy.ExtraWorldPolicy;
import net.cyperia.challenges.plugin.management.scheduler.policy.PlayerCountPolicy;
import net.cyperia.challenges.plugin.management.scheduler.policy.TimerPolicy;
import net.cyperia.challenges.plugin.management.scheduler.task.ScheduledTask;
import net.cyperia.challenges.plugin.management.server.ChallengeEndCause;
import net.cyperia.challenges.plugin.management.server.scoreboard.ChallengeActionBar;
import net.cyperia.challenges.plugin.spigot.events.ChallengeEndEvent;
import net.cyperia.commons.bukkit.utils.animation.SoundSample;
import net.cyperia.commons.bukkit.utils.logging.Logger;
import net.cyperia.commons.bukkit.utils.misc.Regions;
import net.cyperia.commons.common.config.Document;
import net.cyperia.commons.common.config.FileDocument;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

public final class ChallengeTimer {

  private final Map<Locale, TimerFormat> compiledFormats = new ConcurrentHashMap<>();
  private final Map<Locale, TimerFormat> compiledUnitFormats = new ConcurrentHashMap<>();
  private final Document configuredFormat;
  private final Map<String, String> colors;
  @Setter
  @NotNull
  private Function<Player, TimerStyle> styles = _ -> TimerStyle.DEFAULT;

  private final boolean specificStartSounds, defaultStartSound;
  private final boolean holdWhileEmpty;
  private final int gradientDuration;
  private final GradientDirection gradientDirection;
  private TimerActionBarUpdateScheduler updateActionbarScheduler;
  private Object pausedParticleScheduler;

  // Changed on the global region, read from every region
  @Getter
  private volatile boolean playPausedParticled;
  @Getter
  private volatile long time = 0;
  @Getter
  private volatile int countdown;
  @Getter
  private volatile int initialCountdown;
  @Getter
  private volatile boolean countdownRunning = false;
  @Getter
  private volatile boolean countingUp = true;
  @Getter
  private volatile boolean paused = true;
  @Getter
  private volatile boolean hidden = false;

  public ChallengeTimer() {
    Document pluginConfig = Challenges.getInstance().getConfigDocument();
    specificStartSounds = pluginConfig.getBoolean(ConfigManager.Keys.ENABLE_SPECIFIC_START_SOUNDS);
    defaultStartSound = pluginConfig.getBoolean(ConfigManager.Keys.ENABLE_DEFAULT_START_SOUNDS);
    boolean gradientEnabled = pluginConfig.getBoolean(ConfigManager.Keys.TIMER_GRADIENT_ENABLED);
    boolean gradientAnimated = pluginConfig.getBoolean(ConfigManager.Keys.TIMER_GRADIENT_ANIMATED, true);
    gradientDuration = pluginConfig.getInt(ConfigManager.Keys.TIMER_GRADIENT_DURATION);
    gradientDirection = pluginConfig.getEnum(ConfigManager.Keys.TIMER_GRADIENT_DIRECTION, GradientDirection.LTR);
    playPausedParticled = pluginConfig.getBoolean(ConfigManager.Keys.PAUSED_PARTICLES);
    holdWhileEmpty = pluginConfig.getBoolean(ConfigManager.Keys.PAUSE_ON_LAST_LEAVE);
    Map<String, String> gradients = TimerColors.gradients(pluginConfig.getDocument(ConfigManager.Keys.TIMER_COLORS), Logger::warn);
    colors = gradientEnabled ? gradients : TimerColors.solid(gradients);
    configuredFormat = pluginConfig.getDocument(ConfigManager.Keys.TIMER_FORMAT);

    // A gradient that stands still only changes with the text, which the default scheduler sends once a second
    if (gradientEnabled && gradientAnimated) {
      setUpdateActionbarScheduler(new GradientActionBarUpdateScheduler());
    } else {
      setUpdateActionbarScheduler(new DefaultActionBarUpdateScheduler());
    }

    setPlayPausedParticleScheduler(new PausedParticleScheduler());

    Challenges.getInstance().getScheduler().register(this);
    Challenges.getInstance().getLoaderRegistry().subscribe(LanguageLoader.class, this::recompileFormats);
    Challenges.getInstance().getLoaderRegistry().subscribe(LanguageLoader.class, this::updateActionbar);
  }

  public void setUpdateActionbarScheduler(@NotNull TimerActionBarUpdateScheduler updateActionbarScheduler) {
    if (this.updateActionbarScheduler != null) {
      Challenges.getInstance().getScheduler().unregister(this.updateActionbarScheduler);
    }

    this.updateActionbarScheduler = updateActionbarScheduler;
    Challenges.getInstance().getScheduler().register(updateActionbarScheduler);
  }

  public void setPlayPausedParticled(boolean play) {
    onGlobal(() -> {
      if (this.playPausedParticled == play) return;
      setPlayPausedParticleScheduler(pausedParticleScheduler);
      this.playPausedParticled = play;
    });
  }

  public void setPlayPausedParticleScheduler(@Nullable Object pausedParticleScheduler) {
    if (this.pausedParticleScheduler != null) {
      Challenges.getInstance().getScheduler().unregister(this.pausedParticleScheduler);
    }

    this.pausedParticleScheduler = pausedParticleScheduler;
    if (pausedParticleScheduler != null && playPausedParticled) {
      Challenges.getInstance().getScheduler().register(pausedParticleScheduler);
    }
  }

  public void recompileFormats() {
    compiledFormats.clear();
    compiledUnitFormats.clear();
    Locale language = Challenges.getInstance().getLoaderRegistry().findLoaderByClassOrThrow(LanguageLoader.class).getConfigLanguage();
    getOrCompileFormat(language);
  }

  public void enable() {
    boolean fresh = Challenges.getInstance().getServerManager().isFresh();
    for (World world : ChallengeAPI.getGameWorlds()) {
      applyPauseRules(world);
      // Only the overworld has a clock since 26.1, setFullTime throws for the nether and the end.
      if (fresh && world.getEnvironment() == World.Environment.NORMAL) world.setFullTime(0);
      // A pregenerated world brings the weather it was saved with
      if (fresh) {
        world.setStorm(false);
        world.setThundering(false);
      }
    }
  }

  // A paused world stands still, so a server waiting in a pool neither turns to night nor starts raining
  public void applyPauseRules(@NotNull World world) {
    Regions.global(Challenges.getInstance(), () -> {
      // overhaul post-1.21: DO_DAYLIGHT_CYCLE -> ADVANCE_TIME
      world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, !paused);
      world.setGameRule(GameRule.DO_WEATHER_CYCLE, !paused);
    });
  }

  private static void onGlobal(@NotNull Runnable task) {
    Regions.global(Challenges.getInstance(), task);
  }

  private void updatePauseRules() {
    ChallengeAPI.getGameWorlds().forEach(this::applyPauseRules);
  }

  @NotNull
  private TimerFormat getOrCompileFormat(@NotNull Locale locale) {
    // A magnitude the config leaves empty is written as the language writes it
    return compiledFormats.computeIfAbsent(locale, forLocale -> new TimerFormat(magnitude -> {
      String configured = configuredFormat.getString(magnitude, "");
      return configured.isEmpty() ? MessageKey.of("timer.time.format", magnitude).localizeRawValueAsSingleLine(forLocale) : configured;
    }));
  }

  @NotNull
  private TimerFormat getOrCompileFormat(@NotNull Locale locale, @NotNull TimerStyle style) {
    if (!style.units()) return getOrCompileFormat(locale);
    return compiledUnitFormats.computeIfAbsent(locale, forLocale ->
      new TimerFormat(magnitude -> MessageKey.of("timer.time.units", magnitude).localizeRawValueAsSingleLine(forLocale)));
  }

  @ScheduledTask(ticks = 20, async = false, timerPolicy = TimerPolicy.COUNTDOWN, playerPolicy = PlayerCountPolicy.SOMEONE)
  public void decrementCountdownSecond() {
    countdown--;

    if (countdown <= 0) {
      countdown = 0;
      countdownRunning = false;
      resume();
      return;
    }

    if (countdown % 60 == 0
      || countdown <= 30 && countdown % 10 == 0
      || countdown == 5 || countdown <= 3) {
      SoundSample.BASS_ON.broadcast();
      MessageKey.of("timer.messages.countdown.notification").broadcast(Prefix.TIMER, ArgumentFormat.TIME.apply(countdown));
    }
  }

  @ScheduledTask(ticks = 20, async = false, timerPolicy = TimerPolicy.STARTED, playerPolicy = PlayerCountPolicy.ALWAYS)
  public void incrementTimerSecond() {
    // The run stays started while nobody is here, so the players return to it without a /start.
    if (holdWhileEmpty && Challenges.getInstance().getPlayerManager().getPlayers().isEmpty()) return;
    if (countingUp) time++;
    else time--;

    if (time <= 0) {
      time = 0;
      if (!countingUp) handleHitZero();
      countingUp = true;
    }
  }

  public void updateActionbar() {
    updateActionbarScheduler.updateActionbar();
  }

  private void handleHitZero() {
    ChallengeAPI.endChallenge(ChallengeEndCause.TIMER_HIT_ZERO, null, ChallengeEndEvent.Source.TIMER);
  }

  public void resume() {
    resume(true);
  }

  public void resume(boolean playInGameEffects) {
    onGlobal(() -> {
      if (!paused) return;
      paused = false;
      countdownRunning = false;

      updateActionbar();
      updatePauseRules();

      Challenges.getInstance().getScheduler().fireTimerStatusChange();
      if (playInGameEffects) {
        MessageKey.of("timer.messages.started").broadcast(Prefix.TIMER);
        Challenges.getInstance().getTitleManager().sendTimerStatusTitle(MessageKey.of("title.timer-started"));
      }
      Challenges.getInstance().getServerManager().setNotFresh();
      Challenges.getInstance().getAutoResetManager().handleTimerStart();

      // Spectators are explicitly included: whoever died in the previous run is a spectator now and has
      // to be able to play again. Creative is exempt because it is how the server is set up, not how a
      // run is played, and vanished players are not part of the run at all.
      Challenges.getInstance().getPlayerManager().forEachOnOwnThread(Challenges.getInstance().getPlayerManager().getPlayers(), player -> {
        if (player.getGameMode() == GameMode.CREATIVE) return;
        player.setGameMode(GameMode.SURVIVAL);
      });

      if (!playInGameEffects) return;
      IGoal currentGoal = Challenges.getInstance().getChallengeManager().getCurrentGoal();
      if (currentGoal != null && specificStartSounds) {
        currentGoal.getStartSound().broadcast();
      } else if (defaultStartSound) {
        SoundSample.DRAGON_BREATH.broadcast();
      }
    });
  }

  public void pause(boolean playInGameEffects) {
    onGlobal(() -> {
      if (paused) return;
      paused = true;

      updateActionbar();
      updatePauseRules();

      Challenges.getInstance().getScheduler().fireTimerStatusChange();
      if (playInGameEffects) {
        Challenges.getInstance().getTitleManager().sendTimerStatusTitle(MessageKey.of("title.timer-paused"));
        MessageKey.of("timer.messages.paused").broadcast(Prefix.TIMER);
        SoundSample.BASS_OFF.broadcast();
      }
    });
  }

  public void toggle() {
    onGlobal(() -> {
      if (isStarted()) {
        pause(true);
      } else {
        resume();
      }
    });
  }

  public void reset() {
    onGlobal(() -> {
      if (!countingUp) pause(true);
      time = 0;
      countingUp = true;
      updateActionbar();
    });
  }

  @NotNull
  private Component renderActionbar(@NotNull Locale locale, @NotNull TimerStyle style, float phase) {
    String state, content;
    if (countdownRunning) {
      state = "countdown";
      content = MessageKey.of("timer.style.countdown").localizeWithPrimitiveArgsAsSingleLine(locale, getOrCompileFormat(locale, style).format(countdown));
    } else if (paused) {
      state = "paused";
      content = MessageKey.of("timer.style.paused").localizeRawValueAsSingleLine(locale);
    } else {
      state = countingUp ? "up" : "down";
      content = getOrCompileFormat(locale, style).format(time);
    }

    String gradient = style.colors() != null && !paused ? style.colors() : colors.get(state);
    String label = style.label() ? MessageKey.of("timer.style.label").localizeRawValueAsSingleLine(locale) : null;
    Component bar = ComponentFormatter.MINI_MESSAGE.deserialize(TimerStyle.gradient(gradient, phase, label, content));
    return style.dots() ? MessageKey.of("timer.style.dots").asComponent(locale, bar) : bar;
  }

  private record Rendering(@NotNull Locale locale, @NotNull TimerStyle style) {
  }

  private void sendActionbar(@NotNull Collection<? extends Player> targets, float phase) {
    Map<Rendering, Component> rendered = new HashMap<>();
    for (Player target : targets) {
      Rendering rendering = new Rendering(TranslationManager.getLocaleOf(target), styles.apply(target));
      target.sendActionBar(rendered.computeIfAbsent(rendering, key -> renderActionbar(key.locale(), key.style(), phase)));
    }
  }

  public synchronized void loadSession() {
    FileDocument config = Challenges.getInstance().getConfigManager().getSessionConfig();
    time = config.getInt("timer.seconds");
    countingUp = config.getBoolean("timer.countingUp", true);
    hidden = config.getBoolean("timer.hidden", false);
    countdown = config.getInt("timer.countdown.seconds");
    initialCountdown = config.getInt("timer.countdown.initial");
    paused = !config.getBoolean("timer.started", false);
  }

  public synchronized void saveSession(boolean async) {
    FileDocument config = Challenges.getInstance().getConfigManager().getSessionConfig();
    config.set("timer.seconds", time);
    config.set("timer.countingUp", countingUp);
    config.set("timer.hidden", hidden);
    config.set("timer.countdown.seconds", countdown);
    config.set("timer.countdown.initial", initialCountdown);
    config.set("timer.started", !paused);
    config.save(async);
  }

  public void addSeconds(int amount) {
    onGlobal(() -> setSeconds(time + amount));
  }

  public void setSeconds(long seconds) {
    onGlobal(() -> {
      this.time = Math.max(seconds, 0);
      updateActionbar();
    });
  }

  public void addCountdownSeconds(int amount) {
    onGlobal(() -> setCountdown(countdown + amount));
  }

  public void setCountdown(int seconds) {
    onGlobal(() -> {
      this.countdown = Math.max(seconds, 0);
      this.initialCountdown = this.countdown;
      updateActionbar();
    });
  }

  public void resumeCountdown() {
    onGlobal(() -> {
      if (!paused || countdownRunning) return;
      countdownRunning = true;
      updateActionbar();

      Challenges.getInstance().getScheduler().fireTimerStatusChange();

      MessageKey.of("timer.messages.countdown.started").broadcast(Prefix.TIMER, ArgumentFormat.TIME.apply(countdown));
      SoundSample.PLING.broadcast();
    });
  }

  public void pauseCountdown() {
    onGlobal(() -> {
      if (!countdownRunning) return;
      countdownRunning = false;

      updateActionbar();

      Challenges.getInstance().getScheduler().fireTimerStatusChange();

      MessageKey.of("timer.messages.countdown.paused").broadcast(Prefix.TIMER);
      SoundSample.BASS_OFF.broadcast();
    });
  }

  public void toggleCountdown() {
    onGlobal(() -> {
      if (countdownRunning) {
        pauseCountdown();
      } else {
        resumeCountdown();
      }
    });
  }

  public void setHidden(boolean hide) {
    onGlobal(() -> {
      if (this.hidden == hide) return;

      this.hidden = hide;
      updateActionbar();
      MessageKey.of("timer.messages." + (hide ? "hidden" : "shown")).broadcast(Prefix.TIMER);
      SoundSample.BASS_ON.broadcast();
    });
  }

  @NotNull
  public String getFormattedTime(@NotNull Locale locale) {
    return getOrCompileFormat(locale).format(time);
  }

  @NotNull
  public LocalizableMessage getFormattedTime() {
    return getFormattedTimeFor(time);
  }

  @NotNull
  public LocalizableMessage getFormattedTimeFor(long seconds) {
    return LocalizableMessage.from(locale -> getOrCompileFormat(locale).format(seconds));
  }

  @NotNull
  public TimerStatus getStatus() {
    return countdownRunning ? TimerStatus.COUNTDOWN : paused ? TimerStatus.PAUSED : TimerStatus.RUNNING;
  }

  public boolean isStarted() {
    return !paused;
  }

  public void setCountingUp(boolean countingUp) {
    onGlobal(() -> {
      if (this.countingUp == countingUp) return;

      this.countingUp = countingUp;
      updateActionbar();
      MessageKey.of("timer.messages.counting-" + (countingUp ? "up" : "down")).broadcast(Prefix.TIMER); // TODO
      SoundSample.BASS_ON.broadcast();
    });
  }

  public float getCountdownProgress() {
    // Both are read once, they change on another thread
    int remaining = countdown;
    int initial = initialCountdown;
    if (!countdownRunning || remaining > initial - 1) return 0;
    if (initial <= 0) return 0;
    return 1f - (float) remaining / initial;
  }

  public static class PausedParticleScheduler {

    @ScheduledTask(ticks = 20, async = false, timerPolicy = TimerPolicy.PAUSED)
    public void playPausedParticles() {
      Challenges.getInstance().getPlayerManager().forEachChallengePlayer(player -> {
        Location location = player.getLocation();
        if (location.getWorld() == null) return;
        location.getWorld().playEffect(location, Effect.ENDER_SIGNAL, 1);
      });
    }

  }

  public abstract class TimerActionBarUpdateScheduler {

    /** How often a low-network player gets a static actionbar instead of an animated one. */
    static final int REDUCED_INTERVAL_TICKS = 20;

    protected boolean sentEmpty;
    private final int ticksPerUpdate;
    private long tick;

    protected TimerActionBarUpdateScheduler(int ticksPerUpdate) {
      this.ticksPerUpdate = ticksPerUpdate;
    }

    public void updateActionbar() {
      if (shouldNotSendActionbarOrSendEmpty()) return;
      updateTimerActionbar();
    }

    public abstract void updateTimerActionbar();

    protected long getTick() {
      return tick;
    }

    /** Pure: whether this tick should send an actionbar update to a player under the given reduced state. */
    static boolean isDue(boolean reduced, long tick) {
      return !reduced || tick % REDUCED_INTERVAL_TICKS == 0;
    }

    protected boolean shouldNotSendActionbarOrSendEmpty() {
      tick += ticksPerUpdate;

      if (sentEmpty && hidden) return true;
      if (sentEmpty) sentEmpty = false;

      ChallengeActionBar currentActionBar = Challenges.getInstance().getScoreboardManager().getCurrentActionBar();
      if (currentActionBar == null && !hidden) {
        return false;
      }

      if (currentActionBar != null) {
        long currentTick = tick;
        Challenges.getInstance().getPlayerManager().forEachAudience(player -> {
          boolean reduced = Challenges.getInstance().getPlayerManager().isActionBarReduced(player);
          if (isDue(reduced, currentTick)) {
            currentActionBar.send(player);
          }
        });
      } else {
        sentEmpty = true;
        for (Player player : Bukkit.getOnlinePlayers()) {
          player.sendActionBar(Component.empty());
        }
      }

      return true;
    }

  }

  public class DefaultActionBarUpdateScheduler extends TimerActionBarUpdateScheduler {

    public DefaultActionBarUpdateScheduler() {
      super(20);
    }

    @Override
    @ScheduledTask(ticks = 20, timerPolicy = TimerPolicy.ALWAYS, playerPolicy = PlayerCountPolicy.ALWAYS, worldPolicy = ExtraWorldPolicy.ALWAYS)
    public void updateTimerActionbar() {
      if (shouldNotSendActionbarOrSendEmpty()) return;
      sendActionbar(Challenges.getInstance().getPlayerManager().getAudience(), 0);
    }

  }

  public class GradientActionBarUpdateScheduler extends TimerActionBarUpdateScheduler {

    private final int maxGradientTickProgress = gradientDuration * 2;
    private int currentGradientTickProgress;

    public GradientActionBarUpdateScheduler() {
      super(1);
    }

    @Override
    @ScheduledTask(ticks = 1, timerPolicy = TimerPolicy.ALWAYS, playerPolicy = PlayerCountPolicy.ALWAYS, worldPolicy = ExtraWorldPolicy.ALWAYS)
    public void updateTimerActionbar() {
      if (shouldNotSendActionbarOrSendEmpty()) return;

      currentGradientTickProgress = gradientDirection.incrementProgress(currentGradientTickProgress, maxGradientTickProgress);

      float phase = (float) currentGradientTickProgress / gradientDuration - 1; // [-1; 1]
      long currentTick = getTick();

      List<Player> full = new ArrayList<>();
      List<Player> reduced = new ArrayList<>();
      for (Player player : Challenges.getInstance().getPlayerManager().getAudience()) {
        (Challenges.getInstance().getPlayerManager().isActionBarReduced(player) ? reduced : full).add(player);
      }

      sendActionbar(full, phase);
      if (isDue(true, currentTick)) {
        sendActionbar(reduced, 0);
      }
    }

  }

  public enum GradientDirection {

    LTR {
      @Override
      public int incrementProgress(int currentProgress, int maxProgress) {
        if (currentProgress <= 0) {
          return maxProgress;
        } else {
          return currentProgress - 1;
        }
      }

    },
    RTL {
      @Override
      public int incrementProgress(int currentProgress, int maxProgress) {
        if (currentProgress >= maxProgress) {
          return 0;
        } else {
          return currentProgress + 1;
        }
      }
    };

    public abstract int incrementProgress(int currentProgress, int maxProgress);

  }

}
