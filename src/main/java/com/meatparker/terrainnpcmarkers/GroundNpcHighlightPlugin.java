package com.meatparker.terrainnpcmarkers;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.google.inject.Provides;
import com.meatparker.terrainnpcmarkers.GroundNpcHighlightConfig.HpDisplayMode;
import com.meatparker.terrainnpcmarkers.GroundNpcHighlightConfig.HpTargetFilter;
import com.meatparker.terrainnpcmarkers.GroundNpcHighlightConfig.LootTileShape;
import com.meatparker.terrainnpcmarkers.NpcPresets.CatalogEntryState;
import com.meatparker.terrainnpcmarkers.NpcStyleProfile.AttachedRing;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.KeyCode;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.Model;
import net.runelite.api.ModelData;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.RuneLiteObject;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.InteractingChanged;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.NPCManager;
import net.runelite.client.game.NpcUtil;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.components.colorpicker.ColorPickerManager;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.Text;
import net.runelite.client.util.WildcardMatcher;

@PluginDescriptor(
	name = "Terrain NPC Markers",
	description = "Renders True Tile, Drop / Loot Tile, and 3D Aggro Range rings on the terrain underneath NPCs, 3D health readouts",
	tags = {"highlight", "npcs", "true tile", "loot tile", "aggro", "range", "radius", "ground", "terrain", "markers", "3d", "health", "hp"}
)
@Slf4j
public class GroundNpcHighlightPlugin extends Plugin
{
	private static final String CONFIG_GROUP = "groundnpchighlight";
	private static final String KEY_HIGHLIGHTS = "npcToHighlight";
	private static final String KEY_NPC_RANGES = "npcRanges";
	private static final String KEY_RING_PRESETS = "ringPresetsJson";
	private static final String KEY_NPC_PROFILES = "npcProfilesJson";
	private static final String KEY_NPC_HEADERS = "npcHeadersJson";
	private static final String KEY_NPC_CATALOG_STATES = "npcCatalogStatesJson";
	private static final String KEY_AUTO_TAG_COMBAT = "autoTagCombat";
	private static final String KEY_HIGHLIGHT_TRUE_TILE = "highlightTrueTile";
	private static final String KEY_TRUE_TILE_FILL_COLOR = "trueTileFillColor";
	private static final String KEY_TRUE_TILE_OUTLINE_COLOR = "trueTileOutlineColor";
	private static final String KEY_HIGHLIGHT_LOOT_TILE = "highlightLootTile";
	private static final String KEY_LOOT_TILE_SHAPE = "lootTileShape";
	private static final String KEY_LOOT_TILE_FILL_COLOR = "lootTileFillColor";
	private static final String KEY_LOOT_TILE_OUTLINE_COLOR = "lootTileOutlineColor";
	private static final String KEY_SHOW_AGGRO_RING = "showAggroRing";
	private static final String KEY_AGGRO_RADIUS = "aggroRadius";
	private static final String KEY_AGGRO_RING_COLOR = "aggroRingColor";
	private static final String KEY_HP_DISPLAY_MODE = "hpDisplayMode";
	private static final String KEY_HP_TARGET_FILTER = "hpTargetFilter";
	private static final String KEY_HP_TEXT_COLOR = "hpTextColor";

	private static final String TAG = "Tag";
	private static final String UNTAG = "Un-tag";
	private static final String TAG_ALL = "Tag-All";
	private static final String UNTAG_ALL = "Un-tag-All";
	private static final String EDIT_MARKERS = "Edit Markers";

	private static class CachedMarker
	{
		final RuneLiteObject obj;
		final RuneLiteObject hpObj;
		WorldPoint lastWorldPoint;
		int lastSize = -1;
		int lastStyleHash = 0;
		String lastHpKey;

		CachedMarker(RuneLiteObject obj, RuneLiteObject hpObj)
		{
			this.obj = obj;
			this.hpObj = hpObj;
		}
	}
	@Inject
	private NPCManager npcManager;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ConfigManager configManager;

	@Inject
	private GroundNpcHighlightConfig config;

	@Inject
	private NpcUtil npcUtil;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private ColorPickerManager colorPickerManager;

	@Inject
	private Gson gson;

	private final HealthText3DBuilder hpTextBuilder = new HealthText3DBuilder();
	private final Set<Integer> npcTags = new HashSet<>();
	private final Set<Integer> autoTaggedNpcs = new HashSet<>();
	private final Map<NPC, CachedMarker> activeMarkers = new HashMap<>();
	private List<String> highlights = new ArrayList<>();
	private final Map<String, Integer> npcRangeMap = new HashMap<>();

	@Getter
	private final List<RingPreset> ringPresets = new ArrayList<>();

	@Getter
	private final List<NpcStyleProfile> npcProfiles = new ArrayList<>();

	@Getter
	private final List<String> npcHeaders = new ArrayList<>();

	private final List<CatalogEntryState> catalogEntryStates = new ArrayList<>();
	private MonsterIndex monsterIndex = MonsterIndex.empty();

	private final List<RuneLiteObject> aggroRingObjects = new ArrayList<>();
	private Map<Color, Set<WorldPoint>> lastAggroTilesByColor = Collections.emptyMap();
	private int lastAggroWidth = -1;
	private int lastAggroHeightOffset = -1;

	private TerrainNpcPanel panel;
	private NavigationButton navButton;

	@Provides
	GroundNpcHighlightConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(GroundNpcHighlightConfig.class);
	}

	@Override
	protected void startUp()
	{
		loadPresetsAndProfiles();
		loadMonsterIndex();

		panel = new TerrainNpcPanel(this, colorPickerManager);
		BufferedImage icon = loadPluginIcon();
		navButton = NavigationButton.builder()
			.tooltip("Terrain NPC Markers")
			.icon(icon)
			.priority(6)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navButton);

		clientThread.invokeLater(this::rebuild);
	}

	private void loadMonsterIndex()
	{
		try (InputStream stream = getClass().getResourceAsStream("/monsters.tsv"))
		{
			if (stream == null)
			{
				throw new IOException("Missing bundled resource: /monsters.tsv");
			}
			monsterIndex = MonsterIndex.load(
				new InputStreamReader(stream, StandardCharsets.UTF_8),
				message -> log.warn("{}", message));
			log.info("Loaded {} bundled monster entries", monsterIndex.getEntries().size());
		}
		catch (IOException ex)
		{
			log.error("Unable to load bundled monster index; curated NPC presets remain available", ex);
			monsterIndex = MonsterIndex.empty();
		}
	}

	@Override
	protected void shutDown()
	{
		if (panel != null)
		{
			panel.stopPreviewAnimation();
		}
		if (navButton != null)
		{
			clientToolbar.removeNavigation(navButton);
			navButton = null;
		}
		panel = null;

		clientThread.invokeLater(() -> {
			clearAllMarkers();
			npcTags.clear();
		});
	}

	private BufferedImage loadPluginIcon()
	{
		try
		{
			BufferedImage img = ImageUtil.loadImageResource(getClass(), "/icon.png");
			if (img != null)
			{
				return img;
			}
		}
		catch (Exception ignored)
		{
		}
		BufferedImage fallback = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = fallback.createGraphics();
		g.setColor(new Color(0, 220, 220));
		g.drawRect(2, 2, 11, 11);
		g.setColor(new Color(255, 100, 80));
		g.drawRect(5, 5, 5, 5);
		g.dispose();
		return fallback;
	}
	private void loadPresetsAndProfiles()
	{
		ringPresets.clear();
		npcHeaders.clear();
		catalogEntryStates.clear();

		String headersJson = configManager.getConfiguration(CONFIG_GROUP, KEY_NPC_HEADERS);
		if (headersJson == null || headersJson.isEmpty())
		{
			npcHeaders.addAll(NpcPresets.DEFAULT_CATEGORIES);
		}
		else
		{
			try
			{
				Type headersType = new TypeToken<List<String>>() {}.getType();
				List<String> loadedHeaders = gson.fromJson(headersJson, headersType);
				if (loadedHeaders == null)
				{
					throw new IllegalStateException("NPC headers JSON did not contain a list");
				}

				Set<String> seenHeaders = new HashSet<>();
				for (String header : loadedHeaders)
				{
					if (header != null && !header.trim().isEmpty())
					{
						String trimmed = header.trim();
						if (seenHeaders.add(trimmed.toLowerCase(java.util.Locale.ROOT)))
						{
							npcHeaders.add(trimmed);
						}
					}
				}
			}
			catch (JsonParseException | IllegalStateException e)
			{
				log.warn("Failed to parse NPC headers JSON; restoring default headers", e);
				npcHeaders.clear();
				npcHeaders.addAll(NpcPresets.DEFAULT_CATEGORIES);
			}
		}

		String catalogStatesJson = configManager.getConfiguration(CONFIG_GROUP, KEY_NPC_CATALOG_STATES);
		if (catalogStatesJson != null && !catalogStatesJson.isEmpty())
		{
			try
			{
				Type stateListType = new TypeToken<List<CatalogEntryState>>() {}.getType();
				List<CatalogEntryState> loadedStates = gson.fromJson(catalogStatesJson, stateListType);
				if (loadedStates != null)
				{
					Set<String> seenKeys = new HashSet<>();
					for (CatalogEntryState state : loadedStates)
					{
						if (state != null && state.getKey() != null && seenKeys.add(state.getKey()))
						{
							catalogEntryStates.add(state);
						}
					}
				}
			}
			catch (JsonParseException e)
			{
				log.warn("Failed to parse NPC catalog state JSON", e);
			}
		}

		String presetsJson = configManager.getConfiguration(CONFIG_GROUP, KEY_RING_PRESETS);
		if (presetsJson != null && !presetsJson.isEmpty())
		{
			try
			{
				Type listType = new TypeToken<List<RingPreset>>() {}.getType();
				List<RingPreset> loaded = gson.fromJson(presetsJson, listType);
				if (loaded != null)
				{
					for (RingPreset preset : loaded)
					{
						if (preset != null)
						{
							ringPresets.add(preset);
						}
						else
						{
							log.warn("Skipping null ring preset from saved JSON");
						}
					}
				}
			}
			catch (Exception e)
			{
				log.warn("Failed to parse ring presets JSON", e);
			}
		}

		if (ringPresets.isEmpty())
		{
			ringPresets.add(RingPreset.create("Aggro / Hunt Range", 4, new Color(255, 80, 80, 200)));
			ringPresets.add(RingPreset.create("Melee Threat", 1, new Color(255, 180, 0, 210)));
			ringPresets.add(RingPreset.create("Ranged / Mage Attack", 10, new Color(80, 180, 255, 200)));
		}

		npcProfiles.clear();
		String profilesJson = configManager.getConfiguration(CONFIG_GROUP, KEY_NPC_PROFILES);
		if (profilesJson != null && !profilesJson.isEmpty())
		{
			try
			{
				Type listType = new TypeToken<List<NpcStyleProfile>>() {}.getType();
				List<NpcStyleProfile> loaded = gson.fromJson(profilesJson, listType);
				if (loaded != null)
				{
					for (NpcStyleProfile profile : loaded)
					{
						if (profile == null)
						{
							log.warn("Skipping null NPC profile from saved JSON");
							continue;
						}

						if (profile.getRings() == null)
						{
							profile.setRings(new ArrayList<>());
						}
						else
						{
							profile.getRings().removeIf(Objects::isNull);
						}
						npcProfiles.add(profile);
					}
				}
			}
			catch (Exception e)
			{
				log.warn("Failed to parse NPC profiles JSON", e);
			}
		}
	}

	public void savePresetsAndProfiles()
	{
		configManager.setConfiguration(CONFIG_GROUP, KEY_RING_PRESETS, gson.toJson(ringPresets));
		configManager.setConfiguration(CONFIG_GROUP, KEY_NPC_PROFILES, gson.toJson(npcProfiles));
		configManager.setConfiguration(CONFIG_GROUP, KEY_NPC_HEADERS, gson.toJson(npcHeaders));
		configManager.setConfiguration(CONFIG_GROUP, KEY_NPC_CATALOG_STATES, gson.toJson(catalogEntryStates));
		clientThread.invokeLater(() -> {
			lastAggroTilesByColor = Collections.emptyMap();
			for (CachedMarker marker : activeMarkers.values())
			{
				marker.lastWorldPoint = null;
			}
			rebuild();
		});
	}

	public RingPreset findPresetById(String id)
	{
		if (id == null)
		{
			return null;
		}
		for (RingPreset preset : ringPresets)
		{
			if (id.equals(preset.getId()))
			{
				return preset;
			}
		}
		return null;
	}

	public void addRingPreset(RingPreset preset)
	{
		ringPresets.add(preset);
		savePresetsAndProfiles();
	}

	public void deleteRingPreset(String presetId)
	{
		ringPresets.removeIf(p -> p.getId().equals(presetId));
		savePresetsAndProfiles();
	}

	public NpcStyleProfile addProfileFromCatalog(NpcPresets.CatalogEntry entry)
	{
		NpcStyleProfile existing = findProfileForCatalog(entry);
		if (existing != null)
		{
			return existing;
		}

		NpcStyleProfile profile = entry.getNpcId() != null
			? NpcStyleProfile.forNpcId(entry.getNpcId(), entry.getDisplayName())
			: NpcStyleProfile.forName(entry.getNamePattern());
		profile.setTileSize(entry.getTileSize());
		profile.setHeader(getCatalogEntryHeader(entry));

		if (entry.getSuggestedRadius() > 0)
		{
			profile.getRings().add(AttachedRing.custom(
				"Attack / Aggro",
				entry.getSuggestedRadius(),
				config.aggroRingColor()
			));
		}

		npcProfiles.add(0, profile);
		savePresetsAndProfiles();
		return profile;
	}

	public MonsterIndex.SearchResults searchNpcIndex(String query, int tierTwoLimit)
	{
		return monsterIndex.search(query, tierTwoLimit, entry -> !isCatalogEntrySuppressed(entry));
	}

	public NpcStyleProfile getOrCreateProfileForMonster(MonsterIndex.Entry entry, String header)
	{
		Integer npcId = entry.getExactNpcId();
		String namePattern = entry.getNamePatternForRule();
		NpcStyleProfile existing = findProfileByIdentity(npcId, namePattern);
		if (existing != null)
		{
			if (existing.getTileSize() == null || existing.getTileSize() < 1)
			{
				existing.setTileSize(entry.getSize());
				savePresetsAndProfiles();
			}
			return existing;
		}

		NpcStyleProfile profile = npcId != null
			? NpcStyleProfile.forNpcId(npcId, entry.getName())
			: NpcStyleProfile.forName(entry.getBaseName());
		profile.setTileSize(entry.getSize());
		profile.setHeader(header);
		npcProfiles.add(0, profile);
		savePresetsAndProfiles();
		return profile;
	}

	public int getProfileTileSizeFallback(NpcStyleProfile profile)
	{
		if (profile.getTileSize() != null && profile.getTileSize() > 0)
		{
			return profile.getTileSize();
		}
		Integer catalogSize = findCatalogTileSize(profile);
		if (catalogSize != null)
		{
			return catalogSize;
		}
		Integer bundledSize = profile.getNpcId() != null
			? monsterIndex.getTileSizeForId(profile.getNpcId())
			: monsterIndex.getTileSizeForNamePattern(profile.getNamePattern());
		return bundledSize != null ? bundledSize : 1;
	}

	private Integer findCatalogTileSize(NpcStyleProfile profile)
	{
		for (NpcPresets.CatalogEntry entry : NpcPresets.CATALOG)
		{
			if (entry.getNpcId() != null && entry.getNpcId().equals(profile.getNpcId()))
			{
				return entry.getTileSize();
			}
			if (entry.getNamePattern() != null && profile.getNamePattern() != null
				&& entry.getNamePattern().equalsIgnoreCase(profile.getNamePattern()))
			{
				return entry.getTileSize();
			}
		}
		return null;
	}

	public NpcStyleProfile addCustomProfile(String rawInput)
	{
		return addCustomProfile(rawInput, null);
	}

	public NpcStyleProfile addCustomProfile(String rawInput, String header)
	{
		String trimmed = rawInput.trim();
		if (trimmed.isEmpty())
		{
			throw new IllegalArgumentException("NPC ID or name must not be empty");
		}

		Integer npcId = null;
		String namePattern = null;
		if (trimmed.regionMatches(true, 0, "id:", 0, 3))
		{
			npcId = Integer.parseInt(trimmed.substring(3).trim());
		}
		else if (trimmed.matches("\\d+"))
		{
			npcId = Integer.parseInt(trimmed);
		}
		else
		{
			namePattern = trimmed;
		}

		NpcStyleProfile existing = findProfileByIdentity(npcId, namePattern);
		if (existing != null)
		{
			return existing;
		}

		NpcPresets.CatalogEntry catalogEntry = findCatalogEntryByIdentity(npcId, namePattern);
		if (catalogEntry != null && !isCatalogEntrySuppressed(catalogEntry))
		{
			return getOrCreateProfileForCatalog(catalogEntry);
		}

		NpcStyleProfile profile = npcId != null
			? NpcStyleProfile.forNpcId(npcId, "NPC #" + npcId)
			: NpcStyleProfile.forName(namePattern);
		profile.setHeader(header);
		npcProfiles.add(0, profile);
		savePresetsAndProfiles();
		return profile;
	}

	public NpcStyleProfile findProfileByIdentity(Integer npcId, String namePattern)
	{
		String normalizedPattern = NpcPresets.normalizeNamePattern(namePattern);
		for (NpcStyleProfile profile : npcProfiles)
		{
			if (npcId != null && npcId.equals(profile.getNpcId()))
			{
				return profile;
			}
			if (npcId == null && profile.getNpcId() == null && normalizedPattern != null
				&& normalizedPattern.equals(NpcPresets.normalizeNamePattern(profile.getNamePattern())))
			{
				return profile;
			}
		}
		return null;
	}

	public void deleteNpcProfile(String profileId)
	{
		npcProfiles.removeIf(p -> p.getId().equals(profileId));
		savePresetsAndProfiles();
	}

	public boolean addNpcHeader(String header)
	{
		if (header == null || header.trim().isEmpty() || "No Header".equalsIgnoreCase(header.trim()))
		{
			return false;
		}

		String normalized = header.trim();
		for (String existing : npcHeaders)
		{
			if (existing.equalsIgnoreCase(normalized))
			{
				return false;
			}
		}

		npcHeaders.add(normalized);
		savePresetsAndProfiles();
		return true;
	}

	public void deleteNpcHeader(String header, boolean deleteEntries)
	{
		if (header == null || !npcHeaders.removeIf(existing -> existing.equalsIgnoreCase(header)))
		{
			return;
		}

		for (NpcPresets.CatalogEntry entry : NpcPresets.CATALOG)
		{
			NpcStyleProfile profile = findProfileForCatalog(entry);
			String effectiveHeader = profile != null ? getProfileHeader(profile) : getCatalogEntryHeader(entry);
			if (!sameHeader(effectiveHeader, header))
			{
				continue;
			}

			CatalogEntryState state = getOrCreateCatalogEntryState(entry);
			state.setHeader(deleteEntries ? header : null);
			state.setSuppressed(deleteEntries);
			if (profile != null)
			{
				if (deleteEntries)
				{
					npcProfiles.removeIf(candidate -> profileMatchesCatalog(candidate, entry));
				}
				else
				{
					for (NpcStyleProfile candidate : npcProfiles)
					{
						if (profileMatchesCatalog(candidate, entry))
						{
							candidate.setHeader(null);
						}
					}
				}
			}
		}

		if (deleteEntries)
		{
			npcProfiles.removeIf(profile ->
				findCatalogEntryForProfile(profile) == null && sameHeader(getProfileHeader(profile), header));
		}
		else
		{
			for (NpcStyleProfile profile : npcProfiles)
			{
				if (findCatalogEntryForProfile(profile) == null && sameHeader(getProfileHeader(profile), header))
				{
					profile.setHeader(null);
				}
			}
		}

		savePresetsAndProfiles();
	}

	public void setCatalogEntryHeader(NpcPresets.CatalogEntry entry, String header)
	{
		CatalogEntryState state = getOrCreateCatalogEntryState(entry);
		state.setHeader(header);
		state.setSuppressed(false);

		for (NpcStyleProfile profile : npcProfiles)
		{
			if (profileMatchesCatalog(profile, entry))
			{
				profile.setHeader(header);
			}
		}
		savePresetsAndProfiles();
	}

	public void setProfileHeader(String profileId, String header)
	{
		for (NpcStyleProfile profile : npcProfiles)
		{
			if (!profile.getId().equals(profileId))
			{
				continue;
			}

			for (NpcStyleProfile candidate : npcProfiles)
			{
				if (sameProfileIdentity(candidate, profile))
				{
					candidate.setHeader(header);
				}
			}
			NpcPresets.CatalogEntry entry = findCatalogEntryForProfile(profile);
			if (entry != null)
			{
				CatalogEntryState state = getOrCreateCatalogEntryState(entry);
				state.setHeader(header);
			}
			savePresetsAndProfiles();
			return;
		}
	}

	public String getProfileHeader(NpcStyleProfile profile)
	{
		if (profile.isHeaderAssigned())
		{
			return profile.getHeader();
		}

		NpcPresets.CatalogEntry entry = findCatalogEntryForProfile(profile);
		return entry != null ? getCatalogEntryHeader(entry) : null;
	}

	public String getCatalogEntryHeader(NpcPresets.CatalogEntry entry)
	{
		CatalogEntryState state = findCatalogEntryState(entry);
		return state != null ? state.getHeader() : entry.getCategory();
	}

	public boolean isCatalogEntrySuppressed(NpcPresets.CatalogEntry entry)
	{
		CatalogEntryState state = findCatalogEntryState(entry);
		return state != null && state.isSuppressed();
	}

	public String getProfileIdentityKey(NpcStyleProfile profile)
	{
		return profile.getNpcId() != null
			? "id:" + profile.getNpcId()
			: "name:" + NpcPresets.normalizeNamePattern(profile.getNamePattern());
	}

	private NpcPresets.CatalogEntry findCatalogEntryByIdentity(Integer npcId, String namePattern)
	{
		String normalizedPattern = NpcPresets.normalizeNamePattern(namePattern);
		for (NpcPresets.CatalogEntry entry : NpcPresets.CATALOG)
		{
			if (npcId != null && npcId.equals(entry.getNpcId()))
			{
				return entry;
			}
			if (npcId == null && entry.getNpcId() == null && normalizedPattern != null
				&& normalizedPattern.equals(NpcPresets.normalizeNamePattern(entry.getNamePattern())))
			{
				return entry;
			}
		}
		return null;
	}

	private NpcPresets.CatalogEntry findCatalogEntryForProfile(NpcStyleProfile profile)
	{
		return findCatalogEntryByIdentity(profile.getNpcId(), profile.getNamePattern());
	}

	private static boolean profileMatchesCatalog(NpcStyleProfile profile, NpcPresets.CatalogEntry entry)
	{
		return entry.getNpcId() != null
			? entry.getNpcId().equals(profile.getNpcId())
			: profile.getNpcId() == null
				&& NpcPresets.normalizeNamePattern(entry.getNamePattern()) != null
				&& NpcPresets.normalizeNamePattern(entry.getNamePattern())
					.equals(NpcPresets.normalizeNamePattern(profile.getNamePattern()));
	}

	private static boolean sameProfileIdentity(NpcStyleProfile left, NpcStyleProfile right)
	{
		if (left.getNpcId() != null || right.getNpcId() != null)
		{
			return left.getNpcId() != null && left.getNpcId().equals(right.getNpcId());
		}
		String leftPattern = NpcPresets.normalizeNamePattern(left.getNamePattern());
		return leftPattern != null && leftPattern.equals(NpcPresets.normalizeNamePattern(right.getNamePattern()));
	}

	private CatalogEntryState findCatalogEntryState(NpcPresets.CatalogEntry entry)
	{
		String key = NpcPresets.identityKey(entry);
		for (CatalogEntryState state : catalogEntryStates)
		{
			if (key.equals(state.getKey()))
			{
				return state;
			}
		}
		return null;
	}

	private CatalogEntryState getOrCreateCatalogEntryState(NpcPresets.CatalogEntry entry)
	{
		CatalogEntryState state = findCatalogEntryState(entry);
		if (state == null)
		{
			state = new CatalogEntryState(NpcPresets.identityKey(entry), getCatalogEntryHeader(entry), false);
			catalogEntryStates.add(state);
		}
		return state;
	}

	private static boolean sameHeader(String left, String right)
	{
		return left != null && right != null && left.equalsIgnoreCase(right);
	}

	public NpcStyleProfile findProfileForCatalog(NpcPresets.CatalogEntry entry)
	{
		for (NpcStyleProfile p : npcProfiles)
		{
			if (entry.getNpcId() != null && entry.getNpcId().equals(p.getNpcId()))
			{
				return p;
			}
			if (entry.getNpcId() == null && p.getNpcId() == null
				&& NpcPresets.normalizeNamePattern(entry.getNamePattern()) != null
				&& NpcPresets.normalizeNamePattern(entry.getNamePattern())
					.equals(NpcPresets.normalizeNamePattern(p.getNamePattern())))
			{
				return p;
			}
		}
		return null;
	}

	public NpcStyleProfile getOrCreateProfileForCatalog(NpcPresets.CatalogEntry entry)
	{
		NpcStyleProfile existing = findProfileForCatalog(entry);
		if (existing != null)
		{
			return existing;
		}
		return addProfileFromCatalog(entry);
	}

	public boolean isAutoTagCombatEnabled()
	{
		return config.autoTagCombat();
	}

	public void setAutoTagCombatEnabled(boolean enabled)
	{
		setConfigOption(KEY_AUTO_TAG_COMBAT, enabled);
	}

	public boolean isShowTrueTileGlobal()
	{
		return config.highlightTrueTile();
	}

	public void setShowTrueTileGlobal(boolean enabled)
	{
		setConfigOption(KEY_HIGHLIGHT_TRUE_TILE, enabled);
	}

	public boolean isShowLootTileGlobal()
	{
		return config.highlightLootTile();
	}

	public void setShowLootTileGlobal(boolean enabled)
	{
		setConfigOption(KEY_HIGHLIGHT_LOOT_TILE, enabled);
	}

	public LootTileShape getGlobalLootTileShape()
	{
		return config.lootTileShape();
	}

	public void setGlobalLootTileShape(LootTileShape shape)
	{
		setConfigOption(KEY_LOOT_TILE_SHAPE, shape);
	}

	public boolean isShowAggroRingGlobal()
	{
		return config.showAggroRing();
	}

	public void setShowAggroRingGlobal(boolean enabled)
	{
		setConfigOption(KEY_SHOW_AGGRO_RING, enabled);
	}

	public int getGlobalAggroRadius()
	{
		return config.aggroRadius();
	}

	public void setGlobalAggroRadius(int radius)
	{
		setConfigOption(KEY_AGGRO_RADIUS, radius);
	}

	public Color getGlobalAggroRingColor()
	{
		return config.aggroRingColor();
	}

	public void setGlobalAggroRingColor(Color color)
	{
		setConfigOption(KEY_AGGRO_RING_COLOR, color);
	}

	public HpDisplayMode getGlobalHpDisplayMode()
	{
		return config.hpDisplayMode();
	}

	public void setGlobalHpDisplayMode(HpDisplayMode mode)
	{
		setConfigOption(KEY_HP_DISPLAY_MODE, mode);
	}

	public HpTargetFilter getGlobalHpTargetFilter()
	{
		return config.hpTargetFilter();
	}

	public void setGlobalHpTargetFilter(HpTargetFilter filter)
	{
		setConfigOption(KEY_HP_TARGET_FILTER, filter);
	}

	public Color getGlobalHpTextColor()
	{
		return config.hpTextColor();
	}

	public void setGlobalHpTextColor(Color color)
	{
		setConfigOption(KEY_HP_TEXT_COLOR, color);
	}

	public void setGlobalTrueTileFillColor(Color color)
	{
		setConfigOption(KEY_TRUE_TILE_FILL_COLOR, color);
	}

	public void setGlobalTrueTileOutlineColor(Color color)
	{
		setConfigOption(KEY_TRUE_TILE_OUTLINE_COLOR, color);
	}

	public Color getGlobalLootFillColor()
	{
		return config.lootTileFillColor();
	}

	public void setGlobalLootFillColor(Color color)
	{
		setConfigOption(KEY_LOOT_TILE_FILL_COLOR, color);
	}

	public Color getGlobalLootOutlineColor()
	{
		return config.lootTileOutlineColor();
	}

	public void setGlobalLootOutlineColor(Color color)
	{
		setConfigOption(KEY_LOOT_TILE_OUTLINE_COLOR, color);
	}

	public Color getGlobalTrueOutlineColor()
	{
		return config.trueTileOutlineColor();
	}

	public Color getGlobalTrueFillColor()
	{
		return config.trueTileFillColor();
	}

	private void setConfigOption(String key, Object value)
	{
		configManager.setConfiguration(CONFIG_GROUP, key, value);
	}

	public void resolvePreviewTileSize(NpcStyleProfile profile, int fallbackSize, Consumer<Integer> callback)
	{
		clientThread.invokeLater(() -> {
			int tileSize = fallbackSize;
			for (NPC npc : client.getNpcs())
			{
				boolean matchesProfile = profile.getNpcId() != null
					? profile.getNpcId() == npc.getId()
					: profile.getNamePattern() != null
						&& npc.getName() != null
						&& WildcardMatcher.matches(profile.getNamePattern(), npc.getName());
				if (!matchesProfile)
				{
					continue;
				}

				NPCComposition composition = npc.getTransformedComposition();
				if (composition != null && composition.getSize() > 0)
				{
					tileSize = composition.getSize();
					break;
				}
			}

			int resolvedTileSize = tileSize;
			SwingUtilities.invokeLater(() -> callback.accept(resolvedTileSize));
		});
	}

	private NpcStyleProfile resolveProfileForNpc(NPC npc)
	{
		if (npc == null)
		{
			return null;
		}
		for (NpcStyleProfile profile : npcProfiles)
		{
			if (profile.isEnabled() && profile.getNpcId() != null && profile.getNpcId() == npc.getId())
			{
				return profile;
			}
		}
		for (NpcStyleProfile profile : npcProfiles)
		{
			if (profile.isEnabled() && profile.getNpcId() == null && profile.matches(npc))
			{
				return profile;
			}
		}
		return null;
	}

	private void openNpcInSidebar(NPC npc)
	{
		if (npc == null || npc.getName() == null)
		{
			return;
		}

		NpcStyleProfile existing = resolveProfileForNpc(npc);
		if (existing == null)
		{
			existing = NpcStyleProfile.forName(npc.getName());
			npcProfiles.add(0, existing);
			savePresetsAndProfiles();
		}

		final String targetId = existing.getId();
		SwingUtilities.invokeLater(() -> {
			if (navButton != null)
			{
				clientToolbar.openPanel(navButton);
			}
			if (panel != null)
			{
				panel.focusProfile(targetId);
			}
		});
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (CONFIG_GROUP.equals(event.getGroup()))
		{
			clientThread.invokeLater(this::rebuild);
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
		{
			clearAllMarkers();
		}
		else if (event.getGameState() == GameState.LOGGED_IN)
		{
			rebuild();
		}
	}

	@Subscribe
	public void onNpcSpawned(NpcSpawned event)
	{
		NPC npc = event.getNpc();
		if (shouldHighlight(npc))
		{
			ensureMarker(npc);
		}
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		NPC npc = event.getNpc();
		if (npc != null)
		{
			autoTaggedNpcs.remove(npc.getIndex());
		}
		removeMarker(npc);
	}

	@Subscribe
	public void onNpcChanged(NpcChanged event)
	{
		NPC npc = event.getNpc();
		if (npc != null)
		{
			autoTaggedNpcs.remove(npc.getIndex());
		}
		removeMarker(npc);
		if (shouldHighlight(npc))
		{
			ensureMarker(npc);
		}
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		if (!config.autoTagCombat())
		{
			return;
		}

		NPC npc = event.getMenuEntry().getNpc();
		if (npc == null || !isAttackableNpc(npc))
		{
			return;
		}

		String option = Text.removeTags(event.getMenuOption());
		if ("Attack".equalsIgnoreCase(option))
		{
			autoTaggedNpcs.add(npc.getIndex());
			ensureMarker(npc);
		}
	}

	@Subscribe
	public void onInteractingChanged(InteractingChanged event)
	{
		if (!config.autoTagCombat())
		{
			return;
		}

		Player local = client.getLocalPlayer();
		if (local == null)
		{
			return;
		}

		Actor source = event.getSource();
		Actor target = event.getTarget();

		if (source instanceof NPC && target == local)
		{
			NPC npc = (NPC) source;
			if (isAttackableNpc(npc))
			{
				autoTaggedNpcs.add(npc.getIndex());
				ensureMarker(npc);
			}
		}
		else if (source == local && target instanceof NPC)
		{
			NPC npc = (NPC) target;
			if (isAttackableNpc(npc))
			{
				autoTaggedNpcs.add(npc.getIndex());
				ensureMarker(npc);
			}
		}
	}

	@Subscribe
	public void onActorDeath(ActorDeath event)
	{
		Actor actor = event.getActor();
		if (actor instanceof NPC)
		{
			NPC npc = (NPC) actor;
			autoTaggedNpcs.remove(npc.getIndex());
			if (!shouldHighlight(npc))
			{
				removeMarker(npc);
			}
		}
	}

	private boolean isAttackableNpc(NPC npc)
	{
		if (npc == null || npcUtil.isDying(npc))
		{
			return false;
		}
		NPCComposition comp = npc.getTransformedComposition();
		if (comp == null || comp.getCombatLevel() <= 0 || comp.getActions() == null)
		{
			return false;
		}
		return Arrays.stream(comp.getActions())
			.anyMatch(action -> action != null && "Attack".equalsIgnoreCase(Text.removeTags(action)));
	}
	@Subscribe
	public void onClientTick(ClientTick event)
	{
		if (client.getGameState() != GameState.LOGGED_IN || activeMarkers.isEmpty())
		{
			hideAggroRingObjects();
			return;
		}

		int plane = client.getPlane();
		boolean showTrueTile = config.highlightTrueTile();
		boolean showLootTile = showTrueTile && config.highlightLootTile();
		LootTileShape lootShape = config.lootTileShape();
		boolean showAggroRing = config.showAggroRing();
		int globalAggroRadius = config.aggroRadius();
		Color globalAggroColor = config.aggroRingColor();
		int aggroWidth = config.aggroRingWidth();
		Color globalTrueFill = config.trueTileFillColor();
		Color globalTrueOutline = config.trueTileOutlineColor();
		Color lootFill = config.lootTileFillColor();
		Color lootOutline = config.lootTileOutlineColor();
		int outlineWidth = config.outlineWidth();
		int heightOffset = config.heightOffset();

		Map<Color, Set<WorldPoint>> aggroTilesByColor = (showAggroRing && aggroWidth > 0)
			? new LinkedHashMap<>()
			: Collections.emptyMap();

		for (Map.Entry<NPC, CachedMarker> entry : activeMarkers.entrySet())
		{
			NPC npc = entry.getKey();
			CachedMarker cached = entry.getValue();
			RuneLiteObject obj = cached.obj;

			if (npc == null || npcUtil.isDying(npc))
			{
				obj.setActive(false);
				cached.lastWorldPoint = null;
				continue;
			}

			WorldPoint wp = npc.getWorldLocation();
			if (wp == null)
			{
				obj.setActive(false);
				cached.lastWorldPoint = null;
				continue;
			}

			int size = getNpcSize(npc);
			boolean renderLootTile = showLootTile && size > 1;
			NpcStyleProfile profile = resolveProfileForNpc(npc);

			if (showAggroRing && wp.getPlane() == plane && aggroWidth > 0)
			{
				if (profile != null && !profile.getRings().isEmpty())
				{
					for (AttachedRing ring : profile.getRings())
					{
						RingPreset preset = findPresetById(ring.getPresetId());
						Color ringColor = preset != null ? preset.getColor() : ring.getCustomColor();
						int radius = ring.getRadiusOverride() != null
							? ring.getRadiusOverride()
							: (preset != null ? preset.getDefaultRadius() : globalAggroRadius);

						if (radius > 0 && ringColor != null && ringColor.getAlpha() > 0)
						{
							addChebyshevRingTiles(aggroTilesByColor, ringColor, wp, size, radius, plane);
						}
					}
				}
				else
				{
					int fallbackRadius = globalAggroRadius;
					if (npc.getName() != null)
					{
						Integer legacyCustom = npcRangeMap.get(npc.getName().toLowerCase());
						if (legacyCustom != null && legacyCustom > 0)
						{
							fallbackRadius = legacyCustom;
						}
					}

					if (fallbackRadius > 0 && globalAggroColor.getAlpha() > 0)
					{
						addChebyshevRingTiles(aggroTilesByColor, globalAggroColor, wp, size, fallbackRadius, plane);
					}
				}
			}

			if (!showTrueTile && !renderLootTile)
			{
				obj.setActive(false);
				cached.lastWorldPoint = null;
				continue;
			}

			Color effectiveTrueFill = (profile != null && profile.getTrueTileFillColor() != null)
				? profile.getTrueTileFillColor()
				: globalTrueFill;
			Color effectiveTrueOutline = (profile != null && profile.getTrueTileOutlineColor() != null)
				? profile.getTrueTileOutlineColor()
				: globalTrueOutline;
			Color effectiveLootFill = (profile != null && profile.getLootTileFillColor() != null)
				? profile.getLootTileFillColor()
				: lootFill;
			Color effectiveLootOutline = (profile != null && profile.getLootTileOutlineColor() != null)
				? profile.getLootTileOutlineColor()
				: lootOutline;

			int styleHash = Arrays.hashCode(new Object[]{
				effectiveTrueFill, effectiveTrueOutline, effectiveLootFill, effectiveLootOutline,
				lootShape, showTrueTile, renderLootTile, outlineWidth, heightOffset
			});

			if (wp.equals(cached.lastWorldPoint) && size == cached.lastSize && styleHash == cached.lastStyleHash && obj.isActive())
			{
				continue;
			}

			LocalPoint swLp = LocalPoint.fromWorld(client, wp);
			if (swLp == null)
			{
				obj.setActive(false);
				cached.lastWorldPoint = null;
				continue;
			}

			LocalPoint centerLp = swLp;
			if (size > 1)
			{
				int offset = ((size - 1) * Perspective.LOCAL_TILE_SIZE) / 2;
				centerLp = new LocalPoint(swLp.getX() + offset, swLp.getY() + offset);
			}

			Model terrainModel = buildCombinedTerrainModel(
				centerLp,
				plane,
				size,
				showTrueTile,
				renderLootTile,
				lootShape,
				effectiveTrueFill,
				effectiveTrueOutline,
				effectiveLootFill,
				effectiveLootOutline,
				outlineWidth,
				heightOffset
			);

			if (terrainModel == null)
			{
				obj.setActive(false);
				cached.lastWorldPoint = null;
				continue;
			}

			obj.setModel(terrainModel);
			obj.setLocation(centerLp, plane);
			obj.setZ(Perspective.getTileHeight(client, centerLp, plane));
			obj.setActive(true);

			cached.lastWorldPoint = wp;
			cached.lastSize = size;
			cached.lastStyleHash = styleHash;
		}

		updateMergedAggroRing(aggroTilesByColor, plane, aggroWidth, heightOffset);
	}

	private void addChebyshevRingTiles(
		Map<Color, Set<WorldPoint>> tilesByColor,
		Color color,
		WorldPoint wp,
		int size,
		int radius,
		int plane)
	{
		Set<WorldPoint> set = tilesByColor.computeIfAbsent(color, k -> new HashSet<>());
		int minX = wp.getX() - radius;
		int maxX = wp.getX() + size - 1 + radius;
		int minY = wp.getY() - radius;
		int maxY = wp.getY() + size - 1 + radius;

		for (int x = minX; x <= maxX; x++)
		{
			for (int y = minY; y <= maxY; y++)
			{
				set.add(new WorldPoint(x, y, plane));
			}
		}
	}

	@Subscribe
	public void onBeforeRender(BeforeRender event)
	{
		HpDisplayMode mode = config.hpDisplayMode();
		if (client.getGameState() != GameState.LOGGED_IN || mode == HpDisplayMode.OFF || activeMarkers.isEmpty())
		{
			for (CachedMarker cached : activeMarkers.values())
			{
				cached.hpObj.setActive(false);
				cached.lastHpKey = null;
			}
			return;
		}
		Player local = client.getLocalPlayer();
		Actor target = local != null ? local.getInteracting() : null;
		boolean targetOnly = config.hpTargetFilter() == GroundNpcHighlightConfig.HpTargetFilter.CURRENT_TARGET;
		int scale = config.hpTextScale();
		Color color = config.hpTextColor();
		boolean outline = config.hpDarkOutline();
		Map<WorldPoint, Integer> stackCounts = new HashMap<>();

		for (Map.Entry<NPC, CachedMarker> entry : activeMarkers.entrySet())
		{
			NPC npc = entry.getKey();
			CachedMarker cached = entry.getValue();
			if (npc == null || npc.isDead() || npcUtil.isDying(npc) || (targetOnly && npc != target))
			{
				cached.hpObj.setActive(false);
				cached.lastHpKey = null;
				continue;
			}
			String text = formatHpText(npc, mode);
			WorldPoint wp = npc.getWorldLocation();
			int stackIdx = wp != null ? stackCounts.getOrDefault(wp, 0) : 0;
			if (wp != null)
			{
				stackCounts.put(wp, stackIdx + 1);
			}

			Integer cameraPitch = positionHpObject(npc, cached.hpObj, stackIdx * (scale * 2 + 6));
			if (cameraPitch == null)
			{
				cached.hpObj.setActive(false);
				continue;
			}

			String modelKey = text + "|" + scale + "|" + color.getRGB() + "|" + outline + "|" + cameraPitch;
			if (!modelKey.equals(cached.lastHpKey))
			{
				Model m = hpTextBuilder.getOrBuildModel(client, text, scale, color, outline, cameraPitch);
				if (m == null)
				{
					cached.hpObj.setActive(false);
					continue;
				}
				cached.hpObj.setModel(m);
				cached.lastHpKey = modelKey;
			}
			cached.hpObj.setActive(true);
		}
	}

	private String formatHpText(NPC npc, HpDisplayMode mode)
	{
		int ratio = npc.getHealthRatio();
		int scale = npc.getHealthScale();
		Integer maxHp = npcManager.getHealth(npc.getId());

		if (ratio < 0)
		{
			if (mode == HpDisplayMode.PERCENTAGE)
			{
				return "100%";
			}
			return (maxHp != null && maxHp > 0) ? String.valueOf(maxHp) : "100%";
		}

		if (scale <= 0)
		{
			return mode == HpDisplayMode.PERCENTAGE || maxHp == null || maxHp <= 0
				? "100%"
				: String.valueOf(maxHp);
		}

		float pct = (float) ratio / (float) scale;
		if (mode == HpDisplayMode.PERCENTAGE)
		{
			return Math.round(pct * 100f) + "%";
		}

		if (maxHp == null || maxHp <= 0)
		{
			return Math.round(pct * 100f) + "%";
		}
		int cur = Math.max(ratio > 0 ? 1 : 0, Math.round(pct * maxHp));
		return String.valueOf(cur);
	}

		private Integer positionHpObject(NPC npc, RuneLiteObject hpObj, int stackLift)
	{
		LocalPoint swLp = npc.getLocalLocation();
		if (swLp == null)
		{
			return null;
		}

		int size = getNpcSize(npc);
		int cx = swLp.getX();
		int cy = swLp.getY();
		double cameraDx = client.getCameraX() - cx;
		double cameraDy = client.getCameraY() - cy;
		double cameraDistance = Math.hypot(cameraDx, cameraDy);
		double cameraDirX = cameraDistance == 0 ? 0 : cameraDx / cameraDistance;
		double cameraDirY = cameraDistance == 0 ? 0 : cameraDy / cameraDistance;
		double cameraRightX = -cameraDirY;
		double cameraRightY = cameraDirX;

		boolean inFront = config.hpPlacementMode() == GroundNpcHighlightConfig.HpPlacementMode.IN_FRONT;
		int forwardRadius = inFront ? (size * 64) + config.hpForwardPadding() : 0;
		int sidewaysOffset = config.hpSidewaysOffset();

		int tx = cx + (int) Math.round(cameraDirX * forwardRadius + cameraRightX * sidewaysOffset);
		int ty = cy + (int) Math.round(cameraDirY * forwardRadius + cameraRightY * sidewaysOffset);
		LocalPoint targetLp = new LocalPoint(tx, ty, client.getTopLevelWorldView());

		int plane = client.getTopLevelWorldView().getPlane();
		int groundH = Perspective.getTileHeight(client, targetLp.isInScene() ? targetLp : swLp, plane);
		int baseLift = inFront ? config.hpHeightOffset() : (npc.getLogicalHeight() + config.hpHeightOffset());
		int tz = groundH - baseLift - stackLift;

		hpObj.setLocation(targetLp, plane);
		hpObj.setZ(tz);
		double cameraAngle = Math.atan2(-(client.getCameraX() - tx), -(client.getCameraY() - ty));
		int orientation = (int) Math.round(cameraAngle * (1024.0 / Math.PI));
		hpObj.setOrientation(orientation & 2047);

		double readoutCameraDx = client.getCameraX() - tx;
		double readoutCameraDy = client.getCameraY() - ty;
		double readoutCameraDz = client.getCameraZ() - tz;
		double horizontalDistance = Math.hypot(readoutCameraDx, readoutCameraDy);
		double pitchAngle = Math.atan2(readoutCameraDz, horizontalDistance);
		return (int) Math.round(pitchAngle * (1024.0 / Math.PI)) & 2047;
	}
	private void updateMergedAggroRing(
		Map<Color, Set<WorldPoint>> aggroTilesByColor,
		int plane,
		int aggroWidth,
		int heightOffset)
	{
		if (aggroTilesByColor.isEmpty())
		{
			hideAggroRingObjects();
			lastAggroTilesByColor = Collections.emptyMap();
			return;
		}

		if (!aggroRingObjects.isEmpty()
			&& aggroRingObjects.get(0).isActive()
			&& aggroTilesByColor.equals(lastAggroTilesByColor)
			&& aggroWidth == lastAggroWidth
			&& lastAggroHeightOffset == heightOffset)
		{
			return;
		}

		int halfTile = Perspective.LOCAL_TILE_SIZE / 2;
		int yOffset = -heightOffset;
		int poolIndex = 0;

		for (Map.Entry<Color, Set<WorldPoint>> colorGroup : aggroTilesByColor.entrySet())
		{
			Color ringColor = colorGroup.getKey();
			Set<WorldPoint> aggroTiles = colorGroup.getValue();

			for (WorldPoint wp : aggroTiles)
			{
				boolean drawSouth = !aggroTiles.contains(wp.dy(-1));
				boolean drawEast = !aggroTiles.contains(wp.dx(1));
				boolean drawNorth = !aggroTiles.contains(wp.dy(1));
				boolean drawWest = !aggroTiles.contains(wp.dx(-1));

				if (!drawSouth && !drawEast && !drawNorth && !drawWest)
				{
					continue;
				}

				LocalPoint tileLp = LocalPoint.fromWorld(client, wp);
				if (tileLp == null || !tileLp.isInScene())
				{
					continue;
				}

				int tileH = Perspective.getTileHeight(client, tileLp, plane);

				int hC = yOffset;
				int hSW = getRelHeight(tileLp, -halfTile, -halfTile, plane, tileH, yOffset);
				int hSE = getRelHeight(tileLp, halfTile, -halfTile, plane, tileH, yOffset);
				int hNE = getRelHeight(tileLp, halfTile, halfTile, plane, tileH, yOffset);
				int hNW = getRelHeight(tileLp, -halfTile, halfTile, plane, tileH, yOffset);

				int bS = drawSouth ? aggroWidth : 0;
				int bE = drawEast ? aggroWidth : 0;
				int bN = drawNorth ? aggroWidth : 0;
				int bW = drawWest ? aggroWidth : 0;

				int x0 = -halfTile, x1 = halfTile;
				int z0 = -halfTile, z1 = halfTile;
				int ix0 = x0 + bW, ix1 = x1 - bE;
				int iz0 = z0 + bS, iz1 = z1 - bN;

				int ihSW = interpHeight(hC, hSW, bW, bS, halfTile);
				int ihSE = interpHeight(hC, hSE, bE, bS, halfTile);
				int ihNE = interpHeight(hC, hNE, bE, bN, halfTile);
				int ihNW = interpHeight(hC, hNW, bW, bN, halfTile);

				List<ModelData> parts = new ArrayList<>(4);
				if (bS > 0)
				{
					ModelData q = makeQuad(x0, hSW, z0, x1, hSE, z0, ix1, ihSE, iz0, ix0, ihSW, iz0, ringColor);
					if (q != null) parts.add(q);
				}
				if (bE > 0)
				{
					ModelData q = makeQuad(x1, hSE, z0, x1, hNE, z1, ix1, ihNE, iz1, ix1, ihSE, iz0, ringColor);
					if (q != null) parts.add(q);
				}
				if (bN > 0)
				{
					ModelData q = makeQuad(x1, hNE, z1, x0, hNW, z1, ix0, ihNW, iz1, ix1, ihNE, iz1, ringColor);
					if (q != null) parts.add(q);
				}
				if (bW > 0)
				{
					ModelData q = makeQuad(x0, hNW, z1, x0, hSW, z0, ix0, ihSW, iz0, ix0, ihNW, iz1, ringColor);
					if (q != null) parts.add(q);
				}

				if (parts.isEmpty())
				{
					continue;
				}

				ModelData merged = client.mergeModels(parts.toArray(new ModelData[0]));
				Model model = merged != null ? merged.light() : null;
				if (model == null)
				{
					continue;
				}

				RuneLiteObject obj;
				if (poolIndex < aggroRingObjects.size())
				{
					obj = aggroRingObjects.get(poolIndex);
				}
				else
				{
					obj = client.createRuneLiteObject();
					obj.setDrawFrontTilesFirst(true);
					aggroRingObjects.add(obj);
				}
				poolIndex++;

				obj.setModel(model);
				obj.setLocation(tileLp, plane);
				obj.setZ(tileH);
				obj.setActive(true);
			}
		}

		for (int i = poolIndex; i < aggroRingObjects.size(); i++)
		{
			aggroRingObjects.get(i).setActive(false);
		}

		Map<Color, Set<WorldPoint>> snapshot = new LinkedHashMap<>();
		for (Map.Entry<Color, Set<WorldPoint>> e : aggroTilesByColor.entrySet())
		{
			snapshot.put(e.getKey(), new HashSet<>(e.getValue()));
		}
		lastAggroTilesByColor = snapshot;
		lastAggroWidth = aggroWidth;
		lastAggroHeightOffset = heightOffset;
	}

	@Subscribe(priority = -1.0f)
	public void onMenuOpened(MenuOpened event)
	{
		MenuEntry[] menuEntries = event.getMenuEntries();
		if (menuEntries == null || menuEntries.length < 2)
		{
			return;
		}

		List<MenuEntry> entries = new ArrayList<>(Arrays.asList(menuEntries));
		List<MenuEntry> tagEntries = new ArrayList<>(entries);
		boolean changed = false;

		for (MenuEntry tagEntry : tagEntries)
		{
			if (tagEntry.getType() != MenuAction.RUNELITE
				|| !(TAG.equals(tagEntry.getOption()) || UNTAG.equals(tagEntry.getOption())))
			{
				continue;
			}

			MenuEntry tagAllEntry = null;
			for (MenuEntry candidate : entries)
			{
				if (candidate.getType() == MenuAction.RUNELITE
					&& (TAG_ALL.equals(candidate.getOption()) || UNTAG_ALL.equals(candidate.getOption()))
					&& candidate.getIdentifier() == tagEntry.getIdentifier()
					&& candidate.getWorldViewId() == tagEntry.getWorldViewId()
					&& Objects.equals(candidate.getTarget(), tagEntry.getTarget()))
				{
					tagAllEntry = candidate;
					break;
				}
			}

			int tagIndex = entries.indexOf(tagEntry);
			if (tagAllEntry == null)
			{
				if (tagIndex > 1)
				{
					entries.remove(tagEntry);
					entries.add(1, tagEntry);
					changed = true;
				}
				continue;
			}

			int tagAllIndex = entries.indexOf(tagAllEntry);
			if (tagAllIndex != 1 || tagIndex != 2)
			{
				entries.remove(tagEntry);
				entries.remove(tagAllEntry);
				entries.add(1, tagAllEntry);
				entries.add(2, tagEntry);
				changed = true;
			}
		}

		if (changed)
		{
			MenuEntry[] reorderedEntries = entries.toArray(new MenuEntry[0]);
			event.setMenuEntries(reorderedEntries);
			client.getMenu().setMenuEntries(reorderedEntries);
		}
	}

	@Subscribe
	public void onMenuEntryAdded(MenuEntryAdded event)
	{
		MenuEntry menuEntry = event.getMenuEntry();
		NPC npc = menuEntry.getNpc();

		if (npc == null || menuEntry.getType() != MenuAction.EXAMINE_NPC)
		{
			return;
		}

		String npcName = npc.getName();
		if (npcName == null)
		{
			return;
		}

		boolean shiftPressed = client.isKeyPressed(KeyCode.KC_SHIFT);
		if (!shiftPressed)
		{
			client.createMenuEntry(-1)
				.setOption(EDIT_MARKERS)
				.setTarget(event.getTarget())
				.setWorldViewId(menuEntry.getWorldViewId())
				.setIdentifier(event.getIdentifier())
				.setType(MenuAction.RUNELITE)
				.onClick(entry -> {
					WorldView wv = client.getWorldView(entry.getWorldViewId());
					if (wv != null)
					{
						openNpcInSidebar(wv.npcs().byIndex(entry.getIdentifier()));
					}
				});
		}

		if (!shiftPressed)
		{
			return;
		}

		boolean nameMatch = highlights.stream().anyMatch(npcName::equalsIgnoreCase);
		boolean idMatch = npcTags.contains(npc.getIndex());
		boolean wildcardMatch = highlights.stream()
			.filter(h -> !h.equalsIgnoreCase(npcName))
			.anyMatch(h -> WildcardMatcher.matches(h, npcName));

		int idx = -2;

		client.createMenuEntry(idx--)
			.setOption(idMatch ? UNTAG : TAG)
			.setTarget(event.getTarget())
			.setWorldViewId(menuEntry.getWorldViewId())
			.setIdentifier(event.getIdentifier())
			.setType(MenuAction.RUNELITE)
			.onClick(this::tag);

		if (!wildcardMatch)
		{
			client.createMenuEntry(idx--)
				.setOption(nameMatch ? UNTAG_ALL : TAG_ALL)
				.setTarget(event.getTarget())
				.setWorldViewId(menuEntry.getWorldViewId())
				.setIdentifier(event.getIdentifier())
				.setType(MenuAction.RUNELITE)
				.onClick(this::tag);
		}

	}

	private void tag(MenuEntry entry)
	{
		WorldView wv = client.getWorldView(entry.getWorldViewId());
		if (wv == null)
		{
			return;
		}

		int id = entry.getIdentifier();
		NPC npc = wv.npcs().byIndex(id);
		if (npc == null || npc.getName() == null)
		{
			return;
		}

		if (entry.getOption().equals(TAG) || entry.getOption().equals(UNTAG))
		{
			if (npcTags.contains(id))
			{
				npcTags.remove(id);
				if (!shouldHighlight(npc))
				{
					removeMarker(npc);
				}
			}
			else
			{
				npcTags.add(id);
				ensureMarker(npc);
			}
		}
		else
		{
			String name = npc.getName();
			List<String> updated = new ArrayList<>(highlights);
			if (!updated.removeIf(name::equalsIgnoreCase))
			{
				updated.add(name);
			}
			configManager.setConfiguration(CONFIG_GROUP, KEY_HIGHLIGHTS, Text.toCSV(updated));
			rebuild();
		}
	}

	private void rebuild()
	{
		String csv = configManager.getConfiguration(CONFIG_GROUP, KEY_HIGHLIGHTS);
		highlights = (csv == null || csv.isEmpty()) ? Collections.emptyList() : Text.fromCSV(csv);
		npcRangeMap.clear();
		String rangesCsv = configManager.getConfiguration(CONFIG_GROUP, KEY_NPC_RANGES);
		if (rangesCsv != null && !rangesCsv.isEmpty())
		{
			for (String entry : Text.fromCSV(rangesCsv))
			{
				int sep = entry.lastIndexOf(':');
				if (sep > 0)
				{
					try
					{
						String nameKey = entry.substring(0, sep).toLowerCase();
						int rangeVal = Integer.parseInt(entry.substring(sep + 1));
						if (rangeVal > 0)
						{
							npcRangeMap.put(nameKey, rangeVal);
						}
					}
					catch (NumberFormatException ignored)
					{
					}
				}
			}
		}

		clearAllMarkers();

		if (client.getGameState() != GameState.LOGGED_IN && client.getGameState() != GameState.LOADING)
		{
			return;
		}

		rebuildWorldView(client.getTopLevelWorldView());
	}
	private void rebuildWorldView(WorldView wv)
	{
		for (NPC npc : wv.npcs())
		{
			if (shouldHighlight(npc))
			{
				ensureMarker(npc);
			}
		}
		for (WorldView sub : wv.worldViews())
		{
			rebuildWorldView(sub);
		}
	}

	private boolean shouldHighlight(NPC npc)
	{
		if (npc == null || npc.getName() == null)
		{
			return false;
		}
		boolean profileMatch = resolveProfileForNpc(npc) != null;
		boolean autoMatch = config.autoTagCombat() && autoTaggedNpcs.contains(npc.getIndex());
		return profileMatch || autoMatch || npcTags.contains(npc.getIndex()) || highlightMatchesNPCName(npc.getName());
	}

	private boolean highlightMatchesNPCName(String npcName)
	{
		for (String highlight : highlights)
		{
			if (WildcardMatcher.matches(highlight, npcName))
			{
				return true;
			}
		}
		return false;
	}

	private void ensureMarker(NPC npc)
	{
		activeMarkers.computeIfAbsent(npc, k -> {
			RuneLiteObject groundObj = client.createRuneLiteObject();
			groundObj.setDrawFrontTilesFirst(true);
			RuneLiteObject healthObj = client.createRuneLiteObject();
			return new CachedMarker(groundObj, healthObj);
		});
	}

	private void removeMarker(NPC npc)
	{
		CachedMarker entry = activeMarkers.remove(npc);
		if (entry != null)
		{
			entry.obj.setActive(false);
			entry.hpObj.setActive(false);
		}
	}

	private void clearAllMarkers()
	{
		for (CachedMarker cached : activeMarkers.values())
		{
			cached.obj.setActive(false);
			cached.hpObj.setActive(false);
		}
		activeMarkers.clear();
		hpTextBuilder.clearCache();

		for (RuneLiteObject obj : aggroRingObjects)
		{
			obj.setActive(false);
		}
		aggroRingObjects.clear();
		autoTaggedNpcs.clear();
		lastAggroTilesByColor = Collections.emptyMap();
	}

	private void hideAggroRingObjects()
	{
		for (RuneLiteObject obj : aggroRingObjects)
		{
			obj.setActive(false);
		}
	}

	private Model buildCombinedTerrainModel(
		LocalPoint centerLp,
		int plane,
		int tileSpan,
		boolean showTrueTile,
		boolean showLootTile,
		LootTileShape lootShape,
		Color trueFill,
		Color trueOutline,
		Color lootFill,
		Color lootOutline,
		int borderWidth,
		int heightOffset)
	{
		int baseCenterH = Perspective.getTileHeight(client, centerLp, plane);
		int tileSize = Perspective.LOCAL_TILE_SIZE;
		int halfSpan = (tileSize * tileSpan) / 2;
		int halfTile = tileSize / 2;
		int yOffset = -heightOffset;

		boolean replaceSwWithLoot = TileHighlightPolicy.shouldRenderLootTile(showTrueTile, showLootTile, tileSpan);

		List<ModelData> parts = new ArrayList<>();

		for (int tx = 0; tx < tileSpan; tx++)
		{
			for (int ty = 0; ty < tileSpan; ty++)
			{
				boolean isSwCorner = (tx == 0 && ty == 0);
				boolean renderAsLoot = replaceSwWithLoot && isSwCorner;
				boolean renderAsTrue = showTrueTile && !renderAsLoot;

				if (!renderAsLoot && !renderAsTrue)
				{
					continue;
				}

				int cx = -halfSpan + halfTile + tx * tileSize;
				int cz = -halfSpan + halfTile + ty * tileSize;
				LocalPoint subCenter = new LocalPoint(centerLp.getX() + cx, centerLp.getY() + cz);
				if (!subCenter.isInScene())
				{
					continue;
				}

				int hC = (Perspective.getTileHeight(client, subCenter, plane) - baseCenterH) + yOffset;
				int hSW = getRelHeight(subCenter, -halfTile, -halfTile, plane, baseCenterH, yOffset);
				int hSE = getRelHeight(subCenter, halfTile, -halfTile, plane, baseCenterH, yOffset);
				int hNE = getRelHeight(subCenter, halfTile, halfTile, plane, baseCenterH, yOffset);
				int hNW = getRelHeight(subCenter, -halfTile, halfTile, plane, baseCenterH, yOffset);

				if (renderAsLoot && lootShape == LootTileShape.DIAGONAL_CORNER)
				{
					int x0 = cx - halfTile, x1 = cx + halfTile;
					int z0 = cz - halfTile, z1 = cz + halfTile;
					if (showTrueTile && trueFill.getAlpha() > 0)
					{
						parts.add(makeQuad(
							x1, hSE, z0,
							x1, hNE, z1,
							x0, hNW, z1,
							x1, hSE, z0,
							trueFill
						));
					}
					if (lootFill.getAlpha() > 0)
					{
						parts.add(makeQuad(x0, hSW, z0, x1, hSE, z0, x0, hNW, z1, x0, hSW, z0, lootFill));
					}
					if (lootOutline.getAlpha() > 0 && borderWidth > 0)
					{
						int ix0 = x0 + borderWidth;
						int iz0 = z0 + borderWidth;
						int ihSW = interpHeight(hC, hSW, borderWidth, borderWidth, halfTile);
						int ihSE = interpHeight(hC, hSE, 0, borderWidth, halfTile);
						int ihNW = interpHeight(hC, hNW, borderWidth, 0, halfTile);
						parts.add(makeQuad(x0, hSW, z0, x1, hSE, z0, x1, ihSE, iz0, ix0, ihSW, iz0, lootOutline));
						parts.add(makeQuad(x0, hNW, z1, x0, hSW, z0, ix0, ihSW, iz0, ix0, hNW, z1, lootOutline));
						parts.add(makeQuad(x1, hSE, z0, x0, hNW, z1, ix0, hNW, z1, x1, ihSE, iz0, lootOutline));
					}
					if (showTrueTile && tileSpan == 1 && trueOutline.getAlpha() > 0 && borderWidth > 0)
					{
						int ix0 = x0 + borderWidth;
						int ix1 = x1 - borderWidth;
						int iz0 = z0 + borderWidth;
						int iz1 = z1 - borderWidth;
						int ihSE = interpHeight(hC, hSE, borderWidth, 0, halfTile);
						int ihNE = interpHeight(hC, hNE, borderWidth, borderWidth, halfTile);
						int ihNW = interpHeight(hC, hNW, 0, borderWidth, halfTile);
						parts.add(makeQuad(x1, hSE, z0, x1, hNE, z1, ix1, ihNE, iz1, ix1, ihSE, iz0, trueOutline));
						parts.add(makeQuad(x1, hNE, z1, x0, hNW, z1, ix0, ihNW, iz1, ix1, ihNE, iz1, trueOutline));
					}
					continue;
				}

				Color fillColor = renderAsLoot ? lootFill : trueFill;
				Color outlineColor = renderAsLoot ? lootOutline : trueOutline;

				int bS, bE, bN, bW;
				if (renderAsLoot)
				{
					bS = borderWidth;
					bE = borderWidth;
					bN = borderWidth;
					bW = borderWidth;
				}
				else
				{
					bS = (ty == 0) ? borderWidth : 0;
					bE = (tx == tileSpan - 1) ? borderWidth : 0;
					bN = (ty == tileSpan - 1) ? borderWidth : 0;
					bW = (tx == 0) ? borderWidth : 0;
				}

				int x0 = cx - halfTile, x1 = cx + halfTile;
				int z0 = cz - halfTile, z1 = cz + halfTile;
				int ix0 = x0 + bW, ix1 = x1 - bE;
				int iz0 = z0 + bS, iz1 = z1 - bN;

				int ihSW = interpHeight(hC, hSW, bW, bS, halfTile);
				int ihSE = interpHeight(hC, hSE, bE, bS, halfTile);
				int ihNE = interpHeight(hC, hNE, bE, bN, halfTile);
				int ihNW = interpHeight(hC, hNW, bW, bN, halfTile);

				if (fillColor.getAlpha() > 0)
				{
					parts.add(makeQuad(cx, hC, cz, ix0, ihSW, iz0, ix1, ihSE, iz0, ix1, ihNE, iz1, fillColor));
					parts.add(makeQuad(cx, hC, cz, ix1, ihNE, iz1, ix0, ihNW, iz1, ix0, ihSW, iz0, fillColor));
				}

				if (outlineColor.getAlpha() > 0 && borderWidth > 0)
				{
					if (bS > 0) parts.add(makeQuad(x0, hSW, z0, x1, hSE, z0, ix1, ihSE, iz0, ix0, ihSW, iz0, outlineColor));
					if (bE > 0) parts.add(makeQuad(x1, hSE, z0, x1, hNE, z1, ix1, ihNE, iz1, ix1, ihSE, iz0, outlineColor));
					if (bN > 0) parts.add(makeQuad(x1, hNE, z1, x0, hNW, z1, ix0, ihNW, iz1, ix1, ihNE, iz1, outlineColor));
					if (bW > 0) parts.add(makeQuad(x0, hNW, z1, x0, hSW, z0, ix0, ihSW, iz0, ix0, ihNW, iz1, outlineColor));
				}
			}
		}

		if (parts.isEmpty())
		{
			return null;
		}

		ModelData merged = client.mergeModels(parts.toArray(new ModelData[0]));
		return merged != null ? merged.light() : null;
	}

	private int getRelHeight(LocalPoint subCenter, int dx, int dz, int plane, int baseCenterH, int yOffset)
	{
		LocalPoint corner = new LocalPoint(subCenter.getX() + dx, subCenter.getY() + dz);
		if (!corner.isInScene())
		{
			return yOffset;
		}
		return (Perspective.getTileHeight(client, corner, plane) - baseCenterH) + yOffset;
	}

	private static int interpHeight(int hCenter, int hCorner, int bx, int bz, int halfTile)
	{
		float t = 1.0f - (Math.max(bx, bz) / (float) halfTile);
		return Math.round(hCenter + (hCorner - hCenter) * t);
	}

	private ModelData makeQuad(int x0, int y0, int z0, int x1, int y1, int z1, int x2, int y2, int z2, int x3, int y3, int z3, Color color)
	{
		ModelData base = client.loadModelData(3167);
		if (base == null)
		{
			return null;
		}
		ModelData md = base.cloneVertices().cloneColors().cloneTransparencies(true);
		float[] vx = md.getVerticesX();
		float[] vy = md.getVerticesY();
		float[] vz = md.getVerticesZ();

		for (int i = 0; i < md.getVerticesCount(); i++)
		{
			boolean right = vx[i] >= 0;
			boolean top = vz[i] >= 0;
			if (!right && !top) { vx[i] = x0; vy[i] = y0; vz[i] = z0; }
			else if (right && !top) { vx[i] = x1; vy[i] = y1; vz[i] = z1; }
			else if (right && top) { vx[i] = x2; vy[i] = y2; vz[i] = z2; }
			else { vx[i] = x3; vy[i] = y3; vz[i] = z3; }
		}

		short hsl = rgbToJagexHsl(color);
		short[] colors = md.getFaceColors();
		for (int i = 0; i < colors.length; i++)
		{
			colors[i] = hsl;
		}

		int invAlpha = 255 - color.getAlpha();
		byte alpha = (byte) Math.min(254, Math.max(0, invAlpha));

		byte[] trans = md.getFaceTransparencies();
		if (trans != null)
		{
			for (int i = 0; i < trans.length; i++)
			{
				trans[i] = alpha;
			}
		}
		return md;
	}

	private static short rgbToJagexHsl(Color color)
	{
		float[] hsb = Color.RGBtoHSB(color.getRed(), color.getGreen(), color.getBlue(), null);
		int hue = (int) (hsb[0] * 63.0f) & 0x3F;
		int sat = (int) (hsb[1] * 7.0f) & 0x07;
		int lum = (int) (hsb[2] * 127.0f) & 0x7F;
		return (short) ((hue << 10) | (sat << 7) | lum);
	}

	private int getNpcSize(NPC npc)
	{
		NPCComposition comp = npc.getTransformedComposition();
		if (comp != null && comp.getSize() > 0)
		{
			return comp.getSize();
		}

		NpcStyleProfile profile = resolveProfileForNpc(npc);
		if (profile != null && profile.getTileSize() != null && profile.getTileSize() > 0)
		{
			return profile.getTileSize();
		}
		Integer catalogSize = profile != null ? findCatalogTileSize(profile) : null;
		if (catalogSize != null)
		{
			return catalogSize;
		}
		Integer bundledSize = monsterIndex.getTileSizeForId(npc.getId());
		if (bundledSize != null)
		{
			return bundledSize;
		}
		return 1;
	}
}
