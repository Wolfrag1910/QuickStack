# QuickStack 1.1.0 (Paper 26.3)

A lightweight, **server-side only** Paper plugin inspired by **Enshrouded's Quick Stack Station & Magic Chests**, plus a centralized **Storage Terminal** panel powered by Paper 26.3's native **Dialog API** (no client mods or resource packs required).

## Features
- **Quick Stack Station** (craftable special Lodestone): right-click to instantly deposit matching items from your main inventory into linked chests within range.
- **Storage Terminal** (craftable special Lectern): link one or more Terminals around your base to a Station to browse, search, filter, withdraw, and deposit items across all linked chests from one 54-slot GUI.
- **Quick Stack Linker** (craftable special Amethyst Shard): select a Station, then right-click chests/barrels to link them as Magic Chests—or right-click Storage Terminals to link them to that Station.
- **Native Pop-Up Search** (Paper Dialog API): click the Spyglass inside the Terminal for a centered search pop-up (no chat messages). Multi-word matching checks material names, custom names, lore, enchantments (including stored book enchantments), and potion base types.
- **Custom Amount Pop-Up** (Paper Dialog API): Shift + Left-click (or Middle-click) any item in the Terminal to choose a custom withdraw amount using a slider or exact text box (including `all`).
- **New-Item Seeding & Unstackables**: deposit brand-new items from inside the Terminal into any chest with free space (so future Quick Stacks pick them up automatically). Unstackable items (tools, armor, enchanted books, potions) are displayed and grouped by `ItemStack#isSimilar`, while bulk Quick Stack leaves them untouched by default.
- **Configurable Range**: default **16 blocks** (`SPHERE` or `CUBE`), per-station overrides via `/qs range <blocks>`, and `max-chests-per-station: -1` (unlimited) for large storage rooms.
- **Live & Multiplayer Safe**: reads live block states (`getState(false)`), cancels raw drag/swap/double-click exploits, checks player free space before pulling, skips unloaded chunks, normalizes double chests, and refreshes other viewers of the same Station automatically.
- **Persistent Data**: stored in `plugins/QuickStack/stations.yml` (backward compatible with v1.0.0).

## Default Crafting Recipes
- **Quick Stack Station** (`LODESTONE`):
  ```
  [Stone Bricks] [Ender Pearl]  [Stone Bricks]
  [Amethyst]     [Chest]        [Amethyst]
  [Stone Bricks] [Stone Bricks] [Stone Bricks]
  ```
- **Storage Terminal** (`LECTERN`):
  ```
  [Glass Pane]   [Ender Pearl]  [Glass Pane]
  [Amethyst]     [Lectern]      [Amethyst]
  [Stone Bricks] [Chest]        [Stone Bricks]
  ```
- **Quick Stack Linker** (`AMETHYST_SHARD`):
  ```
  [ ] [Ender Pearl] [ ]
  [ ] [Amethyst]    [ ]
  [ ] [Stick]       [ ]
  ```

## How to Use In-Game
1. Craft (or use `/qs station`, `/qs terminal`, `/qs wand` as op) the items and place your **Quick Stack Station** and **Storage Terminal**.
2. Hold the **Quick Stack Linker** and **right-click the Station** to select it.
3. **Right-click each Chest/Barrel** within range to link/unlink it as a Magic Chest.
4. **Right-click the Storage Terminal** with the Linker to link/unlink it to that Station (you can link multiple Terminals to one Station).
5. Put away the Linker:
   - **Right-click the Station** to quick-stack matching items from your main inventory.
   - **Right-click the Terminal** to open the unified storage panel.
   - **Sneak + Right-click** either block to inspect its links and show particle beams.

## Storage Terminal Controls
| Where you click | Action | Result |
| --- | --- | --- |
| **Terminal grid** (slots 0-44) | Left-click | Withdraw up to 1 full stack |
| **Terminal grid** | Right-click | Withdraw half a stack |
| **Terminal grid** | Shift + Right-click | Withdraw 1 item |
| **Terminal grid** | Shift + Left-click (or Middle-click) | Open **Custom Amount** pop-up |
| **Terminal grid** | Drop (`Q`) | Highlight chest(s) containing that item with particle beams |
| **Your inventory** (bottom slots) | Left-click | Deposit that stack into the network |
| **Your inventory** | Right-click | Deposit 1 item (seeds a new item type) |
| **Your inventory** | Shift + Left-click | Deposit all matching stacks of that item |

Control bar (bottom row, slots 45-53): **Previous Page**, **Sort**, **Search** (Right-click to clear), **Category Filter** (`All` / `Stackable` / `Unstackable`), **Station Info**, **Quick Stack**, **Refresh**, **Close**, **Next Page**.

## Commands & Permissions
| Command | Permission | Description |
| --- | --- | --- |
| `/qs help` | `quickstack.use` | Show usage and controls |
| `/qs station` | `quickstack.admin` | Give yourself a Quick Stack Station |
| `/qs terminal` | `quickstack.admin` | Give yourself a Storage Terminal |
| `/qs wand` | `quickstack.admin` | Give yourself a Quick Stack Linker |
| `/qs range <blocks\|reset>` | `quickstack.admin` | Override range on the looked-at Station |
| `/qs reload` | `quickstack.admin` | Reload `config.yml` |

## Building the `.jar`

### Option A: Zero-install via GitHub Actions (Recommended)
1. Upload the **contents** of this `QuickStack-1.1.0/` folder (including `.github/workflows/build.yml`) to a GitHub repository.
2. Open the **Actions** tab and wait for **Build QuickStack Plugin** to finish (~1-2 min).
3. Download **`QuickStack-1.1.0.jar`** from the run's **Artifacts** and drop it into `/home/ubuntu/minecraft-fresh/plugins/`.
4. Restart your Paper 26.3 server.

### Option B: Build Locally (Java 25 + Gradle 9.1+)
```bash
gradle build
```
Output: `build/libs/QuickStack-1.1.0.jar`
