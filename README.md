# Terrain NPC Markers

A RuneLite plugin that renders **True Tile**, **Drop / Loot Tile**, and **3D Aggro / Attack Range Rings** directly on the 3D terrain mesh underneath tagged NPCs.

## Features

- **True 3D Ground Conforming:** Highlights follow slopes, hills, and uneven terrain seamlessly using dynamic 3D ground models rather than flat 2D screen overlays.
- **NPC True Tile:** Displays the exact server-side footprint occupied by an NPC (1x1, 2x2, 3x3, etc.).
- **Drop / Loot Tile (South-West Corner):** Highlights the South-West tile where loot spawns upon an NPC's death.
- **Merged 3D Aggro & Attack Range Rings:** Displays customizable square (Chebyshev) range borders around highlighted NPCs, automatically fusing overlapping zones into a single outer perimeter with zero interior lines.
- **Per-NPC Custom Ranges (`Set Range`):** Hold **Shift** and **Right-Click** any NPC to assign a custom tile radius (pre-filled with your current tile distance), or enter `0` to reset back to the global slider.
- **Non-Persistent Auto-Tag Combat:** Optional top-level toggle that temporarily highlights attackable monsters when you click **Attack** or when they aggro onto you—automatically clearing on death or despawn so respawns start clean.
- **Zero Color Overlap:** For NPCs larger than 1x1, the Drop / Loot Tile cleanly replaces the South-West corner with a single-width seam so transparent fills never overlap or muddy colors.
- **Independent Customization:** Separate color, opacity, border width, and ground height offset controls for True Tiles, Drop / Loot Tiles, and Aggro Rings.

## Usage

1. Hold **Shift** and **Right-Click** any NPC in-game.
2. Select **Tag** (for that specific NPC instance), **Tag-All** (for all NPCs sharing that name), or **Set Range** (to customize its aggro/attack radius; enter `0` to reset).
3. Open the **Terrain NPC Markers** configuration panel in RuneLite to toggle **Auto-Tag Combat**, **True Tile**, **Drop / Loot Tile**, and **Aggro Ring** visibility or customize colors.

## License

Licensed under the [BSD 2-Clause License](LICENSE).
