package net.cyperia.challenges.plugin.challenges.type;

import net.cyperia.challenges.plugin.content.i18n.LocalizableMessage;
import net.cyperia.challenges.plugin.management.menu.MenuType;
import org.jetbrains.annotations.NotNull;

public interface ChecklistGoal extends IGoal, Checklist {

  @NotNull
  @Override
  default LocalizableMessage getChecklistTitle() {
    return MenuType.GOAL.getMenuName();
  }

}
