package net.cyperia.challenges.plugin.challenges.type;

import net.cyperia.challenges.plugin.content.i18n.LocalizableMessage;
import net.cyperia.challenges.plugin.content.i18n.MessageKey;
import net.cyperia.commons.bukkit.utils.item.ItemUtils;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface Checklist {

  @NotNull
  LocalizableMessage getName();

  @NotNull
  LocalizableMessage getChecklistTitle();

  @NotNull
  List<ChecklistEntry> getChecklist(@NotNull Player viewer);

  // Parts of the checklist the menu can show on their own, empty for a goal with one kind of entry. Together they
  // are the whole checklist in its order: the menu builds only these when there are any
  @NotNull
  default List<ChecklistCategory> getChecklistCategories(@NotNull Player viewer) {
    return List.of();
  }

  // {0} is the names of the players who got an entry, like "Killed by {0}"
  @NotNull
  MessageKey getFinderMessage();

  // Whether entries with an id can be ticked off or taken back in /goal by somebody with the permission
  default boolean isEditable() {
    return false;
  }

  /**
   * Ticks the entry off without a finder, or takes its find back.
   *
   * @return whether anything changed
   */
  default boolean setDone(@NotNull String id, boolean done) {
    return false;
  }

  /**
   * @param foundAt timer time in seconds when the entry was done, {@code null} if not done or not known
   * @param id      what {@link #setDone} takes, {@code null} for an entry that cannot be edited
   */
  record ChecklistEntry(@NotNull Object name, @NotNull ItemStack icon, boolean done, @NotNull List<UUID> finders,
                        @Nullable Long foundAt, @NotNull List<LocalizableMessage> details, @Nullable String id) {

    public ChecklistEntry(@NotNull Object name, @NotNull ItemStack icon, boolean done, @NotNull List<UUID> finders,
                          @Nullable Long foundAt, @NotNull List<LocalizableMessage> details) {
      this(name, icon, done, finders, foundAt, details, null);
    }

    public ChecklistEntry(@NotNull Object name, @NotNull ItemStack icon, boolean done, @NotNull List<UUID> finders,
                          @Nullable Long foundAt) {
      this(name, icon, done, finders, foundAt, List.of());
    }

    public ChecklistEntry(@NotNull Object name, @NotNull ItemStack icon, boolean done, @NotNull List<UUID> finders) {
      this(name, icon, done, finders, null);
    }

    @NotNull
    public static ChecklistEntry of(@NotNull Object value, boolean done, @NotNull Collection<UUID> finders) {
      return of(value, done, finders, null);
    }

    @NotNull
    public static ChecklistEntry of(@NotNull Object value, boolean done, @NotNull Collection<UUID> finders, @Nullable Long foundAt) {
      return new ChecklistEntry(value, new ItemStack(ItemUtils.getIcon(value)), done, List.copyOf(finders), foundAt);
    }

  }

  record ChecklistCategory(@NotNull LocalizableMessage name, @NotNull ItemStack icon, @NotNull List<ChecklistEntry> entries) {

    public long doneCount() {
      return entries.stream().filter(ChecklistEntry::done).count();
    }

  }

}
