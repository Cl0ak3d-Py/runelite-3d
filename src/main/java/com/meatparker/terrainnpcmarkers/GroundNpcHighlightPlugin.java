package com.meatparker.terrainnpcmarkers;

import com.google.inject.Provides;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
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
import net.runelite.api.RuneLiteObject;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.NpcUtil;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.util.Text;
import net.runelite.client.util.WildcardMatcher;
import net.runelite.api.Player;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import java.util.Arrays;
import net.runelite.api.Actor;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.InteractingChanged;
import net.runelite.api.events.MenuOptionClicked;

@PluginDescriptor(
	name = "Terrain NPC Markers",
	description = "Renders True Tile, Drop / Loot Tile, and 3D Aggro Range rings on the terrain underneath NPCs",
	tags = {"highlight", "npcs", "true tile", "loot tile", "aggro", "range", "radius", "ground", "terrain", "markers", "3d"}
)
@Slf4j
public class GroundNpcHighlightPlugin extends Plugin
{
	private static final String CONFIG_GROUP = "groundnpchighlight";
	private static final String KEY_HIGHLIGHTS = "npcToHighlight";

	private static final String TAG = "Tag";
	private static final String UNTAG = "Un-tag";
	private static final String TAG_ALL = "Tag-All";
	private static final String UNTAG_ALL = "Un-tag-All";
	private static final String KEY_NPC_RANGES = "npcRanges";


	private static class CachedMarker
	{
		final RuneLiteObject obj;
		WorldPoint lastWorldPoint;
		int lastSize = -1;

		CachedMarker(RuneLiteObject obj)
		{
			this.obj = obj;
		}
	}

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
	private ChatboxPanelManager chatboxPanelManager; 

	private static final String SET_RANGE = "Set Range";
	private final Set<Integer> npcTags = new HashSet<>();
	private final Set<Integer> autoTaggedNpcs = new HashSet<>();
	private final Map<NPC, CachedMarker> activeMarkers = new HashMap<>();
	private List<String> highlights = new ArrayList<>();
	private final Map<String, Integer> npcRangeMap = new HashMap<>();
	private final List<RuneLiteObject> aggroRingObjects = new ArrayList<>();
	private Set<WorldPoint> lastAggroTiles = Collections.emptySet();
	private int lastAggroRadius = -1;
	private int lastAggroWidth = -1;
	private Color lastAggroColor = null;
	private int lastAggroHeightOffset = -1;

	@Provides
	GroundNpcHighlightConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(GroundNpcHighlightConfig.class);
	}

	@Override
	protected void startUp()
	{
		clientThread.invokeLater(this::rebuild);
	}

	@Override
	protected void shutDown()
	{
		clientThread.invokeLater(() -> {
			clearAllMarkers();
			npcTags.clear();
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
			if (!npcTags.contains(npc.getIndex()) && !highlightMatchesNPCName(npc.getName()))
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
		boolean showLootTile = config.highlightLootTile();
		boolean showAggroRing = config.showAggroRing();
		int aggroRadius = showAggroRing ? config.aggroRadius() : 0;
		Color aggroColor = config.aggroRingColor();
		int aggroWidth = config.aggroRingWidth();
		Color trueFill = config.trueTileFillColor();
		Color trueOutline = config.trueTileOutlineColor();
		Color lootFill = config.lootTileFillColor();
		Color lootOutline = config.lootTileOutlineColor();
		int outlineWidth = config.outlineWidth();
		int heightOffset = config.heightOffset();

		Set<WorldPoint> currentAggroTiles = (aggroRadius > 0 && aggroColor.getAlpha() > 0 && aggroWidth > 0)
			? new HashSet<>()
			: Collections.emptySet();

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

			int npcRadius = 0;
			if (showAggroRing && npc.getName() != null)
			{
				Integer custom = npcRangeMap.get(npc.getName().toLowerCase());
				npcRadius = (custom != null && custom > 0) ? custom : config.aggroRadius();
			}

			if (npcRadius > 0 && wp.getPlane() == plane && aggroColor.getAlpha() > 0 && aggroWidth > 0)
			{
				int minX = wp.getX() - npcRadius;
				int maxX = wp.getX() + size - 1 + npcRadius;
				int minY = wp.getY() - npcRadius;
				int maxY = wp.getY() + size - 1 + npcRadius;

				for (int x = minX; x <= maxX; x++)
				{
					for (int y = minY; y <= maxY; y++)
					{
						currentAggroTiles.add(new WorldPoint(x, y, plane));
					}
				}
			}

			if (!showTrueTile && !showLootTile)
			{
				obj.setActive(false);
				cached.lastWorldPoint = null;
				continue;
			}

			if (wp.equals(cached.lastWorldPoint) && size == cached.lastSize && obj.isActive())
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
				showLootTile,
				trueFill,
				trueOutline,
				lootFill,
				lootOutline,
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
		}

		updateMergedAggroRing(currentAggroTiles, plane, aggroRadius, aggroColor, aggroWidth, heightOffset);
	}

	private void updateMergedAggroRing(
		Set<WorldPoint> aggroTiles,
		int plane,
		int aggroRadius,
		Color aggroColor,
		int aggroWidth,
		int heightOffset)
	{
		if (aggroTiles.isEmpty())
		{
			hideAggroRingObjects();
			lastAggroTiles = Collections.emptySet();
			return;
		}

		if (!aggroRingObjects.isEmpty()
			&& aggroRingObjects.get(0).isActive()
			&& aggroTiles.equals(lastAggroTiles)
			&& aggroRadius == lastAggroRadius
			&& aggroWidth == lastAggroWidth
			&& lastAggroHeightOffset == heightOffset
			&& aggroColor.equals(lastAggroColor))
		{
			return;
		}

		int halfTile = Perspective.LOCAL_TILE_SIZE / 2;
		int yOffset = -heightOffset;
		int poolIndex = 0;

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
				ModelData q = makeQuad(x0, hSW, z0, x1, hSE, z0, ix1, ihSE, iz0, ix0, ihSW, iz0, aggroColor);
				if (q != null) parts.add(q);
			}
			if (bE > 0)
			{
				ModelData q = makeQuad(x1, hSE, z0, x1, hNE, z1, ix1, ihNE, iz1, ix1, ihSE, iz0, aggroColor);
				if (q != null) parts.add(q);
			}
			if (bN > 0)
			{
				ModelData q = makeQuad(x1, hNE, z1, x0, hNW, z1, ix0, ihNW, iz1, ix1, ihNE, iz1, aggroColor);
				if (q != null) parts.add(q);
			}
			if (bW > 0)
			{
				ModelData q = makeQuad(x0, hNW, z1, x0, hSW, z0, ix0, ihSW, iz0, ix0, ihNW, iz1, aggroColor);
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

		for (int i = poolIndex; i < aggroRingObjects.size(); i++)
		{
			aggroRingObjects.get(i).setActive(false);
		}

		lastAggroTiles = aggroTiles;
		lastAggroRadius = aggroRadius;
		lastAggroWidth = aggroWidth;
		lastAggroColor = aggroColor;
		lastAggroHeightOffset = heightOffset;
	}

	@Subscribe
	public void onMenuEntryAdded(MenuEntryAdded event)
	{
		MenuEntry menuEntry = event.getMenuEntry();
		NPC npc = menuEntry.getNpc();

		if (npc == null || menuEntry.getType() != MenuAction.EXAMINE_NPC || !client.isKeyPressed(KeyCode.KC_SHIFT))
		{
			return;
		}

		String npcName = npc.getName();
		if (npcName == null)
		{
			return;
		}

		boolean nameMatch = highlights.stream().anyMatch(npcName::equalsIgnoreCase);
		boolean idMatch = npcTags.contains(npc.getIndex());
		boolean wildcardMatch = highlights.stream()
			.filter(h -> !h.equalsIgnoreCase(npcName))
			.anyMatch(h -> WildcardMatcher.matches(h, npcName));

		int idx = -1;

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
		client.createMenuEntry(idx--)
			.setOption(SET_RANGE)
			.setTarget(event.getTarget())
			.setWorldViewId(menuEntry.getWorldViewId())
			.setIdentifier(event.getIdentifier())
			.setType(MenuAction.RUNELITE)
			.onClick(this::promptSetRange);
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
				if (!highlightMatchesNPCName(npc.getName()))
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

		private void saveNpcRanges()
	{
		List<String> entries = new ArrayList<>();
		for (Map.Entry<String, Integer> e : npcRangeMap.entrySet())
		{
			entries.add(e.getKey() + ":" + e.getValue());
		}
		configManager.setConfiguration(CONFIG_GROUP, KEY_NPC_RANGES, Text.toCSV(entries));
	}

		private void promptSetRange(MenuEntry entry)
	{
		WorldView wv = client.getWorldView(entry.getWorldViewId());
		if (wv == null)
		{
			return;
		}

		NPC npc = wv.npcs().byIndex(entry.getIdentifier());
		if (npc == null || npc.getName() == null)
		{
			return;
		}

		String npcName = npc.getName();
		int defaultVal = npcRangeMap.getOrDefault(npcName.toLowerCase(), config.aggroRadius());

		Player local = client.getLocalPlayer();
		if (local != null && npc.getWorldArea() != null && local.getWorldArea() != null)
		{
			int currentDist = npc.getWorldArea().distanceTo(local.getWorldArea());
			if (currentDist >= 1 && currentDist <= 15)
			{
				defaultVal = currentDist;
			}
		}


		    chatboxPanelManager.openTextInput("Set range for " + npcName + " (0 to reset):")
			.value(String.valueOf(defaultVal))
			.onDone((String input) -> {
				clientThread.invokeLater(() -> {
					try
					{
						int parsed = Integer.parseInt(input.trim());
						String key = npcName.toLowerCase();
						if (parsed <= 0)
						{
							npcRangeMap.remove(key);
						}
						else
						{
							npcRangeMap.put(key, Math.min(15, parsed));
						}
						saveNpcRanges();
						lastAggroTiles = Collections.emptySet();
					}
					catch (NumberFormatException ignored)
					{
					}
				});
			})
			.build();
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
		boolean autoMatch = config.autoTagCombat() && autoTaggedNpcs.contains(npc.getIndex());
		return autoMatch || npcTags.contains(npc.getIndex()) || highlightMatchesNPCName(npc.getName());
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
			RuneLiteObject obj = client.createRuneLiteObject();
			obj.setDrawFrontTilesFirst(true);
			return new CachedMarker(obj);
		});
	}

	private void removeMarker(NPC npc)
	{
		CachedMarker cached = activeMarkers.remove(npc);
		if (cached != null)
		{
			cached.obj.setActive(false);
		}
	}

	private void clearAllMarkers()
	{
		for (CachedMarker cached : activeMarkers.values())
		{
			cached.obj.setActive(false);
		}
		activeMarkers.clear();

		for (RuneLiteObject obj : aggroRingObjects)
		{
			obj.setActive(false);
		}
		aggroRingObjects.clear();
		autoTaggedNpcs.clear();
		lastAggroTiles = Collections.emptySet();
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

		boolean replaceSwWithLoot = showLootTile && (tileSpan > 1 || !showTrueTile);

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
		return comp != null ? Math.max(1, comp.getSize()) : 1;
	}
}
