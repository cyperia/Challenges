package net.cyperia.challenges.plugin.challenges.implementation.setting;

import net.cyperia.challenges.plugin.challenges.type.abstraction.GameRuleSetting;
import org.bukkit.GameRule;

public class ImmediateRespawnSetting extends GameRuleSetting {

  public ImmediateRespawnSetting() {
    super(GameRule.DO_IMMEDIATE_RESPAWN, true);
  }

}
