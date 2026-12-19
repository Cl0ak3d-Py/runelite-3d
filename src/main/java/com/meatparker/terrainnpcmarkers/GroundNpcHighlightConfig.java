package com.meatparker.terrainnpcmarkers;

import java.awt.Color;
import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;

@ConfigGroup("groundnpchighlight")
public interface GroundNpcHighlightConfig extends Config
{
	@ConfigItem(
		keyName = "autoTagCombat",
		name = "Auto-Tag Combat",
		description = "Temporarily highlight attackable NPCs when you click Attack or when they aggro you (clears on death)",
		position = 0
	)
	default boolean autoTagCombat()
	{
		return false;
	}

	@ConfigSection(
		name = "True Tile",
		description = "Settings for the NPC true tile highlight",
		position = 0
	)
	String trueTileSection = "trueTileSection";

	@ConfigSection(
		name = "Drop / Loot Tile",
		description = "Settings for the South-West loot drop tile highlight",
		position = 1
	)
	String lootTileSection = "lootTileSection";

	@ConfigSection(
		name = "Aggro Ring",
		description = "Settings for the outer aggro and attack range ring",
		position = 2,
		closedByDefault = true
	)
	String aggroRingSection = "aggroRingSection";

	@ConfigSection(
		name = "3D Terrain Rendering",
		description = "Global border thickness and ground height offset",
		position = 3,
		closedByDefault = true
	)
	String renderingSection = "renderingSection";

	// --- True Tile ---
	@ConfigItem(
		keyName = "highlightTrueTile",
		name = "Enable True Tile",
		description = "Highlight the full true tile area occupied by the NPC",
		position = 1,
		section = trueTileSection
	)
	default boolean highlightTrueTile()
	{
		return true;
	}

	@Alpha
	@ConfigItem(
		keyName = "trueTileFillColor",
		name = "Fill Color",
		description = "Fill color and opacity for the NPC True Tile",
		position = 2,
		section = trueTileSection
	)
	default Color trueTileFillColor()
	{
		return new Color(0, 255, 255, 90);
	}

	@Alpha
	@ConfigItem(
		keyName = "trueTileOutlineColor",
		name = "Outline Color",
		description = "Outline color and opacity for the NPC True Tile border",
		position = 3,
		section = trueTileSection
	)
	default Color trueTileOutlineColor()
	{
		return new Color(0, 255, 255, 220);
	}

	// --- Drop / Loot Tile ---
	@ConfigItem(
		keyName = "highlightLootTile",
		name = "Enable Drop / Loot Tile",
		description = "Highlight the South-West tile where loot drops",
		position = 4,
		section = lootTileSection
	)
	default boolean highlightLootTile()
	{
		return false;
	}

	@Alpha
	@ConfigItem(
		keyName = "lootTileFillColor",
		name = "Fill Color",
		description = "Fill color and opacity for the Drop / Loot Tile",
		position = 5,
		section = lootTileSection
	)
	default Color lootTileFillColor()
	{
		return new Color(255, 255, 0, 90);
	}

	@Alpha
	@ConfigItem(
		keyName = "lootTileOutlineColor",
		name = "Outline Color",
		description = "Outline color and opacity for the Drop / Loot Tile border",
		position = 6,
		section = lootTileSection
	)
	default Color lootTileOutlineColor()
	{
		return new Color(255, 255, 0, 220);
	}

	// --- Aggro Ring ---
	@ConfigItem(
		keyName = "showAggroRing",
		name = "Enable Aggro Ring",
		description = "Render a terrain-conforming aggro/attack range perimeter around tagged NPCs",
		position = 7,
		section = aggroRingSection
	)
	default boolean showAggroRing()
	{
		return false;
	}

	@Range(min = 1, max = 15)
	@ConfigItem(
		keyName = "aggroRadius",
		name = "Aggro Radius",
		description = "Distance in tiles outward from the NPC's footprint (1 = melee, 4 = standard hunt, 7-10 = ranged/mage)",
		position = 8,
		section = aggroRingSection
	)
	default int aggroRadius()
	{
		return 4;
	}

	@Alpha
	@ConfigItem(
		keyName = "aggroRingColor",
		name = "Ring Color",
		description = "Color and opacity for the 3D terrain Aggro Ring",
		position = 9,
		section = aggroRingSection
	)
	default Color aggroRingColor()
	{
		return new Color(255, 80, 80, 200);
	}

	@Range(min = 1, max = 32)
	@ConfigItem(
		keyName = "aggroRingWidth",
		name = "Ring Width",
		description = "Thickness of the 3D Aggro Ring border in local units (128 = 1 tile)",
		position = 10,
		section = aggroRingSection
	)
	default int aggroRingWidth()
	{
		return 6;
	}

	// --- 3D Terrain Rendering ---
	@Range(min = 0, max = 32)
	@ConfigItem(
		keyName = "outlineWidth",
		name = "Tile Outline Width",
		description = "Thickness of the 3D ground border in local units (128 = 1 tile)",
		position = 11,
		section = renderingSection
	)
	default int outlineWidth()
	{
		return 8;
	}

	@Range(min = 1, max = 16)
	@ConfigItem(
		keyName = "heightOffset",
		name = "Height Offset",
		description = "Vertical lift above the ground in local units to prevent flickering (128 = 1 tile)",
		position = 12,
		section = renderingSection
	)
	default int heightOffset()
	{
		return 5;
	}
		@ConfigItem(
		keyName = "npcRanges",
		name = "Saved NPC Ranges",
		description = "Per-NPC custom aggro/attack range overrides",
		hidden = true
	)
	default String npcRanges()
	{
		return "";
	}

}
