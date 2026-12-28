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
	enum LootTileShape
	{
		FULL_SQUARE("Full Square"),
		DIAGONAL_CORNER("Diagonal Corner");

		private final String label;

		LootTileShape(String label)
		{
			this.label = label;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	enum HpDisplayMode
	{
		OFF("Off"),
		EXACT_HP("Exact HP"),
		PERCENTAGE("Percentage");

		private final String label;

		HpDisplayMode(String label)
		{
			this.label = label;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	enum HpPlacementMode
	{
		IN_FRONT("In Front"),
		OVERHEAD("Overhead");

		private final String label;

		HpPlacementMode(String label)
		{
			this.label = label;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	enum HpTargetFilter
	{
		CURRENT_TARGET("Current Target Only"),
		ALL_TAGGED("All Tagged NPCs");

		private final String label;

		HpTargetFilter(String label)
		{
			this.label = label;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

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

	@ConfigSection(
		name = "3D Health Display",
		description = "3D exact HP or percentage readout settings",
		position = 4
	)
	String healthDisplaySection = "healthDisplaySection";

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

	@ConfigItem(
		keyName = "lootTileShape",
		name = "Loot Tile Shape",
		description = "Shape used to render the South-West Drop / Loot Tile",
		position = 5,
		section = lootTileSection
	)
	default LootTileShape lootTileShape()
	{
		return LootTileShape.FULL_SQUARE;
	}

	@Alpha
	@ConfigItem(
		keyName = "lootTileFillColor",
		name = "Fill Color",
		description = "Fill color and opacity for the Drop / Loot Tile",
		position = 6,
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
		position = 7,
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
		position = 8,
		section = aggroRingSection
	)
	default boolean showAggroRing()
	{
		return false;
	}

	@Range(min = 0, max = 15)
	@ConfigItem(
		keyName = "aggroRadius",
		name = "Default Aggro Radius",
		description = "Global fallback radius in tiles (0 = hide unconfigured NPCs, show custom per-NPC rings only)",
		position = 9,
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
		description = "Global color and opacity for the 3D terrain Aggro Ring",
		position = 10,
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
		position = 11,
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
		position = 12,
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
		position = 13,
		section = renderingSection
	)
	default int heightOffset()
	{
		return 5;
	}

	// --- 3D Health Display ---
	@ConfigItem(
		keyName = "hpDisplayMode",
		name = "Display Mode",
		description = "Choose Off, Exact HP, or Percentage",
		position = 14,
		section = healthDisplaySection
	)
	default HpDisplayMode hpDisplayMode()
	{
		return HpDisplayMode.OFF;
	}

	@ConfigItem(
		keyName = "hpPlacementMode",
		name = "Placement",
		description = "Position in front of the NPC or overhead",
		position = 15,
		section = healthDisplaySection
	)
	default HpPlacementMode hpPlacementMode()
	{
		return HpPlacementMode.IN_FRONT;
	}

	@ConfigItem(
		keyName = "hpTargetFilter",
		name = "Show On",
		description = "Show only on your active target or all tagged NPCs",
		position = 16,
		section = healthDisplaySection
	)
	default HpTargetFilter hpTargetFilter()
	{
		return HpTargetFilter.CURRENT_TARGET;
	}

	@Range(min = -192, max = 192)
	@ConfigItem(
		keyName = "hpSidewaysOffset",
		name = "Sideways Offset",
		description = "Left (-) or right (+) camera-relative offset in local units",
		position = 17,
		section = healthDisplaySection
	)
	default int hpSidewaysOffset()
	{
		return 0;
	}

	@Range(min = 0, max = 128)
	@ConfigItem(
		keyName = "hpForwardPadding",
		name = "Forward Padding",
		description = "Distance outside the NPC edge in In Front mode",
		position = 18,
		section = healthDisplaySection
	)
	default int hpForwardPadding()
	{
		return 24;
	}

	@Range(min = -64, max = 256)
	@ConfigItem(
		keyName = "hpHeightOffset",
		name = "Height Offset",
		description = "Vertical lift above terrain (In Front) or head (Overhead)",
		position = 19,
		section = healthDisplaySection
	)
	default int hpHeightOffset()
	{
		return 48;
	}

	@Range(min = 6, max = 24)
	@ConfigItem(
		keyName = "hpTextScale",
		name = "Text Size",
		description = "Character width in local units",
		position = 20,
		section = healthDisplaySection
	)
	default int hpTextScale()
	{
		return 12;
	}

	@Alpha
	@ConfigItem(
		keyName = "hpTextColor",
		name = "Text Color",
		description = "Foreground color of the 3D HP digits",
		position = 21,
		section = healthDisplaySection
	)
	default Color hpTextColor()
	{
		return Color.WHITE;
	}

	@ConfigItem(
		keyName = "hpDarkOutline",
		name = "Dark Outline",
		description = "Add a dark backing outline for contrast against any background",
		position = 22,
		section = healthDisplaySection
	)
	default boolean hpDarkOutline()
	{
		return true;
	}

	// --- Hidden Persistence Keys ---
	@ConfigItem(
		keyName = "npcRanges",
		name = "Saved NPC Ranges",
		description = "Legacy per-NPC custom aggro/attack range overrides",
		hidden = true
	)
	default String npcRanges()
	{
		return "";
	}

	@ConfigItem(
		keyName = "ringPresetsJson",
		name = "Ring Presets JSON",
		description = "Serialized named ring presets",
		hidden = true
	)
	default String ringPresetsJson()
	{
		return "";
	}

	@ConfigItem(
		keyName = "npcProfilesJson",
		name = "NPC Style Profiles JSON",
		description = "Serialized per-NPC style profiles",
		hidden = true
	)
	default String npcProfilesJson()
	{
		return "";
	}

	@ConfigItem(
		keyName = "npcHeadersJson",
		name = "NPC Headers JSON",
		description = "Serialized NPC dropdown section headers",
		hidden = true
	)
	default String npcHeadersJson()
	{
		return "";
	}

	@ConfigItem(
		keyName = "npcCatalogStatesJson",
		name = "NPC Catalog States JSON",
		description = "Serialized NPC catalog header overrides and suppressions",
		hidden = true
	)
	default String npcCatalogStatesJson()
	{
		return "";
	}
}
