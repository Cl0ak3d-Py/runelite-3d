package com.meatparker.terrainnpcmarkers;

final class TileHighlightPolicy
{
	private TileHighlightPolicy()
	{
	}

	static boolean shouldRenderLootTile(boolean showTrueTile, boolean showLootTile, int tileSpan)
	{
		return showTrueTile && showLootTile && tileSpan > 1;
	}
}
