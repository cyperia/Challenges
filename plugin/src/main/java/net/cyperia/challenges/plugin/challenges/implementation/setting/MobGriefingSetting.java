package net.cyperia.challenges.plugin.challenges.implementation.setting;

import net.cyperia.challenges.plugin.challenges.type.abstraction.GameRuleSetting;
import org.bukkit.GameRule;

public class MobGriefingSetting extends GameRuleSetting {

  public MobGriefingSetting() {
    super(GameRule.MOB_GRIEFING, false);
  }

}
