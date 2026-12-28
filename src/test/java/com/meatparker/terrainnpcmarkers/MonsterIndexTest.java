package com.meatparker.terrainnpcmarkers;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class MonsterIndexTest
{
	private static final String HEADER = "ids\tname\tsize\tlevel\n";

	@Test
	public void parsesAndCleansMonsterRows() throws IOException
	{
		List<String> warnings = new ArrayList<>();
		MonsterIndex index = load(
			HEADER
				+ "100001,42\tGiant rat (1)\t0\t18\n"
				+ "70,71\tImp (Wilderness)\t1\t5\n"
				+ "100001\tSynthetic Yama\t1\t3\n"
				+ "bad-id\tBroken row\t1\t2\n",
			Collections.emptyList(),
			warnings);

		assertEquals(2, index.getEntries().size());
		MonsterIndex.Entry rat = index.getEntries().get(0);
		assertEquals(Arrays.asList(42), rat.getIds());
		assertEquals(Integer.valueOf(42), rat.getExactNpcId());
		assertNull(rat.getNamePatternForRule());
		assertEquals("Giant rat", rat.getName());
		assertEquals("Giant rat", rat.getBaseName());
		assertEquals(1, rat.getSize());
		assertEquals(18, rat.getLevel());
		MonsterIndex.Entry multiId = index.getEntries().get(1);
		assertNull(multiId.getExactNpcId());
		assertEquals("Imp", multiId.getNamePatternForRule());
		assertEquals(1, warnings.size());
	}

	@Test
	public void ranksCuratedPrefixesAndSuppressesDuplicates() throws IOException
	{
		List<NpcPresets.CatalogEntry> catalog = Arrays.asList(
			new NpcPresets.CatalogEntry("Bosses", "Alpha mob", 101, null, 5, 2),
			new NpcPresets.CatalogEntry("Bosses", "The Alpha champion", 102, null, 4, 1),
			new NpcPresets.CatalogEntry("Slayer", "Worm", null, "*worm", 3, 1));
		MonsterIndex index = load(
			HEADER
				+ "101\tOther beast\t1\t20\n"
				+ "301\tAlpha mob (Catacombs)\t1\t30\n"
				+ "202\tBlack alpha\t2\t40\n"
				+ "203\tGiant worm\t1\t50\n",
			catalog,
			new ArrayList<>());

		MonsterIndex.SearchResults alpha = index.search("alpha", 30);
		assertEquals(Arrays.asList("Alpha mob", "The Alpha champion"), Arrays.asList(
			alpha.getCurated().get(0).getDisplayName(),
			alpha.getCurated().get(1).getDisplayName()));
		assertEquals(1, alpha.getBundled().size());
		assertEquals("Black alpha", alpha.getBundled().get(0).getName());

		MonsterIndex.SearchResults associatedId = index.search("203", 30);
		assertEquals(1, associatedId.getCurated().size());
		assertEquals("Worm", associatedId.getCurated().get(0).getDisplayName());
		assertTrue(associatedId.getBundled().isEmpty());
	}

	@Test
	public void capsTierTwoResults() throws IOException
	{
		StringBuilder tsv = new StringBuilder(HEADER);
		for (int i = 0; i < 35; i++)
		{
			tsv.append(1000 + i)
				.append("\tSlayer creature ")
				.append(String.format("%02d", i))
				.append("\t1\t10\n");
		}

		MonsterIndex index = load(tsv.toString(), Collections.emptyList(), new ArrayList<>());

		assertEquals(30, index.search("slayer", 30).getBundled().size());
		assertTrue(index.search("no such creature", 30).getBundled().isEmpty());
	}

	@Test
	public void rejectsIncorrectHeader() throws IOException
	{
		try
		{
			load("id\tname\tsize\tlevel\n", Collections.emptyList(), new ArrayList<>());
		}
		catch (IOException ex)
		{
			assertTrue(ex.getMessage().contains("Expected TSV header"));
			return;
		}
		throw new AssertionError("Expected malformed TSV header to be rejected");
	}

	@Test
	public void loadsTheCleanedBundledIndex() throws IOException
	{
		try (InputStream stream = getClass().getResourceAsStream("/monsters.tsv"))
		{
			assertNotNull(stream);
			MonsterIndex index = MonsterIndex.load(
				new InputStreamReader(stream, StandardCharsets.UTF_8),
				message -> {
					throw new AssertionError(message);
				});

			assertEquals(2330, index.getEntries().size());
			assertEquals(Integer.valueOf(2), index.getTileSizeForId(2510));
			assertNull(index.getTileSizeForId(100001));
			for (MonsterIndex.Entry entry : index.getEntries())
			{
				assertTrue(entry.getSize() >= 1);
				assertFalse(entry.getName().matches(".*\\s+\\([12]\\)$"));
				for (int id : entry.getIds())
				{
					assertTrue(id < 100000);
				}
			}
		}
	}

	private static MonsterIndex load(
		String tsv,
		List<NpcPresets.CatalogEntry> catalog,
		List<String> warnings) throws IOException
	{
		return MonsterIndex.load(new StringReader(tsv), catalog, warnings::add);
	}
}
