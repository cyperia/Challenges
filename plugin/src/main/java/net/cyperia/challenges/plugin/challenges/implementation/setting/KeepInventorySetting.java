package net.cyperia.challenges.plugin.challenges.implementation.setting;

import net.cyperia.challenges.plugin.challenges.type.abstraction.GameRuleSetting;
import org.bukkit.GameRule;

public class KeepInventorySetting extends GameRuleSetting {

  public KeepInventorySetting() {
    super(GameRule.KEEP_INVENTORY, true);
  }

}
