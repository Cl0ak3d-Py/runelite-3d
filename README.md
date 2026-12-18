# Terrain NPC Markers

A RuneLite plugin that renders **True Tile** and **Drop / Loot Tile** highlights directly on the 3D terrain mesh underneath tagged NPCs.

## Features

- **True 3D Ground Conforming:** Highlights follow slopes, hills, and uneven terrain seamlessly using dynamic 3D ground models rather than flat 2D screen overlays.
- **NPC True Tile:** Displays the exact server-side footprint occupied by an NPC (1x1, 2x2, 3x3, etc.).
- **Drop / Loot Tile (South-West Corner):** Highlights the South-West tile where loot spawns upon an NPC's death.
- **Zero Color Overlap:** For NPCs larger than 1x1, the Drop / Loot Tile cleanly replaces the South-West corner with a single-width seam so transparent fills never overlap or muddy colors.
- **Independent Customization:** Separate fill color, outline color, and opacity controls for both True Tiles and Drop / Loot Tiles, plus adjustable border width and ground height offset.

## Usage

1. Hold **Shift** and **Right-Click** any NPC in-game.
2. Select **Tag** (for that specific NPC instance) or **Tag-All** (for all NPCs sharing that name).
3. Open the **Terrain NPC Markers** configuration panel in RuneLite to toggle **True Tile** and **Drop / Loot Tile** visibility or customize colors.

## License

Licensed under the [BSD 2-Clause License](LICENSE).
