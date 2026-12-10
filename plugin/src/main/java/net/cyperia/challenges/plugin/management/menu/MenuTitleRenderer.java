package net.cyperia.challenges.plugin.management.menu;

import net.cyperia.challenges.plugin.content.i18n.LocalizableMessage;
import net.cyperia.challenges.plugin.content.i18n.MessageKey;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public interface MenuTitleRenderer {

  MenuTitleRenderer VANILLA = (locale, title, subtitle, rows, page, pageCount) -> {
    if (pageCount > 1) {
      Object[] parts = subtitle == null ? new Object[]{page + 1} : new Object[]{subtitle, page + 1};
      subtitle = LocalizableMessage.join(MessageKey.of("menu.title-delimiter"), null, parts.length, parts);
    }
    return subtitle == null
      ? MessageKey.of("menu.title-format").asComponent(locale, title)
      : MessageKey.of("menu.title-format-sub").asComponent(locale, title, subtitle);
  };

  /**
   * {@code page} counts from 0.
   */
  @NotNull
  Component render(@NotNull Locale locale, @NotNull LocalizableMessage title, @Nullable LocalizableMessage subtitle, int rows, int page, int pageCount);

}
