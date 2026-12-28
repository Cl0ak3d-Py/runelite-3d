package com.meatparker.terrainnpcmarkers;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TileHighlightPolicyTest
{
	@Test
	public void rendersLootOnlyForEnabledTrueTileAndMultiTileFootprint()
	{
		assertTrue(TileHighlightPolicy.shouldRenderLootTile(true, true, 2));
		assertTrue(TileHighlightPolicy.shouldRenderLootTile(true, true, 5));
	}

	@Test
	public void hidesLootWhenEitherLayerIsDisabled()
	{
		assertFalse(TileHighlightPolicy.shouldRenderLootTile(false, true, 2));
		assertFalse(TileHighlightPolicy.shouldRenderLootTile(true, false, 2));
	}

	@Test
	public void hidesLootForSingleTileOrInvalidFootprint()
	{
		assertFalse(TileHighlightPolicy.shouldRenderLootTile(true, true, 1));
		assertFalse(TileHighlightPolicy.shouldRenderLootTile(true, true, 0));
	}
}
