package com.meatparker.terrainnpcmarkers;

import com.meatparker.terrainnpcmarkers.NpcPresets.CatalogEntry;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.runelite.client.util.WildcardMatcher;

public final class MonsterIndex
{
	private static final int SYNTHETIC_ID_LIMIT = 100000;

	public static final class Entry
	{
		private final List<Integer> ids;
		private final Set<Integer> idSet;
		private final String name;
		private final String normalizedName;
		private final String baseName;
		private final String normalizedBaseName;
		private final int size;
		private final int level;

		private Entry(List<Integer> ids, String name, int size, int level)
		{
			this.ids = Collections.unmodifiableList(new ArrayList<>(ids));
			this.idSet = Collections.unmodifiableSet(new HashSet<>(ids));
			this.name = name;
			this.normalizedName = normalize(name);
			this.baseName = stripParentheticalContext(name);
			this.normalizedBaseName = normalize(baseName);
			this.size = size;
			this.level = level;
		}

		public List<Integer> getIds()
		{
			return ids;
		}

		public int getPrimaryId()
		{
			return ids.get(0);
		}

		public int getAdditionalIdCount()
		{
			return ids.size() - 1;
		}

		public Integer getExactNpcId()
		{
			return ids.size() == 1 ? ids.get(0) : null;
		}

		public String getNamePatternForRule()
		{
			return ids.size() > 1 ? baseName : null;
		}

		public boolean hasId(int id)
		{
			return idSet.contains(id);
		}

		public String getName()
		{
			return name;
		}

		public String getBaseName()
		{
			return baseName;
		}

		public String getNormalizedName()
		{
			return normalizedName;
		}

		public String getNormalizedBaseName()
		{
			return normalizedBaseName;
		}

		public int getSize()
		{
			return size;
		}

		public int getLevel()
		{
			return level;
		}
	}

	public static final class SearchResults
	{
		private final List<CatalogEntry> curated;
		private final List<Entry> bundled;

		private SearchResults(List<CatalogEntry> curated, List<Entry> bundled)
		{
			this.curated = Collections.unmodifiableList(curated);
			this.bundled = Collections.unmodifiableList(bundled);
		}

		public List<CatalogEntry> getCurated()
		{
			return curated;
		}

		public List<Entry> getBundled()
		{
			return bundled;
		}
	}

	private static final class CuratedEntry
	{
		private final CatalogEntry catalogEntry;
		private final Set<Integer> ids = new LinkedHashSet<>();
		private final int order;

		private CuratedEntry(CatalogEntry catalogEntry, int order)
		{
			this.catalogEntry = catalogEntry;
			this.order = order;
			if (catalogEntry.getNpcId() != null)
			{
				ids.add(catalogEntry.getNpcId());
			}
		}
	}

	private static final class RankedEntry<T>
	{
		private final T entry;
		private final int rank;
		private final int order;

		private RankedEntry(T entry, int rank, int order)
		{
			this.entry = entry;
			this.rank = rank;
			this.order = order;
		}
	}

	private final List<Entry> entries;
	private final List<CuratedEntry> curatedEntries;
	private final Map<Integer, Integer> tileSizesById;

	private MonsterIndex(List<Entry> entries, List<CatalogEntry> catalog)
	{
		this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
		this.curatedEntries = buildCuratedEntries(catalog);
		Map<Integer, Integer> sizes = new java.util.HashMap<>();
		for (Entry entry : entries)
		{
			for (int id : entry.ids)
			{
				sizes.putIfAbsent(id, entry.size);
			}
		}
		this.tileSizesById = Collections.unmodifiableMap(sizes);
	}

	public static MonsterIndex load(Reader input, Consumer<String> warningSink) throws IOException
	{
		return load(input, NpcPresets.CATALOG, warningSink);
	}

	static MonsterIndex load(Reader input, List<CatalogEntry> catalog, Consumer<String> warningSink) throws IOException
	{
		BufferedReader reader = input instanceof BufferedReader
			? (BufferedReader) input
			: new BufferedReader(input);
		String header = reader.readLine();
		if (header != null && header.startsWith("\uFEFF"))
		{
			header = header.substring(1);
		}
		if (!"ids\tname\tsize\tlevel".equals(header))
		{
			throw new IOException("Expected TSV header: ids<TAB>name<TAB>size<TAB>level");
		}

		List<Entry> entries = new ArrayList<>();
		String line;
		int lineNumber = 1;
		while ((line = reader.readLine()) != null)
		{
			lineNumber++;
			if (line.trim().isEmpty())
			{
				continue;
			}

			String[] fields = line.split("\t", -1);
			if (fields.length != 4)
			{
				warningSink.accept("Skipping malformed monsters.tsv row " + lineNumber + ": expected 4 fields");
				continue;
			}

			String name = fields[1].trim();
			if (name.isEmpty())
			{
				warningSink.accept("Skipping monsters.tsv row " + lineNumber + ": empty name");
				continue;
			}

			List<Integer> ids = parseIds(fields[0]);
			if (ids == null)
			{
				warningSink.accept("Skipping monsters.tsv row " + lineNumber + ": invalid ID list");
				continue;
			}
			if (ids.isEmpty())
			{
				continue;
			}

			int size;
			int level;
			try
			{
				size = Integer.parseInt(fields[2].trim());
				level = Integer.parseInt(fields[3].trim());
			}
			catch (NumberFormatException ex)
			{
				warningSink.accept("Skipping monsters.tsv row " + lineNumber + ": invalid size or level");
				continue;
			}

			entries.add(new Entry(ids, stripNumericNameSuffix(name), Math.max(1, size), level));
		}

		return new MonsterIndex(entries, catalog);
	}

	public static MonsterIndex empty()
	{
		return new MonsterIndex(Collections.emptyList(), NpcPresets.CATALOG);
	}

	public List<Entry> getEntries()
	{
		return entries;
	}

	public Integer getTileSizeForId(int id)
	{
		return tileSizesById.get(id);
	}

	public Integer getTileSizeForNamePattern(String namePattern)
	{
		String pattern = normalize(namePattern);
		if (pattern.isEmpty())
		{
			return null;
		}
		for (Entry entry : entries)
		{
			if (WildcardMatcher.matches(pattern, entry.normalizedName)
				|| WildcardMatcher.matches(pattern, entry.normalizedBaseName))
			{
				return entry.size;
			}
		}
		return null;
	}

	public SearchResults search(String rawQuery, int tierTwoLimit)
	{
		return search(rawQuery, tierTwoLimit, entry -> true);
	}

	public SearchResults search(String rawQuery, int tierTwoLimit, Predicate<CatalogEntry> includeCatalogEntry)
	{
		String query = normalize(rawQuery);
		if (query.startsWith("id:"))
		{
			query = normalize(query.substring(3));
		}
		if (query.isEmpty())
		{
			return new SearchResults(Collections.emptyList(), Collections.emptyList());
		}

		Integer numericId = parseNumericQuery(query);
		List<RankedEntry<CuratedEntry>> curatedMatches = new ArrayList<>();
		for (CuratedEntry curated : curatedEntries)
		{
			if (!includeCatalogEntry.test(curated.catalogEntry))
			{
				continue;
			}
			int rank = numericId != null
				? (curated.ids.contains(numericId) ? (numericId.equals(curated.catalogEntry.getNpcId()) ? 0 : 1) : -1)
				: textMatchRank(query, curated.catalogEntry.getDisplayName(), curated.catalogEntry.getNamePattern());
			if (rank >= 0)
			{
				curatedMatches.add(new RankedEntry<>(curated, rank, curated.order));
			}
		}
		curatedMatches.sort(Comparator
			.comparingInt((RankedEntry<CuratedEntry> result) -> result.rank)
			.thenComparingInt(result -> result.order));

		Set<Integer> curatedIds = new HashSet<>();
		Set<String> curatedBaseNames = new HashSet<>();
		List<String> curatedPatterns = new ArrayList<>();
		List<CatalogEntry> curatedResults = new ArrayList<>();
		for (RankedEntry<CuratedEntry> result : curatedMatches)
		{
			CuratedEntry curated = result.entry;
			curatedResults.add(curated.catalogEntry);
			curatedIds.addAll(curated.ids);
			String displayBase = stripParentheticalContext(curated.catalogEntry.getDisplayName());
			if (!displayBase.isEmpty())
			{
				curatedBaseNames.add(normalize(displayBase));
			}
			String pattern = curated.catalogEntry.getNamePattern();
			if (pattern != null && !pattern.trim().isEmpty())
			{
				String normalizedPattern = normalize(pattern);
				if (normalizedPattern.indexOf('*') >= 0 || normalizedPattern.indexOf('?') >= 0)
				{
					curatedPatterns.add(normalizedPattern);
				}
				else
				{
					curatedBaseNames.add(normalize(stripParentheticalContext(pattern)));
				}
			}
		}

		List<RankedEntry<Entry>> bundledMatches = new ArrayList<>();
		for (int i = 0; i < entries.size(); i++)
		{
			Entry entry = entries.get(i);
			int rank = numericId != null
				? (entry.hasId(numericId) ? 0 : -1)
				: textMatchRankNormalized(query, entry.normalizedName);
			if (rank < 0 || isCuratedDuplicate(entry, curatedIds, curatedBaseNames, curatedPatterns))
			{
				continue;
			}
			bundledMatches.add(new RankedEntry<>(entry, rank, i));
		}

		bundledMatches.sort(Comparator
			.comparingInt((RankedEntry<Entry> result) -> result.rank)
			.thenComparing(result -> result.entry.normalizedName)
			.thenComparingInt(result -> result.order));

		List<Entry> bundledResults = new ArrayList<>();
		int resultLimit = Math.max(0, tierTwoLimit);
		for (int i = 0; i < Math.min(resultLimit, bundledMatches.size()); i++)
		{
			bundledResults.add(bundledMatches.get(i).entry);
		}

		return new SearchResults(curatedResults, bundledResults);
	}

	public static String stripParentheticalContext(String name)
	{
		if (name == null)
		{
			return "";
		}
		String stripped = name.replaceAll("\\s*\\([^)]*\\)", " ").trim().replaceAll("\\s+", " ");
		return stripped.isEmpty() ? name.trim() : stripped;
	}

	public static String normalize(String value)
	{
		return value == null ? "" : value.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
	}

	private static String stripNumericNameSuffix(String name)
	{
		return name.replaceFirst("\\s+\\([12]\\)$", "").trim();
	}

	private static List<Integer> parseIds(String rawIds)
	{
		LinkedHashSet<Integer> ids = new LinkedHashSet<>();
		for (String rawId : rawIds.split(",", -1))
		{
			try
			{
				int id = Integer.parseInt(rawId.trim());
				if (id < SYNTHETIC_ID_LIMIT)
				{
					ids.add(id);
				}
			}
			catch (NumberFormatException ex)
			{
				return null;
			}
		}
		return new ArrayList<>(ids);
	}

	private static Integer parseNumericQuery(String query)
	{
		if (!query.matches("\\d+"))
		{
			return null;
		}
		try
		{
			return Integer.parseInt(query);
		}
		catch (NumberFormatException ex)
		{
			return -1;
		}
	}

	private static int textMatchRank(String query, String... fields)
	{
		String[] normalizedFields = new String[fields.length];
		for (int i = 0; i < fields.length; i++)
		{
			normalizedFields[i] = normalize(fields[i]);
		}
		return textMatchRankNormalized(query, normalizedFields);
	}

	private static int textMatchRankNormalized(String query, String... normalizedFields)
	{
		boolean contains = false;
		for (String normalized : normalizedFields)
		{
			if (!normalized.isEmpty() && normalized.startsWith(query))
			{
				return 0;
			}
			if (!normalized.isEmpty() && normalized.contains(query))
			{
				contains = true;
			}
		}
		return contains ? 1 : -1;
	}

	private static boolean isCuratedDuplicate(
		Entry entry,
		Set<Integer> curatedIds,
		Set<String> curatedBaseNames,
		List<String> curatedPatterns)
	{
		for (int id : entry.ids)
		{
			if (curatedIds.contains(id))
			{
				return true;
			}
		}
		if (curatedBaseNames.contains(entry.normalizedBaseName))
		{
			return true;
		}
		for (String pattern : curatedPatterns)
		{
			if (WildcardMatcher.matches(pattern, entry.normalizedBaseName))
			{
				return true;
			}
		}
		return false;
	}

	private List<CuratedEntry> buildCuratedEntries(List<CatalogEntry> catalog)
	{
		List<CuratedEntry> result = new ArrayList<>();
		for (int i = 0; i < catalog.size(); i++)
		{
			CatalogEntry entry = catalog.get(i);
			CuratedEntry curated = new CuratedEntry(entry, i);
			String pattern = entry.getNamePattern();
			if (pattern != null && !pattern.trim().isEmpty())
			{
				String normalizedPattern = normalize(pattern);
				for (Entry monster : entries)
				{
					if (WildcardMatcher.matches(normalizedPattern, monster.normalizedName)
						|| WildcardMatcher.matches(normalizedPattern, monster.normalizedBaseName))
					{
						curated.ids.addAll(monster.ids);
					}
				}
			}
			result.add(curated);
		}
		return Collections.unmodifiableList(result);
	}
}
