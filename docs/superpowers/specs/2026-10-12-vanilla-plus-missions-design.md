# Vanilla Plus Missions — Especificação de Design

- **Data:** 2026-10-12
- **Autor:** José Bieco
- **Status:** aguardando revisão
- **Plataforma:** Minecraft 26.3 · Forge 66.0.x (Java 21+, conforme o MDK)
- **Mod ID:** `vpmissions` · **Pacote base:** `com.josebieco.vpmissions`

---

## 1. Objetivo

Dar novas utilidades às vilas e aos villagers por meio de um sistema de **missões**. O jogador recebe missões de um **Quadro de Missões** e dos **villagers com profissão**, cumpre os objetivos pelo mundo e volta à vila para receber **XP + itens**, de acordo com a dificuldade. O mod deve parecer parte do jogo: toda a interface segue a linguagem visual do vanilla.

### Critérios de sucesso

1. Um jogador num servidor dedicado consegue aceitar, cumprir, entregar, cancelar e ver o histórico de missões, sem dessincronização.
2. O HUD de missões ativas pode ser ocultado e reposicionado, e não se distingue visualmente de elementos vanilla (scoreboard, toasts).
3. Novas missões podem ser adicionadas **apenas com JSON** (datapack), sem recompilar.
4. O Diário mostra, para cada missão encerrada: status, recompensas recebidas, data de conclusão e local de entrega.
5. Os testes automatizados (JUnit + GameTest) passam.

### Fora do escopo da v1

Reputação por vila · itens exclusivos de recompensa · missões em grupo/compartilhadas · objetivos de troca, encantamento e cozimento · integração com outros mods (JEI, FTB etc.).

---

## 2. Glossário

| Termo | Significado |
|---|---|
| **Modelo (template)** | Definição JSON de um tipo de missão, com faixas de valores. |
| **Oferta** | Missão gerada a partir de um modelo e exibida num quadro/villager, ainda não aceita. |
| **Missão (instância)** | Oferta aceita por um jogador, com estado e progresso próprios. |
| **Emissor** | Quem ofereceu a missão: um Quadro de Missões (posição) ou um villager (UUID). |
| **Tier** | Dificuldade: `common`, `uncommon`, `rare`, `epic`, `legendary`. |
| **Rank** | Nível global de aventureiro do jogador. |
| **Dia de jogo** | 24 000 ticks de `gameTime` (monotônico; não é afetado por `/time set`). |

---

## 3. Loop de jogo

```
 Oferta ──aceitar──► ACTIVE ──objetivo cumprido──► READY_TO_TURN_IN ──entregar──► COMPLETED
                       │                                  │
                       ├──cancelar──► CANCELLED           ├──cancelar──► CANCELLED
                       └──prazo esgotado──► EXPIRED       └──prazo esgotado──► EXPIRED
```

1. **Ofertas.** Cada Quadro de Missões mostra `boardOfferCount` ofertas (padrão 4). Villagers com profissão (exceto nitwit, desempregado e filhote) oferecem 1 missão no nível Novato e 2 a partir do nível Aprendiz, com temas da profissão. As ofertas não aceitas se renovam a cada `offerRefreshDays` dias de jogo (padrão 2). Uma oferta aceita sai da lista.
2. **Aceitar.** Só é possível se o jogador tiver vaga (limite pelo rank, §7) e o rank mínimo do modelo. Caso contrário, o botão fica desabilitado e o tooltip explica o motivo.
3. **Progresso.** É rastreado só no servidor e sincronizado ao cliente (§9).
4. **Pronta para entregar.** Ao cumprir o objetivo, a missão vai para `READY_TO_TURN_IN`. Toast + som.
   - Em objetivos **cumulativos** (minerar, matar, craftar, pescar, criar animais, visitar), o estado é permanente.
   - Em **coleta/entrega**, o progresso reflete o inventário atual. Se o jogador descartar itens, a missão volta para `ACTIVE`.
5. **Entrega.**
   - Missões de quadro podem ser entregues em **qualquer** Quadro de Missões.
   - Missões de villager são entregues **no mesmo villager** (por UUID). Se ele morrer ou não for encontrado, a missão pode ser entregue em qualquer quadro (o tooltip informa isso).
   - Em coleta/entrega, os itens são removidos do inventário nesse momento.
6. **Recompensa.** XP (sempre) + itens sorteados de uma loot table (§6), entregues diretamente no inventário. O que não couber é dropado aos pés do jogador. Todo o pacote é registrado no histórico.
7. **Cancelar.** Pode ser feito pelo Diário a qualquer momento. Não há penalidade na v1, só a perda do progresso.
8. **Expirar.** Missões com `time_limit_days` expiram quando `gameTime` ultrapassa o prazo. A checagem roda a cada 100 ticks e também no login.

---

## 4. Tipos de objetivo (v1)

Todos ficam no enum `ObjectiveKind` do core (ID no JSON: `vpmissions:<id>`). Cada tipo tem um tracker (listener de evento) na camada `mc` e um texto descritivo. Adicionar um tipo = nova constante + novo tracker.

| ID | Alvo | Contagem | Evento/fonte |
|---|---|---|---|
| `collect_item` | item ou tag de item | itens no inventário | checagem a cada 20 ticks |
| `mine_block` | bloco ou tag de bloco | blocos quebrados | evento de quebra de bloco |
| `kill_entity` | tipo ou tag de entidade | abates | evento de morte de entidade |
| `kill_boss` | entidade chefe | 1 | evento de morte + regra de participação |
| `visit` | bioma, tag de bioma ou estrutura | 1 | checagem a cada 40 ticks |
| `craft_item` | item ou tag | itens criados | evento de craft |
| `fish_item` | item ou tag | itens pescados | evento de pesca |
| `breed_animal` | tipo de entidade | filhotes gerados | evento de reprodução |

**Regras anti-exploração**

- `mine_block`: blocos colocados por jogadores não contam (`ignorePlayerPlaced`, padrão `true`). As posições colocadas por jogadores **somente de blocos que são alvo de algum modelo carregado** ficam guardadas em dados anexados ao chunk e são removidas quando o bloco é quebrado.
- `kill_entity`: só conta se o golpe final for do jogador (direto ou projétil dele).
- `kill_boss`: contam todos os jogadores que causaram dano ao chefe nos últimos 30 s **e** estão a até 128 blocos no momento da morte. Isso permite derrotar o Dragão em grupo, cada um com a sua missão.
- `visit` de estrutura: o jogador precisa estar dentro do bounding box de uma peça da estrutura.

---

## 5. Modelos JSON (datapack)

Local: `data/<namespace>/vpmissions/missions/<id>.json`. Os modelos são recarregados com `/reload`.

```json
{
  "objective": {
    "type": "vpmissions:mine_block",
    "target": "#minecraft:iron_ores",
    "count": { "min": 16, "max": 32 }
  },
  "tier": "common",
  "sources": ["board", "villager"],
  "professions": ["minecraft:armorer", "minecraft:toolsmith", "minecraft:weaponsmith"],
  "min_rank": "novice",
  "weight": 10,
  "time_limit_days": { "min": 3, "max": 5 },
  "rewards": {
    "xp": { "min": 60, "max": 100 },
    "loot_table": "vpmissions:rewards/common"
  }
}
```

| Campo | Obrigatório | Padrão |
|---|---|---|
| `objective` | sim | — |
| `tier` | sim | — |
| `sources` | não | `["board"]` |
| `professions` | se `sources` contém `villager` | — |
| `min_rank` | não | rank que libera o tier (§7) |
| `weight` | não | `10` |
| `time_limit_days` | não | sem prazo |
| `rewards.xp` | não | faixa padrão do tier (§6) |
| `rewards.loot_table` | não | `vpmissions:rewards/<tier>` |

Um modelo inválido é ignorado e registrado no log, sem derrubar o carregamento dos demais.

**Gerador.** As ofertas pertencem ao emissor e são as mesmas para todos os jogadores durante um ciclo. A semente é `seed(mundo) ^ pos/uuid do emissor ^ número do ciclo de renovação`. Para cada vaga de oferta:
1. sorteia o tier pelos pesos `common 50 · uncommon 25 · rare 15 · epic 7 · legendary 3`. Em villagers, o tier máximo é limitado pelo nível do villager (Novato→common, Aprendiz→uncommon, Experiente→rare, Especialista e Mestre→epic). Missões `legendary`/chefe só aparecem em quadros;
2. escolhe um modelo daquele tier por `weight` entre os elegíveis (fonte e profissão). Se não houver modelo, desce um tier;
3. sorteia `count`, prazo e XP dentro das faixas.

O rank **não** filtra a geração. Ofertas acima do rank do jogador aparecem com cadeado e o tooltip mostra "Requer rank X". Isso também mostra o que vem pela frente.

O mod inclui pelo menos **40 modelos**: no mínimo 2 por profissão vanilla + modelos gerais de quadro + 4 de chefe (Ender Dragon, Wither, Warden, Elder Guardian).

---

## 6. Recompensas

| Tier | XP padrão | Pontos de rank | Loot table padrão |
|---|---|---|---|
| common | 50–100 | 1 | `vpmissions:rewards/common` |
| uncommon | 150–300 | 3 | `vpmissions:rewards/uncommon` |
| rare | 400–700 | 8 | `vpmissions:rewards/rare` |
| epic | 1000–1500 | 20 | `vpmissions:rewards/epic` |
| legendary | 3000–5000 | 50 | `vpmissions:rewards/legendary` |

- O XP é multiplicado por `xpMultiplier` (config do servidor, padrão 1.0) e dado como pontos de experiência (não níveis).
- As loot tables usam só itens vanilla. Exemplos de progressão: comum → pão, ferro, esmeraldas; raro → diamantes, livros encantados; lendário → netherite, totem, elytra (só no tier `legendary`).

---

## 7. Rank do jogador

| Rank | Pontos | Missões ativas | Tier máximo liberado |
|---|---|---|---|
| Novato (`novice`) | 0 | 2 | common |
| Aprendiz (`apprentice`) | 10 | 3 | uncommon |
| Aventureiro (`adventurer`) | 40 | 4 | rare |
| Veterano (`veteran`) | 120 | 5 | epic |
| Herói (`hero`) | 300 | 6 | legendary |
| Lendário (`legend`) | 600 | 6 | legendary |

Ao subir de rank, há toast + som de advancement. O rank "Lendário" é só título. Os pontos nunca diminuem.

---

## 8. Interface (padrão vanilla)

**Princípio:** usar somente fonte, sprites de GUI, cores de texto (`ChatFormatting`), toasts e sons do vanilla. Nenhuma textura nova além do bloco do Quadro.

### 8.1 HUD de missões ativas
- Estilo da barra lateral do scoreboard: fundo preto com alfa igual ao do scoreboard, fonte padrão e um título opcional "Missões".
- Linha: ícone do alvo renderizado como item (para entidades, o ovo de spawn; para biomas/estruturas, a bússola/mapa) + `Descrição  atual/total`.
- Cores: branco = ativa; verde = pronta para entregar; amarelo = menos de 1 dia de jogo restante.
- Oculto com F1, com a tela de debug e com qualquer `Screen` aberta.
- Posição: 9 âncoras + deslocamento X/Y em pixels de GUI. A **tela de edição** permite arrastar o painel; a âncora mais próxima é escolhida automaticamente.
- Opções (config do cliente): `hudEnabled`, `hudAnchor`, `hudOffsetX/Y`, `hudCompact` (só ícone + contador), `hudMaxLines` (padrão 5), `hudShowTitle`.

### 8.2 Toasts
Usam o formato do toast de advancement para: missão aceita, missão pronta para entregar, missão entregue, missão expirada e rank aumentado.

### 8.3 Tela do Quadro / Villager
Layout da tela de trocas do villager: lista de ofertas à esquerda (ícone + nome + cor do tier) e painel de detalhes à direita (objetivo, prazo, tier, XP, prévia dos itens possíveis da loot table com tooltip). Os botões são Aceitar e Entregar (lista as missões que podem ser entregues neste emissor). A mesma tela serve para quadros e villagers.

### 8.4 Diário de Missões
- Abre com a tecla `J` (configurável). Também há uma tecla sem atalho padrão para alternar o HUD.
- Fundo e abas laterais no estilo da tela de Advancements: **Ativas · Concluídas · Canceladas/Expiradas · Estatísticas**.
- Ativas: progresso, prazo restante, emissor e coordenadas de origem, botão Cancelar (pede confirmação).
- Concluídas: recompensas recebidas (ícones), dia de jogo e data real da entrega, local de entrega (dimensão + coordenadas + bioma) e emissor (profissão/nome customizado do villager, ou "Quadro de Missões").
  - *Observação:* vilas vanilla não têm nome. O "onde" é registrado como dimensão + coordenadas + bioma + emissor.
- Estatísticas: rank, barra de progresso até o próximo rank (visual da barra de XP), total por status, total por tipo de objetivo e chefes derrotados.
- Busca por texto e paginação. Há um botão "Editar HUD" que abre a tela de edição.
- Todo texto vem de `lang/en_us.json` e `lang/pt_br.json`.

---

## 9. Arquitetura

### 9.1 Componentes

| Lado | Componente | Responsabilidade |
|---|---|---|
| comum | `MissionTemplate`, `Objective`, `RewardSpec`, `Tier`, `Rank` | Modelos de dados imutáveis + codecs |
| servidor | `MissionTemplateLoader` | Reload listener do datapack; valida e indexa modelos |
| servidor | `MissionGenerator` | Gera ofertas de forma determinística (§5) |
| servidor | `MissionBoardBlock` / `MissionBoardBlockEntity` | Bloco; guarda ofertas e o ciclo de renovação |
| servidor | `VillagerOffers` (dado anexado ao villager) | Ofertas por villager |
| servidor | `PlayerMissionData` (dado anexado ao jogador, persiste na morte) | Missões ativas, histórico, pontos de rank |
| servidor | `ObjectiveTrackers` | Listeners de eventos → `MissionService.progress(...)` |
| servidor | `MissionService` | Única porta de entrada para mudar o estado: aceitar, progredir, entregar, cancelar, expirar |
| servidor | `RewardService`, `RankService`, `ExpiryTicker` | Recompensas, rank, expiração |
| rede | `VpmNetwork` + payloads | Sincronização e ações (§9.3) |
| cliente | `ClientMissionCache` | Espelho do estado recebido |
| cliente | `MissionHudOverlay`, `HudEditScreen` | HUD e edição |
| cliente | `MissionBoardScreen`, `JournalScreen`, toasts | Telas |
| comum | `VpmConfig` (cliente + servidor) | Configurações |

**Regra de isolamento:** a lógica de estado (`MissionService`, `MissionGenerator`, `RankService`, expiração) não depende de classes de cliente e, sempre que possível, depende de interfaces pequenas, para ser testável com JUnit sem subir o jogo.

### 9.2 Dados persistidos

`MissionInstance`: `id (UUID)`, `templateId`, `objective (resolvido, com count)`, `progress`, `status`, `tier`, `rewardSpec`, `issuer {type: BOARD|VILLAGER, pos, dimension, villagerUuid?, villagerName?, profession?}`, `acceptedAtGameTime`, `deadlineGameTime?`, `closedAtGameTime?`, `closedAtEpochMillis?`, `closedLocation {dimension, pos, biome}?`, `rewardsGranted {xp, items[]}?`.

O histórico (`COMPLETED`, `CANCELLED`, `EXPIRED`) é limitado a `maxHistory` (padrão 200) mais recentes. Contadores agregados de estatística são mantidos à parte e nunca truncados.

### 9.3 Rede (servidor é autoridade)

| Direção | Payload | Quando |
|---|---|---|
| S→C | `SyncActiveMissions` (completo) | login, troca de dimensão, respawn |
| S→C | `MissionDelta` (id, progress, status) | a cada mudança, agrupado no máximo 1×/tick |
| S→C | `SyncRank` | ao mudar pontos |
| S→C | `OpenBoardScreen` (ofertas + entregáveis) | ao interagir com quadro/villager |
| S→C | `HistoryPage` | quando o Diário pede |
| C→S | `AcceptOffer(emissor, offerId)` | botão Aceitar |
| C→S | `TurnIn(missionId, emissor)` | botão Entregar |
| C→S | `CancelMission(missionId)` | botão Cancelar |
| C→S | `RequestHistory(filtro, página)` | navegação no Diário |

Toda ação C→S é revalidada no servidor: distância ≤ 8 blocos do emissor, oferta ainda existe, vaga disponível, itens presentes.

### 9.4 Configuração do servidor
`boardOfferCount` (4) · `offerRefreshDays` (2) · `xpMultiplier` (1.0) · `maxHistory` (200) · `ignorePlayerPlaced` (true) · `enableBossMissions` (true) · `bossParticipationRadius` (128).

### 9.5 Comandos de administração/teste
`/vpmissions give <player> <template>` · `complete <player> <missionId>` · `reset <player>` · `rank set <player> <points>` · `refresh <pos>`. Todos exigem nível de permissão 2.

---

## 10. Conteúdo novo

- **Bloco:** Quadro de Missões (`vpmissions:mission_board`). Pode ser colocado na parede ou no chão (como uma placa grande), com textura de madeira e papéis presos.
- **Receita:** `P P P / W B W / W W W` (P = papel, B = livro, W = qualquer tábua).
- **Geração em vilas:** um Quadro é adicionado ao centro das vilas vanilla (planícies, deserto, savana, taiga, neve) por injeção na pool de estruturas da vila. Se não houver uma forma suportada no Forge 66 sem mixin, a alternativa é um mixin mínimo na pool de "meeting point". Essa decisão fica registrada na Fase 0 (`docs/api-notes.md`).

---

## 11. Tratamento de erros e casos de borda

- Modelo JSON inválido → ignorado + log `WARN` com o arquivo e o motivo.
- Missão ativa cujo modelo foi removido do datapack → continua funcionando (a instância guarda o objetivo resolvido). O texto usa o fallback do objetivo.
- Villager emissor morto/descarregado → entrega permitida em qualquer quadro.
- Quadro destruído → as ofertas são perdidas, as missões já aceitas não são afetadas.
- Inventário cheio na entrega → os itens excedentes são dropados aos pés do jogador.
- Jogador offline quando o prazo vence → a missão expira no próximo login (o histórico registra a data do prazo).
- Pacotes C→S inválidos ou fora de alcance → ignorados silenciosamente, com log `DEBUG`.

---

## 12. Testes

- **JUnit (sem jogo):** gerador determinístico e respeito a pesos/elegibilidade; transições de estado do `MissionService` (todas as setas do §3, incluindo a reversão de coleta); cálculo de XP/rank; expiração; truncamento do histórico; validação de modelos inválidos.
- **GameTest do Forge:** aceitar → quebrar blocos-alvo → `READY_TO_TURN_IN` → entregar → XP + itens recebidos; bloco colocado pelo jogador não conta; coleta reverte ao descartar itens; expiração após avançar `gameTime`.
- **Manual (checklist no plano):** servidor dedicado + 2 clientes; HUD em todas as âncoras e escalas de GUI; F1/F3; idioma pt_br/en_us; Dragão em grupo.

---

## 13. Riscos

| Risco | Impacto | Mitigação |
|---|---|---|
| Forge 66 / MC 26.3 é recente; APIs (dados anexados, rede, camadas de HUD, codecs) mudaram desde 1.20/1.21 e assistentes de IA tendem a gerar código antigo | Alto | **Fase 0** obrigatória: ler o MDK e os fontes do Forge 66, escrever `docs/api-notes.md` com assinaturas reais e compilar um "hello world" de cada API antes de usá-la |
| Injeção de estrutura nas vilas sem API oficial | Médio | Fase isolada no fim; o bloco é craftável de qualquer forma |
| Exploração colocar/quebrar minério | Médio | Rastreamento de blocos colocados por chunk (§4) |
| Crescimento do save com o histórico | Baixo | `maxHistory` + estatísticas agregadas |
| Conflito visual com scoreboard/bossbar/efeitos | Baixo | Âncoras + tela de edição |
