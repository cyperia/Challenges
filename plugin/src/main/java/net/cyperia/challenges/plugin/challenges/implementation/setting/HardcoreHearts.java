package net.cyperia.challenges.plugin.challenges.implementation.setting;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.events.PacketEvent;
import com.comphenix.protocol.reflect.accessors.FieldAccessor;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.BooleanSupplier;

// Marks the world as hardcore in the login packet only, so the client draws hardcore hearts while the server
// keeps its own difficulty and death screen. The client keeps the flag across respawns until the next login.
final class HardcoreHearts extends PacketAdapter {

  private final BooleanSupplier shown;

  private HardcoreHearts(@NotNull Plugin plugin, @NotNull BooleanSupplier shown) {
    super(plugin, ListenerPriority.NORMAL, PacketType.Play.Server.LOGIN);
    this.shown = shown;
  }

  @NotNull
  static HardcoreHearts register(@NotNull Plugin plugin, @NotNull BooleanSupplier shown) {
    HardcoreHearts listener = new HardcoreHearts(plugin, shown);
    ProtocolLibrary.getProtocolManager().addPacketListener(listener);
    return listener;
  }

  void unregister() {
    ProtocolLibrary.getProtocolManager().removePacketListener(this);
  }

  @Override
  public void onPacketSending(PacketEvent event) {
    if (!shown.getAsBoolean()) return;
    PacketContainer packet = event.getPacket();
    int index = hardcoreIndex(packet);
    if (index >= 0) packet.getBooleans().write(index, true);
  }

  // -1 when the mapping has no field named hardcore
  private static int hardcoreIndex(@NotNull PacketContainer packet) {
    List<FieldAccessor> fields = packet.getBooleans().getFields();
    for (int i = 0; i < fields.size(); i++) {
      if (fields.get(i).getField().getName().equals("hardcore")) return i;
    }
    return -1;
  }

}
