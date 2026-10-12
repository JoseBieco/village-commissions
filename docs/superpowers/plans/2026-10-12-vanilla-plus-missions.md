# Vanilla Plus Missions — Plano de Implementação

> **Para agentes:** SUB-SKILL OBRIGATÓRIA: use `superpowers:subagent-driven-development` (recomendado) ou `superpowers:executing-plans` para executar este plano tarefa por tarefa. Os passos usam checkbox (`- [ ]`) para acompanhamento.

**Objetivo:** construir um mod Forge que adiciona missões procedurais oferecidas por um Quadro de Missões e por villagers, com HUD e Diário no estilo vanilla, funcionando em multiplayer.

**Arquitetura:** o código é dividido em duas camadas.
- **`core`** (Java puro, **sem nenhum import `net.minecraft`/`net.minecraftforge`**): modelos, regras de estado, gerador, rank, recompensas e serialização JSON (Gson). É 100% testável com JUnit.
- **`mc`**: adaptadores finos que ligam o core aos eventos, persistência, rede e telas do Forge.

O servidor é a autoridade. O cliente só espelha o estado recebido por pacotes.

**Tech stack:** Minecraft 26.3 · Forge 66.0.x (MDK oficial) · Gradle (ForgeGradle) · Java na versão exigida pelo MDK · Gson (já incluso no MC) · JUnit 5 · Forge GameTest.

**Spec:** `docs/superpowers/specs/2026-10-12-vanilla-plus-missions-design.md`. Leia a spec inteira antes da Tarefa 1. Toda tarefa referencia seções dela (§).

## Restrições globais

- Mod ID `vpmissions`; pacote base `com.josebieco.vpmissions`.
- `com.josebieco.vpmissions.core..` não importa nada de `net.minecraft` nem de `net.minecraftforge` (verificado por teste na Tarefa 1).
- IDs de recurso no core são `String` no formato `namespace:path`. Tags começam com `#`.
- 1 dia de jogo = `24000` ticks de `level.getGameTime()` (nunca `dayTime`).
- Todo texto visível vem de `assets/vpmissions/lang/en_us.json` e `pt_br.json`. Chaves no formato `vpmissions.<área>.<nome>`.
- UI: só fonte, sprites de GUI, `ChatFormatting`, toasts e sons vanilla. A única textura nova é a do bloco `mission_board`.
- Toda ação vinda do cliente é revalidada no servidor (distância ≤ 8 blocos do emissor, oferta existe, vaga, rank, itens).
- **Antes de usar qualquer API do Forge/MC, consulte `docs/api-notes.md` (Tarefa 0).** Se a API não estiver lá, leia os fontes do Forge 66 descompilados pelo Gradle, adicione a entrada ao arquivo e só depois escreva o código. Não confie em memória de versões 1.20/1.21.
- Commits pequenos, um por tarefa no mínimo, com mensagens `feat:`/`test:`/`chore:`.

## Foco de revisão

1. **Corrida pela mesma oferta:** dois jogadores clicam Aceitar na mesma oferta no mesmo tick → só o primeiro recebe a missão; o segundo vê a mensagem `vpmissions.msg.offer_taken`. *(testes nas Tarefas 8 e 9)*
2. **Morte/respawn e troca de dimensão:** as missões ativas, o histórico e o rank sobrevivem à morte e à volta do End, e o HUD é ressincronizado. *(teste na Tarefa 7)*
3. **Modelo removido do datapack com missão ativa:** a missão continua rastreando e pode ser entregue. *(teste na Tarefa 3)*
4. **`/time set` ou dormir não altera prazos:** os prazos usam `gameTime`. Pular a noite não expira missões. *(teste na Tarefa 2)*
5. **Mudança de GUI scale/tamanho de janela:** o HUD nunca sai da tela (posição sempre limitada aos limites visíveis). *(teste na Tarefa 14)*

---

## Estrutura de arquivos

```
src/main/java/com/josebieco/vpmissions/
  VpMissions.java                      # @Mod, registro de tudo
  core/
    model/   Tier, Rank, MissionStatus, ObjectiveKind, IntRange, ObjectiveSpec,
             IssuerType, Issuer, Location, ItemReward, GrantedRewards,
             RewardSpec, MissionOffer, MissionInstance, OfferSource
    state/   PlayerMissionState, MissionStats, MissionService, TurnInResult,
             AcceptResult, ProgressChange, TurnInRules
    template/ MissionTemplate, TemplateParser, ParseResult, TemplateIndex
    gen/     MissionGenerator, OfferContext, OfferSeeds
    reward/  RewardCalculator
    json/    CoreJson                  # (de)serialização Gson de todo o core
  mc/
    config/  VpmServerConfig, VpmClientConfig
    registry/ VpmBlocks, VpmBlockEntities, VpmItems, VpmCreativeTab
    data/    MissionTemplateLoader, PlayerMissionAttachment, VillagerOffersAttachment,
             PlacedBlocksAttachment, Attachments
    board/   MissionBoardBlock, MissionBoardBlockEntity, OfferStore
    track/   TargetMatcher, ObjectiveTrackers, BossParticipation
    service/ ServerMissions (fachada MC→core), RewardGranter, ExpiryTicker, IssuerResolver
    net/     VpmNetwork + payloads/*
    command/ VpmCommands
    gametest/ VpmGameTests
  client/
    ClientMissionCache, VpmKeybinds, ClientEvents
    hud/     MissionHudOverlay, HudLayout, HudEditScreen
    screen/  MissionBoardScreen, JournalScreen, journal/*Tab
    toast/   MissionToast
src/main/resources/
  data/vpmissions/vpmissions/missions/*.json   # ≥ 40 modelos
  data/vpmissions/loot_table/rewards/{common,uncommon,rare,epic,legendary}.json
  data/vpmissions/recipe/mission_board.json
  assets/vpmissions/{blockstates,models,textures,lang}/...
src/test/java/com/josebieco/vpmissions/core/...   # JUnit
docs/api-notes.md
```

---

## Tarefa 0: Setup do projeto + notas de API (Fase 0)

**Arquivos:**
- Criar: projeto a partir do MDK do Forge 66.0.x (versão mais recente para 26.3), `docs/api-notes.md`, `.gitignore`
- Modificar: `gradle.properties` (`mod_id=vpmissions`, `mod_name=Vanilla Plus Missions`, `mod_group_id=com.josebieco.vpmissions`, `mod_authors=José Bieco`)

**Interfaces:**
- Produz: build funcional; `docs/api-notes.md` com uma seção por tópico abaixo, cada uma com nome da classe/método **verificado nos fontes** e um trecho mínimo que compila.

- [ ] **Passo 1:** baixar o MDK do Forge para 26.3 (66.0.x mais recente) em `https://files.minecraftforge.net`, extrair para a raiz do repositório, `git init`, adicionar `.gitignore` do MDK e fazer o primeiro commit.
- [ ] **Passo 2:** rodar `./gradlew build` → esperado `BUILD SUCCESSFUL`. Rodar `./gradlew runClient` → o jogo abre com o mod listado.
- [ ] **Passo 3:** configurar JUnit 5 no `build.gradle` (`testImplementation 'org.junit.jupiter:junit-jupiter:<versão atual>'`, `test { useJUnitPlatform() }`). Rodar `./gradlew test` → `BUILD SUCCESSFUL` (sem testes).
- [ ] **Passo 4:** escrever `docs/api-notes.md`. Para **cada** tópico, procurar nos fontes do Forge/MC (jar descompilado pelo ForgeGradle e exemplos do MDK) e registrar a classe, o método e um exemplo:
  1. Versão do Java exigida e nome atual de `ResourceLocation` (pode ter virado `Identifier`); mapeamentos/ofuscação usados.
  2. Registro de blocos, block entities, itens, aba criativa (`DeferredRegister` ou equivalente).
  3. **Registro customizado** (se necessário) e reload listener de datapack (`AddReloadListenerEvent` ou equivalente).
  4. Dados anexados a **jogador** (persistente + cópia na morte/`PlayerEvent.Clone`), **entidade** (villager) e **chunk**: capabilities ou attachments.
  5. Rede: canal/payloads, registro, envio S→C e C→S, execução na thread principal.
  6. Camadas de HUD (registro de overlay/GUI layer e ordem relativa ao scoreboard).
  7. `Screen`, `AbstractWidget`, sprites de GUI (`GuiGraphics.blitSprite` ou equivalente), sprites da tela de trocas e de advancements, toasts (`Toast`, `ToastManager`/`ToastComponent`).
  8. Config (`ForgeConfigSpec` ou equivalente; tipos client/server).
  9. Key mappings.
  10. Eventos: quebra de bloco, colocação de bloco, morte de entidade, dano, craft, pesca, reprodução, tick do jogador e do servidor, login/logout, mudança de dimensão, interação com entidade.
  11. Loot tables: rolar uma tabela por ID com `LootParams` para um jogador.
  12. Tags: testar se item/bloco/entidade/bioma está numa tag; estruturas: testar se a posição está dentro de uma estrutura.
  13. Comandos (Brigadier) e níveis de permissão.
  14. GameTest no Forge: anotação/registro, task `runGameTestServer`.
  15. Injeção em pools de jigsaw das vilas (existe API? senão, qual alvo de mixin).
- [ ] **Passo 5:** provar cada tópico com um "smoke test" temporário que compila (`./gradlew build` → sucesso). Depois apagar o código temporário e manter só os trechos no `api-notes.md`.
- [ ] **Passo 6:** commit `chore: forge 66 mdk setup + api notes`.

---

## Tarefa 1: Modelos do core

**Arquivos:**
- Criar: `core/model/*.java` (lista na estrutura)
- Teste: `src/test/java/.../core/model/RankTest.java`, `TierTest.java`, `CoreIsolationTest.java`

**Interfaces (produz):**
```java
enum Tier { COMMON, UNCOMMON, RARE, EPIC, LEGENDARY;
  String id();            // "common"...
  int rankPoints();       // 1,3,8,20,50
  IntRange defaultXp();   // 50–100,150–300,400–700,1000–1500,3000–5000
  int offerWeight();      // 50,25,15,7,3
  Tier lower();           // COMMON.lower() == null
  static Tier byId(String) }
enum Rank { NOVICE(0,2,COMMON), APPRENTICE(10,3,UNCOMMON), ADVENTURER(40,4,RARE),
            VETERAN(120,5,EPIC), HERO(300,6,LEGENDARY), LEGEND(600,6,LEGENDARY);
  int minPoints(); int maxActive(); Tier maxTier(); String id();
  static Rank forPoints(int points);
  static Rank minimumFor(Tier tier);   // primeiro rank cujo maxTier >= tier
  Rank next();                         // LEGEND.next() == null
  static Rank byId(String) }
enum MissionStatus { ACTIVE, READY_TO_TURN_IN, COMPLETED, CANCELLED, EXPIRED; boolean isClosed(); }
enum ObjectiveKind { COLLECT_ITEM, MINE_BLOCK, KILL_ENTITY, KILL_BOSS, VISIT, CRAFT_ITEM, FISH_ITEM, BREED_ANIMAL;
  String id();           // "collect_item"... (JSON usa "vpmissions:<id>")
  boolean cumulative();  // false só para COLLECT_ITEM
  static ObjectiveKind byId(String fullOrShortId) }
enum OfferSource { BOARD, VILLAGER }
enum IssuerType { BOARD, VILLAGER }
record IntRange(int min, int max) { int roll(java.util.random.RandomGenerator r); } // min<=max validado no construtor
record ObjectiveSpec(ObjectiveKind kind, String target, int count)
record Issuer(IssuerType type, String dimension, long packedPos, @Nullable UUID villagerUuid,
              @Nullable String villagerName, @Nullable String profession)
record Location(String dimension, long packedPos, String biome)
record ItemReward(String itemId, int count)
record GrantedRewards(int xp, List<ItemReward> items)
record RewardSpec(int xp, String lootTable)
record MissionOffer(UUID offerId, String templateId, ObjectiveSpec objective, Tier tier,
                    RewardSpec reward, long timeLimitTicks /* 0 = sem prazo */, Rank requiredRank)
final class MissionInstance  // mutável; campos de §9.2 da spec com getters/setters
```

- [ ] **Passo 1: testes que falham**
```java
@Test void rankForPoints() {
  assertEquals(Rank.NOVICE, Rank.forPoints(0));
  assertEquals(Rank.NOVICE, Rank.forPoints(9));
  assertEquals(Rank.APPRENTICE, Rank.forPoints(10));
  assertEquals(Rank.HERO, Rank.forPoints(599));
  assertEquals(Rank.LEGEND, Rank.forPoints(10_000)); }
@Test void minimumRankForTier() {
  assertEquals(Rank.NOVICE, Rank.minimumFor(Tier.COMMON));
  assertEquals(Rank.ADVENTURER, Rank.minimumFor(Tier.RARE));
  assertEquals(Rank.HERO, Rank.minimumFor(Tier.LEGENDARY)); }
@Test void tierValues() {
  assertEquals(20, Tier.EPIC.rankPoints());
  assertEquals(new IntRange(400, 700), Tier.RARE.defaultXp());
  assertEquals(100, Arrays.stream(Tier.values()).mapToInt(Tier::offerWeight).sum()); }
@Test void collectIsOnlyNonCumulative() {
  assertFalse(ObjectiveKind.COLLECT_ITEM.cumulative());
  assertTrue(ObjectiveKind.MINE_BLOCK.cumulative());
  assertEquals(ObjectiveKind.MINE_BLOCK, ObjectiveKind.byId("vpmissions:mine_block")); }
@Test void coreHasNoMinecraftImports() throws IOException {
  // percorre src/main/java/com/josebieco/vpmissions/core/** e falha se alguma linha começar com
  // "import net.minecraft" ou "import net.minecraftforge"
}
```
- [ ] **Passo 2:** `./gradlew test` → FALHA (classes não existem).
- [ ] **Passo 3:** implementar os tipos acima com os valores da spec (§6, §7).
- [ ] **Passo 4:** `./gradlew test` → PASSA.
- [ ] **Passo 5:** commit `feat(core): models, tiers and ranks`.

---

## Tarefa 2: Estado do jogador e regras de transição

**Arquivos:**
- Criar: `core/state/{PlayerMissionState, MissionStats, MissionService, AcceptResult, ProgressChange, TurnInResult, TurnInRules}.java`
- Teste: `src/test/java/.../core/state/MissionServiceTest.java`, `TurnInRulesTest.java`

**Interfaces:**
- Consome: Tarefa 1.
- Produz:
```java
final class PlayerMissionState {
  List<MissionInstance> active(); Deque<MissionInstance> history(); // mais recente primeiro
  int rankPoints(); Rank rank(); MissionStats stats(); }
final class MissionStats { int byStatus(MissionStatus); int completedByKind(ObjectiveKind);
  Map<String,Integer> bossesKilled(); }
enum AcceptResult { OK, NO_SLOT, RANK_TOO_LOW }
record ProgressChange(UUID missionId, int progress, MissionStatus status, boolean statusChanged)
record TurnInResult(Rank before, Rank after) { boolean rankedUp(); }
final class MissionService {
  MissionService(int maxHistory);
  AcceptResult canAccept(PlayerMissionState s, MissionOffer o);
  MissionInstance accept(PlayerMissionState s, MissionOffer o, Issuer issuer, long gameTime); // lança se canAccept != OK
  Optional<ProgressChange> addProgress(PlayerMissionState s, UUID id, int amount);   // cumulativos
  Optional<ProgressChange> setProgress(PlayerMissionState s, UUID id, int value);    // coleta
  TurnInResult turnIn(PlayerMissionState s, UUID id, GrantedRewards g, Location at, long gameTime, long epochMillis);
  boolean cancel(PlayerMissionState s, UUID id, long gameTime, long epochMillis);
  List<MissionInstance> expireDue(PlayerMissionState s, long gameTime, long epochMillis); }
final class TurnInRules {
  static boolean canTurnInAt(MissionInstance m, Issuer at, boolean originalVillagerReachable); }
```
Regras (§3): progresso limitado a `count`; cumulativo que chega a `count` → `READY_TO_TURN_IN` permanente; coleta com valor `< count` volta a `ACTIVE`; `turnIn` só a partir de `READY_TO_TURN_IN`; ao fechar, a missão sai de `active`, entra no início de `history`, e `history` é truncado em `maxHistory`; `turnIn` soma `tier.rankPoints()` e atualiza as estatísticas (`KILL_BOSS` incrementa `bossesKilled[target]`); `expireDue` usa `closedAtGameTime = deadline`; `deadline = acceptedAt + timeLimitTicks` quando `timeLimitTicks > 0`.

- [ ] **Passo 1: testes que falham** — um teste por regra, incluindo:
```java
@Test void acceptRespectsSlotsByRank()          // NOVICE com 2 ativas → NO_SLOT
@Test void acceptRejectsLowRank()               // oferta requiredRank=ADVENTURER, 0 pontos → RANK_TOO_LOW
@Test void cumulativeBecomesReadyAndStays()     // count 32: +40 → progress 32, READY; nada reverte
@Test void collectRevertsWhenItemsDropped()     // setProgress(32)→READY; setProgress(10)→ACTIVE
@Test void turnInOnlyWhenReady()                // ACTIVE → IllegalStateException
@Test void turnInMovesToHistoryAndAddsPoints()  // RARE → +8 pontos; history.peekFirst()==m; COMPLETED
@Test void turnInReportsRankUp()                // 9 pontos + COMMON(1) → before NOVICE, after APPRENTICE
@Test void historyTruncatedToMax()              // maxHistory=3, fecha 5 → size 3, mais recentes
@Test void statsNotTruncated()                  // após truncar, byStatus(COMPLETED)==5
@Test void expireUsesGameTimeDeadline()         // accept em t=1000, limite 48000; expireDue(49000) expira; closedAtGameTime==49000
@Test void noDeadlineNeverExpires()
@Test void sleepingOrTimeSetDoesNotExpire()     // Foco 4: expireDue(acceptedAt+23999) com limite 24000 → nada expira
@Test void cancelFromActiveOrReady()
```
`TurnInRulesTest`: missão de quadro aceita em qualquer `BOARD` e recusada em `VILLAGER`; missão de villager aceita no mesmo UUID, recusada em outro villager e aceita em `BOARD` só se `originalVillagerReachable == false`.
- [ ] **Passo 2:** `./gradlew test` → FALHA.
- [ ] **Passo 3:** implementar.
- [ ] **Passo 4:** `./gradlew test` → PASSA.
- [ ] **Passo 5:** commit `feat(core): mission state machine`.

---

## Tarefa 3: Modelos JSON (parser + índice)

**Arquivos:**
- Criar: `core/template/{MissionTemplate, TemplateParser, ParseResult, TemplateIndex}.java`
- Teste: `TemplateParserTest.java`, `TemplateIndexTest.java`, `src/test/resources/templates/*.json`

**Interfaces:**
- Produz:
```java
record MissionTemplate(String id, ObjectiveKind kind, String target, IntRange count, Tier tier,
  Set<OfferSource> sources, Set<String> professions, Rank minRank, int weight,
  @Nullable IntRange timeLimitDays, @Nullable IntRange xp, @Nullable String lootTable)
sealed interface ParseResult { record Ok(MissionTemplate t); record Error(String id, String reason); }
final class TemplateParser { static ParseResult parse(String id, com.google.gson.JsonObject json); }
final class TemplateIndex {
  static TemplateIndex of(Collection<MissionTemplate> ts);
  List<MissionTemplate> eligible(Tier tier, OfferSource src, @Nullable String profession);
  Optional<MissionTemplate> get(String id); int size(); }
```
Padrões e obrigatoriedade exatamente como na tabela da §5 (`sources` padrão `[board]`; `weight` padrão `10`; `minRank` padrão `Rank.minimumFor(tier)`). `eligible` para `VILLAGER` exige que a `profession` esteja em `professions`.

- [ ] **Passo 1: testes que falham:** `parsesFullExample` (o JSON da §5, com todos os campos conferidos); `appliesDefaults`; erros com motivo legível para: `tier` ausente, tipo de objetivo desconhecido, `count.min > count.max`, `villager` sem `professions`, `weight <= 0`; `eligibleFiltersBySourceAndProfession`.
- [ ] **Passo 2:** `./gradlew test` → FALHA.
- [ ] **Passo 3:** implementar com Gson.
- [ ] **Passo 4:** `./gradlew test` → PASSA.
- [ ] **Passo 5:** commit `feat(core): template parsing`.

> Foco de revisão 3: `MissionInstance` guarda `ObjectiveSpec` resolvido e `templateId`. Nenhum código de rastreio ou entrega consulta o `TemplateIndex`. Adicione a `MissionServiceTest` o teste `missionWorksWithoutTemplate` (aceitar, progredir e entregar sem nenhum índice).

---

## Tarefa 4: Gerador de ofertas

**Arquivos:**
- Criar: `core/gen/{MissionGenerator, OfferContext, OfferSeeds}.java`, `core/reward/RewardCalculator.java`
- Teste: `MissionGeneratorTest.java`, `RewardCalculatorTest.java`

**Interfaces:**
- Consome: `TemplateIndex`, modelos.
- Produz:
```java
record OfferContext(OfferSource source, @Nullable String profession, int villagerLevel /*1..5; 0 p/ quadro*/,
                    long seed, int slots)
final class OfferSeeds {
  static long cycle(long gameTime, int refreshDays);                  // gameTime / (refreshDays*24000)
  static long seed(long worldSeed, long issuerKey, long cycle); }     // issuerKey: pos.asLong() ou uuid.msb^lsb
final class MissionGenerator { static List<MissionOffer> generate(OfferContext ctx, TemplateIndex idx); }
final class RewardCalculator { static int finalXp(int baseXp, double multiplier); } // Math.round, mínimo 0
```
Algoritmo (§5): `Random r = new Random(ctx.seed())`. Para cada slot: sortear o tier pelos `offerWeight`. Limitar ao teto: em villager, nível 1→COMMON, 2→UNCOMMON, 3→RARE, 4–5→EPIC; LEGENDARY só em BOARD. Escolher o modelo por `weight` entre `eligible`; se vazio, `tier.lower()` até COMMON; se continuar vazio, pular o slot. Sortear `count`, `timeLimitDays*24000` e `xp` (`template.xp()` ou `tier.defaultXp()`). `offerId = new UUID(ctx.seed(), slotIndex)`. Não repetir o mesmo `templateId` no mesmo emissor enquanto houver alternativas.

- [ ] **Passo 1: testes que falham:** `sameSeedSameOffers`; `differentCycleDifferentOffers`; `villagerLevel1OnlyCommon` (1000 seeds); `legendaryNeverFromVillager`; `fallsBackToLowerTier` (índice só com COMMON e sorteio EPIC → COMMON); `emptyIndexReturnsEmpty`; `rollsWithinRanges`; `tierDistributionApproximatesWeights` (10 000 slots de quadro, cada tier ±3 pontos percentuais); `finalXpAppliesMultiplier` (`finalXp(100, 1.5) == 150`, `finalXp(100, -1) == 0`).
- [ ] **Passo 2:** `./gradlew test` → FALHA.
- [ ] **Passo 3:** implementar.
- [ ] **Passo 4:** `./gradlew test` → PASSA.
- [ ] **Passo 5:** commit `feat(core): deterministic offer generator`.

---

## Tarefa 5: Serialização JSON do core

**Arquivos:**
- Criar: `core/json/CoreJson.java`
- Teste: `CoreJsonTest.java`

**Interfaces (produz):**
```java
final class CoreJson {
  static JsonObject write(PlayerMissionState s);   static PlayerMissionState readState(JsonObject o);
  static JsonObject write(MissionOffer o);         static MissionOffer readOffer(JsonObject o);
  static JsonObject write(MissionInstance m);      static MissionInstance readInstance(JsonObject o);
  int SCHEMA_VERSION = 1; }  // gravado em "v"; leitura de versão desconhecida → estado vazio + log
```
Decisão: a persistência (NBT) e a rede guardam/enviam o JSON do core como **string**. Isso tem um custo pequeno de tamanho, mas dá uma única forma de serialização, testável sem o jogo.

- [ ] **Passo 1: testes que falham:** `stateRoundTrip` (estado com 2 ativas, 3 no histórico com `granted`/`closedLocation`, estatísticas e pontos → `readState(write(s))` igual campo a campo); `offerRoundTrip`; `nullableFieldsRoundTrip`; `unknownVersionYieldsEmptyState`.
- [ ] **Passo 2–4:** FALHA → implementar → PASSA.
- [ ] **Passo 5:** commit `feat(core): json serialization`.

---

## Tarefa 6: Bootstrap do mod, configs e registro

**Arquivos:**
- Criar: `VpMissions.java`, `mc/config/VpmServerConfig.java`, `mc/config/VpmClientConfig.java`, `mc/registry/*`
- Modificar: `src/main/resources/META-INF/mods.toml` (descrição, autor, licença)

**Interfaces (produz):**
- `VpmServerConfig`: `boardOfferCount=4 (1..8)`, `offerRefreshDays=2 (1..30)`, `xpMultiplier=1.0 (0..10)`, `maxHistory=200 (10..2000)`, `ignorePlayerPlaced=true`, `enableBossMissions=true`, `bossParticipationRadius=128 (16..512)`.
- `VpmClientConfig`: `hudEnabled=true`, `hudAnchor=TOP_RIGHT` (enum `HudAnchor` com 9 valores), `hudOffsetX=0`, `hudOffsetY=0`, `hudCompact=false`, `hudMaxLines=5 (1..10)`, `hudShowTitle=true`.
- `VpmBlocks.MISSION_BOARD`, `VpmBlockEntities.MISSION_BOARD`, `VpmItems.MISSION_BOARD` (BlockItem); o item aparece na aba "Blocos funcionais" vanilla (não criar aba própria).

- [ ] **Passo 1:** implementar seguindo `docs/api-notes.md` §2 e §8 (o bloco pode ser provisório; a lógica entra na Tarefa 8).
- [ ] **Passo 2:** `./gradlew runClient` → o mundo abre, o item está na aba criativa, os arquivos `config/vpmissions-*.toml` são gerados com os padrões acima.
- [ ] **Passo 3:** commit `feat: mod bootstrap, configs and registry`.

---

## Tarefa 7: Carregador de modelos e dados anexados

**Arquivos:**
- Criar: `mc/data/{MissionTemplateLoader, PlayerMissionAttachment, VillagerOffersAttachment, PlacedBlocksAttachment, Attachments}.java`, `mc/service/ServerMissions.java`
- Criar (temporário, substituído na Tarefa 17): `data/vpmissions/vpmissions/missions/test_mine_iron.json` (exemplo da §5)
- Teste: `mc/gametest/VpmGameTests.java` (primeiros testes)

**Interfaces:**
- Consome: core inteiro; `docs/api-notes.md` §3, §4, §14.
- Produz:
```java
final class MissionTemplateLoader { static TemplateIndex current(); }  // atualizado no /reload; loga WARN por ParseResult.Error
final class ServerMissions {   // fachada única que o resto da camada mc usa
  static PlayerMissionState state(ServerPlayer p);
  static MissionService service();                        // com maxHistory da config
  static void markDirtyAndSync(ServerPlayer p);           // full sync (Tarefa 9 liga a rede)
  static void sendDelta(ServerPlayer p, ProgressChange c); }
```
- `PlayerMissionAttachment`: `PlayerMissionState` salvo como string JSON (`CoreJson`), persistente, **copiado no clone de morte e na volta do End**.
- `VillagerOffersAttachment`: `List<MissionOffer>` + `long cycle`.
- `PlacedBlocksAttachment` (chunk): `LongSet` de posições colocadas por jogador.

- [ ] **Passo 1: GameTests que falham:** `stateSurvivesDeath` (dá uma missão via `ServerMissions`, mata o jogador simulado, verifica após o respawn) e `templatesLoaded` (`MissionTemplateLoader.current().get("vpmissions:test_mine_iron")` presente).
- [ ] **Passo 2:** `./gradlew runGameTestServer` → FALHA.
- [ ] **Passo 3:** implementar.
- [ ] **Passo 4:** `./gradlew runGameTestServer` → PASSA. Teste manual: entrar no End e voltar pelo portal de saída → as missões continuam lá.
- [ ] **Passo 5:** commit `feat: template loader and attachments`.

---

## Tarefa 8: Bloco Quadro de Missões e ofertas

**Arquivos:**
- Criar: `mc/board/{MissionBoardBlock, MissionBoardBlockEntity, OfferStore}.java`, `mc/service/IssuerResolver.java`, blockstate/modelos/textura (16×16, madeira + papéis), `data/vpmissions/recipe/mission_board.json`, entradas de lang
- Teste: GameTests

**Interfaces:**
- Produz:
```java
final class OfferStore {   // abstrai quadro e villager
  static List<MissionOffer> offersFor(ServerLevel l, Issuer issuer);   // gera/renova pelo ciclo atual
  static boolean take(ServerLevel l, Issuer issuer, UUID offerId); }   // remove; false se já foi tirada
final class IssuerResolver {
  static Issuer board(ServerLevel l, BlockPos pos);
  static Optional<Issuer> villager(Villager v);  // vazio p/ nitwit, desempregado, filhote
  static boolean villagerReachable(ServerLevel l, UUID uuid); }  // carregado e vivo
```
- Bloco: pode ser colocado no chão ou na parede (como placa), com propriedade `FACING`. Clique direito → `OfferStore.offersFor` + abrir a tela (pacote na Tarefa 9). Villager: **Shift + clique direito** abre missões; clique normal continua abrindo as trocas.
- Número de ofertas: quadro = `boardOfferCount`; villager = 1 no nível 1, 2 nos níveis ≥ 2.
- Receita moldada: `PPP / WBW / WWW` (P=`minecraft:paper`, B=`minecraft:book`, W=`#minecraft:planks`).

- [ ] **Passo 1: GameTests que falham:** `boardOffersStableWithinCycle`; `boardOffersRefreshNextCycle` (avança `gameTime` em `2*24000`); `takeIsAtomic` (Foco 1: duas chamadas `take` com o mesmo `offerId` → `true`, depois `false`); `nitwitHasNoOffers`.
- [ ] **Passo 2–4:** FALHA → implementar → PASSA.
- [ ] **Passo 5:** teste manual: criar o bloco pela receita, colocá-lo na parede e no chão.
- [ ] **Passo 6:** commit `feat: mission board block and offer store`.

---

## Tarefa 9: Rede e cache do cliente

**Arquivos:**
- Criar: `mc/net/VpmNetwork.java`, `mc/net/payloads/*` (um por linha da tabela §9.3), `client/ClientMissionCache.java`

**Interfaces:**
- Produz: os payloads da §9.3 com os nomes exatos `SyncActiveMissions`, `MissionDelta`, `SyncRank`, `OpenBoardScreen`, `HistoryPage`, `AcceptOffer`, `TurnIn`, `CancelMission`, `RequestHistory`. Corpo em JSON do core quando houver estruturas.
- `ClientMissionCache`: `List<MissionInstance> active()`, `int rankPoints()`, `Rank rank()`, `void apply(...)` por payload, listener `onChange(Runnable)`.
- Handlers C→S chamam o `MissionService` só depois de validar (Restrições globais). Falhas enviam mensagem de sistema traduzida: `vpmissions.msg.offer_taken`, `.no_slot`, `.rank_too_low`, `.too_far`, `.missing_items`, `.wrong_issuer`.
- Sync completo no login, respawn e troca de dimensão. Deltas agrupados no máximo 1×/tick por jogador.
- `HistoryPage`: 20 itens por página; o filtro é `status` (`COMPLETED` ou `CANCELLED+EXPIRED`) + texto de busca aplicado no servidor sobre o nome traduzível do alvo.

- [ ] **Passo 1: GameTest que falha:** `acceptViaHandlerValidates` (chama o handler de `AcceptOffer` com o jogador a 20 blocos → nenhuma missão; a 3 blocos → 1 missão; mesmo `offerId` de novo → `offer_taken`).
- [ ] **Passo 2–4:** FALHA → implementar → PASSA.
- [ ] **Passo 5:** teste manual com `runServer` + 2 clientes (`runClient` com nomes diferentes): aceitar a mesma oferta nos dois → só um recebe.
- [ ] **Passo 6:** commit `feat: networking and client cache`.

---

## Tarefa 10: Rastreadores de objetivos

**Arquivos:**
- Criar: `mc/track/{TargetMatcher, ObjectiveTrackers, BossParticipation}.java`

**Interfaces:**
- Produz:
```java
final class TargetMatcher {  // "#ns:tag" ou "ns:id"
  static boolean matchesItem(String target, ItemStack s);
  static boolean matchesBlock(String target, BlockState b);
  static boolean matchesEntity(String target, EntityType<?> t);
  static boolean matchesBiome(String target, Holder<Biome> b);
  static boolean insideStructure(String target, ServerLevel l, BlockPos p); }
final class BossParticipation {   // §4: dano nos últimos 30 s (600 ticks) + raio da config
  static void recordDamage(LivingEntity boss, ServerPlayer p, long gameTime);
  static List<ServerPlayer> participants(LivingEntity boss, long gameTime, int radius); }
```
- Mapeamento evento → objetivo (§4): quebra de bloco → `MINE_BLOCK` (ignora posições em `PlacedBlocksAttachment` se `ignorePlayerPlaced`); colocação de bloco → registrar a posição **só** se o bloco é alvo de algum modelo `MINE_BLOCK` carregado; morte com golpe final do jogador ou do projétil dele → `KILL_ENTITY`; morte de chefe → `KILL_BOSS` para cada participante; craft → `CRAFT_ITEM` (quantidade do resultado, contando shift-click); pesca → `FISH_ITEM`; filhote nascido → `BREED_ANIMAL` para o jogador que causou a reprodução; tick do jogador a cada 20 → `COLLECT_ITEM` via `setProgress` contando **só o inventário principal + hotbar + mão secundária** (não conta itens dentro de shulker ou bundle); tick a cada 40 → `VISIT`.
- `ServerMissions.sendDelta` após cada `ProgressChange`; toast "pronta para entregar" quando `statusChanged && status == READY_TO_TURN_IN`.

- [ ] **Passo 1: GameTests que falham:** `mineCountsNaturalOre`; `minePlacedOreDoesNotCount`; `killCountsOnlyPlayerFinalBlow`; `collectTracksInventoryAndReverts`; `collectIgnoresShulkerContents`; `craftCountsShiftClick`; `bossCreditsAllParticipantsInRadius` (Wither com 2 jogadores a 50 blocos e 1 a 200 → 2 creditados); `visitBiome`.
- [ ] **Passo 2–4:** FALHA → implementar → PASSA.
- [ ] **Passo 5:** commit `feat: objective trackers`.

---

## Tarefa 11: Entrega, recompensas e expiração

**Arquivos:**
- Criar: `mc/service/{RewardGranter, ExpiryTicker}.java`, `data/vpmissions/loot_table/rewards/*.json` (5 tabelas)

**Interfaces:**
- Produz:
```java
final class RewardGranter {
  static GrantedRewards grant(ServerPlayer p, MissionInstance m);  // XP = RewardCalculator.finalXp(...)
}                                                                    // rola loot table; inventário ou drop aos pés
final class ExpiryTicker { /* a cada 100 ticks e no login: service().expireDue(...) + toast + sync */ }
```
- Fluxo do `TurnIn` (handler da Tarefa 9): validar `TurnInRules.canTurnInAt(m, issuerAtual, IssuerResolver.villagerReachable(...))`; para `COLLECT_ITEM`, remover `count` itens e falhar com `missing_items` se faltar; `grant`; `service().turnIn(...)` com `Location(dimensão, pos do jogador, bioma)` + `gameTime` + `System.currentTimeMillis()`; toast de entrega; toast de rank se `rankedUp()`; sons `ENTITY_EXPERIENCE_ORB_PICKUP` (entrega) e `UI_TOAST_CHALLENGE_COMPLETE` (rank).
- Loot tables (só itens vanilla, §6). Elytra e totem só em `legendary`. Netherite só em `epic` e `legendary`.

- [ ] **Passo 1: GameTests que falham:** `turnInGrantsXpAndItems`; `turnInCollectConsumesItems`; `turnInFullInventoryDrops`; `villagerMissionAtOtherVillagerRejected`; `expiresAfterDeadline` (avança `gameTime`); `expiresOnLoginWhenOfflinePastDeadline`.
- [ ] **Passo 2–4:** FALHA → implementar → PASSA.
- [ ] **Passo 5:** commit `feat: turn-in, rewards and expiry`.

---

## Tarefa 12: Comandos de administração

**Arquivos:** criar `mc/command/VpmCommands.java`

- Produz exatamente (§9.5, permissão 2): `/vpmissions give <player> <template>`, `complete <player> <missionId>` (põe em `READY_TO_TURN_IN`), `reset <player>`, `rank set <player> <points>`, `refresh <pos>`. Sugestões (autocomplete) para `template` e `missionId`.
- [ ] **Passo 1: GameTest que falha:** `giveAndCompleteCommands`.
- [ ] **Passo 2–4:** FALHA → implementar → PASSA.
- [ ] **Passo 5:** commit `feat: admin commands`.

---

## Tarefa 13: Tela do Quadro / Villager

**Arquivos:** criar `client/screen/MissionBoardScreen.java`

- Layout da tela de trocas vanilla (mesmo tamanho e sprites, consultar `api-notes` §7). À esquerda, lista rolável de ofertas: ícone do alvo + nome + cor do tier (COMMON `WHITE`, UNCOMMON `GREEN`, RARE `AQUA`, EPIC `LIGHT_PURPLE`, LEGENDARY `GOLD`). À direita, objetivo, quantidade, prazo em dias, tier, XP e grade de itens possíveis da loot table (tooltip vanilla).
- Ofertas com `requiredRank` acima do rank do jogador aparecem com o sprite de cadeado vanilla e o tooltip `vpmissions.board.requires_rank`.
- Botões: **Aceitar** (desabilitado com tooltip quando `canAccept != OK`) e uma seção **Entregar** com as missões que podem ser entregues neste emissor.
- Ícone do alvo: item/bloco → o próprio item; entidade → ovo de spawn (sem ovo → `minecraft:skeleton_skull`); bioma → `minecraft:compass`; estrutura → `minecraft:filled_map`; tag → primeiro elemento da tag.
- [ ] **Passo 1:** implementar. A prévia da loot table vem no `OpenBoardScreen` como lista de itens possíveis calculada no servidor.
- [ ] **Passo 2:** teste manual: abrir quadro e villager; aceitar; entregar; GUI scale 1–4; pt_br e en_us.
- [ ] **Passo 3:** commit `feat: board screen`.

---

## Tarefa 14: HUD de missões + toasts + teclas

**Arquivos:** criar `client/hud/{MissionHudOverlay, HudLayout}.java`, `client/toast/MissionToast.java`, `client/VpmKeybinds.java`
**Teste:** `src/test/java/.../client/hud/HudLayoutTest.java` (`HudLayout` é Java puro)

**Interfaces:**
```java
final class HudLayout {  // puro, testável
  static Rect place(HudAnchor a, int offX, int offY, int panelW, int panelH, int screenW, int screenH);
  // sempre limitado a [0, screenW-panelW] × [0, screenH-panelH]
  static HudAnchor nearestAnchor(int panelX, int panelY, int panelW, int panelH, int screenW, int screenH); }
record Rect(int x, int y, int w, int h)
```
- Visual (§8.1): fundo `0x4C000000`, ou a mesma cor do scoreboard se for diferente (conferir em `api-notes` §6/§7); fonte padrão; título opcional `vpmissions.hud.title`. Linha = ícone 16px (escala 0.5 no modo compacto) + descrição + `atual/total`. Cores: ACTIVE `WHITE`, READY `GREEN`, menos de 24000 ticks restantes `YELLOW`. Mostra até `hudMaxLines`; se houver mais, aparece a linha `+N`.
- Oculto quando: `hudEnabled=false`, F1, tela de debug aberta ou qualquer `Screen` aberta. Camada registrada logo **abaixo** do scoreboard.
- Teclas: `vpmissions.key.journal` = `J`; `vpmissions.key.toggle_hud` = sem atalho. Categoria `vpmissions.key.category`.
- `MissionToast`: sprite e layout do toast de advancement; tipos `ACCEPTED`, `READY`, `TURNED_IN`, `EXPIRED`, `RANK_UP`.

- [ ] **Passo 1: testes que falham (Foco 5):** `placeClampsInsideScreen` (deslocamento enorme → painel dentro da tela); `placeRespectsAnchor` (TOP_RIGHT, offset 0 → `x == screenW - w`); `nearestAnchorPicksCorner`; `shrinkingScreenKeepsPanelVisible` (o mesmo layout em 1920×1080 e 320×240 fica dentro da tela).
- [ ] **Passo 2–4:** FALHA → implementar → PASSA.
- [ ] **Passo 5:** teste manual: as 9 âncoras, GUI scale 1–4, F1, F3, com scoreboard e bossbar ativos.
- [ ] **Passo 6:** commit `feat: vanilla-style mission HUD and toasts`.

---

## Tarefa 15: Tela de edição do HUD

**Arquivos:** criar `client/hud/HudEditScreen.java`

- Mostra o painel com dados de exemplo (ou as missões reais, se houver). Arrastar com o mouse move o painel; ao soltar, `HudLayout.nearestAnchor` + deslocamento são salvos na config do cliente. Botões vanilla: **Concluído**, **Restaurar padrão** (TOP_RIGHT, 0, 0), alternar **Compacto** e **Título**.
- Acessível pelo botão "Editar HUD" do Diário e pela tela de config do mod (lista de mods).
- [ ] **Passo 1:** implementar.
- [ ] **Passo 2:** teste manual: arrastar para cada canto, reiniciar o jogo e conferir que a posição persiste; mudar a GUI scale e conferir que o painel continua visível.
- [ ] **Passo 3:** commit `feat: HUD edit screen`.

---

## Tarefa 16: Diário de Missões

**Arquivos:** criar `client/screen/JournalScreen.java`, `client/screen/journal/{ActiveTab, CompletedTab, ClosedTab, StatsTab}.java`

- Fundo e abas laterais no estilo da tela de Advancements (§8.4), abrindo pela tecla `J`.
- **Ativas** (do `ClientMissionCache`): progresso, prazo restante em dias/horas de jogo, emissor, coordenadas de origem, botão **Cancelar** com `ConfirmScreen` vanilla.
- **Concluídas** e **Canceladas/Expiradas** (via `RequestHistory`/`HistoryPage`, 20 por página): ícones das recompensas, `Dia N` (gameTime/24000 + 1) e data real formatada no locale do cliente, local (dimensão + XYZ + bioma traduzido), emissor (`Quadro de Missões` ou nome/profissão do villager).
- **Estatísticas**: rank atual, barra até o próximo rank com o sprite da barra de XP, totais por status e por tipo, chefes derrotados.
- Busca com `EditBox` estilo criativo (envia `RequestHistory` 300 ms após parar de digitar). Botão **Editar HUD**.
- [ ] **Passo 1:** implementar.
- [ ] **Passo 2:** teste manual: popular com `/vpmissions give` + `complete` + entrega/cancelamento, e conferir paginação, busca e os dois idiomas.
- [ ] **Passo 3:** commit `feat: mission journal`.

---

## Tarefa 17: Conteúdo — modelos, loot e idiomas

**Arquivos:**
- Criar: `data/vpmissions/vpmissions/missions/*.json` (≥ 40). Remover `test_mine_iron.json`, mantendo uma cópia equivalente com nome definitivo.
- Completar: `lang/en_us.json`, `lang/pt_br.json`
- Teste: `src/test/java/.../content/BundledTemplatesTest.java`

- Cobertura mínima: **2 modelos por profissão vanilla** (armorer, butcher, cartographer, cleric, farmer, fisherman, fletcher, leatherworker, librarian, mason, shepherd, toolsmith, weaponsmith = 26); **10 de quadro** gerais, cobrindo todos os `ObjectiveKind`; **4 de chefe** `legendary`, só `board` (`minecraft:ender_dragon`, `minecraft:wither`, `minecraft:warden`, `minecraft:elder_guardian`). Pelo menos 3 modelos por tier.
- Os modelos de chefe são ignorados pelo gerador quando `enableBossMissions=false` (filtro aplicado em `OfferStore`).
- [ ] **Passo 1: teste que falha:** `BundledTemplatesTest` lê todos os JSON de `src/main/resources/data/vpmissions/vpmissions/missions` com `TemplateParser` → 0 erros, ≥ 40 modelos, cada profissão com ≥ 2, cada tier com ≥ 3, cada `ObjectiveKind` presente. Teste extra: todas as chaves de `en_us.json` existem em `pt_br.json` e vice-versa.
- [ ] **Passo 2–4:** FALHA → escrever o conteúdo → PASSA.
- [ ] **Passo 5:** commit `feat: bundled missions, loot and translations`.

---

## Tarefa 18: Quadro gerado nas vilas

**Arquivos:** seguir a decisão registrada em `docs/api-notes.md` §15 (evento/API de pool ou mixin mínimo)

- Adicionar uma peça (`.nbt` com o quadro + base de madeira) aos pools de centro/rua das vilas plains, desert, savanna, taiga e snowy, com peso que resulte em ~1 quadro por vila.
- [ ] **Passo 1:** implementar.
- [ ] **Passo 2:** teste manual: `/locate structure minecraft:village_plains` em 5 mundos novos (um por tipo) e conferir que o quadro aparece e funciona.
- [ ] **Passo 3:** commit `feat: mission board in villages`.

---

## Tarefa 19: QA final e release

- [ ] **Passo 1:** `./gradlew test runGameTestServer build` → tudo passa.
- [ ] **Passo 2:** checklist manual (spec §12) num **servidor dedicado** (`runServer`) com 2 clientes: aceitar/entregar/cancelar/expirar; Dragão em grupo; morte e volta do End; `/reload` removendo um modelo com missão ativa; HUD nas 9 âncoras; pt_br/en_us; GUI scale 1–4.
- [ ] **Passo 3:** abrir um mundo vanilla existente com o mod e conferir que não há crash nem erro no log.
- [ ] **Passo 4:** `README.md` com descrição, como criar missões por datapack (formato da §5) e comandos.
- [ ] **Passo 5:** commit `chore: release 1.0.0` e tag `v1.0.0`.
