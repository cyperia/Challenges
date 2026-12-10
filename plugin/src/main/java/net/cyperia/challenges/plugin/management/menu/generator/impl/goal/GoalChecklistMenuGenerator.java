package net.cyperia.challenges.plugin.management.menu.generator.impl.goal;

import org.jetbrains.annotations.Nullable;
import net.cyperia.challenges.plugin.ChallengeAPI;
import net.cyperia.challenges.plugin.Challenges;
import net.cyperia.commons.bukkit.utils.misc.Regions;
import net.cyperia.challenges.plugin.challenges.type.Checklist;
import net.cyperia.challenges.plugin.challenges.type.Checklist.ChecklistCategory;
import net.cyperia.challenges.plugin.challenges.type.Checklist.ChecklistEntry;
import net.cyperia.challenges.plugin.challenges.type.helper.GoalLeaderboard;
import net.cyperia.challenges.plugin.content.i18n.LocalizableMessage;
import net.cyperia.challenges.plugin.content.i18n.MessageKey;
import net.cyperia.challenges.plugin.management.menu.format.ItemFormatter;
import net.cyperia.challenges.plugin.management.menu.generator.MultiPageSelectMenuGenerator;
import net.cyperia.challenges.plugin.permission.ChallengesPermissions;
import net.cyperia.challenges.plugin.content.i18n.Prefix;
import net.cyperia.commons.bukkit.utils.animation.SoundSample;
import net.cyperia.commons.bukkit.utils.menu.MenuClickInfo;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import org.bukkit.inventory.Inventory;
import org.bukkit.Material;
import net.cyperia.commons.bukkit.utils.menu.MenuClickType;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public class GoalChecklistMenuGenerator extends MultiPageSelectMenuGenerator<ChecklistEntry> {

  private static final int COLUMNS = 7;
  private static final int MAX_ROWS = 4;
  private static final Map<GoalChecklistView.Sort, Material> SORT_ITEMS = Map.of(
    GoalChecklistView.Sort.DEFAULT, Material.REPEATER,
    GoalChecklistView.Sort.TIME, Material.CLOCK,
    GoalChecklistView.Sort.FINDER, Material.PLAYER_HEAD);
  private static final Map<GoalChecklistView.Filter, Material> FILTER_ITEMS = Map.of(
    GoalChecklistView.Filter.ALL, Material.ENDER_EYE,
    GoalChecklistView.Filter.MISSING, Material.GRAY_DYE,
    GoalChecklistView.Filter.FOUND, Material.LIME_DYE);

  // Kept while the server runs, so /goal opens the way it was left
  private static final Map<UUID, GoalChecklistView> views = new ConcurrentHashMap<>();

  private final Checklist goal;
  private final Player viewer;
  private final GoalChecklistView view;
  private final List<ChecklistCategory> categories;
  private final int size;
  private final int[] slots;

  public GoalChecklistMenuGenerator(@NotNull Checklist goal, @NotNull Player viewer) {
    this(goal, viewer, views.getOrDefault(viewer.getUniqueId(), GoalChecklistView.DEFAULT));
  }

  private GoalChecklistMenuGenerator(@NotNull Checklist goal, @NotNull Player viewer, @NotNull GoalChecklistView view) {
    this(goal, viewer, view, goal.getChecklistCategories(viewer));
  }

  private GoalChecklistMenuGenerator(@NotNull Checklist goal, @NotNull Player viewer, @NotNull GoalChecklistView view,
                                     @NotNull List<ChecklistCategory> categories) {
    super(view.apply(view.select(() -> categories.isEmpty() ? goal.getChecklist(viewer) : GoalChecklistView.allOf(categories), categories),
        uuid -> Bukkit.getOfflinePlayer(uuid).getName())
      .toArray(ChecklistEntry[]::new));
    this.goal = goal;
    this.viewer = viewer;
    this.view = view;
    this.categories = categories;
    int rows = Math.clamp(Math.ceilDiv(elements.length, COLUMNS), 1, MAX_ROWS);
    this.size = (rows + 2) * 9;
    this.slots = calcSlots(rows, COLUMNS, size);
  }

  // a finder's name may need a lookup to be shown properly, so the menu opens once those are done
  public static void open(@NotNull Checklist checklist, @NotNull Player player) {
    GoalChecklistMenuGenerator menu = new GoalChecklistMenuGenerator(checklist, player);
    Challenges.getInstance().getPlayerManager().getNameProvider().load(menu.getFinders())
      .exceptionally(_ -> null)
      .thenRun(() -> Regions.nextTick(Challenges.getInstance(), player, () -> {
        if (!player.isOnline()) return;
        SoundSample.PLOP.play(player);
        menu.openMenu(player, 0);
      }));
  }

  @NotNull
  public Set<UUID> getFinders() {
    return Arrays.stream(elements).flatMap(entry -> entry.finders().stream()).collect(Collectors.toSet());
  }

  @NotNull
  @Override
  public LocalizableMessage getMenuName() {
    return goal.getChecklistTitle();
  }

  @NotNull
  @Override
  public LocalizableMessage getMenuSubtitle() {
    return goal.getName();
  }

  // Shift right click, so a stray click while browsing never changes the round
  @Override
  public void handleElementClick(@NotNull ChecklistEntry element, @NotNull MenuClickInfo info) {
    Player player = info.getPlayer();
    if (info.getType() != MenuClickType.RIGHT_SHIFT || !canEdit(element, player)) return;
    if (!goal.setDone(Objects.requireNonNull(element.id()), !element.done())) {
      SoundSample.BASS_OFF.play(player);
      return;
    }
    MessageKey.of(element.done() ? "menu.goal.edit.undone" : "menu.goal.edit.done")
      .broadcast(Prefix.CHALLENGES, element.name(), player);
    SoundSample.PLING.play(player);
    int page = Arrays.asList(elements).indexOf(element) / getMaxEntriesPerPage();
    new GoalChecklistMenuGenerator(goal, player, view).openMenu(player, Math.max(0, page));
  }

  private boolean canEdit(@NotNull ChecklistEntry element, @NotNull Player player) {
    return element.id() != null && goal.isEditable() && player.hasPermission(ChallengesPermissions.COMMAND_GOAL_EDIT);
  }

  @NotNull
  @Override
  public ItemStack createDisplayItem(@NotNull ChecklistEntry element, @NotNull Locale locale) {
    ItemFormatter item = new ItemFormatter(element.icon())
      .name(MessageKey.of("menu.goal.entry").withArgs(element.name()))
      .suffix(MessageKey.of(element.done() ? "suffix.selected" : "suffix.unselected"))
      .description(describe(element));
    if (!element.details().isEmpty()) item.states(element.details());
    if (canEdit(element, viewer)) {
      item.tooltip(MenuClickType.RIGHT_SHIFT, MessageKey.of(element.done() ? "menu.goal.edit.undo" : "menu.goal.edit.tick"));
    }
    return item.build(locale);
  }

  @Nullable
  private LocalizableMessage describe(@NotNull ChecklistEntry element) {
    LocalizableMessage finders = element.finders().isEmpty() ? null : goal.getFinderMessage().withArgs(finderNames(element));
    if (element.foundAt() == null) return finders;
    LocalizableMessage time = ChallengeAPI.formatTime(element.foundAt());
    return finders == null
      ? MessageKey.of("menu.goal.found-at").withArgs(time)
      : MessageKey.of("menu.goal.found-by-at").withArgs(finders, time);
  }

  // rank colors for online players and the viewer underlined, like the goal leaderboards
  @NotNull
  private Component finderNames(@NotNull ChecklistEntry element) {
    return Component.join(JoinConfiguration.commas(true), element.finders().stream()
      .map(Bukkit::getOfflinePlayer)
      .sorted(Comparator.comparing(player -> Objects.requireNonNullElse(player.getName(), ""), String.CASE_INSENSITIVE_ORDER))
      .map(player -> GoalLeaderboard.nameComponent(player, viewer))
      .toList());
  }

  @Override
  public void updateInventoryContent(@NotNull Inventory inventory, int page, @NotNull Player viewer) {
    super.updateInventoryContent(inventory, page, viewer);
    Locale locale = localeOf(viewer);
    String sort = view.sort().name().toLowerCase(Locale.ROOT);
    inventory.setItem(getSortSlot(), new ItemFormatter(SORT_ITEMS.get(view.sort()))
      .name(MessageKey.of("menu.goal.view.sort." + sort))
      .tooltip(MenuClickType.LEFT, MessageKey.of("menu.goal.view.switch-sort").withArgs(
        MessageKey.of("menu.goal.view.sort-name." + view.sort().next().name().toLowerCase(Locale.ROOT))))
      .build(locale));
    inventory.setItem(getDirectionSlot(), new ItemFormatter(view.descending() ? Material.HOPPER : Material.DROPPER)
      .name(MessageKey.of(view.descending() ? "menu.goal.view.descending" : "menu.goal.view.ascending"))
      .tooltip(MenuClickType.LEFT, MessageKey.of(view.descending() ? "menu.goal.view.switch-ascending" : "menu.goal.view.switch-descending"))
      .build(locale));
    String filter = view.filter().name().toLowerCase(Locale.ROOT);
    inventory.setItem(getFilterSlot(), new ItemFormatter(FILTER_ITEMS.get(view.filter()))
      .name(MessageKey.of("menu.goal.view.filter." + filter))
      .tooltip(MenuClickType.LEFT, MessageKey.of("menu.goal.view.switch-filter").withArgs(
        MessageKey.of("menu.goal.view.filter-name." + view.filter().next().name().toLowerCase(Locale.ROOT))))
      .build(locale));
    for (int i = 0; i < categories.size(); i++) {
      inventory.setItem(getCategorySlot(i), createCategoryItem(categories.get(i), i == view.category(), locale));
    }
  }

  @NotNull
  private ItemStack createCategoryItem(@NotNull ChecklistCategory category, boolean shown, @NotNull Locale locale) {
    ItemStack icon = category.icon().clone();
    icon.editMeta(meta -> meta.setEnchantmentGlintOverride(shown));
    return new ItemFormatter(icon)
      .name(category.name())
      .description(MessageKey.of("menu.goal.category.progress").withArgs(category.doneCount(), category.entries().size()))
      .tooltip(MenuClickType.LEFT, MessageKey.of(shown ? "menu.goal.category.show-all" : "menu.goal.category.show"))
      .build(locale);
  }

  // Centered in the top row
  private int getCategorySlot(int index) {
    return 4 - categories.size() / 2 + index;
  }

  private int getCategoryAt(int slot) {
    for (int i = 0; i < categories.size(); i++) {
      if (getCategorySlot(i) == slot) return i;
    }
    return -1;
  }

  private int getSortSlot() {
    return getInventorySize() - 6;
  }

  private int getDirectionSlot() {
    return getInventorySize() - 5;
  }

  private int getFilterSlot() {
    return getInventorySize() - 4;
  }

  private void changeView(@NotNull Player player, @NotNull GoalChecklistView changed) {
    views.put(player.getUniqueId(), changed);
    SoundSample.CLICK.play(player);
    new GoalChecklistMenuGenerator(goal, player, changed).openMenu(player, 0);
  }

  @Override
  public int[] getSlots() {
    return slots;
  }

  @Override
  public int getInventorySize() {
    return size;
  }

  // /goal is open to every player, so the home button closes instead of opening the settings menu
  @NotNull
  @Override
  public GeneratorMenuPosition createMenuPosition(int page, @NotNull Player player) {
    return new MultiPageSelectMenuPosition(page, player) {
      @Override
      public void handleClick(@NotNull MenuClickInfo info) {
        Player player = info.getPlayer();
        int slot = info.getSlot();
        int category = getCategoryAt(slot);
        if (category >= 0) {
          changeView(player, view.toggleCategory(category));
        } else if (slot == getSortSlot()) {
          changeView(player, view.withSort(view.sort().next(), view.descending()));
        } else if (slot == getDirectionSlot()) {
          changeView(player, view.withSort(view.sort(), !view.descending()));
        } else if (slot == getFilterSlot()) {
          changeView(player, view.withFilter(view.filter().next()));
        } else if (slot == getNavigateHomeSlot()) {
          SoundSample.OPEN.play(player);
          player.closeInventory();
        } else {
          super.handleClick(info);
        }
      }
    };
  }

}
