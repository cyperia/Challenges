package net.cyperia.challenges.plugin.challenges.type.abstraction;

import net.cyperia.commons.bukkit.utils.misc.Regions;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

public abstract class GameRuleSetting extends Setting {

  private final GameRule<Boolean> rule;
  private final boolean enabledValue;

  protected GameRuleSetting(@NotNull GameRule<Boolean> rule, boolean enabledValue) {
    this.rule = rule;
    this.enabledValue = enabledValue;
  }

  @Override
  protected void onEnable() {
    setRule(enabledValue);
  }

  @Override
  protected void onDisable() {
    setRule(!enabledValue);
  }

  // A regionised server disables plugins on its shutdown thread, where game rules cannot change.
  // The saved round keeps the setting, which applies the rule again when it resumes.
  @Override
  public void handleShutdown() {
    if (Bukkit.isGlobalTickThread()) super.handleShutdown();
  }

  private void setRule(boolean value) {
    Regions.global(plugin, () -> {
      for (World world : Bukkit.getWorlds()) {
        world.setGameRule(rule, value);
      }
    });
  }

}
