package com.meatparker.terrainnpcmarkers;

import java.awt.Color;
import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;

@ConfigGroup("groundnpchighlight")
public interface GroundNpcHighlightConfig extends Config
{
	@ConfigItem(
		keyName = "highlightTrueTile",
		name = "True Tile",
		description = "Highlight the full true tile area occupied by the NPC",
		position = 1
	)
	default boolean highlightTrueTile()
	{
		return true;
	}

	@Alpha
	@ConfigItem(
		keyName = "trueTileFillColor",
		name = "True Tile Fill Color",
		description = "Fill color and opacity for the NPC True Tile",
		position = 2
	)
	default Color trueTileFillColor()
	{
		return new Color(0, 255, 255, 90);
	}

	@Alpha
	@ConfigItem(
		keyName = "trueTileOutlineColor",
		name = "True Tile Outline Color",
		description = "Outline color and opacity for the NPC True Tile border",
		position = 3
	)
	default Color trueTileOutlineColor()
	{
		return new Color(0, 255, 255, 220);
	}

	@ConfigItem(
		keyName = "highlightLootTile",
		name = "Drop / Loot Tile",
		description = "Highlight the South-West tile where loot drops",
		position = 4
	)
	default boolean highlightLootTile()
	{
		return false;
	}

	@Alpha
	@ConfigItem(
		keyName = "lootTileFillColor",
		name = "Drop / Loot Fill Color",
		description = "Fill color and opacity for the Drop / Loot Tile",
		position = 5
	)
	default Color lootTileFillColor()
	{
		return new Color(255, 255, 0, 90);
	}

	@Alpha
	@ConfigItem(
		keyName = "lootTileOutlineColor",
		name = "Drop / Loot Outline Color",
		description = "Outline color and opacity for the Drop / Loot Tile border",
		position = 6
	)
	default Color lootTileOutlineColor()
	{
		return new Color(255, 255, 0, 220);
	}

	@Range(min = 0, max = 32)
	@ConfigItem(
		keyName = "outlineWidth",
		name = "Outline Width",
		description = "Thickness of the 3D ground border in local units (128 = 1 tile)",
		position = 7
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
		position = 8
	)
	default int heightOffset()
	{
		return 5;
	}
}
