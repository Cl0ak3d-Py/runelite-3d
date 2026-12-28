<p align="center">
  <img src="src/main/resources/banner.png" alt="Terrain NPC Markers" width="340">
</p>

# Terrain NPC Markers

A RuneLite plugin that renders True Tiles, Drop / Loot Tiles, Multi-Color 3D Aggro / Attack Range Rings, and Camera-Facing 3D Health Readouts directly in the 3D game world underneath tagged NPCs, paired with a dedicated sidebar inspector and live 3D spinning preview.

## Features

- **True 3D Ground Conforming:** Highlights follow slopes, hills, and uneven terrain seamlessly using dynamic 3D ground models rather than flat 2D screen overlays.
- **NPC True Tile & Drop / Loot Tile:** Displays the exact server-side footprint occupied by an NPC (1x1, 2x2, 3x3, etc.) alongside its South-West loot spawn tile using either Full Square or Diagonal Corner geometry.
- **3D Health Readout (Exact HP & Percentage):** Renders procedural 7-segment 3D digits directly in the game world with a high-contrast dark backing outline. Supports Off, Exact HP (including maximum HP before the first hit), and Percentage (%) modes.
- **Camera-Facing Health Display:** Health digits track the camera's yaw and elevation pitch, remaining upright and readable from ground-level to top-down angles. Adjustable Sideways Offset, Forward Padding, and Height Offset control positioning.
- **Flexible Health Placement & Filtering:** Choose In Front (camera-side tile edge) or Overhead placement, filter visibility to Current Target Only or All Tagged NPCs, and automatically center digits across multi-tile NPCs. Stacked NPCs receive automatic vertical staggering with immediate cleanup on death.
- **Named Ring Presets & Multi-Color Aggro Merging:** Create reusable named ring presets (1–15 tile radius with alpha-enabled colors), attach multiple rings to any NPC, and automatically merge overlapping rings of the same color into clean unified perimeters. Global 0 radius mode displays custom rings only.
- **Per-NPC ID, Name & Wildcard Profiles:** Customize True Tile fill/outline colors and attached rings per exact NPC ID, NPC name, or `*` wildcard, supporting multi-phase bosses like Zulrah and Verzik.
- **Sidebar Inspector & Live 3D Spinning Preview:** Manage NPC profiles, custom section headers, True Tile color overrides, and attached rings in a dedicated RuneLite sidebar panel featuring automatic NxN footprint detection and a live 3D spinning preview with a grounded low-poly obelisk marker.
- **Two-Tier NPC Search & Combat Index:** Live-search curated Raids, Bosses, Slayer, and Minigame presets first, followed by a bundled index of 2,260+ combat monsters with combat levels and IDs. Automatically distinguishes single-ID results from multi-ID variants when creating profiles.
- **Non-Persistent Auto-Tag Combat:** Optional toggle that temporarily highlights attackable monsters when you click Attack or when they aggro onto you, automatically clearing on death or despawn so respawns start clean.

## Usage

### Tagging & Inspecting NPCs In-Game

1. **Tagging:** Hold Shift and Right-Click any NPC in-game, then select Tag (for that specific NPC instance) or Tag-All (for all NPCs sharing that name).
2. **Editing Markers:** Right-Click (without holding Shift) any NPC and select Edit Markers to open the Terrain NPC Markers sidebar panel focused directly on that NPC.

### Configuring Global Settings

1. Expand `1. Global Defaults` in the sidebar to configure Auto-Tag Combat, True Tile, Drop / Loot Tile, Aggro Ring, and 3D health display modes, colors, and shapes.
2. Use the RuneLite plugin configuration panel for the remaining `3D Terrain Rendering` and `3D Health Layout` calibration settings, including widths and offsets.
3. Manage reusable Ring Presets from the + Ring menu in the active NPC card in the sidebar.

### Customizing NPCs in the Sidebar Panel

1. Open the Terrain NPC Markers sidebar tab via the toolbar icon or by right-clicking an NPC and choosing Edit Markers.
2. Use the Search / Load NPC bar to live-search curated presets first, followed by bundled combat monsters (showing combat level and IDs). Click a result or highlight it with the arrow keys and press Enter to load it.
   - Search text clears after loading so you can immediately search again.
   - With an empty query, use the arrow to browse saved profiles and grouped presets.
   - Curated results include their configured radius.
   - Selecting a bundled single-ID result creates an exact-ID profile, while a multi-ID result creates a base-name profile.
   - Use Add NPC to create a custom exact-ID, name, or `*` wildcard profile.
   - Organize entries under custom section headers using + Section / - Section.
3. In the active NPC card:
   - Inspect its NxN footprint and live 3D spinning preview.
   - Override True Outline / True Fill colors.
   - Click + Ring at the bottom of the card to attach one or more ring presets.

## License

Licensed under the BSD 2-Clause License.
