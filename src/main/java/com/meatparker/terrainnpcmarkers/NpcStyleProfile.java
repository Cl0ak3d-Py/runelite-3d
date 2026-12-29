package com.meatparker.terrainnpcmarkers;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import net.runelite.api.NPC;
import net.runelite.client.util.WildcardMatcher;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NpcStyleProfile
{
	@Data
	@NoArgsConstructor
	@AllArgsConstructor
	public static class AttachedRing
	{
		/**
		 * References a RingPreset.id, or null if this is a standalone custom ring.
		 */
		private String presetId;
		private String customLabel;
		/**
		 * Optional radius override; when null and presetId is set, inherits preset.getDefaultRadius().
		 */
		private Integer radiusOverride;
		/**
		 * Fallback ARGB when presetId is null or deleted.
		 */
		private int customArgb;

		public static AttachedRing fromPreset(RingPreset preset)
		{
			return new AttachedRing(preset.getId(), preset.getName(), null, preset.getArgb());
		}

		public static AttachedRing custom(String label, int radius, Color color)
		{
			return new AttachedRing(null, label, Math.max(1, Math.min(15, radius)), color.getRGB());
		}

		public Color getCustomColor()
		{
			return new Color(customArgb, true);
		}

		public void setCustomColor(Color color)
		{
			this.customArgb = color != null ? color.getRGB() : new Color(255, 80, 80, 200).getRGB();
		}
	}

	private String id;
	private String displayName;
	/**
	 * Exact NPC ID match (for multi-phase bosses). Null when matching by name/wildcard.
	 */
	private Integer npcId;
	/**
	 * NPC name or wildcard pattern (e.g. "Zulrah", "*Wyvern*"). Used when npcId == null.
	 */
	private String namePattern;
	private Integer tileSize;
	private String header;
	private boolean headerAssigned;
	private boolean enabled = true;
	private Integer trueTileFillArgb;
	private Integer trueTileOutlineArgb;
	private Integer lootTileFillArgb;
	private Integer lootTileOutlineArgb;
	private List<AttachedRing> rings = new ArrayList<>();

	public void setHeader(String header)
	{
		this.header = header;
		this.headerAssigned = true;
	}

	public static NpcStyleProfile forName(String name)
	{
		NpcStyleProfile p = new NpcStyleProfile();
		p.id = UUID.randomUUID().toString();
		p.displayName = name;
		p.namePattern = name;
		p.enabled = true;
		return p;
	}

	public static NpcStyleProfile forNpcId(int npcId, String label)
	{
		NpcStyleProfile p = new NpcStyleProfile();
		p.id = UUID.randomUUID().toString();
		p.displayName = label;
		p.npcId = npcId;
		p.enabled = true;
		return p;
	}

	public Color getTrueTileFillColor()
	{
		return trueTileFillArgb != null ? new Color(trueTileFillArgb, true) : null;
	}

	public void setTrueTileFillColor(Color color)
	{
		this.trueTileFillArgb = color != null ? color.getRGB() : null;
	}

	public Color getTrueTileOutlineColor()
	{
		return trueTileOutlineArgb != null ? new Color(trueTileOutlineArgb, true) : null;
	}

	public void setTrueTileOutlineColor(Color color)
	{
		this.trueTileOutlineArgb = color != null ? color.getRGB() : null;
	}

	public Color getLootTileFillColor()
	{
		return lootTileFillArgb != null ? new Color(lootTileFillArgb, true) : null;
	}

	public void setLootTileFillColor(Color color)
	{
		this.lootTileFillArgb = color != null ? color.getRGB() : null;
	}

	public Color getLootTileOutlineColor()
	{
		return lootTileOutlineArgb != null ? new Color(lootTileOutlineArgb, true) : null;
	}

	public void setLootTileOutlineColor(Color color)
	{
		this.lootTileOutlineArgb = color != null ? color.getRGB() : null;
	}

	public boolean matches(NPC npc)
	{
		if (!enabled || npc == null)
		{
			return false;
		}
		if (npcId != null)
		{
			return npc.getId() == npcId;
		}
		String npcName = npc.getName();
		if (npcName == null || namePattern == null || namePattern.isEmpty())
		{
			return false;
		}
		return WildcardMatcher.matches(namePattern, npcName);
	}

	public String getMatchBadge()
	{
		if (namePattern != null && !namePattern.isEmpty())
		{
			return namePattern;
		}
		return displayName != null && !displayName.isEmpty() ? displayName : "Preset";
	}
}
