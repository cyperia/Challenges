package net.cyperia.challenges.plugin.challenges.implementation.challenge.world;

import org.bukkit.Material;
import org.bukkit.World.Environment;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NaturalBlocksTest {

  private static final Predicate<String> IS_BLOCK = id -> {
    Material material = Material.getMaterial(id.toUpperCase(Locale.ROOT));
    return material != null && !material.isLegacy();
  };

  @TempDir
  Path data;

  @Test
  void readsSurfaceFeaturesTemplatesAndProcessorsButNoPredicates() throws IOException {
    write("worldgen/world_preset/normal.json", """
      {"dimensions": {"minecraft:overworld": {"generator": {"settings": "minecraft:overworld"}}}}""");
    write("worldgen/noise_settings/overworld.json", """
      {"default_block": "minecraft:stone", "material_rule": "minecraft:overworld"}""");
    write("worldgen/material_rule/overworld.json", """
      {"type": "minecraft:block", "result_state": "minecraft:grass_block"}""");
    write("tags/worldgen/biome/is_overworld.json", """
      {"values": ["minecraft:plains"]}""");
    write("tags/worldgen/biome/is_nether.json", """
      {"values": []}""");
    write("tags/worldgen/biome/is_end.json", """
      {"values": []}""");
    write("tags/worldgen/biome/has_hut.json", """
      {"values": [{"id": "#minecraft:is_overworld", "required": false}]}""");
    write("worldgen/biome/plains.json", """
      {"features": [[], ["minecraft:flower"]]}""");
    write("worldgen/placed_feature/flower.json", """
      {"feature": "minecraft:flower", "placement": [{"type": "minecraft:block_predicate_filter",
        "predicate": {"type": "minecraft:would_survive", "state": "minecraft:cactus"}}]}""");
    write("worldgen/feature/flower.json", """
      {"type": "minecraft:simple_block", "to_place": {"id": "minecraft:poppy"},
       "can_be_placed_on": ["minecraft:diamond_block"]}""");
    write("worldgen/structure/hut.json", """
      {"type": "minecraft:jigsaw", "biomes": "#minecraft:has_hut", "start_pool": "minecraft:hut/start"}""");
    write("worldgen/structure/witch.json", """
      {"type": "minecraft:swamp_hut", "biomes": ["minecraft:plains"]}""");
    write("worldgen/template_pool/hut/start.json", """
      {"elements": [{"element": {"element_type": "minecraft:single_pool_element", "location": "minecraft:hut/base",
        "processors": {"processors": [{"processor_type": "minecraft:rule", "rules": [{
          "input_predicate": {"block": "minecraft:emerald_block", "predicate_type": "minecraft:block_match"},
          "output_state": "minecraft:mossy_cobblestone"}]}]}}}]}""");
    template("structure/hut/base.nbt");

    Map<Environment, Set<String>> blocks = NaturalBlocks.scan(data, IS_BLOCK);

    assertEquals(Set.of(Environment.NORMAL), blocks.keySet());
    Set<String> overworld = blocks.get(Environment.NORMAL);
    for (String block : Set.of("stone", "grass_block", "poppy", "oak_planks", "oak_stairs", "mossy_cobblestone", "crafting_table")) {
      assertTrue(overworld.contains(block), block);
    }
    for (String block : Set.of("cactus", "diamond_block", "emerald_block", "jigsaw", "air")) {
      assertFalse(overworld.contains(block), block);
    }
  }

  // Run against the real data: unzip data/minecraft from the vanilla server jar and point this at that folder
  @Test
  @EnabledIfEnvironmentVariable(named = "VANILLA_DATA", matches = ".+")
  void findsEachDimensionsBlocksInTheVanillaData() throws IOException {
    Map<Environment, Set<String>> blocks = NaturalBlocks.scan(Path.of(System.getenv("VANILLA_DATA")), IS_BLOCK);
    blocks.forEach((dimension, list) -> System.out.println(dimension + " " + list.size()));

    Set<String> overworld = blocks.get(Environment.NORMAL);
    Set<String> nether = blocks.get(Environment.NETHER);
    Set<String> end = blocks.get(Environment.THE_END);
    for (String block : Set.of("stone", "deepslate", "diamond_ore", "amethyst_block", "bee_nest", "prismarine", "sculk",
      "end_portal_frame", "bell", "suspicious_gravel", "tube_coral", "kelp")) {
      assertTrue(overworld.contains(block), block);
    }
    for (String block : Set.of("netherrack", "nether_bricks", "ancient_debris", "twisting_vines", "gilded_blackstone")) {
      assertTrue(nether.contains(block), block);
    }
    for (String block : Set.of("end_stone", "purpur_block", "chorus_flower", "end_rod", "obsidian")) {
      assertTrue(end.contains(block), block);
    }
    for (Set<String> dimension : blocks.values()) {
      for (String block : Set.of("command_block", "barrier", "jigsaw", "structure_block", "wither_rose", "netherite_block")) {
        assertFalse(dimension.contains(block), block);
      }
    }
  }

  private void write(String path, String json) throws IOException {
    Path file = data.resolve(path);
    Files.createDirectories(file.getParent());
    Files.writeString(file, json);
  }

  // palette: oak planks and a jigsaw, which becomes oak stairs
  private void template(String path) throws IOException {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (DataOutputStream out = new DataOutputStream(bytes)) {
      out.writeByte(10);
      out.writeUTF("");
      out.writeByte(9);
      out.writeUTF("palette");
      out.writeByte(10);
      out.writeInt(2);
      out.writeByte(8);
      out.writeUTF("id");
      out.writeUTF("minecraft:oak_planks");
      out.writeByte(0);
      out.writeByte(8);
      out.writeUTF("Name");
      out.writeUTF("minecraft:jigsaw");
      out.writeByte(0);
      out.writeByte(9);
      out.writeUTF("blocks");
      out.writeByte(10);
      out.writeInt(1);
      out.writeByte(3);
      out.writeUTF("state");
      out.writeInt(1);
      out.writeByte(10);
      out.writeUTF("nbt");
      out.writeByte(8);
      out.writeUTF("final_state");
      out.writeUTF("minecraft:oak_stairs[facing=east]");
      out.writeByte(8);
      out.writeUTF("pool");
      out.writeUTF("minecraft:empty");
      out.writeByte(0);
      out.writeByte(0);
      out.writeByte(0);
    }
    Path file = data.resolve(path);
    Files.createDirectories(file.getParent());
    try (OutputStream out = new GZIPOutputStream(Files.newOutputStream(file))) {
      out.write(bytes.toByteArray());
    }
  }

}
