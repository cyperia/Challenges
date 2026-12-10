package net.cyperia.challenges.plugin.challenges.implementation.challenge.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.World.Environment;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;

/**
 * Every block the world generation of each dimension can place, read from the vanilla data pack
 * ({@code data/minecraft}): biomes and their features, the surface rules, structures and their templates.
 */
public final class NaturalBlocks {

  private static final String NAMESPACE = "minecraft:";

  // Features, tree decorators and structures that place these in code rather than naming them in their data
  private static final Map<String, List<String>> PLACED_IN_CODE = Map.ofEntries(
    Map.entry("bamboo", List.of("bamboo", "podzol")),
    Map.entry("beehive", List.of("bee_nest")),
    Map.entry("blue_ice", List.of("blue_ice")),
    Map.entry("chorus_plant", List.of("chorus_plant", "chorus_flower")),
    Map.entry("cocoa", List.of("cocoa")),
    Map.entry("coral_claw", corals()),
    Map.entry("coral_mushroom", corals()),
    Map.entry("coral_tree", corals()),
    Map.entry("creaking_heart", List.of("creaking_heart")),
    Map.entry("end_gateway", List.of("end_gateway", "bedrock")),
    Map.entry("end_island", List.of("end_stone")),
    Map.entry("end_platform", List.of("obsidian")),
    Map.entry("end_spike", List.of("obsidian", "iron_bars")),
    Map.entry("freeze_top_layer", List.of("ice", "snow")),
    Map.entry("iceberg", List.of("snow_block")),
    Map.entry("leave_vine", List.of("vine")),
    Map.entry("monster_room", List.of("cobblestone", "mossy_cobblestone", "spawner", "chest")),
    Map.entry("pale_moss", List.of("pale_moss_block", "pale_moss_carpet", "pale_hanging_moss")),
    Map.entry("sculk_patch", List.of("sculk", "sculk_vein", "sculk_sensor", "sculk_shrieker")),
    Map.entry("shelf_mushroom", List.of("shelf_mushroom")),
    Map.entry("trunk_vine", List.of("vine")),
    Map.entry("underwater_magma", List.of("magma_block")),
    Map.entry("vines", List.of("vine")),

    Map.entry("buried_treasure", List.of("chest")),
    Map.entry("desert_pyramid", List.of("sandstone", "cut_sandstone", "chiseled_sandstone", "sandstone_stairs",
      "orange_terracotta", "blue_terracotta", "tnt", "stone_pressure_plate", "chest", "suspicious_sand")),
    Map.entry("fortress", List.of("nether_bricks", "nether_brick_fence", "nether_brick_stairs", "nether_wart",
      "soul_sand", "spawner", "chest")),
    Map.entry("jungle_temple", List.of("cobblestone", "mossy_cobblestone", "cobblestone_stairs", "chiseled_stone_bricks",
      "lever", "sticky_piston", "repeater", "redstone_wire", "tripwire_hook", "tripwire", "dispenser", "chest", "vine")),
    Map.entry("mineshaft", List.of("oak_planks", "oak_fence", "dark_oak_planks", "dark_oak_fence", "rail", "cobweb",
      "spawner", "wall_torch", "iron_chain")),
    Map.entry("ocean_monument", List.of("prismarine", "prismarine_bricks", "dark_prismarine", "sea_lantern",
      "wet_sponge", "gold_block")),
    Map.entry("ocean_ruin", List.of("suspicious_gravel", "suspicious_sand")),
    Map.entry("ruined_portal", List.of("obsidian", "crying_obsidian", "netherrack", "magma_block", "vine", "jungle_leaves",
      "mossy_stone_bricks", "cracked_stone_bricks", "mossy_stone_brick_stairs", "mossy_stone_brick_slab")),
    Map.entry("stronghold", List.of("stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks", "infested_stone_bricks",
      "cobblestone", "cobblestone_stairs", "stone_brick_stairs", "smooth_stone_slab", "oak_planks", "oak_fence",
      "oak_door", "iron_door", "stone_button", "iron_bars", "bookshelf", "ladder", "wall_torch", "cobweb",
      "end_portal_frame", "spawner", "chest")),
    Map.entry("swamp_hut", List.of("spruce_planks", "oak_log", "oak_fence", "spruce_stairs", "crafting_table",
      "cauldron", "potted_red_mushroom"))
  );

  // Structures built in code from the templates in these folders of data/minecraft/structure
  private static final Map<String, String> CODE_TEMPLATES = Map.of(
    "end_city", "end_city",
    "igloo", "igloo",
    "nether_fossil", "nether_fossils",
    "ocean_ruin", "underwater_ruin",
    "ruined_portal", "ruined_portal",
    "shipwreck", "shipwreck",
    "woodland_mansion", "woodland_mansion"
  );

  // These only test blocks, placing none of them
  private static final Set<String> PREDICATE_TYPES = Set.of("matching_blocks", "matching_block_tag", "matching_fluids",
    "would_survive", "solid", "replaceable", "has_sturdy_face", "inside_world_bounds", "any_of", "all_of", "not",
    "true", "unobstructed");
  private static final Set<String> PREDICATE_KEYS = Set.of("blocks", "can_be_placed_on", "valid_blocks",
    "valid_base_block", "accepted_neighbors", "muddy_roots_in", "target", "tag", "noise", "random_name", "type",
    "fluids", "biomes", "biome");

  // A string under these keys names another feature, even when a block has the same name
  private static final Set<String> FEATURE_KEYS = Set.of("feature", "features", "default", "feature_true",
    "feature_false", "vegetation_feature");

  private static final List<String> REFERENCED = List.of("worldgen/placed_feature", "worldgen/feature",
    "worldgen/material_rule", "worldgen/block_state_provider", "worldgen/processor_list", "worldgen/template_pool");

  private static final Set<String> NOT_PLACED = Set.of("air", "cave_air", "void_air", "structure_void", "jigsaw",
    "structure_block");

  private static final Map<String, Environment> DIMENSIONS = Map.of(
    "overworld", Environment.NORMAL,
    "the_nether", Environment.NETHER,
    "the_end", Environment.THE_END
  );

  private static final Map<String, Environment> DIMENSION_TAGS = Map.of(
    "is_overworld", Environment.NORMAL,
    "is_nether", Environment.NETHER,
    "is_end", Environment.THE_END
  );

  private final Path data;
  private final Predicate<String> isBlock;
  private final Map<Environment, Set<String>> found = new EnumMap<>(Environment.class);
  private final Set<String> visited = new HashSet<>();
  private final Map<Environment, Set<String>> biomes = new EnumMap<>(Environment.class);

  private NaturalBlocks(@NotNull Path data, @NotNull Predicate<String> isBlock) {
    this.data = data;
    this.isBlock = isBlock;
  }

  /**
   * @param data    the {@code data/minecraft} folder of the vanilla data pack
   * @param isBlock whether a block id without namespace is a block of this server
   * @return block ids without namespace by the dimension that generates them
   */
  @NotNull
  public static Map<Environment, Set<String>> scan(@NotNull Path data, @NotNull Predicate<String> isBlock) throws IOException {
    return new NaturalBlocks(data, isBlock).scan();
  }

  @NotNull
  private Map<Environment, Set<String>> scan() throws IOException {
    for (Map.Entry<String, Environment> tag : DIMENSION_TAGS.entrySet()) {
      biomes.put(tag.getValue(), biomeTag(tag.getKey(), new HashSet<>()));
    }

    JsonObject dimensions = read(data.resolve("worldgen/world_preset/normal.json")).getAsJsonObject("dimensions");
    for (Map.Entry<String, JsonElement> dimension : dimensions.entrySet()) {
      Environment environment = DIMENSIONS.get(strip(dimension.getKey()));
      if (environment == null) continue;
      String settings = dimension.getValue().getAsJsonObject().getAsJsonObject("generator").get("settings").getAsString();
      JsonObject noise = read(data.resolve("worldgen/noise_settings/" + strip(settings) + ".json"));
      add(environment, noise.get("default_block").getAsString());
      walk(environment, noise.get("material_rule"), "material_rule");
    }

    for (Map.Entry<Environment, Set<String>> dimension : biomes.entrySet()) {
      for (String biome : dimension.getValue()) {
        walk(dimension.getKey(), read(data.resolve("worldgen/biome/" + biome + ".json")).get("features"), "features");
      }
    }

    try (Stream<Path> files = Files.list(data.resolve("worldgen/structure"))) {
      for (Path file : files.sorted().toList()) {
        structure(read(file));
      }
    }
    return found;
  }

  private void structure(@NotNull JsonObject structure) throws IOException {
    String type = strip(structure.get("type").getAsString());
    for (Environment environment : environmentsOf(structure.get("biomes"))) {
      if (type.equals("jigsaw")) {
        file(environment, data.resolve("worldgen/template_pool/" + strip(structure.get("start_pool").getAsString()) + ".json"));
        continue;
      }
      placedInCode(environment, type);
      String templates = CODE_TEMPLATES.get(type);
      if (templates == null) continue;
      try (Stream<Path> files = Files.walk(data.resolve("structure/" + templates))) {
        for (Path file : files.filter(path -> path.toString().endsWith(".nbt")).sorted().toList()) {
          template(environment, file);
        }
      }
    }
  }

  @NotNull
  private Set<Environment> environmentsOf(@NotNull JsonElement biomeList) throws IOException {
    Set<String> structureBiomes = new HashSet<>();
    if (biomeList.isJsonArray()) {
      for (JsonElement biome : biomeList.getAsJsonArray()) structureBiomes.add(strip(biome.getAsString()));
    } else {
      structureBiomes.addAll(biomeTag(strip(biomeList.getAsString().substring(1)), new HashSet<>()));
    }

    Set<Environment> environments = new HashSet<>();
    biomes.forEach((environment, list) -> {
      if (list.stream().anyMatch(structureBiomes::contains)) environments.add(environment);
    });
    return environments;
  }

  @NotNull
  private Set<String> biomeTag(@NotNull String tag, @NotNull Set<String> seen) throws IOException {
    Set<String> result = new HashSet<>();
    if (!seen.add(tag)) return result;
    for (JsonElement value : read(data.resolve("tags/worldgen/biome/" + tag + ".json")).getAsJsonArray("values")) {
      String id = value.isJsonObject() ? value.getAsJsonObject().get("id").getAsString() : value.getAsString();
      if (id.startsWith("#")) result.addAll(biomeTag(strip(id.substring(1)), seen));
      else result.add(strip(id));
    }
    return result;
  }

  private void file(@NotNull Environment environment, @NotNull Path file) throws IOException {
    if (!visited.add(environment + file.toString())) return;
    JsonElement json = read(file);
    // A placed feature's own feature is a configured one, which may share the placed feature's name
    if (file.getParent().endsWith("placed_feature") && json.getAsJsonObject().get("feature").isJsonPrimitive()) {
      JsonObject placed = json.getAsJsonObject().deepCopy();
      String feature = placed.remove("feature").getAsString();
      Path configured = data.resolve("worldgen/feature/" + strip(feature) + ".json");
      if (Files.exists(configured)) file(environment, configured);
      json = placed;
    }
    walk(environment, json, null);
  }

  private void walk(@NotNull Environment environment, @Nullable JsonElement json, @Nullable String key) throws IOException {
    if (json == null || json.isJsonNull()) return;
    if (json.isJsonArray()) {
      for (JsonElement element : json.getAsJsonArray()) walk(environment, element, key);
      return;
    }
    if (json.isJsonObject()) {
      JsonObject object = json.getAsJsonObject();
      if (object.has("predicate_type")) return;
      if (object.get("type") instanceof JsonElement type && type.isJsonPrimitive()) {
        String name = strip(type.getAsString());
        if (PREDICATE_TYPES.contains(name)) return;
        placedInCode(environment, name);
      }
      for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
        if (PREDICATE_KEYS.contains(entry.getKey()) && !entry.getValue().isJsonObject()) continue;
        walk(environment, entry.getValue(), entry.getKey().equals("id") ? key : entry.getKey());
      }
      return;
    }
    if (!json.getAsJsonPrimitive().isString()) return;

    String value = json.getAsString();
    if (!value.startsWith(NAMESPACE)) return;
    String id = strip(value);
    if (!FEATURE_KEYS.contains(key) && isBlock.test(blockOf(id))) {
      add(environment, id);
      return;
    }
    for (String registry : REFERENCED) {
      Path file = data.resolve(registry + "/" + id + ".json");
      if (Files.exists(file)) {
        file(environment, file);
        return;
      }
    }
    Path template = data.resolve("structure/" + id + ".nbt");
    if (Files.exists(template)) template(environment, template);
  }

  private void template(@NotNull Environment environment, @NotNull Path file) throws IOException {
    if (!visited.add(environment + file.toString())) return;
    Map<String, Object> structure;
    try (InputStream in = new GZIPInputStream(Files.newInputStream(file))) {
      structure = Nbt.read(new DataInputStream(in));
    }

    List<Object> palettes = new ArrayList<>();
    if (structure.get("palettes") instanceof List<?> list) palettes.addAll(list);
    if (structure.get("palette") != null) palettes.add(structure.get("palette"));
    for (Object palette : palettes) {
      for (Object state : (List<?>) palette) {
        Map<?, ?> map = (Map<?, ?>) state;
        add(environment, String.valueOf(map.containsKey("id") ? map.get("id") : map.get("Name")));
      }
    }

    if (!(structure.get("blocks") instanceof List<?> blocks)) return;
    for (Object block : blocks) {
      if (!(((Map<?, ?>) block).get("nbt") instanceof Map<?, ?> nbt)) continue;
      if (nbt.get("final_state") instanceof String finalState) add(environment, finalState);
      if (nbt.get("pool") instanceof String pool) {
        Path poolFile = data.resolve("worldgen/template_pool/" + strip(pool) + ".json");
        if (Files.exists(poolFile)) file(environment, poolFile);
      }
    }
  }

  private void placedInCode(@NotNull Environment environment, @NotNull String type) {
    for (String block : PLACED_IN_CODE.getOrDefault(type, List.of())) add(environment, block);
  }

  private void add(@NotNull Environment environment, @NotNull String state) {
    String block = blockOf(strip(state));
    if (NOT_PLACED.contains(block) || !isBlock.test(block)) return;
    found.computeIfAbsent(environment, _ -> new LinkedHashSet<>()).add(block);
  }

  @NotNull
  private static List<String> corals() {
    List<String> blocks = new ArrayList<>(List.of("sea_pickle"));
    for (String coral : List.of("tube", "brain", "bubble", "fire", "horn")) {
      blocks.addAll(List.of(coral + "_coral_block", coral + "_coral", coral + "_coral_fan", coral + "_coral_wall_fan"));
    }
    return blocks;
  }

  @NotNull
  private static String blockOf(@NotNull String state) {
    int properties = state.indexOf('[');
    return properties < 0 ? state : state.substring(0, properties);
  }

  @NotNull
  private static String strip(@NotNull String id) {
    return id.startsWith(NAMESPACE) ? id.substring(NAMESPACE.length()) : id;
  }

  @NotNull
  private static JsonObject read(@NotNull Path file) throws IOException {
    try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
      return JsonParser.parseReader(reader).getAsJsonObject();
    }
  }

  /**
   * Reads the named binary tag format of structure templates, keeping compounds, lists and strings.
   */
  static final class Nbt {

    private Nbt() {
    }

    @NotNull
    @SuppressWarnings("unchecked")
    static Map<String, Object> read(@NotNull DataInputStream in) throws IOException {
      byte type = in.readByte();
      in.readUTF();
      return (Map<String, Object>) payload(in, type);
    }

    @Nullable
    private static Object payload(@NotNull DataInputStream in, byte type) throws IOException {
      switch (type) {
        case 1 -> in.skipNBytes(1);
        case 2 -> in.skipNBytes(2);
        case 3, 5 -> in.skipNBytes(4);
        case 4, 6 -> in.skipNBytes(8);
        case 7 -> in.skipNBytes(in.readInt());
        case 8 -> {
          return in.readUTF();
        }
        case 9 -> {
          byte elementType = in.readByte();
          int length = in.readInt();
          List<Object> list = new ArrayList<>(Math.max(length, 0));
          for (int i = 0; i < length; i++) list.add(payload(in, elementType));
          return list;
        }
        case 10 -> {
          Map<String, Object> compound = new HashMap<>();
          for (byte entry = in.readByte(); entry != 0; entry = in.readByte()) {
            compound.put(in.readUTF(), payload(in, entry));
          }
          return compound;
        }
        case 11 -> in.skipNBytes(in.readInt() * 4L);
        case 12 -> in.skipNBytes(in.readInt() * 8L);
        default -> throw new IOException("Unknown tag type " + type);
      }
      return null;
    }

  }

}
