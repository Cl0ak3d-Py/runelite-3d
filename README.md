<p align="center">
  <img src="src/main/resources/banner.png" alt="Terrain NPC Markers" width="340">
</p>

# Terrain NPC Markers

A RuneLite plugin that renders **True Tiles**, **Drop / Loot Tiles**, **Multi-Color 3D Aggro / Attack Range Rings**, and **Camera-Facing 3D Health Readouts** directly in the 3D game world underneath tagged NPCs, paired with a dedicated sidebar inspector and live 3D spinning preview.

## Features
* **True 3D Ground Conforming:** Highlights follow slopes, hills, and uneven terrain seamlessly using dynamic 3D ground models rather than flat 2D screen overlays.
* **NPC True Tile & Drop / Loot Tile:** Displays the exact server-side footprint occupied by an NPC (`1x1`, `2x2`, `3x3`, etc.) alongside its South-West loot spawn tile using either **Full Square** or **Diagonal Corner** geometry with zero color overlap.
* **3D Health Readout (Exact HP & Percentage):** Renders crisp, procedural 7-segment 3D digits directly in the game world with full camera-facing billboarding (yaw and elevation pitch), **In Front** or **Overhead** placement, **Current Target Only** or **All Tagged NPCs** filtering, and automatic vertical staggering when multiple NPCs stack on the same tile.
* **Named Ring Presets & Multi-Color Aggro Merging:** Create reusable named ring presets (1–15 tile radius and alpha-enabled colors) from the sidebar's **+ Ring** menu, attach multiple rings to any NPC, and automatically fuse overlapping rings of the same color into clean unified perimeters (including global `0` radius mode to show custom rings only).
* **Sidebar Inspector & Live 3D Spinning Preview:** Manage NPC profiles, custom section headers, per-NPC True Tile color overrides, and attached rings in a dedicated RuneLite sidebar panel featuring automatic `NxN` footprint detection and a live 3D spinning preview stage.
* **Per-NPC Name, Wildcard & Boss Phase Profiles:** Customize markers by NPC name or `*wildcards*`, backed by a built-in Raids, Bosses, and Slayer catalog (including curated multi-phase boss presets like Zulrah and Verzik).
* **Non-Persistent Auto-Tag Combat:** Optional toggle that temporarily highlights attackable monsters when you click **Attack** or when they aggro onto you, automatically clearing on death or despawn so respawns start clean.

## Usage

### Tagging & Inspecting NPCs In-Game
1. **Tagging:** Hold **Shift** and **Right-Click** any NPC in-game, then select **Tag** (for that specific NPC instance) or **Tag-All** (for all NPCs sharing that name).
2. **Editing Markers:** **Right-Click** (without holding Shift) any NPC and select **Edit Markers** to open the Terrain NPC Markers sidebar panel focused directly on that NPC.

### Customizing NPCs & Global Controls in the Sidebar Panel
1. Open the **Terrain NPC Markers** sidebar tab (via the toolbar icon or by right-clicking an NPC and choosing **Edit Markers**).
2. Use the global controls at the top of the sidebar panel to toggle **Auto-Tag Combat**, **True Tile**, **Drop / Loot Tile**, **Aggro Ring**, and **3D Health Display**, and adjust default colors, loot tile shapes, and target filters.
3. Type an NPC name or `*wildcard*` in the **NPC Selection** field to live-search curated presets first, followed by bundled combat monsters (showing combat level and footprint size). Curated results include their configured radius; selecting a bundled monster creates a base-name profile. Use **Add NPC** to create a custom name or `*wildcard*` profile, and organize entries under custom section headers (**+ Section** / **- Section**).
4. In the active NPC card, inspect its `NxN` footprint and live 3D spinning preview, override **True Outline** / **True Fill** colors, and click **+ Ring** at the bottom of the card to create, manage, and attach one or more reusable ring presets.

### Fine-Tuning Layout & Thickness in the Config Panel
1. Open **Terrain NPC Markers** in RuneLite's **Configuration** panel (the wrench icon).
2. Expand **3D Terrain Rendering** to adjust **Ring Width**, **Tile Outline Width**, and ground **Height Offset**.
3. Expand **3D Health Layout** to adjust **Placement** (In Front or Overhead), **Sideways Offset**, **Forward Padding**, **Height Offset**, **Text Size**, and **Dark Outline**.

## License
Licensed under the BSD 2-Clause License.
