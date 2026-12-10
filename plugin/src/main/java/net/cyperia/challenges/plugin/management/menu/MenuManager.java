package net.cyperia.challenges.plugin.management.menu;

import com.google.common.base.Preconditions;
import lombok.Getter;
import net.cyperia.challenges.plugin.ChallengeAPI;
import net.cyperia.challenges.plugin.Challenges;
import net.cyperia.challenges.plugin.challenges.type.EntryAccess;
import net.cyperia.challenges.plugin.challenges.type.IChallenge;
import net.cyperia.challenges.plugin.challenges.type.abstraction.menu.MenuSetting;
import net.cyperia.challenges.plugin.content.i18n.LocalizableMessage;
import net.cyperia.challenges.plugin.content.i18n.MessageKey;
import net.cyperia.challenges.plugin.content.i18n.Prefix;
import net.cyperia.challenges.plugin.content.loader.LanguageLoader;
import net.cyperia.challenges.plugin.management.files.ConfigManager;
import net.cyperia.challenges.plugin.management.menu.generator.AbstractMenuGenerator;
import net.cyperia.challenges.plugin.management.menu.generator.impl.MainMenuGenerator;
import net.cyperia.challenges.plugin.management.menu.generator.types.IChallengesMenuGenerator;
import net.cyperia.challenges.plugin.permission.ChallengesPermissions;
import net.cyperia.commons.bukkit.utils.animation.SoundSample;
import net.cyperia.commons.bukkit.utils.menu.MenuPosition;
import net.cyperia.commons.common.config.Document;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permissible;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;


public final class MenuManager {

  public static final int[] GUI_SLOTS = {30, 32, 19, 25, 11, 15, 4};
  @Getter
  private final boolean newSuffix;
  @Getter
  private final boolean updatedSuffix;
  @Getter
  private final boolean displayNewInFront;
  @Getter
  private final boolean displayUpdatedInFront;

  private final boolean permissionToManageGUI;
  private final Set<String> lockedMenus;
  @Getter
  private boolean generated = false;
  private final MainMenuGenerator mainMenu;
  private MenuTitleRenderer titleRenderer = MenuTitleRenderer.VANILLA;

  public MenuManager() {
    Document config = Challenges.getInstance().getConfigDocument();
    newSuffix = config.getBoolean(ConfigManager.Keys.NEW_SUFFIX);
    updatedSuffix = config.getBoolean(ConfigManager.Keys.UPDATED_SUFFIX);
    displayNewInFront = config.getBoolean(ConfigManager.Keys.NEW_IN_FRONT);
    displayUpdatedInFront = config.getBoolean(ConfigManager.Keys.UPDATED_IN_FRONT);
    permissionToManageGUI = config.getBoolean(ConfigManager.Keys.MANAGE_SETTINGS_PERMISSION);
    lockedMenus = lockedMenus(config.getStringList(ConfigManager.Keys.LOCKED_MENUS));

    mainMenu = new MainMenuGenerator();

    ChallengeAPI.subscribeLoader(LanguageLoader.class, this::generateMenus);
    ChallengeAPI.subscribeLoader(LanguageLoader.class, this::reopenCurrentMenus);
    ChallengeAPI.subscribeLoader(LanguageLoader.class, mainMenu::updatePages);
  }

  public void generateMenus() {
    for (MenuType<?> value : MenuType.values()) {
      if (value.getMenuGenerator() instanceof IChallengesMenuGenerator generator) {
        generator.resetCache();
      }
    }

    for (IChallenge challenge : Challenges.getInstance().getChallengeManager().getChallenges()) {
      if (!challenge.isVisible()) continue;
      challenge.getMenu().getMenuGenerator().addToCache(challenge);
      if (challenge instanceof MenuSetting menuSetting) {
        menuSetting.getMenuGenerator().updatePages(); // trigger regeneration (e.g. to apply message override)
      }
    }

    mainMenu.updatePages();
    for (MenuType<?> value : MenuType.values()) {
      value.getMenuGenerator().updatePages();
    }

    generated = true;
  }

  public void setTitleRenderer(@NotNull MenuTitleRenderer titleRenderer) {
    Preconditions.checkNotNull(titleRenderer, "Cannot set MenuTitleRenderer to null");
    this.titleRenderer = titleRenderer;
    mainMenu.markStale();
  }

  @NotNull
  public Component renderTitle(@NotNull Locale locale, @NotNull LocalizableMessage title, @Nullable LocalizableMessage subtitle, int rows, int page, int pageCount) {
    return titleRenderer.render(locale, title, subtitle, rows, page, pageCount);
  }

  public void invalidateMainMenu() {
    mainMenu.markStale();
  }

  public void openMainMenu(@NotNull Player player) {
    SoundSample.PLOP.play(player);
    mainMenu.openMenu(player);
  }

  public void openMainMenuInstantly(@NotNull Player player) {
    mainMenu.openMenuInstantly(player, true);
  }

  /**
   * @return If the specified menu page be opened.
   * The menu may not be opened, when there are no challenges registered to that menu, the languages are not loaded or the menu is locked
   */
  public boolean openMenu(@NotNull Player player, @NotNull MenuType<?> type, int page) {
    if (!generated) {
      SoundSample.BASS_OFF.play(player);
      player.sendMessage(Prefix.FALLBACK + "§cCould not open gui, languages are not loaded");
      player.sendMessage(Prefix.FALLBACK + "§cIs the plugin set up correctly?");
      return false;
    }

    if (isMenuLocked(type)) {
      SoundSample.BASS_OFF.play(player);
      MessageKey.of("menu.restricted.click").send(player, Prefix.CHALLENGES);
      return false;
    }

    type.getMenuGenerator().openMenu(player, page);

    return true;
  }

  public void reopenCurrentMenus() {
    for (Player player : Bukkit.getOnlinePlayers()) {
      reopenCurrentMenu(player);
    }
  }

  public void reopenCurrentMenu(@NotNull Player player) {
    // applies language change
    if (MenuPosition.get(player) instanceof AbstractMenuGenerator.GeneratorMenuPosition position) {
      position.reopen(player);
    }
  }

  public void playNoPermissionsEffect(@NotNull Player player) {
    SoundSample.BASS_OFF.play(player);
    MessageKey.of("command.no-permission").send(player, Prefix.CHALLENGES);
  }

  // true means the rejection effect has already been played and the click must not be handled
  public boolean denySettingsChange(@NotNull Player player) {
    if (maySettingsChange(permissionToManageGUI, player)) return false;
    playNoPermissionsEffect(player);
    return true;
  }

  // true means the rejection effect has already been played and the click must not be handled
  public boolean denyLockedChange(@NotNull Player player, @NotNull IChallenge challenge) {
    if (!isLocked(challenge, player)) return false;
    SoundSample.BASS_OFF.play(player);
    MessageKey.of("menu.restricted.click").send(player, Prefix.CHALLENGES);
    return true;
  }

  public boolean isLocked(@NotNull IChallenge challenge, @NotNull Permissible viewer) {
    return EntryAccess.isLocked(challenge, viewer) || isMenuLocked(challenge.getMenu());
  }

  public boolean isMenuLocked(@NotNull MenuType<?> menu) {
    return lockedMenus.contains(menu.getKey());
  }

  static Set<String> lockedMenus(@NotNull List<String> keys) {
    Set<String> locked = new HashSet<>();
    for (String key : keys) locked.add(key.trim().toLowerCase(Locale.ROOT));
    return Set.copyOf(locked);
  }

  static boolean maySettingsChange(boolean permissionRequired, @NotNull Permissible player) {
    return !permissionRequired || player.hasPermission(ChallengesPermissions.MANAGE);
  }

}
