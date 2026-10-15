# Vanilla Plus Missions

A Minecraft Forge mod (Forge 66 / Minecraft 26.3, mod id `vpmissions`) that adds a vanilla-style mission system: take missions from a **Mission Board** or from **villagers**, track progress on a HUD, hand them in for XP and loot, and climb a rank ladder. Missions are plain JSON datapack files, so packs and servers can add their own.

*Há uma seção em português no final deste arquivo.*

## Features

- **Mission Board** block (`vpmissions:mission_board`), also generated in vanilla villages (plains, desert, savanna, taiga, snowy). Recipe: `P P P / W B W / W W W` (P = paper, B = book, W = any planks).
- **Villager missions**: villagers with a profession offer 1 mission at Novice level and 2 from Apprentice on, themed by profession. **Shift + right-click** a villager to see its missions (a normal right-click still opens trading); villager missions are handed in to the same villager (or at any Mission Board if that villager is gone).
- **Offers are shared** between players for a refresh cycle (default 2 game days); an accepted offer leaves the list. You can't take a second copy of a mission you already have active (for example the same mission from another board).
- **8 objective types**: collect, mine, kill, boss, visit, craft, fish and breed.
- **74 bundled missions** across five tiers (common, uncommon, rare, epic, legendary), including the Ender Dragon, Wither, Warden and Elder Guardian.
- **Ranks**: Novice, Apprentice, Adventurer, Veteran, Hero, Legend. A higher rank means more active missions and unlocks higher tiers.
- **Rewards**: XP plus items drawn from a loot table, given directly to the inventory (overflow drops at your feet).
- **Vanilla-style UI**: HUD with 9 anchors (editable in game), toasts, and a Mission Journal (default key `J`) with active missions, history, search and stats.
- **Server authoritative**: progress is tracked on the server; every client action is revalidated (distance, offer, free slot, rank, items).
- **Anti-exploit**: player-placed blocks do not count for mining, kills need the final blow by the player, bosses can be killed in a group, and deadlines use game time (sleeping or `/time set` never expires missions).
- Languages: English (`en_us`) and Brazilian Portuguese (`pt_br`).

## Installation

1. Install Minecraft **26.3** with Forge **66** (`26.3-66.0.9` or later in the 66 line).
2. Put `vpmissions-1.0.0.jar` in the `mods` folder (client and server; the mod is required on both).
3. Launch the game. Nothing else is required.

Build from source: `./gradlew build` produces `build/libs/vpmissions-1.0.0.jar`. Run the tests with `./gradlew test runGameTestServer`.

## Creating missions with a datapack

Mission templates live in a datapack (or in a mod's resources) at:

```
data/<namespace>/vpmissions/missions/<id>.json
```

The template id is `<namespace>:<id>`. Templates reload with `/reload`. An invalid template is skipped and logged as a warning; the others still load. A template with the same id as a bundled one overrides it.

```json
{
  "objective": {
    "type": "vpmissions:mine_block",
    "target": "#minecraft:iron_ores",
    "count": { "min": 16, "max": 32 }
  },
  "tier": "common",
  "sources": ["board", "villager"],
  "professions": ["minecraft:armorer", "minecraft:toolsmith"],
  "min_rank": "novice",
  "weight": 10,
  "time_limit_days": { "min": 3, "max": 5 },
  "rewards": {
    "xp": { "min": 60, "max": 100 },
    "loot_table": "vpmissions:rewards/common"
  }
}
```

| Field | Required | Default |
|---|---|---|
| `objective.type` | yes | none |
| `objective.target` | yes | none |
| `objective.count` (`{min,max}`, integers, 0 <= min <= max) | yes | none |
| `tier` (`common`, `uncommon`, `rare`, `epic`, `legendary`) | yes | none |
| `sources` (`board`, `villager`) | no | `["board"]` |
| `professions` (profession ids) | only if `sources` has `villager` | none |
| `min_rank` | no | the rank that unlocks the tier |
| `weight` (integer > 0) | no | `10` |
| `time_limit_days` (`{min,max}` in game days, 0 <= min <= max) | no | no deadline |
| `rewards.xp` (`{min,max}`, 0 <= min <= max) | no | the default range of the tier |
| `rewards.loot_table` | no | `vpmissions:rewards/<tier>` |

Every `{min,max}` range must use non-negative integers with `min <= max`; otherwise the template is skipped with a warning. Each offer rolls `count`, the deadline and the XP inside the given ranges. Offers above the player rank are shown locked, with a tooltip.

### Objective types

| Type | `target` | Counts |
|---|---|---|
| `vpmissions:collect_item` | item id or item tag (`#`) | matching items in the inventory; taken on hand-in |
| `vpmissions:mine_block` | block id or block tag | blocks broken (player-placed ones ignored by default) |
| `vpmissions:kill_entity` | entity type id or entity type tag | kills where the player lands the final blow (direct or projectile) |
| `vpmissions:kill_boss` | boss entity type id | 1; every player who damaged the boss in the last 30 s and is within 128 blocks counts |
| `vpmissions:visit` | biome id, biome tag (`#`), structure id or structure tag (`#`, e.g. `#minecraft:village`) | 1; for structures the player must be inside a structure piece |
| `vpmissions:craft_item` | item id or item tag | items crafted |
| `vpmissions:fish_item` | item id or item tag | items fished |
| `vpmissions:breed_animal` | entity type id | babies bred |

Targets are `namespace:path` ids. Tags start with `#`, for example `#minecraft:logs` or `#minecraft:iron_ores`.

Missions already accepted keep working if their template is removed later (the resolved objective is stored in the player data).

## Rewards and loot tables

| Tier | Default XP | Rank points | Default loot table |
|---|---|---|---|
| common | 50-100 | 1 | `vpmissions:rewards/common` |
| uncommon | 150-300 | 3 | `vpmissions:rewards/uncommon` |
| rare | 400-700 | 8 | `vpmissions:rewards/rare` |
| epic | 1000-1500 | 20 | `vpmissions:rewards/epic` |
| legendary | 3000-5000 | 50 | `vpmissions:rewards/legendary` |

XP is multiplied by `xpMultiplier` and granted as experience points. To change the loot, override the loot table in a datapack, for example `data/vpmissions/loot_table/rewards/rare.json`, or point the `rewards.loot_table` of a template to your own table (`mypack:my_reward`). Use the `minecraft:gift` loot type, like the bundled tables.

## Ranks

| Rank | Points | Active missions | Highest tier |
|---|---|---|---|
| Novice (`novice`) | 0 | 2 | common |
| Apprentice (`apprentice`) | 10 | 3 | uncommon |
| Adventurer (`adventurer`) | 40 | 4 | rare |
| Veteran (`veteran`) | 120 | 5 | epic |
| Hero (`hero`) | 300 | 6 | legendary |
| Legend (`legend`) | 600 | 6 | legendary |

## Configuration

Server config (`serverconfig/vpmissions-server.toml` in the world folder):

| Key | Default | Range | Meaning |
|---|---|---|---|
| `boardOfferCount` | `4` | 1-8 | offers per board / issuer |
| `offerRefreshDays` | `2` | 1-30 | game days between offer refreshes |
| `xpMultiplier` | `1.0` | 0.0-10.0 | multiplier for mission XP |
| `maxHistory` | `200` | 10-2000 | finished missions kept per player |
| `ignorePlayerPlaced` | `true` | | player-placed blocks do not count for mining |
| `enableBossMissions` | `true` | | `false` stops boss missions from being generated (accepted ones still count) |
| `bossParticipationRadius` | `128` | 16-512 | radius for boss kill participation |

Client config (`config/vpmissions-client.toml`, also editable with the in-game HUD editor):

| Key | Default | Meaning |
|---|---|---|
| `hudEnabled` | `true` | show the HUD |
| `hudAnchor` | `TOP_RIGHT` | one of `TOP_LEFT`, `TOP_CENTER`, `TOP_RIGHT`, `MIDDLE_LEFT`, `CENTER`, `MIDDLE_RIGHT`, `BOTTOM_LEFT`, `BOTTOM_CENTER`, `BOTTOM_RIGHT` |
| `hudOffsetX` | `0` | horizontal offset from the anchor (pixels) |
| `hudOffsetY` | `0` | vertical offset from the anchor (pixels) |
| `hudCompact` | `false` | compact layout |
| `hudMaxLines` | `5` | maximum mission lines (1-10) |
| `hudShowTitle` | `true` | show the HUD title |

Keys (Controls menu, category "Vanilla Plus Missions"): Mission Journal (`J`) and Toggle Mission HUD (unbound).

## Commands

All commands require permission level 2.

| Command | Effect |
|---|---|
| `/vpmissions give <player> <template>` | give the player a mission from a template (for example `vpmissions:mine_iron`) |
| `/vpmissions complete <player> <missionId>` | mark an active mission as ready to turn in (the id is a UUID) |
| `/vpmissions reset <player>` | clear the missions, history and rank of the player |
| `/vpmissions rank set <player> <points>` | set the rank points |
| `/vpmissions refresh <pos>` | re-roll the offers of the board at the position |

## Known limitations

- **Player-placed blocks** are remembered by position when a player places them and forgotten when a player breaks them. Blocks moved by pistons, picked up by endermen or destroyed by explosions are not followed: a placed block pushed by a piston (or carried by an enderman) counts as natural at its new position, and the old position stays marked, so a block that later appears there by other means (an enderman, lava meeting water) does not count for mining.
- **Unreadable player data**: if a player's mission data cannot be read (corrupt, or saved by a newer version of the mod), the player starts with empty missions and the stored data is kept untouched instead of being overwritten. It stays in the player's data file (capability `vpmissions:player_missions`, key `state`, or `unreadable_state` once new progress is saved), so a server admin can inspect or restore it.
- Tag and structure names come from the mod's language files; targets from other mods or datapacks that have no translation show a readable form of their id.

## License

`mods.toml` declares the license as **All Rights Reserved**. The `LICENSE.txt` in the repository is the Minecraft Forge MDK license (LGPL 2.1 for Forge itself), which covers Forge, not the code of this mod. Minecraft is a trademark of Mojang AB; this mod is not affiliated with Mojang or Microsoft.

---

## Português (pt_br)

**Vanilla Plus Missions** adiciona um sistema de missões no estilo vanilla para Minecraft 26.3 com Forge 66. Pegue missões no **Quadro de Missões** (também gerado nas vilas) ou com villagers, acompanhe o progresso no HUD, entregue para ganhar XP e itens e suba de rank (Novato, Aprendiz, Aventureiro, Veterano, Herói, Lendário).

- **Instalação:** coloque `vpmissions-1.0.0.jar` na pasta `mods` (cliente e servidor).
- **Missões de aldeões:** aldeões com profissão oferecem missões do seu ofício. **Shift + clique direito** no aldeão abre as missões dele (o clique direito normal continua abrindo as trocas); a entrega é feita no mesmo aldeão (ou em qualquer Quadro de Missões se ele não existir mais).
- **Diário de Missões:** tecla `J`. O HUD pode ser editado no jogo.
- **Criar missões:** arquivos JSON em `data/<namespace>/vpmissions/missions/<id>.json` (formato descrito acima); recarregue com `/reload`. Alvos usam `namespace:id`, e tags começam com `#`.
- **Recompensas:** sobrescreva `data/vpmissions/loot_table/rewards/<tier>.json` ou use `rewards.loot_table` no modelo.
- **Comandos** (permissão 2): `/vpmissions give|complete|reset|rank set|refresh`.
- **Limitações conhecidas:** blocos colocados por jogadores são lembrados pela posição; pistões, endermen e explosões não são acompanhados (um bloco empurrado por pistão conta como natural na nova posição). Se os dados de missões de um jogador não puderem ser lidos, ele começa sem missões e os dados salvos são mantidos intactos (capability `vpmissions:player_missions`, chave `state` ou `unreadable_state`) para o admin inspecionar. Faixas `{min,max}` usam inteiros não negativos; `vpmissions:visit` aceita também tags de estrutura (`#minecraft:village`).
- **Licença:** todos os direitos reservados (conforme `mods.toml`); a `LICENSE.txt` é a licença do Forge MDK.
