<p align="center">
  <!-- PLACEHOLDER: banner/logo (recommended 1280×400 PNG) -->
  <img src="docs/images/banner.png" alt="Village Commissions" width="100%">
</p>

<h1 align="center">Village Commissions</h1>

<p align="center">
  Villagers and village boards hand out commissions, from mining iron to slaying the Ender Dragon, rewarded with XP and loot.
</p>

<p align="center">
  <b>English</b> · <a href="README.pt-BR.md">Português (Brasil)</a>
</p>

<p align="center">
  <img alt="Minecraft" src="https://img.shields.io/badge/Minecraft-26.3-62B47A">
  <img alt="Forge" src="https://img.shields.io/badge/Forge-66.0.x-1E2D3D">
  <img alt="Status" src="https://img.shields.io/badge/status-in%20development-orange">
</p>

> **Status:** in active development. The features below describe the planned 1.0 release.

---

## What it does

In vanilla Minecraft, villages are places you visit to trade and then leave. Village Commissions gives you reasons to come back. Villagers ask for help with things that match their profession, a **Commission Board** in the village square posts jobs, and finishing them earns XP, loot and a growing reputation as an adventurer.

Everything is designed to look and feel like part of the base game: the vanilla font, vanilla GUI sprites, vanilla toasts and vanilla sounds.

<p align="center">
  <img src="docs/images/village-board.png" alt="Commission Board in a village" width="75%">
</p>

## Features

### Commissions from boards and villagers
- **Commission Board.** A new block that appears in generated villages and can also be crafted. It posts a set of general commissions that refresh every few in-game days.
- **Villager commissions.** Shift + right-click a villager with a profession to see their requests. An armorer wants ore, a fisherman wants a catch, a cartographer wants you to explore. Higher-level villagers offer harder jobs.
- **A familiar screen.** Offers open in a screen laid out like the villager trading menu.

<p align="center">
  <img src="docs/images/board-screen.png" alt="Commission Board offers screen" width="48%">
  <img src="docs/images/missao_villager_cartographer.png" alt="Villager commission offers screen" width="48%">
</p>

### Many kinds of objectives

<p align="center">
  <img src="docs/images/mission-objectives.png" alt="Mission objectives showcase" width="90%">
</p>

| Objective | Example |
|---|---|
| Gather / deliver | Bring 20 wheat |
| Mine | Mine 32 iron ore |
| Hunt | Defeat 15 undead |
| Boss | Slay the Ender Dragon, the Wither, the Warden or an Elder Guardian |
| Explore | Visit a jungle or find an ocean monument |
| Craft | Craft 4 bookshelves |
| Fish | Catch 5 salmon |
| Breed | Breed 6 cows |

Commissions are **procedurally generated** from templates, so the same request rarely shows up twice with the same numbers.

### Rewards and difficulty tiers
Every commission gives **XP**, plus items rolled according to its tier:

<p align="center">
  <img src="docs/images/reward-tiers.png" alt="Reward tiers and loot" width="90%">
</p>

| Tier | Base XP | Example rewards |
|---|---|---|
| Common | 50–100 | Bread, iron, emeralds |
| Uncommon | 150–300 | Gold, tools, more emeralds |
| Rare | 400–700 | Diamonds, enchanted books |
| Epic | 1000–1500 | Netherite scrap, rare enchantments |
| Legendary | 3000–5000 | Netherite, Totem of Undying, Elytra |

When a job is done, you **return to the village** to turn it in. That trip is what makes villages matter.

### Adventurer rank
Each commission you complete earns rank points. A higher rank lets you hold more commissions at once and take harder tiers. Legendary boss hunts only open up for proven heroes.

<p align="center">
  <img src="docs/images/adventurer-ranks.png" alt="Adventurer ranks" width="90%">
</p>

| Rank | Points | Active commissions | Unlocks |
|---|---|---|---|
| Novice | 0 | 2 | Common |
| Apprentice | 10 | 3 | Uncommon |
| Adventurer | 40 | 4 | Rare |
| Veteran | 120 | 5 | Epic |
| Hero | 300 | 6 | Legendary |
| Legend | 600 | 6 | Title only |

Offers above your rank still appear on the board, locked, so you can see what's coming.

### Deadlines
Some commissions must be finished within a set number of in-game days. Sleeping or `/time set` won't make them expire early.

### A HUD that fits in
Your active commissions are listed on screen in the same style as the vanilla scoreboard sidebar. Toasts let you know when a job is ready to turn in or when you rank up.

- Turn it off at any time, or switch to a compact mode.
- **Drag it anywhere** in the HUD editor. It snaps to the nearest of 9 anchors and stays on screen at every GUI scale.
- It hides automatically with F1, the debug screen and open menus.

<p align="center">
  <!-- PLACEHOLDER: in-game screenshot showing the HUD with 2–3 active commissions (one green / ready) -->
  <img src="docs/images/hud.png" alt="Commission HUD" width="80%">
</p>

<!-- <p align="center">
 PLACEHOLDER: short GIF dragging the HUD around in the HUD editor
  <img src="docs/images/hud-editor.gif" alt="HUD editor" width="70%">
</p> -->

### Commission Journal
Press **J** to open your journal. It has tabs styled like the Advancements screen:

- **Active:** progress, time left, who gave the job and where.
- **Completed:** rewards received, the in-game day and real date, and where you turned it in (dimension, coordinates, biome, board or villager).
- **Cancelled / Expired.**
- **Statistics:** your rank, progress to the next one, totals by type and bosses defeated.

<p align="center">
  <img src="docs/images/missoes_aceitas.png" alt="Commission Journal - Active missions tab" width="48%">
  <img src="docs/images/estatisticas.png" alt="Commission Journal - Statistics tab" width="48%">
</p>

### Multiplayer
Built for servers from day one. The server is the authority over all progress. In boss fights, every player who helped gets credit for their own commission.

---

## Installation

1. Install **Minecraft Forge 66.0.x** for **Minecraft 26.3**.
2. Put the `.jar` in your `mods` folder.
3. On servers, the mod is required on **both** the server and every client.

<!-- PLACEHOLDER: CurseForge / Modrinth links once the project pages exist -->
Downloads: *coming soon* (CurseForge · Modrinth)

## Crafting the Commission Board

<p align="center">
  <img src="docs/images/commission-board-crafting.png" alt="Crafting the Commission Board" width="85%">
</p>

```
Paper  Paper  Paper
Plank  Book   Plank
Plank  Plank  Plank
```
Any wooden planks work.

<!-- PLACEHOLDER (optional): screenshot of the recipe in the crafting table -->

## Controls

| Key | Action |
|---|---|
| `J` | Open the Commission Journal |
| *(unbound)* | Toggle the HUD |
| Shift + right-click villager | View that villager's commissions |
| Right-click Commission Board | View the board's commissions |

All keys can be changed in *Options → Controls*.

## Configuration

**Client** (`config/villagecommissions-client.toml`): HUD on/off, anchor, offset, compact mode, maximum lines, title.

**Server** (`villagecommissions-server.toml`):

| Option | Default | Description |
|---|---|---|
| `boardOfferCount` | 4 | Offers per board |
| `offerRefreshDays` | 2 | In-game days before offers refresh |
| `xpMultiplier` | 1.0 | Multiplier on all XP rewards |
| `maxHistory` | 200 | Closed commissions kept per player |
| `ignorePlayerPlaced` | true | Player-placed blocks don't count for mining |
| `enableBossMissions` | true | Allow boss commissions |
| `bossParticipationRadius` | 128 | Range in which helpers get boss credit |

## Adding your own commissions (datapacks)

Commissions are plain JSON. Add files to `data/<your_namespace>/villagecommissions/missions/` in a datapack and run `/reload`:

```json
{
  "objective": {
    "type": "villagecommissions:mine_block",
    "target": "#minecraft:iron_ores",
    "count": { "min": 16, "max": 32 }
  },
  "tier": "common",
  "sources": ["board", "villager"],
  "professions": ["minecraft:armorer", "minecraft:toolsmith"],
  "weight": 10,
  "time_limit_days": { "min": 3, "max": 5 },
  "rewards": {
    "xp": { "min": 60, "max": 100 },
    "loot_table": "villagecommissions:rewards/common"
  }
}
```

Objective types: `collect_item`, `mine_block`, `kill_entity`, `kill_boss`, `visit`, `craft_item`, `fish_item`, `breed_animal`. Targets accept IDs (`minecraft:iron_ore`) or tags (`#minecraft:iron_ores`). Reward loot tables can be overridden like any other loot table.

## Commands

Require permission level 2.

| Command | Description |
|---|---|
| `/villagecommissions give <player> <template>` | Give a commission |
| `/villagecommissions complete <player> <id>` | Mark a commission as ready to turn in |
| `/villagecommissions reset <player>` | Clear a player's commissions and history |
| `/villagecommissions rank set <player> <points>` | Set rank points |
| `/villagecommissions refresh <pos>` | Re-roll a board's offers |

## Building from source

Requires the JDK version used by Forge 66.

```bash
git clone https://github.com/<your-user>/village-commissions.git
cd village-commissions
./gradlew build               # jar in build/libs
./gradlew test                # unit tests
./gradlew runGameTestServer   # in-game tests
```

Target Minecraft/Forge versions live in `gradle.properties`. Porting to a new Minecraft version: see [docs/porting.md](docs/porting.md).

## Translations

Available in English and Portuguese (Brazil). Translations are welcome: copy `src/main/resources/assets/villagecommissions/lang/en_us.json` and open a pull request.

## License

This project is licensed under **MIT**. See [`LICENSE`](LICENSE.txt).

---

<sub>Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.</sub>
