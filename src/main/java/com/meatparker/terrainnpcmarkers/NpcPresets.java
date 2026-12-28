package com.meatparker.terrainnpcmarkers;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.Value;

public final class NpcPresets
{
	public static final List<String> DEFAULT_CATEGORIES = Collections.unmodifiableList(Arrays.asList(
		"Raids",
		"Bosses",
		"Slayer",
		"Minigame"
	));

	@Data
	@NoArgsConstructor
	@AllArgsConstructor
	public static class CatalogEntryState
	{
		private String key;
		private String header;
		private boolean suppressed;
	}

	@Value
	public static class CatalogEntry
	{
		String category;
		String displayName;
		Integer npcId;
		String namePattern;
		int suggestedRadius;
		int tileSize;

		@Override
		public String toString()
		{
			return displayName;
		}
	}

	public static String identityKey(CatalogEntry entry)
	{
		return entry.getNpcId() != null
			? "id:" + entry.getNpcId()
			: "name:" + normalizeNamePattern(entry.getNamePattern());
	}

	public static String normalizeNamePattern(String namePattern)
	{
		return namePattern == null ? null : namePattern.trim().toLowerCase(java.util.Locale.ROOT);
	}

	public static final List<CatalogEntry> CATALOG = Collections.unmodifiableList(Arrays.asList(
		// --- Raids (Multi-Phase & Encounters) ---
		new CatalogEntry("Raids", "Zulrah (Serpentine / Green)", 2042, null, 10, 5),
		new CatalogEntry("Raids", "Zulrah (Magma / Red)", 2043, null, 1, 5),
		new CatalogEntry("Raids", "Zulrah (Tanzanite / Blue)", 2044, null, 10, 5),
		new CatalogEntry("Raids", "Great Olm (Head)", 7554, null, 10, 5),
		new CatalogEntry("Raids", "Verzik Vitur (P1)", 8370, null, 10, 5),
		new CatalogEntry("Raids", "Verzik Vitur (P2)", 8372, null, 1, 3),
		new CatalogEntry("Raids", "Verzik Vitur (P3)", 8374, null, 1, 5),
		new CatalogEntry("Raids", "Nylocas Vasilias (Melee)", 8355, null, 1, 3),
		new CatalogEntry("Raids", "Nylocas Vasilias (Magic)", 8356, null, 10, 3),
		new CatalogEntry("Raids", "Nylocas Vasilias (Ranged)", 8357, null, 10, 3),
		new CatalogEntry("Raids", "Akkha", null, "Akkha", 1, 3),
		new CatalogEntry("Raids", "Ba-Ba", null, "Ba-Ba", 1, 5),
		new CatalogEntry("Raids", "Kephri", null, "Kephri", 10, 5),
		new CatalogEntry("Raids", "Zebak", null, "Zebak", 12, 7),
		new CatalogEntry("Raids", "Tumeken's Warden", 11761, null, 10, 5),

		// --- Bosses ---
		new CatalogEntry("Bosses", "Vorkath", null, "Vorkath", 10, 5),
		new CatalogEntry("Bosses", "General Graardor", null, "General Graardor", 1, 3),
		new CatalogEntry("Bosses", "Commander Zilyana", null, "Commander Zilyana", 1, 2),
		new CatalogEntry("Bosses", "Kree'arra", null, "Kree'arra", 10, 4),
		new CatalogEntry("Bosses", "K'ril Tsutsaroth", null, "K'ril Tsutsaroth", 1, 3),
		new CatalogEntry("Bosses", "Nex", null, "Nex", 10, 3),
		new CatalogEntry("Bosses", "Corrupted Hunllef", null, "Corrupted Hunllef", 10, 5),
		new CatalogEntry("Bosses", "Phantom Muspah", null, "Phantom Muspah", 8, 5),
		new CatalogEntry("Bosses", "The Leviathan", null, "The Leviathan", 12, 5),
		new CatalogEntry("Bosses", "The Whisperer", null, "The Whisperer", 10, 3),
		new CatalogEntry("Bosses", "Vardorvis", null, "Vardorvis", 1, 3),
		new CatalogEntry("Bosses", "Duke Sucellus", null, "Duke Sucellus", 1, 5),
		new CatalogEntry("Bosses", "Alchemical Hydra", null, "Alchemical Hydra", 10, 5),
		new CatalogEntry("Bosses", "Cerberus", null, "Cerberus", 8, 5),
		new CatalogEntry("Bosses", "Araxxor", null, "Araxxor", 1, 5),
		new CatalogEntry("Bosses", "Yama", null, "Yama", 10, 5),

		// --- Slayer ---
		new CatalogEntry("Slayer", "Abyssal Demon", null, "Abyssal demon", 4, 1),
		new CatalogEntry("Slayer", "Nechryael / Greater Nechryael", null, "*Nechryael", 4, 1),
		new CatalogEntry("Slayer", "Dust Devil", null, "Dust devil", 4, 1),
		new CatalogEntry("Slayer", "Gargoyle", null, "Gargoyle", 4, 1),
		new CatalogEntry("Slayer", "Kurask", null, "Kurask", 4, 1),
		new CatalogEntry("Slayer", "Smoke Devil", null, "Smoke devil", 4, 1),
		new CatalogEntry("Slayer", "Demonic Gorilla", null, "Demonic gorilla", 7, 2),
		new CatalogEntry("Slayer", "Tormented Demon", null, "Tormented Demon", 8, 2),
		new CatalogEntry("Slayer", "Basilisk Knight", null, "Basilisk Knight", 7, 2),
		new CatalogEntry("Slayer", "Brutal Black Dragon", null, "Brutal black dragon", 8, 4),
		new CatalogEntry("Slayer", "Rune Dragon", null, "Rune dragon", 7, 3)
	));

	private NpcPresets()
	{
	}
}
