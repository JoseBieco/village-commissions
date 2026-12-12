# Notas de API — Forge 66.0.9 / Minecraft 26.3

> **Fonte da verdade para as Tarefas 1+.** Tudo aqui foi lido nos fontes reais e **compilado** num
> smoke test temporário (Tarefa 0). Os tópicos marcados **[runtime ✔]** também foram executados com
> sucesso em `./gradlew runGameTestServer`. Se precisar de uma API que não está aqui, leia os fontes
> (ver "Onde estão os fontes") e acrescente uma seção antes de usar.
>
> Este arquivo vale para a versão do MC do branch em que está (ver `gradle.properties`). Ao portar,
> atualize-o no lugar e registre as mudanças em `docs/porting.md`.

## Onde estão os fontes

| O quê | Caminho |
|---|---|
| MC 26.3 + patches do Forge + classes `net.minecraftforge.*` (fontes `.java`) | `~/.gradle/caches/minecraftforge/forgegradle/mavenizer/caches/forge/net/minecraftforge/forge/26.3-66.0.9/injected-sources.jar` (7 938 arquivos) |
| Só os fontes do Forge | `~/.gradle/caches/minecraftforge/forgegradle/mavenizer/caches/maven/forge/net/minecraftforge/forge/26.3-66.0.9/forge-26.3-66.0.9-sources.jar` |
| FML (`@Mod`, `FMLJavaModLoadingContext`, `ModConfig`, `ObfuscationReflectionHelper`) — só `.class`, usar `javap` | `.../caches/maven/forge/net/minecraftforge/{fmlcore,fmlloader,javafmllanguage}/26.3-66.0.9/*.jar` |
| EventBus 7 (`EventBus`, `CancellableEventBus`, `Priority`) — só `.class` | `.../caches/maven/forge/net/minecraftforge/eventbus/7.0.6/eventbus-7.0.6.jar` |
| Configs de run do userdev (`gameTestServer` etc.) | `config.json` dentro de `forge-26.3-66.0.9-userdev.jar` |

Para `javap` use o JDK 25 provisionado: `~/.gradle/jdks/eclipse_adoptium-25-amd64-windows.2/bin/javap` (o JDK 21 local não lê classes v69). No Git Bash passe caminhos com `cygpath -w`.

## Mudanças grandes em relação a 1.20/1.21 (leia primeiro)

| Antes (1.20/1.21) | Agora (26.3 / Forge 66) |
|---|---|
| `ResourceLocation` | `net.minecraft.resources.Identifier` |
| `MinecraftForge.EVENT_BUS.register(...)` / `IEventBus` | **EventBus 7**: cada evento tem `public static final EventBus<E> BUS` (ou `CancellableEventBus`); `Evento.BUS.addListener(...)`. Eventos de mod: `Evento.getBus(modBusGroup)` |
| `@Cancelable` + `event.setCanceled(true)` | Listener `Predicate<E>` que **retorna `true` para cancelar**; monitor = `ObjBooleanBiConsumer<E>` `(e, cancelled) -> ...` |
| `GuiGraphics`, `render(...)`, `renderWidget(...)` | `GuiGraphicsExtractor`, `extractRenderState(...)`, `extractWidgetRenderState(...)`; `drawString` → `text(...)`, `renderItem` → `item(...)` |
| `Minecraft.screen` / `mc.setScreen(...)` | `mc.gui.screen()` / `mc.gui.setScreen(...)` (classe `net.minecraft.client.gui.Gui`) |
| `Gui` (HUD) | `net.minecraft.client.gui.Hud`, acessível como `mc.gui.hud` |
| `mc.getToasts()` | `mc.gui.toastManager()` (`ToastManager`) |
| `RegisterGuiOverlaysEvent` | `AddGuiOverlayLayersEvent` + `ForgeLayeredDraw` |
| `load(CompoundTag)` / `saveAdditional(CompoundTag)` em BlockEntity | `loadAdditional(ValueInput)` / `saveAdditional(ValueOutput)` |
| `SavedData.Factory` | `SavedDataType<T>(Identifier, Supplier<T>, Codec<T>, DataFixTypes)` |
| `PlayerInteractEvent.EntityInteract` | **removido**; só existe `EntityInteractSpecific` |
| `Commands.hasPermission(2)` int | `Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)` (`PermissionCheck`) |
| Ofuscação/SRG/refmap | **Não existe**: MC 26.x é distribuído sem ofuscação; mapeamento `official-26.3` (Mojang); nomes de campos/métodos em runtime = nomes do fonte |
| `@GameTest`/`@GameTestHolder` do Forge | Anotação `net.minecraftforge.gametest.GameTest` existe **mas não é descoberta** em 66.0.9. Use o registro vanilla `Registries.TEST_FUNCTION` + JSON `test_instance` (tópico 14) |
| Códigos de tecla GLFW (`GLFW.GLFW_KEY_J`) | `com.mojang.blaze3d.platform.InputConstants.KEY_J` (valor 13 — não é mais GLFW!); LWJGL GLFW **não está** no classpath de compilação |

---

## 1. Java, `Identifier`, mapeamentos

- **Java 25** (`java.toolchain.languageVersion = JavaLanguageVersion.of(25)` no `build.gradle`; `version.json` do MC 26.3: `"java_version": 25`). O Gradle provisiona o JDK 25 via foojay (`~/.gradle/jdks/eclipse_adoptium-25-...`). Sintaxe Java 25 disponível (o próprio MC usa `_` como parâmetro não usado, `switch` com padrões).
- `ResourceLocation` **não existe**. Classe: `net.minecraft.resources.Identifier` (fonte: `net/minecraft/resources/Identifier.java`).
  - `Identifier.fromNamespaceAndPath(ns, path)`, `Identifier.parse("ns:path")`, `Identifier.tryParse(s)` (nullable), `Identifier.withDefaultNamespace(path)`, `getNamespace()`, `getPath()`, `withPrefix/withSuffix/withPath`.
  - `Identifier.CODEC`, `Identifier.STREAM_CODEC`.
- Mapeamentos: `official-26.3` (log do Mavenizer: `Using Mappings: official-26.3`, `srg2names[Empty]`). Não há reobfuscação nem refmap; reflexão por nome do fonte funciona em runtime (provado no tópico 15).
- Anotações de nulidade usadas pelo MC/Forge: `org.jspecify.annotations.Nullable` (e `org.jetbrains.annotations` em partes do Forge).
- `ResourceKey.create(Registries.X, identifier)`; `TagKey.create(Registries.X, identifier)`.

```java
Identifier id = Identifier.fromNamespaceAndPath("vpmissions", "mission_board");
Identifier parsed = Identifier.parse("minecraft:iron_ingot");
```

## 2. Registro: blocos, block entities, itens, aba criativa

Fontes: `net/minecraftforge/registries/DeferredRegister.java`, `ForgeRegistries.java`, `RegistryObject.java`, `net/minecraft/world/level/block/entity/BlockEntityType.java`, `BlockEntity.java`, `BaseEntityBlock.java`, `EntityBlock.java`, `state/BlockBehaviour.java`, `item/CreativeModeTab.java`.

- `DeferredRegister.create(ForgeRegistries.BLOCKS | ITEMS | BLOCK_ENTITY_TYPES, MODID)` ou `DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID)` (qualquer `ResourceKey<Registry<T>>` vanilla funciona, inclusive `Registries.TEST_FUNCTION`).
- `register(name, supplier)` → `RegistryObject<T>`; `DEFERRED.key(name)` → `ResourceKey<T>` (obrigatório em `Properties.setId(...)`).
- `DEFERRED.register(BusGroup modBusGroup)` no construtor do mod (`context.getModBusGroup()`).
- **Propriedades exigem id**: `BlockBehaviour.Properties.of().setId(BLOCKS.key("x"))`, `new Item.Properties().setId(ITEMS.key("x"))`.
- `BlockEntityType` tem construtor público: `new BlockEntityType<>(BlockEntitySupplier, Set<Block>)` (não há mais `Builder`).
- `BaseEntityBlock` **não** exige `codec()`. Interação: sobrescrever `protected InteractionResult useWithoutItem(BlockState, Level, BlockPos, Player, BlockHitResult)` (e `useItemOn(ItemStack, BlockState, Level, BlockPos, Player, InteractionHand, BlockHitResult)`).
- BlockEntity: `protected void saveAdditional(ValueOutput)` / `protected void loadAdditional(ValueInput)` (fonte `BlockEntity.java:96/109`). `ValueOutput.putInt/putString/store(name, codec, value)`; `ValueInput.getIntOr(name, def)`, `read(name, codec)` → `Optional`. Sync: `getUpdatePacket()`, `getUpdateTag(HolderLookup.Provider)`.
- Ticker: `EntityBlock.getTicker(Level, BlockState, BlockEntityType<T>)`; helper `BaseEntityBlock.createTickerHelper(actual, expected, ticker)`.
- Aba criativa: `CreativeModeTab.builder().title(...).icon(() -> stack).displayItems((params, output) -> output.accept(item)).build()`. Para abas vanilla: `BuildCreativeModeTabContentsEvent.BUS.addListener(e -> { if (e.getTabKey() == CreativeModeTabs.X) e.accept(item); })` (exemplo do MDK).

```java
public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MODID);
public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

public static final RegistryObject<Block> BOARD = BLOCKS.register("mission_board",
    () -> new MissionBoardBlock(BlockBehaviour.Properties.of().setId(BLOCKS.key("mission_board")).strength(1.5f)));
public static final RegistryObject<Item> BOARD_ITEM = ITEMS.register("mission_board",
    () -> new BlockItem(BOARD.get(), new Item.Properties().setId(ITEMS.key("mission_board"))));
public static final RegistryObject<BlockEntityType<MissionBoardBlockEntity>> BOARD_BE = BLOCK_ENTITIES.register("mission_board",
    () -> new BlockEntityType<>(MissionBoardBlockEntity::new, Set.of(BOARD.get())));
public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
    .title(Component.translatable("itemGroup.vpmissions"))
    .icon(() -> new ItemStack(BOARD_ITEM.get()))
    .displayItems((params, output) -> output.accept(BOARD_ITEM.get()))
    .build());

// no construtor do @Mod:
BusGroup modBus = context.getModBusGroup();
BLOCKS.register(modBus); ITEMS.register(modBus); BLOCK_ENTITIES.register(modBus); TABS.register(modBus);

// BlockEntity
@Override protected void saveAdditional(ValueOutput out) { super.saveAdditional(out); out.putInt("cycle", cycle); }
@Override protected void loadAdditional(ValueInput in) { super.loadAdditional(in); cycle = in.getIntOr("cycle", 0); }

// Block
@Override
protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
    if (!level.isClientSide() && player instanceof ServerPlayer sp) { /* abrir tela via pacote */ }
    return InteractionResult.SUCCESS;
}
```

- **[runtime ✔ Tarefa 8] Bloco tipo placa (chão/parede)** (fontes `WallSignBlock`, `StandingSignBlock`, `Block.java:155-191`, `Shapes.java:404`, `EnumProperty.java:84`): `EnumProperty.create("face", AttachFace.class, AttachFace.FLOOR, AttachFace.WALL)` (subconjunto de valores) + `HorizontalDirectionalBlock.FACING`; `registerDefaultState(...)` + `createBlockStateDefinition(builder)`. Formas: `Shapes.rotateHorizontal(Block.box(...))` → `Map<Direction, VoxelShape>` a partir da forma NORTH. Sobrevivência: `protected boolean canSurvive(BlockState, LevelReader, BlockPos)` (placas usam `getBlockState(...).isSolid()`); soltar ao perder apoio: `protected BlockState updateShape(BlockState, LevelReader, ScheduledTickAccess, BlockPos, Direction toNeighbour, BlockPos, BlockState, RandomSource)` retornando `Blocks.AIR.defaultBlockState()`. Colocação: `getStateForPlacement(BlockPlaceContext)` com `getClickedFace()`, `getHorizontalDirection()`, `getNearestLookingDirections()`. `rotate/mirror` protegidos como em `WallSignBlock`.
- Recursos 26.3 (conferidos no `client.jar`): modelo do item em `assets/<ns>/items/<id>.json` = `{"model":{"type":"minecraft:model","model":"<ns>:block/<m>"}}`; receita `data/<ns>/recipe/<id>.json` com `"type":"minecraft:crafting_shaped"`, `"category"`, `"key"` (tag como string `"#minecraft:planks"`), `"pattern"`, `"result":{"id":...}`; loot table do bloco `data/<ns>/loot_table/blocks/<id>.json`; tag `data/minecraft/tags/block/mineable/axe.json`. Em runtime: `server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id))`, `server.reloadableRegistries().getLootTable(key)` (`LootTable.EMPTY` se ausente).
- BlockEntity em teste: `be.saveCustomOnly(registryAccess)` → `CompoundTag`; `be.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registryAccess, tag))`. `ValueInput.getString(k)` → `Optional`, `getLongOr(k, def)`.
- Outros (Tarefa 8): `ServerLevel.getSeed()`; `level.dimension().identifier()`; `ServerLevel.getEntityInAnyDimension(UUID)` (procura em todas as dimensões); avançar `gameTime` em GameTest: `((ServerLevelData) level.getLevelData()).setGameTime(t)` (overworld = `PrimaryLevelData`; `DerivedLevelData.setGameTime` é no-op). Villager: `v.setVillagerData(v.getVillagerData().withProfession(registryAccess, VillagerProfession.X).withLevel(n))`, `Holder.is(ResourceKey)`, `holder.unwrapKey()`, `Mob.setBaby(boolean)`. `InteractionResult.SUCCESS`; `player.isSecondaryUseActive()` (= shift).

## 3. Registro customizado e reload listener de datapack

Fontes: `net/minecraftforge/event/AddReloadListenerEvent.java`, `net/minecraft/server/packs/resources/SimpleJsonResourceReloadListener.java`, `SimplePreparableReloadListener.java`, `net/minecraft/resources/FileToIdConverter.java`, `net/minecraftforge/registries/DataPackRegistryEvent.java`.

- **Registro customizado: não é necessário** (`ObjectiveKind` é enum no core). Existe `DataPackRegistryEvent.NewRegistry` (com `.reloadable()`), mas a decisão é usar reload listener. **[runtime ✔]**
- `AddReloadListenerEvent.BUS.addListener(e -> e.addListener(listener))` (bus do jogo, não do mod). Disparado a cada carga/`/reload`. `e.getRegistries()` dá o `HolderLookup.Provider` com tags atualizadas.
- `SimpleJsonResourceReloadListener<T>(Codec<T>, FileToIdConverter)`: implementar `protected void apply(Map<Identifier, T> prepared, ResourceManager, ProfilerFiller)`. O mapa vem com ids **sem** prefixo/extensão (`data/<ns>/vpmissions/missions/x.json` → `<ns>:x`).
- Arquivo inválido: o próprio listener faz `LOGGER.error("Couldn't parse data file '{}' from '{}': {}")` e **pula** só aquele arquivo (verificado no runtime). Atenção: é nível **ERROR**, não WARN. Se o spec exigir `WARN` com o motivo, estenda `SimplePreparableReloadListener<Map<Identifier, JsonElement>>` e faça o parse manual com `codec.parse(JsonOps.INSTANCE, json)` + `LOGGER.warn`.
- `FileToIdConverter.json("vpmissions/missions")` lista `data/*/vpmissions/missions/*.json`.

```java
public final class TemplateLoader extends SimpleJsonResourceReloadListener<TemplateStub> {
    public TemplateLoader() { super(TemplateStub.CODEC, FileToIdConverter.json("vpmissions/missions")); }
    @Override
    protected void apply(Map<Identifier, TemplateStub> prepared, ResourceManager manager, ProfilerFiller profiler) {
        loaded = Map.copyOf(prepared);
    }
}
AddReloadListenerEvent.BUS.addListener(e -> e.addListener(new TemplateLoader()));
```
Log real: `SMOKE: reload listener loaded {vpmissions:smoke=TemplateStub[type=vpmissions:mine_block, weight=7]}` e `ERROR ... Couldn't parse data file 'vpmissions:invalid' ...`.

## 4. Dados anexados: jogador, villager, chunk

Fontes: `net/minecraftforge/event/AttachCapabilitiesEvent.java`, `common/capabilities/{Capability,CapabilityManager,CapabilityToken,ICapabilityProvider,ICapabilitySerializable,AutoRegisterCapability,CapabilityProvider}.java`, `common/util/{INBTSerializable,LazyOptional}.java`, `event/entity/player/PlayerEvent.java`, `server/level/ServerPlayer.java:1712`, `server/players/PlayerList.java:403-408`, `world/entity/Entity.java:2169,2246`, `world/level/chunk/LevelChunk.java`, `server/level/ChunkMap.java:771`, `event/level/ChunkDataEvent.java`, `world/level/saveddata/{SavedData,SavedDataType}.java`, `world/level/storage/SavedDataStorage.java`.

**Forge 66 ainda usa Capabilities** (não há "attachments" nem `RegisterCapabilitiesEvent`).
- Registro do tipo: anotar a interface com `@AutoRegisterCapability` (o `CapabilityManager.injectCapabilities()` escaneia a anotação). Obter: `CapabilityManager.get(new CapabilityToken<>() {})`.
- Anexar: `AttachCapabilitiesEvent.Entities.BUS.addListener(e -> { if (e.getObject() instanceof Player) e.addCapability(id, provider); })`. Há também `.BlockEntities`, `.ItemStacks`, `.Levels`, `.LevelChunks` (cada um com seu `BUS`; filtrar por `instanceof`).
- Provider: `ICapabilitySerializable<CompoundTag>`: `getCapability(Capability<T>, @Nullable Direction)` → `CAP.orEmpty(cap, lazyOpt)`; `serializeNBT(HolderLookup.Provider)` / `deserializeNBT(HolderLookup.Provider, CompoundTag)`.
- **Persistência de entidade**: `Entity` grava `"ForgeCaps"` com `serializeCaps(...)` (Entity.java:2169) e lê em 2246 → caps de **jogador e villager persistem** no save. `CompoundTag.getIntOr(key, def)` (getters `...Or`).
- **Morte / volta do End**: `PlayerList.respawn` remove o jogador antigo (`removePlayerImmediately` → `remove()` → `invalidateCaps()`) **antes** de `restoreFrom` → `ForgeEventFactory.onPlayerClone`. Portanto no `PlayerEvent.Clone` é obrigatório `original.reviveCaps()` … copiar … `original.invalidateCaps()`. `Clone` é record: `getEntity()`, `getOriginal()`, `isWasDeath()` (false = volta do End).
- **Chunk: NÃO usar capability de chunk.** Em 66.0.9 `LevelChunk.writeCapsToNBT/readCapsFromNBT` não são chamados por ninguém (`SerializableChunkData` não tem patch do Forge) e `ChunkDataEvent.Load` nunca é disparado (só `Save`, em `ChunkMap.java:771`). Dados de chunk anexados **não persistem**. Substituto verificado: `SavedData` por dimensão, chaveado por `ChunkPos`/`BlockPos.asLong()`. **[runtime ✔]** — arquivo gerado em `<world>/dimensions/minecraft/overworld/data/vpmissions/placed_blocks.dat`.
- `SavedDataType` aceita `dataFixType = null` (o próprio Forge faz isso em `LevelCapabilityData`). Acesso: `serverLevel.getDataStorage().computeIfAbsent(TYPE)`; dados globais: `server.getDataStorage()` (ou o overworld). Chamar `setDirty()` após mudar.
- **[runtime ✔ Tarefa 7]** `@AutoRegisterCapability` funciona direto numa **classe** final (não precisa de interface). Só `ServerPlayer` recebe a cap de missões (filtrar `instanceof ServerPlayer` no `AttachCapabilitiesEvent.Entities`); `Villager` fica em `net.minecraft.world.entity.npc.villager.Villager` e o tipo é `EntityTypes.VILLAGER` (classe `EntityTypes`, **não** `EntityType`). `CompoundTag.getString(k)` retorna `Optional<String>`; `getLongOr(k, def)`. JSON de string: `net.minecraft.util.StrictJsonParser.parse(String|Reader)` (lança `JsonSyntaxException`). `Resource.sourcePackId()` dá o pack de origem para logs.

```java
@AutoRegisterCapability
public interface IMissionData { int points(); void setPoints(int p); }

public static final Capability<IMissionData> MISSION_DATA = CapabilityManager.get(new CapabilityToken<>() {});

public static final class MissionDataProvider implements ICapabilitySerializable<CompoundTag> {
    private final MissionData data = new MissionData();
    private final LazyOptional<IMissionData> opt = LazyOptional.of(() -> data);
    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction side) { return MISSION_DATA.orEmpty(cap, opt); }
    @Override public CompoundTag serializeNBT(HolderLookup.Provider r) { CompoundTag t = new CompoundTag(); t.putInt("points", data.points()); return t; }
    @Override public void deserializeNBT(HolderLookup.Provider r, CompoundTag t) { data.setPoints(t.getIntOr("points", 0)); }
}

AttachCapabilitiesEvent.Entities.BUS.addListener(e -> {
    if (e.getObject() instanceof Player || e.getObject() instanceof Villager)
        e.addCapability(Identifier.fromNamespaceAndPath(MODID, "mission_data"), new MissionDataProvider());
});
PlayerEvent.Clone.BUS.addListener(e -> {
    Player original = e.getOriginal();
    original.reviveCaps();
    original.getCapability(MISSION_DATA).ifPresent(old ->
        e.getEntity().getCapability(MISSION_DATA).ifPresent(now -> now.setPoints(old.points())));
    original.invalidateCaps();
});

// Substituto de dados de chunk
public static final class PlacedBlocksData extends SavedData {
    public static final Codec<PlacedBlocksData> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.LONG.listOf().fieldOf("placed").forGetter(d -> List.copyOf(d.placed))
    ).apply(i, PlacedBlocksData::new));
    public static final SavedDataType<PlacedBlocksData> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath(MODID, "placed_blocks"), PlacedBlocksData::new, CODEC, null);
    private final List<Long> placed;
    public PlacedBlocksData() { placed = new ArrayList<>(); }
    private PlacedBlocksData(List<Long> l) { placed = new ArrayList<>(l); }
    public void add(BlockPos pos) { placed.add(pos.asLong()); setDirty(); }
    public static PlacedBlocksData get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(TYPE); }
}
```

## 5. Rede

Fontes: `net/minecraftforge/network/{ChannelBuilder,SimpleChannel,Channel,PacketDistributor,NetworkInitialization}.java`, `network/simple/{SimpleConnection,SimpleProtocol,SimpleFlow,BaseProtocol}.java`, `network/payload/*.java`, `event/network/CustomPayloadEvent.java`.

- Construção fluente (é assim que o próprio Forge define seus canais em `NetworkInitialization`): `ChannelBuilder.named(Identifier).networkProtocolVersion(int).simpleChannel()` → `.play()` → `.clientbound()` / `.serverbound()` / `.bidirectional()` → `.add(...)` ou `.addMain(...)` → `.build()` → `SimpleChannel`.
- `addMain(Class<MSG>, StreamCodec<RegistryFriendlyByteBuf, MSG>, BiConsumer<MSG, CustomPayloadEvent.Context>)` **já enfileira na thread principal** (`ForgeHooks.enqueuePacket`) e marca `setPacketHandled(true)`. `add(...)` roda na thread de rede (aí use `ctx.enqueueWork(...)`).
- Mensagens são records simples (não precisam implementar `CustomPacketPayload` no `SimpleChannel`). Alternativa com `CustomPacketPayload`: `.payloadChannel()` + `add(Type<MSG>, codec, handler)`.
- Envio S→C: `CHANNEL.send(msg, PacketDistributor.PLAYER.with(serverPlayer))`. C→S: `CHANNEL.send(msg, PacketDistributor.SERVER.noArg())`. Outros: `ALL.noArg()`, `TRACKING_ENTITY.with(e)`, `TRACKING_ENTITY_AND_SELF`, `DIMENSION.with(key)`, `NEAR.with(TargetPoint)`, `TRACKING_CHUNK.with(levelChunk)`.
- `ctx.getSender()` → `ServerPlayer` (null no cliente). `ctx.isServerSide()`.
- O canal precisa ser criado durante a construção do mod: referencie a classe (campo `static final`) a partir do construtor do `@Mod`.
- Codecs: `StreamCodec.composite(codec1, getter1, ..., ctor)` (até 6+ campos), `ByteBufCodecs.VAR_INT/VAR_LONG/BOOL/STRING_UTF8`, `UUIDUtil.STREAM_CODEC`, `BlockPos.STREAM_CODEC`, `Identifier.STREAM_CODEC`, `ItemStack.STREAM_CODEC` (RegistryFriendlyByteBuf).
- O handler clientbound é lambda dentro de classe comum: só chame código de cliente por indireção (classe holder/`Consumer` setado no cliente) para não carregar classes de cliente no servidor dedicado.

```java
public record SyncMsg(UUID id, int progress) {
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncMsg> STREAM_CODEC = StreamCodec.composite(
        UUIDUtil.STREAM_CODEC, SyncMsg::id, ByteBufCodecs.VAR_INT, SyncMsg::progress, SyncMsg::new);
}
public record AcceptMsg(BlockPos issuer, int offer) {
    public static final StreamCodec<RegistryFriendlyByteBuf, AcceptMsg> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, AcceptMsg::issuer, ByteBufCodecs.VAR_INT, AcceptMsg::offer, AcceptMsg::new);
}
public static final SimpleChannel CHANNEL = ChannelBuilder
    .named(Identifier.fromNamespaceAndPath(MODID, "main"))
    .networkProtocolVersion(1)
    .simpleChannel()
        .play()
            .clientbound()
                .addMain(SyncMsg.class, SyncMsg.STREAM_CODEC, (msg, ctx) -> ClientHooks.onSync(msg))
            .serverbound()
                .addMain(AcceptMsg.class, AcceptMsg.STREAM_CODEC, (msg, ctx) -> {
                    ServerPlayer sender = ctx.getSender();
                    if (sender == null) return;
                    /* revalidar distância etc. — já na thread do servidor */
                })
    .build();

CHANNEL.send(new SyncMsg(id, 3), PacketDistributor.PLAYER.with(serverPlayer)); // S→C
CHANNEL.send(new AcceptMsg(pos, 0), PacketDistributor.SERVER.noArg());          // C→S
```

**[runtime ✔ Tarefa 9]** Fontes: `network/codec/{ByteBufCodecs,StreamCodec}.java`, `core/UUIDUtil.java`, `network/RegistryFriendlyByteBuf.java`, `common/ForgeHooks.java:1320`, `network/simple/SimpleFlow.java`, `gametest/framework/GameTestHelper.java:396`, `client/event/ClientPlayerNetworkEvent.java`; `javap` de `FMLEnvironment`, `Dist`.
- `ByteBufCodecs.STRING_UTF8` limita a **32 767** caracteres; para JSON grande use `ByteBufCodecs.stringUtf8(max)`.
- Listas: `codec.apply(ByteBufCodecs.list())` (aninhável: `STRING_UTF8.apply(list()).apply(list())`). Enum: `ByteBufCodecs.idMapper(i -> E.values()[i], E::ordinal)`. `UUIDUtil.STREAM_CODEC`, `ByteBufCodecs.VAR_INT/BOOL`. `StreamCodec.composite(...)` com 1–5 pares usado na Tarefa 9.
- `addMain` também vale no cliente: `ForgeHooks.enqueuePacket` agenda na thread principal do lado lógico do contexto.
- Teste de codec sem rede: `new RegistryFriendlyByteBuf(Unpooled.buffer(), registryAccess)`, `codec.encode(buf, v)`, `codec.decode(buf)`, `buf.release()`.
- `makeMockServerPlayerInLevel()` tem uma `Connection` real sobre `EmbeddedChannel`: `CHANNEL.send(msg, PLAYER.with(mock))` e `sendSystemMessage` funcionam sem erro em GameTest.
- Lado: `net.minecraftforge.fml.loading.FMLEnvironment.dist` (`Dist.CLIENT` / `DEDICATED_SERVER`; `isClient()`). Instalar o receptor de cliente só com `if (FMLEnvironment.dist.isClient())` no construtor do mod.
- Fim de sessão no cliente: `ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(e -> ...)` (classe só de cliente).
- Outros: `level.getEntity(UUID)` (só a dimensão do nível); `server.getPlayerList().getPlayer(UUID)` (objeto atual, muda no respawn); `serverPlayer.sendSystemMessage(Component)`; `entity.setPos(Vec3)`; `Vec3.atCenterOf(pos)`, `distanceToSqr(Vec3)`; `level.getBiome(pos).unwrapKey()`.

## 6. Camadas de HUD

Fontes: `net/minecraftforge/client/event/AddGuiOverlayLayersEvent.java`, `client/gui/overlay/{ForgeLayeredDraw,ForgeLayer}.java`, `net/minecraft/client/gui/{Hud,Gui}.java`, `client/gui/components/debug/DebugScreenEntryList.java`, `client/Options.java`.

- `RegisterGuiOverlaysEvent` foi removido (arquivo comentado). Use `AddGuiOverlayLayersEvent.BUS.addListener(e -> e.getLayeredDraw()....)` (evento `SelfDestructing`, disparado uma vez quando o HUD resolve a ordem; registre no construtor do mod, só no cliente).
- `ForgeLayer` = `void extract(GuiGraphicsExtractor gg, DeltaTracker dt)`.
- Estrutura (ForgeLayeredDraw.init): raiz `VANILLA_ROOT` → `PRE_SLEEP_STACK` (camera, crosshair, hotbar…, `POTION_EFFECTS`, `BOSS_OVERLAY`) → `SLEEP_OVERLAY` → `POST_SLEEP_STACK` (`DEMO_OVERLAY`, **`SCOREBOARD`**, `HOTBAR_MESSAGE`, `TITLE_OVERLAY`, `CHAT_OVERLAY`, `TAB_LIST`, `SUBTITLE_OVERLAY`). As pilhas pré/pós-sono só desenham com `!hud.isHidden()` (F1 já esconde a camada).
- Ordem relativa ao scoreboard: `addBelow(ForgeLayeredDraw.POST_SLEEP_STACK, ourId, ForgeLayeredDraw.SCOREBOARD, layer)` (desenha antes = embaixo) ou `addAbove(...)`. Também `addWithCondition(...)`, `putAbove/putBelow/move/replace`.
- Visual do scoreboard (Hud.extractScoreboardSidebar): fundo `mc.options.getBackgroundColor(0.3F)`, cabeçalho `getBackgroundColor(0.4F)`, linhas de 9 px, `graphics.text(font, comp, x, y, -1, false)` (sem sombra).
- Esconder: F1 → `mc.gui.hud.isHidden()`; F3 → `mc.debugEntries.isOverlayVisible()`; tela aberta → `mc.gui.screen() != null`.
- Limites da tela: `gg.guiWidth()`, `gg.guiHeight()`.

```java
static final Identifier HUD_LAYER = Identifier.fromNamespaceAndPath(MODID, "missions_hud");
AddGuiOverlayLayersEvent.BUS.addListener(e -> e.getLayeredDraw()
    .addBelow(ForgeLayeredDraw.POST_SLEEP_STACK, HUD_LAYER, ForgeLayeredDraw.SCOREBOARD, MissionHud::render));

static void render(GuiGraphicsExtractor g, DeltaTracker dt) {
    Minecraft mc = Minecraft.getInstance();
    if (mc.gui.hud.isHidden() || mc.debugEntries.isOverlayVisible() || mc.gui.screen() != null) return;
    int bg = mc.options.getBackgroundColor(0.3F);
    int x = Math.max(0, Math.min(g.guiWidth() - 100, 4));
    g.fill(x - 2, 10, x + 100, 30, bg);
    g.item(new ItemStack(Items.IRON_ORE), x, 12);
    g.text(mc.font, Component.literal("3/16"), x + 18, 16, 0xFFFFFFFF, false);
}
```

**[compilado ✔ Tarefa 14]** Fontes: `client/gui/Hud.java` (`displayScoreboardSidebar`), `client/Options.java`, `ChatFormatting.java`, `components/toasts/{RecipeToast,ToastManager}.java`, `network/chat/{CommonComponents,FormattedText}.java`.
- `mc.options.getBackgroundColor(0.3F)` = `0x4C000000` com a opacidade padrão (o scoreboard usa isso; segue a opção de opacidade do fundo de texto). Antes de desenhar, o scoreboard chama `graphics.nextStratum()`; o HUD do mod faz o mesmo.
- `ChatFormatting` em 26.3 **não tem** `getColor()` (só código/`toString`): para colorir texto use `component.withStyle(ChatFormatting.X)` e passe `-1` a `text(...)`.
- Item em escala: `g.pose().pushMatrix(); g.pose().translate(x, y); g.pose().scale(0.5F, 0.5F); g.fakeItem(stack, 0, 0); g.pose().popMatrix();` (padrão de `RecipeToast`, `Matrix3x2fStack` do JOML).
- Cortar com reticências: `font.substrByWidth(text, w - font.width(CommonComponents.ELLIPSIS))` + `FormattedText.composite(head, CommonComponents.ELLIPSIS)` + `Language.getInstance().getVisualOrder(...)`.

## 7. Screen, AbstractWidget, sprites, toasts

Fontes: `net/minecraft/client/gui/screens/Screen.java`, `components/{AbstractWidget,Button,Tooltip}.java`, `components/events/GuiEventListener.java`, `client/input/MouseButtonEvent.java`, `GuiGraphicsExtractor.java`, `screens/inventory/MerchantScreen.java`, `screens/advancements/{AdvancementTabType,AdvancementWidgetType,AdvancementWidget,AdvancementsScreen}.java`, `components/toasts/{Toast,ToastManager,AdvancementToast}.java`.

- `Screen(Component title)`; `protected void init()`; `addRenderableWidget(w)`; `public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)` (chamar `super` primeiro: desenha fundo + widgets); `extractBackground(...)`; `isPauseScreen()`; `onClose()`; `tick()`; `width/height/font/minecraft` são campos.
- Abrir: `Minecraft.getInstance().gui.setScreen(screen)`; atual: `mc.gui.screen()`.
- `AbstractWidget(x, y, w, h, Component)`: implementar `protected void extractWidgetRenderState(GuiGraphicsExtractor, int, int, float)` e `protected void updateWidgetNarration(NarrationElementOutput)` (use `defaultButtonNarrationText(output)`). Clique: `public void onClick(MouseButtonEvent event, boolean doubleClick)`. `isHovered()`, `setTooltip(Tooltip)`, `setMessage`, `active`, `visible`.
- Eventos de entrada mudaram: `mouseClicked(MouseButtonEvent, boolean doubleClick)`, `mouseReleased(MouseButtonEvent)`, `mouseDragged(MouseButtonEvent, dx, dy)`, `mouseScrolled(x, y, scrollX, scrollY)`, `keyPressed(KeyEvent)`, `charTyped(CharacterEvent)`. `MouseButtonEvent` é record `(x, y, buttonInfo)` com `button()`. **Atenção:** em 26.3 `button()` não usa a numeração GLFW: `InputConstants.MOUSE_BUTTON_LEFT = 1`, `MIDDLE = 2`, `RIGHT = 3` (o vanilla `ContainerEventHandler` testa `button() == 1` para arrastar). Compare sempre com as constantes, nunca com `0`.
- `Button.builder(Component, b -> ...).bounds(x, y, w, h).tooltip(Tooltip.create(c)).build()`.
- Desenho: `g.blitSprite(RenderPipelines.GUI_TEXTURED, spriteId, x, y, w, h)` (sprites do atlas de GUI, nine-slice automático); textura inteira: `g.blit(RenderPipelines.GUI_TEXTURED, textureId, x, y, u, v, w, h, texW, texH)`; `g.fill`, `g.text`, `g.centeredText`, `g.item(stack, x, y)`, `g.setTooltipForNextFrame(font, comp, x, y)`, `g.enableScissor/disableScissor`.
- **Tela de trocas** (`MerchantScreen`): fundo é textura `minecraft:textures/gui/container/villager.png` (512×256, área 276×166). Sprites: `container/villager/out_of_stock`, `experience_bar_background`, `experience_bar_current`, `experience_bar_result`, `scroller`, `scroller_disabled`, `trade_arrow_out_of_stock`, `trade_arrow`, `discount_strikethrough` (todos `minecraft:`).
- **Advancements**: janela `minecraft:textures/gui/advancements/window.png`; abas `advancements/tab_{above,below}_{left,middle,right}[_selected]`, `advancements/tab_{left,right}_{top,middle,bottom}[_selected]`; `advancements/box_obtained|box_unobtained`, `task_frame_*`, `challenge_frame_*`, `goal_frame_*`, `advancements/title_box`.
- **Toasts**: interface `Toast` (anotada `@OnlyIn(Dist.CLIENT)`): `Visibility getWantedVisibility()`, `void update(ToastManager, long fullyVisibleForMs)`, `void extractRenderState(GuiGraphicsExtractor, Font, long)`; opcionais `getToken()`, `width()`=160, `height()`=32, `getSoundEvent()`. Fundo do toast de advancement: sprite `minecraft:toast/advancement`; `AdvancementToast.DISPLAY_TIME = 5000`. Adicionar: `mc.gui.toastManager().addToast(toast)`.
- Som de UI: `mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F))`; `SoundEvents.UI_TOAST_CHALLENGE_COMPLETE`, `SoundEvents.PLAYER_LEVELUP`.

```java
final class JournalScreen extends Screen {
    JournalScreen() { super(Component.translatable("vpmissions.journal.title")); }
    @Override protected void init() {
        addRenderableWidget(Button.builder(Component.translatable("vpmissions.button.accept"), b -> onClose())
            .bounds(width / 2 - 50, height / 2 + 40, 100, 20).tooltip(Tooltip.create(Component.literal("tooltip"))).build());
        addRenderableWidget(new OfferWidget(width / 2 - 100, height / 2 - 40, 88, 20, Component.literal("offer")));
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        int x = width / 2 - 138, y = height / 2 - 83;
        g.blit(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("textures/gui/container/villager.png"), x, y, 0.0F, 0.0F, 276, 166, 512, 256);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("container/villager/trade_arrow"), x + 100, y + 30, 10, 9);
        g.centeredText(font, title, width / 2, y + 6, 0xFF404040);
    }
    @Override public boolean isPauseScreen() { return false; }
}
final class OfferWidget extends AbstractWidget {
    OfferWidget(int x, int y, int w, int h, Component msg) { super(x, y, w, h, msg); }
    @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
        g.fill(getX(), getY(), getX() + width, getY() + height, isHovered() ? 0x80FFFFFF : 0x40000000);
    }
    @Override public void onClick(MouseButtonEvent event, boolean doubleClick) { /* ... */ }
    @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
}
final class MissionToast implements Toast {
    private Toast.Visibility wanted = Toast.Visibility.SHOW;
    @Override public Toast.Visibility getWantedVisibility() { return wanted; }
    @Override public void update(ToastManager m, long visibleMs) { wanted = visibleMs >= 5000L ? Toast.Visibility.HIDE : Toast.Visibility.SHOW; }
    @Override public void extractRenderState(GuiGraphicsExtractor g, Font font, long visibleMs) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("toast/advancement"), 0, 0, width(), height());
        g.item(new ItemStack(Items.PAPER), 8, 8);
        g.text(font, Component.literal("..."), 30, 12, 0xFFFFFFFF, false);
    }
}
Minecraft.getInstance().gui.toastManager().addToast(new MissionToast());
```
Cores em `text(...)` são ARGB: use alfa `0xFF` (ex.: `0xFFFFFFFF`), ou `-1` para branco.
- Sons de toast **[Tarefa 14]**: o `ToastManager` toca `getSoundEvent()` (padrão `null`) quando o toast sai da fila e ganha um slot, e os sons de entrada/saída (`Toast.Visibility.SHOW/HIDE` → `UI_TOAST_IN/OUT`); um toast que não sobrescreve `getSoundEvent()` não repete sons do servidor (R22). Cores do título do `AdvancementToast`: `-256` (`0xFFFFFF00`, tarefa/meta) e `-30465` (`0xFFFF88FF`, desafio); texto dividido em 125 px; com 2+ linhas o título some em 1,5 s e o corpo aparece (fade de 300 ms).

**[compilado ✔ Tarefa 13]** Fontes: `client/gui/{Gui,Font}.java`, `screens/Screen.java`, `components/{AbstractWidget,AbstractButton,WidgetTooltipHolder}.java`, `world/item/SpawnEggItem.java`, `network/chat/Component.java`, `util/Util.java`, `core/{Registry,HolderGetter,DefaultedMappedRegistry}.java`, `world/entity/npc/villager/VillagerProfession.java`.
- Ciclo de vida: `gui.setScreen(s)` chama `old.removed()` e depois `s.added()`; `init()` roda de novo a cada resize (`rebuildWidgets` → `clearWidgets` + `init`), então assinaturas/listeners vão em `added()`/`removed()`, não em `init()`. `Screen.tick()` roda a cada tick do cliente.
- `Screen.extractBackground` (stratum anterior) → `extractRenderState` (widgets via `super`, depois o seu conteúdo). Telas que não são de container: `isInGameUi()` = false (fundo borrado/menu).
- Widgets inativos (`active=false`) **mostram** o tooltip (`WidgetTooltipHolder` só olha hover/foco); `mouseClicked` ignora inativos.
- Sprites vanilla úteis: `widget/button`, `widget/button_highlighted`, `widget/button_disabled` (nine-slice, como `AbstractButton.SPRITES`); `container/slot` (18×18); `container/cartography_table/locked` (cadeado 10×14). `villager.png`: lista à esquerda `x 4..99`, scroller em `x 94, y 18` (barra 139, scroller 6×27, deslocamento 0..113); área direita `x 101..272, y 14..162` é cinza `0xFFC6C6C6` com slots.
- Texto: `font.split(FormattedText, w)` → linhas `FormattedCharSequence`; `font.substrByWidth(FormattedText, w)` + `Language.getInstance().getVisualOrder(ft)` para cortar numa linha; `font.lineHeight` = 9. Cor do `Style` do componente vence a cor passada a `text(...)`.
- Itens só de exibição: `g.fakeItem(stack, x, y)`; tooltip vanilla do item: `g.setTooltipForNextFrame(font, stack, x, y)`; várias linhas: `g.setComponentTooltipForNextFrame(font, List<Component>, x, y)`.
- Nomes traduzidos: item `new ItemStack(item).getHoverName()`; bloco `block.getName()`; entidade `entityType.getDescription()`; bioma `Util.makeDescriptionId("biome", id)` (`biome.ns.path`); profissão `entity.<ns>.villager.<path>`. Com fallback: `Component.translatableWithFallback(key, fallback[, args])`. Posicionais `%2$s` funcionam nas traduções.
- Ovo de spawn: `SpawnEggItem.byId(EntityType)` → `Optional<Holder<Item>>` (busca por componente `ENTITY_DATA`; filtre `instanceof SpawnEggItem`).
- Registros: `BuiltInRegistries.X.getOptional(Identifier)` (o defaulted não devolve o default), `registry.get(TagKey)` → `Optional<HolderSet.Named<T>>` (`.stream()` → holders, ordem da tag). No cliente, `mc.level.registryAccess().lookup(Registries.BIOME)` existe (sincronizado, com tags); o registro de **estruturas não é sincronizado** ao cliente.

**[compilado ✔ Tarefa 15]** Tela de config na lista de mods (fontes `net/minecraftforge/client/ConfigScreenHandler.java`, `ModListScreen`; `javap` de `ModContainer`): `context.getContainer().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class, () -> new ConfigScreenHandler.ConfigScreenFactory(parent -> new MyScreen(parent)))` (também existe o record com `BiFunction<Minecraft, Screen, Screen>`). Só cliente; o botão Config da lista de mods fica ativo se a extensão existe. `Screen.onClose()` padrão = `minecraft.gui.popLayer()`; para voltar à tela anterior use `minecraft.gui.setScreen(parent)`. `GuiGraphicsExtractor.outline(x, y, w, h, argb)`; `CommonComponents.GUI_DONE`, `CommonComponents.optionStatus(Component name, boolean)` ("Nome: On/Off"). `mouseDragged(MouseButtonEvent, dx, dy)` e `mouseReleased(MouseButtonEvent)` são sobrescrevíveis em `Screen`.

**[compilado ✔ Tarefa 16]** Diário (fontes `screens/advancements/{AdvancementsScreen,AdvancementTab,AdvancementTabType}.java`, `components/EditBox.java`, `screens/ConfirmScreen.java`, `screens/inventory/CreativeModeInventoryScreen.java`, `contextualbar/ExperienceBar.java`, `resources/language/LanguageManager.java`, `gui/Gui.java`, `KeyMapping.java`):
- Janela de advancements: `window.png` 252×140 (textura 256×256), interior 234×113 em (9, 18) é transparente na textura — desenhe o conteúdo e depois a janela, ou a janela no `extractBackground` e o conteúdo com `enableScissor` no interior. Fundo de aba vanilla: `minecraft:textures/gui/advancements/backgrounds/stone.png` (16×16, ladrilhado). Título em (8, 6) cor `0xFF404040`.
- Abas laterais: o enum público `AdvancementTabType.LEFT` (32×28) serve direto: `extractRenderState(g, left + getX(i), top + getY(i), selected, i)`, `extractIcon(g, left, top, i, stack)`, `isMouseOver(left, top, i, mx, my)` (x = −28, y = 28·i).
- Busca estilo criativo: `new EditBox(font, x, y, w, 9, narration)` + `setBordered(false)`, `setTextColor(-1)`, `setMaxLength(50)`; caixa desenhada com o sprite `widget/text_field` (nine-slice). `setHint(c.withStyle(EditBox.SEARCH_HINT_STYLE))`, `setResponder(Consumer<String>)` (chamado também por `setValue` — registre depois), `capturesInput()` = ativo + focado + editável; o criativo consome todas as teclas (exceto Esc) com a caixa focada.
- `new ConfirmScreen(BooleanConsumer callback, Component title, Component message)` (botões Sim/Não); o callback deve reabrir a tela anterior com `gui.setScreen(parent)`.
- Barra de XP: sprites `hud/experience_bar_background` e `hud/experience_bar_progress` (182×5); parcial: `blitSprite(GUI_TEXTURED, sprite, 182, 5, 0, 0, x, y, filled, 5)`.
- Ícone com contagem: `g.itemDecorations(font, stack, x, y, countText)`.
- Locale do cliente: `mc.getLanguageManager().getJavaLocale()` (Forge; `pt_br` → `Locale.of("pt", "BR")`).
- `Gui.setScreen(s)`: `old.removed()` → `s.added()` → `s.init(w, h)` (added antes de init). `KeyMapping.matches(KeyEvent)` para fechar a tela com a própria tecla (como `keyAdvancements`).

## 8. Config

Fontes: `net/minecraftforge/common/ForgeConfigSpec.java`, `fml/event/config/ModConfigEvent.java`; `javap` de `ModLoadingContext`, `ModConfig$Type`.

- `ForgeConfigSpec.Builder`: `push/pop`, `comment(...)`, `translation(key)`, `define(path, boolean)` → `BooleanValue`, `defineInRange(path, int, min, max)` → `IntValue`, `defineInRange(path, double, ...)` → `DoubleValue`, `defineEnum(path, E)` → `EnumValue<E>`, `defineList/defineListAllowEmpty`, `build()`.
- Tipos: `ModConfig.Type.COMMON | CLIENT | SERVER` (SERVER é por mundo: `<world>/serverconfig/vpmissions-server.toml`, sincronizado aos clientes). Registro: `context.registerConfig(ModConfig.Type.SERVER, SPEC)` (método de `ModLoadingContext`, herdado por `FMLJavaModLoadingContext`).
- Ler: `VALUE.get()`; gravar (ex.: HUD no cliente): `VALUE.set(v); VALUE.save();`.
- Evento: `ModConfigEvent` é `sealed interface` com records `Loading`, `Reloading`, `Unloading`; `ModConfigEvent.Loading.getBus(modBusGroup).addListener(e -> e.getConfig()...)`. **[runtime ✔]** (`config loaded vpmissions-server.toml`).

```java
ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
b.push("missions");
BOARD_OFFER_COUNT = b.comment("Offers per board").translation("vpmissions.config.boardOfferCount").defineInRange("boardOfferCount", 4, 1, 8);
XP_MULTIPLIER = b.defineInRange("xpMultiplier", 1.0, 0.0, 100.0);
IGNORE_PLAYER_PLACED = b.define("ignorePlayerPlaced", true);
b.pop();
SERVER_SPEC = b.build();

context.registerConfig(ModConfig.Type.SERVER, SERVER_SPEC);
context.registerConfig(ModConfig.Type.CLIENT, CLIENT_SPEC);
ModConfigEvent.Loading.getBus(context.getModBusGroup()).addListener(e -> { /* cache */ });
```

## 9. Key mappings

Fontes: `net/minecraftforge/client/event/RegisterKeyMappingsEvent.java`, `net/minecraft/client/KeyMapping.java`, `com/mojang/blaze3d/platform/InputConstants.java`, `event/TickEvent.java`.

- `RegisterKeyMappingsEvent.BUS.addListener(e -> e.register(key))` (SelfDestructing; registrar no construtor, só cliente).
- Categoria agora é record: `KeyMapping.Category.register(Identifier)`; texto da categoria vem da chave `key.category.<ns>.<path>` (`id.toLanguageKey("key.category")`) → **exceção** ao formato `vpmissions.<área>.<nome>`: use `key.category.vpmissions.missions`. Nome da tecla: string livre, ex. `key.vpmissions.journal` (padrão vanilla `key.*`).
- Construtores: `new KeyMapping(name, int keyCode, Category)` (tipo KEYBOARD) e `new KeyMapping(name, InputConstants.Type, int, Category)`. Sem tecla: `InputConstants.UNKNOWN.getValue()`. Teclas: `InputConstants.KEY_J` etc. (**não** GLFW; `org.lwjgl.glfw` não compila). Há construtores Forge com `IKeyConflictContext`/`KeyModifier`.
- Consumir em `TickEvent.ClientTickEvent.Post.BUS.addListener(e -> { while (KEY.consumeClick()) ... })`.

```java
static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MODID, "missions"));
static final KeyMapping OPEN_JOURNAL = new KeyMapping("key.vpmissions.journal", InputConstants.KEY_J, CATEGORY);
static final KeyMapping TOGGLE_HUD = new KeyMapping("key.vpmissions.toggle_hud", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY);

RegisterKeyMappingsEvent.BUS.addListener(e -> { e.register(OPEN_JOURNAL); e.register(TOGGLE_HUD); });
TickEvent.ClientTickEvent.Post.BUS.addListener(e -> {
    Minecraft mc = Minecraft.getInstance();
    while (OPEN_JOURNAL.consumeClick()) if (mc.player != null && mc.gui.screen() == null) mc.gui.setScreen(new JournalScreen());
});
```

**[compilado ✔ Tarefa 14]** O nome da tecla (1º argumento) é uma chave de tradução livre — o mod usa as do brief, `vpmissions.key.journal` / `vpmissions.key.toggle_hud`. Só a categoria é forçada: `KeyMapping.Category.register(vpmissions:missions)` → `key.category.vpmissions.missions` (o brief pedia `vpmissions.key.category`, impossível em 26.3). `Category.register` lança `IllegalArgumentException` se o mesmo id for registrado duas vezes (guarde-o num `static final`).

## 10. Eventos

Fontes: `net/minecraftforge/event/level/BlockEvent.java`, `event/entity/living/{LivingDeathEvent,LivingDamageEvent,LivingHurtEvent,BabyEntitySpawnEvent}.java`, `event/entity/player/{PlayerEvent,ItemFishedEvent,PlayerInteractEvent}.java`, `event/TickEvent.java`, `event/server/ServerAboutToStartEvent.java`, `world/entity/player/Player.java:853`, `client/multiplayer/MultiPlayerGameMode.java:485`; `javap` de `EventBus`, `CancellableEventBus`, `Priority`, `ObjBooleanBiConsumer`.

**EventBus 7 — regras:**
- `EventBus<E>.addListener(Consumer<E>)` / `addListener(byte priority, Consumer<E>)`.
- `CancellableEventBus<E>`: `addListener(Predicate<E>)` (retorne `true` para cancelar), `addListener(byte, Predicate<E>)`, `addListener(boolean alwaysCancelling, Consumer<E>)`, e **monitor** `addListener(ObjBooleanBiConsumer<E>)` = `(event, wasCancelled) -> {}` (sem parâmetro de prioridade; roda depois de todos). Use o monitor para contar progresso somente se o evento não foi cancelado. **⚠ Corrigido na Tarefa 10 [runtime ✔]: em EventBus 7.0.6 um listener monitor NÃO é chamado quando o bus não tem nenhum listener comum** (`LivingDeathEvent`, `LivingDamageEvent`, `EntityPlaceEvent` com só o nosso monitor: zero chamadas; `BreakEvent` passou a chamar o monitor assim que um `Predicate` foi registrado no mesmo bus). Para "contar só o que não foi cancelado" use `BUS.addListener(Priority.LOWEST, (E e) -> { ...; return false; })`: listeners de prioridade menor não rodam depois que um anterior cancela. Os exemplos com `(e, cancelled)` abaixo compilam, mas não confie neles. O compilador pode precisar do tipo explícito no lambda: `(BlockEvent.BreakEvent e, boolean cancelled) -> ...`.
- `Priority.HIGHEST=127, HIGH=64, NORMAL=0, LOW=-64, LOWEST=-127, MONITOR=-128`.
- Eventos de mod (`IModBusEvent`): `Evento.getBus(modBusGroup)`. Eventos de jogo: `Evento.BUS`.
- O MDK liga `eventbus.api.strictRuntimeChecks=true` nos runs; todos os listeners abaixo passaram no `runGameTestServer`. **[runtime ✔]**

| Necessidade | Evento (bus) | Acesso |
|---|---|---|
| Quebra de bloco | `BlockEvent.BreakEvent.BUS` (cancellable) | `getLevel()` (LevelAccessor), `getPos()`, `getState()`, `getPlayer()` |
| Colocação de bloco | `BlockEvent.EntityPlaceEvent.BUS` (cancellable; `EntityMultiPlaceEvent` é subclasse) | `getEntity()`, `getPos()`, `getPlacedBlock()`, `getLevel()` |
| Morte | `LivingDeathEvent.BUS` (record, cancellable) | `getEntity()`, `getSource()`; atacante = `getSource().getEntity()` (dono do projétil); projétil = `getDirectEntity()` |
| Dano | `LivingDamageEvent.BUS` (dano final, após armadura) ou `LivingHurtEvent.BUS` (antes) | `getEntity()`, `getSource()`, `getAmount()` |
| Craft | `PlayerEvent.ItemCraftedEvent.BUS` (record) | `getEntity()`, `getCrafting()`, `getContainer()` |
| Pesca | `ItemFishedEvent.BUS` (cancellable) | `getEntity()`, `getDrops()`, `getHookEntity()` |
| Reprodução | `BabyEntitySpawnEvent.BUS` (cancellable) | `getParentA/B()`, `getCausedByPlayer()` (nullable), `getChild()` |
| Tick do jogador | `TickEvent.PlayerTickEvent.Pre/Post.BUS` (records) | `player()`, `side()` |
| Tick do servidor | `TickEvent.ServerTickEvent.Pre/Post.BUS` | `server()`, `haveTime()` |
| Tick de nível | `TickEvent.LevelTickEvent.Pre/Post.BUS` | `level()`, `side()` |
| Login/Logout | `PlayerEvent.PlayerLoggedInEvent.BUS` / `PlayerLoggedOutEvent.BUS` | `getEntity()` |
| Respawn | `PlayerEvent.PlayerRespawnEvent.BUS` | `getEntity()`, `isEndConquered()` |
| Troca de dimensão | `PlayerEvent.PlayerChangedDimensionEvent.BUS` | `getEntity()`, `getFrom()`, `getTo()` |
| Interação com entidade | `PlayerInteractEvent.EntityInteractSpecific.BUS` (cancellable) | `getEntity()`, `getTarget()`, `getHand()`, `getLevel()`, `setCancellationResult(...)` |
| Início do servidor | `ServerAboutToStartEvent.BUS` (record) | `getServer()` |

Notas:
- `EntityInteract` não existe mais; em 26.3 toda interação com entidade passa por `Player.interactOn(entity, hand, location)` que dispara `EntityInteractSpecific` (lado servidor 1×; no **cliente** dispara 2× — `MultiPlayerGameMode.interact` e `Player.interactOn`). Sempre filtre `!e.getLevel().isClientSide()`. Para abrir a tela de missões em vez do comércio: retorne `true` (cancela) e `setCancellationResult(InteractionResult.SUCCESS)`; no cliente também cancele (sem abrir nada) para não abrir a UI de trocas.
- `getLevel()` dos BlockEvents é `LevelAccessor`: teste `instanceof ServerLevel`.
- `PlayerEvent.Clone` — ver tópico 4.

```java
BlockEvent.BreakEvent.BUS.addListener((BlockEvent.BreakEvent e, boolean cancelled) -> {
    if (!cancelled && e.getLevel() instanceof ServerLevel) { /* contar */ }
});
BlockEvent.EntityPlaceEvent.BUS.addListener((BlockEvent.EntityPlaceEvent e, boolean cancelled) -> {
    if (!cancelled && e.getEntity() instanceof ServerPlayer && e.getLevel() instanceof ServerLevel sl) PlacedBlocksData.get(sl).add(e.getPos());
});
LivingDeathEvent.BUS.addListener((LivingDeathEvent e, boolean cancelled) -> {
    if (!cancelled && e.getSource().getEntity() instanceof ServerPlayer killer) { /* ... */ }
});
LivingDamageEvent.BUS.addListener((LivingDamageEvent e, boolean cancelled) -> { /* participação em chefe */ });
PlayerEvent.ItemCraftedEvent.BUS.addListener(e -> e.getCrafting());
ItemFishedEvent.BUS.addListener((ItemFishedEvent e, boolean cancelled) -> { if (!cancelled) e.getDrops(); });
BabyEntitySpawnEvent.BUS.addListener((BabyEntitySpawnEvent e, boolean cancelled) -> {
    if (!cancelled && e.getCausedByPlayer() instanceof ServerPlayer) e.getChild();
});
TickEvent.PlayerTickEvent.Post.BUS.addListener(e -> { if (e.player() instanceof ServerPlayer sp && sp.tickCount % 20 == 0) { } });
TickEvent.ServerTickEvent.Post.BUS.addListener(e -> e.server().getTickCount());
PlayerEvent.PlayerLoggedInEvent.BUS.addListener(e -> e.getEntity());
PlayerEvent.PlayerChangedDimensionEvent.BUS.addListener(e -> { e.getFrom(); e.getTo(); });
PlayerInteractEvent.EntityInteractSpecific.BUS.addListener(e -> {
    if (e.getLevel().isClientSide() || !(e.getTarget() instanceof Villager v)) return false;
    e.setCancellationResult(InteractionResult.SUCCESS);
    return true; // cancela o comércio vanilla
});
```

**Tarefa 10 — rastreadores [runtime ✔]** (fontes `ForgeHooks.java:410-520`, `ServerPlayerGameMode.java:290,400`, `world/inventory/{ResultSlot,CraftingMenu,AbstractContainerMenu,Slot}.java`, `LivingEntity.java:1206,1493,2023`, `boss/enderdragon/EnderDragon.java:478-600`, `animal/Animal.java:210`, `event/entity/living/BabyEntitySpawnEvent.java`, `event/level/BlockEvent.java`, `common/util/BlockSnapshot.java`; `javap` de `CancellableEventBus`):
- `BreakEvent` é postado com `BUS.fire(event)` e o hook só olha `event.getResult().isDenied()` (pré-negado se a ferramenta não pode quebrar / `blockActionRestricted`). Cheque `!e.getResult().isDenied()`. É disparado **antes** de remover o bloco (`ServerPlayerGameMode.destroyBlock`), inclusive no criativo. Explosões/pistões não disparam `BreakEvent`.
- Colocação: `ItemStack.useOn` → `ForgeHooks.onPlaceItemIntoWorld` captura snapshots e dispara **`EntityPlaceEvent.BUS`** (1 bloco) ou **`EntityMultiPlaceEvent.BUS`** (cama, porta…) — são **buses separados**, registre nos dois. `BlockSnapshot.getCurrentBlock()` = estado colocado; `getLevel()` (`LevelAccessor`), `getPos()`; multi: `getReplacedBlockSnapshots()`.
- `LivingDeathEvent` (record, `post`) é disparado no início de `LivingEntity.die`, **antes** do guard `!dead`. Atacante = `getSource().getEntity()` (dono do projétil; um pet domado é ele mesmo a entidade, não o dono). O Dragão do Fim morre por esse caminho no golpe final (depois entra em `DYING` por 200 ticks, ainda no mundo).
- `LivingDamageEvent` (mutável, `post`) vem de `actuallyHurt`, depois de armadura/absorção, antes de `setHealth` → o golpe final também passa por ele antes do `LivingDeathEvent`. O dano ao Dragão (inclusive explosão de cristal, `explosion(crystal, player)`) chega por `reallyHurt` → `LivingEntity.hurtServer`.
- Cooldown de dano: `LivingEntity.hurtServer` usa o campo privado `damageCooldownTime` (não `invulnerableTime`): dentro de 10 ticks um golpe só conta se for **maior** que `lastHurt`. Em GameTest use danos crescentes.
- **Craft e shift-click:** `ItemCraftedEvent` sai de `ResultSlot.checkTakeAchievements` quando `removeCount > 0`. Clique normal: 1 evento com o stack pego (contagem = resultado da receita). **Shift-click**: `AbstractContainerMenu.doClick(QUICK_MOVE)` repete `quickMoveStack` enquanto o resultado continuar o mesmo item; cada repetição faz `slot.onQuickCraft(stack, clicked)` → **1 evento por craft** com `getCrafting()` = cópia do resultado (contagem cheia da receita, mesmo se o inventário encheu e o resto foi dropado). Somar `getCrafting().getCount()` por evento dá o total. Leia a contagem dentro do listener. Também dispara no cliente (filtre `ServerPlayer`).
- `BabyEntitySpawnEvent`: `getCausedByPlayer()` = `getLoveCause()` do pai A, senão do B; `getChild()` pode ser `null`. Teste: `animal.setInLove(player)` + `animal.spawnChildFromBreeding(level, partner)`.
- `PlayerTickEvent.Pre/Post` sai de `Player.tick`, que no servidor é chamado por `ServerPlayer.doTick()` (via conexão) — **o mock de GameTest não é tickado**; chame a lógica diretamente. `tickCount` sobe em `Entity.baseTick`.
- Inventário: `getInventory().getNonEquipmentItems()` = 36 slots (hotbar 0–8 + principal); `getOffhandItem()`; armadura fica fora. Conteúdo de shulker/bundle está em componentes (`DataComponents.CONTAINER` / `BUNDLE_CONTENTS`), não em slots. `ItemContainerContents.fromItems(list)`.
- `EntityLeaveLevelEvent` (record, `EventBus`) também dispara no cliente — filtre `!e.getLevel().isClientSide()` antes de mexer em estado do servidor.
- Craft em GameTest: `new CraftingMenu(id, player.getInventory(), ContainerLevelAccess.create(level, pos))`, `menu.getSlot(1).set(stack)` recalcula o resultado; `menu.clicked(CraftingMenu.RESULT_SLOT, 0, ContainerInput.QUICK_MOVE, player)`. Colocação: `player.gameMode.useItemOn(player, level, stack, hand, new BlockHitResult(...))`; quebra: `player.gameMode.destroyBlock(pos)`.

Outros dados verificados: `level.getGameTime()` (`LevelAccessor`), `player.giveExperiencePoints(int)`, `player.getInventory().add(stack)`, `player.drop(stack, false, Prediction)`; villager: `villager.getVillagerData()` → record `VillagerData(Holder<VillagerType> type, Holder<VillagerProfession> profession, int level)`, chaves `VillagerProfession.NONE`, `VillagerProfession.NITWIT` (`ResourceKey`), `villager.isBaby()`.

## 11. Loot tables

Fontes: `net/minecraft/world/level/storage/loot/{LootTable,LootParams}.java`, `parameters/{LootContextParamSets,LootContextParams}.java`, `server/ReloadableServerRegistries.java`, `server/commands/LootCommand.java`.

- Tabela: `server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id))` (retorna `LootTable.EMPTY` se não existir).
- Parâmetros: `new LootParams.Builder(serverLevel).withParameter(LootContextParams.ORIGIN, vec3).withParameter(LootContextParams.THIS_ENTITY, player).withLuck(player.getLuck()).create(LootContextParamSets.GIFT)` (GIFT exige ORIGIN + THIS_ENTITY; CHEST exige ORIGIN).
- Rolar: `table.getRandomItems(params)` → `ObjectArrayList<ItemStack>`; com semente: `getRandomItems(params, long seed)`.
- Prévia no cliente: o cliente **não** tem loot tables; o servidor precisa enviar a prévia (itens possíveis) no pacote da tela.

```java
public static List<ItemStack> rollLoot(ServerPlayer player, Identifier tableId) {
    ServerLevel level = player.level();
    LootTable table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, tableId));
    LootParams params = new LootParams.Builder(level)
        .withParameter(LootContextParams.ORIGIN, player.position())
        .withParameter(LootContextParams.THIS_ENTITY, player)
        .withLuck(player.getLuck())
        .create(LootContextParamSets.GIFT);
    return table.getRandomItems(params);
}
```

**Prévia dos itens possíveis [runtime ✔ Tarefa 9]** (fontes `LootTable.java:37`, `LootPool.java:30`, `entries/{LootPoolEntries,LootItem,TagEntry,NestedLootTable}.java`): `LootTable.pools` e as entradas são privados. Caminho público: re-encodar a tabela carregada com `LootTable.DIRECT_CODEC.encodeStart(server.registryAccess().createSerializationContext(JsonOps.INSTANCE), table)` e percorrer o JSON. Tipos de entrada: `minecraft:item` (`"name"`), `minecraft:tag` (`"items"`: `"#ns:tag"`, id ou lista), `minecraft:loot_table` (`"value"`: id de outra tabela, `#tag` ou tabela inline), além de `empty`, `dynamic`, `slots`, `alternatives`, `sequence`, `group` (os compostos têm `"children"`). Tag de item → `BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, id))`. Implementado em `mc/service/LootPreview`. Vanilla para testes: `minecraft:gameplay/fishing` (aninha `.../fish`, `.../junk`, `.../treasure`).

**Nomes traduzidos no servidor (R8'):** `Language.getInstance()` é **global da JVM** (`has(key)`, `getOrDefault(key)`), e `Component.getString()` resolve com ele. Servidor **dedicado**: en_us (o `server.jar` traz `assets/minecraft/lang/en_us.json`, `Language.loadDefault`). Servidor **integrado** (singleplayer/LAN host): é o idioma escolhido no cliente do host, porque `LanguageManager` injeta a `ClientLanguage` com `Language.inject(...)` (`client/resources/language/LanguageManager.java:71-72`). Não presuma en_us. Exemplos: `new ItemStack(item).getHoverName().getString()`, `block.getName().getString()`, `entityType.getDescription().getString()`, bioma `id.toLanguageKey("biome")`. `BuiltInRegistries.X.containsKey(id)` antes de `getValue(id)` (registros com default devolvem o default para ids desconhecidos).

**Recompensas de missão — Tarefa 11 [runtime ✔]** (fontes `loot/LootTable.java`, `parameters/LootContextParamSets.java:87`, JSONs `data/minecraft/loot_table/**` do `client/extra.jar` do mcp_config 26.3, `server/commands/GiveCommand.java`, `world/entity/player/{Player,Inventory}.java`, `world/entity/item/ItemEntity.java`, `network/protocol/game/ClientboundSoundPacket.java`, `sounds/SoundEvents.java`, `event/ForgeEventFactory.java:724`):
- **Formato JSON 26.3** (igual ao vanilla): `"type": "minecraft:gift"`, `"pools": [{ "entries": [...], "rolls": 1 | {"type":"minecraft:uniform","min":a,"max":b} }]`, `"random_sequence": "<ns>:<path>"`. Funções de item agora ficam em **`"modifier"`** (objeto único ou lista; o antigo `"functions"` não aparece nos arquivos 26.3) e condições em `"condition"`. Exemplos: `{"type":"minecraft:set_count","count":{"type":"minecraft:uniform","min":1,"max":4}}`, `{"type":"minecraft:enchant_randomly","options":"#minecraft:on_random_loot"}`, `{"type":"minecraft:enchant_with_levels","levels":{...},"options":"#minecraft:on_random_loot"}`. Entrada: `{"type":"minecraft:item","name":"minecraft:diamond","weight":20,"modifier":...}`. Tabelas do mod: `data/vpmissions/loot_table/rewards/{common,uncommon,rare,epic,legendary}.json` (GIFT: `ORIGIN` + `THIS_ENTITY` + luck do jogador).
- XP: `serverPlayer.giveExperiencePoints(int)` = **pontos** (dispara `PlayerXpEvent.XpChange` do Forge); total em `player.totalExperience`.
- Inventário: `inventory.add(stack)` encolhe o stack pelo que coube (o resto fica no próprio stack). **Criativo** (`abilities.instabuild`): `add` zera o excedente e retorna true — nada sobra para dropar (o mock `makeMockServerPlayerInLevel` é criativo; em teste de inventário cheio use `p.getAbilities().instabuild = false`).
- Drop aos pés: `new ItemEntity(level, x, y, z, stack, 0, 0, 0)` + `setNoPickUpDelay()` + `setTarget(uuid)` (só esse jogador pega; mesmo padrão do `/give`) + `level.addFreshEntity`. `createItemStackToDrop`/`drop` soltam na altura dos olhos com impulso — não usar para "aos pés".
- Som só para um jogador: `p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), SoundSource.PLAYERS, x, y, z, vol, pitch, seed))`. `level.playSound(null, ...)` toca para todos por perto. Nomes: `SoundEvents.EXPERIENCE_ORB_PICKUP`, `SoundEvents.UI_TOAST_CHALLENGE_COMPLETE`.
- Login em teste: `ForgeEventFactory.firePlayerLoggedIn(player)` posta `PlayerLoggedInEvent` (o mesmo que `PlayerList.placeNewPlayer` faz).
- **Toasts de entrega/expiração/rank (decisão Tarefa 11):** o servidor envia o payload S→C `MissionEvent(type, missionJson, rank)` — `TURNED_IN` (missão fechada com recompensas), `EXPIRED`, `RANK_UP` (missionJson vazio) — por `ClientPayloadSink.handle(MissionEvent)`. Não dá para derivar do diff de `SyncActiveMissions`: uma missão que sai da lista pode ter sido entregue, cancelada ou expirada. Os **sons** (orbe de XP na entrega, desafio no rank) já são tocados pelo servidor: o toast da Tarefa 14 não deve tocar som para esses tipos. O toast READY continua vindo do `MissionDelta.statusChanged` (R7).

## 12. Tags e estruturas

Fontes: `net/minecraft/core/TypedInstance.java`, `world/item/ItemInstance.java`, `world/level/block/state/BlockBehaviour.java:437`, `world/entity/{Entity,EntityType}.java`, `core/Holder.java`, `tags/{ItemTags,BlockTags,EntityTypeTags,BiomeTags,StructureTags,TagKey}.java`, `world/level/StructureManager.java`, `levelgen/structure/StructureStart.java`.

- `ItemStack` (via `ItemInstance extends TypedInstance<Item>`) e `BlockState` (`BlockStateBase implements TypedInstance<Block>`): `is(TagKey<T>)`, `is(T)`, `is(Holder<T>)`, `is(ResourceKey<T>)`, `is(HolderSet<T>)`.
- Entidade: `entity.is(TagKey<EntityType<?>>)`. `EntityType` **não** tem `is(TagKey)`; `entityType.builtInRegistryHolder().is(tag)` compila mas é `@Deprecated` → prefira `entity.is(tag)` ou `BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(type).is(tag)`.
- Bioma: `level.getBiome(pos)` → `Holder<Biome>`; `.is(BiomeTags.IS_FOREST)` / `.is(ResourceKey<Biome>)`.
- Estrutura (dentro de **peça**): `serverLevel.structureManager().getStructureWithPieceAt(pos, TagKey<Structure>)` → `StructureStart`; `.isValid()`. Variantes com `HolderSet<Structure>`, `Predicate<Holder<Structure>>`; `getStructureAt(pos, Structure)` testa só o bounding box geral.
- Tag de string `"#ns:path"` → `TagKey.create(Registries.ITEM, Identifier.parse("ns:path"))`.
- **[runtime ✔ Tarefa 10]** `Holder.is(Identifier)` existe. Igualdade por id: `BuiltInRegistries.ITEM/BLOCK/ENTITY_TYPE.getKey(x)`; tag de entidade: `BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(type).is(tag)`. Registros dinâmicos: `registryAccess().lookupOrThrow(Registries.BIOME|STRUCTURE)` → `Registry<T>`: `containsKey(Identifier)`, `get(TagKey)` → `Optional<HolderSet.Named>` (presente só se a tag existe), `key()`. `getStructureWithPieceAt(pos, Predicate<Holder<Structure>>)` com `h -> h.is(resourceKey)` para um id.
- **Regra VISIT (Tarefa 10, `TargetMatcher.isStructureTarget`)**: o alvo é estrutura sse nomeia um id/tag existente no registro `STRUCTURE` **e não** um id/tag existente em `BIOME`; caso contrário é bioma (empate → bioma; no vanilla não há id/tag nos dois). Estrutura exige estar dentro de uma **peça** (`getStructureWithPieceAt`).

```java
TagKey<Item> custom = TagKey.create(Registries.ITEM, Identifier.parse("c:ingots"));
boolean item = stack.is(ItemTags.PLANKS) || stack.is(custom);
boolean block = state.is(BlockTags.IRON_ORES);
boolean ent = entity.is(EntityTypeTags.UNDEAD);
boolean biome = level.getBiome(pos).is(BiomeTags.IS_FOREST);
boolean inVillage = level.structureManager().getStructureWithPieceAt(pos, StructureTags.VILLAGE).isValid();
```

## 13. Comandos e permissões

Fontes: `net/minecraftforge/event/RegisterCommandsEvent.java`, `net/minecraft/commands/{Commands,CommandSourceStack}.java`, `commands/arguments/{EntityArgument,IdentifierArgument,UuidArgument}.java`, `arguments/coordinates/BlockPosArgument.java`, `server/commands/TimeCommand.java`.

- `RegisterCommandsEvent.BUS.addListener(e -> e.getDispatcher().register(...))` (record: `getDispatcher()`, `getCommandSelection()`, `getBuildContext()`).
- Permissão: `.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))` (= nível 2). Também `LEVEL_ALL`, `LEVEL_MODERATORS` (1), `LEVEL_ADMINS` (3), `LEVEL_OWNERS` (4). **Não** existe mais `hasPermission(int)`.
- Argumentos: `EntityArgument.player()`/`getPlayer(ctx, n)`, `IdentifierArgument.id()`/`getId(ctx, n)`, `UuidArgument.uuid()`/`getUuid(ctx, n)`, `BlockPosArgument.blockPos()`/`getLoadedBlockPos(ctx, n)`, `IntegerArgumentType.integer(min)` (Brigadier).
- Saída: `ctx.getSource().sendSuccess(() -> Component, broadcastToOps)`, `sendFailure(Component)`, `getPlayerOrException()`, `getLevel()`.

```java
RegisterCommandsEvent.BUS.addListener(e -> e.getDispatcher().register(
    Commands.literal("vpmissions")
        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
        .then(Commands.literal("rank").then(Commands.literal("set")
            .then(Commands.argument("player", EntityArgument.player())
                .then(Commands.argument("points", IntegerArgumentType.integer(0))
                    .executes(ctx -> {
                        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                        int pts = IntegerArgumentType.getInteger(ctx, "points");
                        ctx.getSource().sendSuccess(() -> Component.translatable("vpmissions.cmd.rank_set", target.getDisplayName(), pts), true);
                        return 1;
                    })))))
        .then(Commands.literal("give").then(Commands.argument("player", EntityArgument.player())
            .then(Commands.argument("template", IdentifierArgument.id()).executes(ctx -> {
                Identifier id = IdentifierArgument.getId(ctx, "template");
                return 1;
            }))))));
```

## 14. GameTest no Forge 66 **[runtime ✔]**

Fontes: `net/minecraftforge/gametest/{GameTest,GameTestNamespace,GameTestPrefix,ForgeGameTestHooks}.java`, `net/minecraft/gametest/framework/{FunctionGameTestInstance,GameTestInstance,TestData,GameTestEnvironments,GameTestHelper,GameTestMainUtil,BuiltinTestFunctions}.java`, `net/minecraft/gametest/Main.java`, `server/Main.java`, `core/registries/{Registries,BuiltInRegistries}.java`, `config.json` do userdev.

**Achado importante:** a anotação `net.minecraftforge.gametest.GameTest` (e `@GameTestNamespace/@GameTestPrefix`) existe, mas `ForgeGameTestHooks.gatherTests(...)` **não é chamado por nenhum código** em 66.0.9. Teste real: um método `@GameTest public static void annotatedSmoke(GameTestHelper)` numa classe `@GameTestNamespace("vpmissions")` **não foi executado** (contagem de testes não mudou). A propriedade `forge.enabledGameTestNamespaces` também **não é lida** por nenhum jar do Forge 66 (busca em todos os jars do Forge/FML) — ela está no `build.gradle` (= `vpmissions`) só por compatibilidade com o MDK.

**Como declarar (funciona):** sistema vanilla data-driven.
1. Função de teste num registro builtin vanilla: `DeferredRegister.create(Registries.TEST_FUNCTION, MODID)` com `Consumer<GameTestHelper>`.
2. Instância de teste (registro de datapack `Registries.TEST_INSTANCE`): JSON em `src/gametest/resources/data/vpmissions/test_instance/<nome>.json` (ver "Source set `gametest`" abaixo):
   ```json
   {
     "type": "minecraft:function",
     "function": "vpmissions:<nome_da_funcao>",
     "environment": "minecraft:default",
     "structure": "vpmissions:<estrutura>",
     "max_ticks": 100
   }
   ```
   Campos opcionais (`TestData.CODEC`): `dimension`, `setup_ticks`, `required`, `rotation`, `manual_only`, `max_attempts`, `required_successes`, `sky_access`, `padding`.
3. Estrutura: precisa existir um template `data/vpmissions/structure/<estrutura>.nbt`. **⚠ Corrigido na Tarefa 18:** em 26.3 cada entrada da `palette` usa as chaves **`id`** e **`properties`** (`NbtUtils.readBlockState`; os `.nbt` vanilla também), não `Name`/`Properties`. O gerador abaixo escreve `Name`, então o `empty3x3x3.nbt` dele é lido como **só ar** (explica o achado da Tarefa 10 sobre o bloco em y=0). Para blocos de verdade use `id`/`properties` (ver tópico 15). **Não existe `forge:empty3x3x3`** no jar universal do Forge 66 (apesar do default da anotação). Gerar o `.nbt` (gzip) sem o jogo — programa Java de arquivo único, rodar com `~/.gradle/jdks/eclipse_adoptium-25-amd64-windows.2/bin/java GenStructure.java <saida.nbt>` (DataVersion 26.3 = `5023`, de `version.json`):
   ```java
   import java.io.*; import java.util.zip.GZIPOutputStream;
   public class GenStructure {   // 3x3x3, piso de pedra em y=0
       static void name(DataOutputStream o, int type, String n) throws IOException { o.writeByte(type); o.writeUTF(n); }
       public static void main(String[] a) throws IOException {
           try (DataOutputStream o = new DataOutputStream(new GZIPOutputStream(new FileOutputStream(a[0])))) {
               name(o, 10, "");
               name(o, 3, "DataVersion"); o.writeInt(5023);
               name(o, 9, "size"); o.writeByte(3); o.writeInt(3); o.writeInt(3); o.writeInt(3); o.writeInt(3);
               name(o, 9, "palette"); o.writeByte(10); o.writeInt(1); name(o, 8, "Name"); o.writeUTF("minecraft:stone"); o.writeByte(0);
               name(o, 9, "blocks"); o.writeByte(10); o.writeInt(9);
               for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) {
                   name(o, 9, "pos"); o.writeByte(3); o.writeInt(3); o.writeInt(x); o.writeInt(0); o.writeInt(z);
                   name(o, 3, "state"); o.writeInt(0); o.writeByte(0);
               }
               name(o, 9, "entities"); o.writeByte(0); o.writeInt(0);
               o.writeByte(0);
           }
       }
   }
   ```
4. Rodar: `./gradlew runGameTestServer` → roda **todos** os `test_instance` carregados e encerra; sucesso = `All N required tests passed :)` e `BUILD SUCCESSFUL` (exit 0). Filtro: argumento `--tests vpmissions:*` (`GameTestMainUtil`; pode ser passado via `args` no run `gameTestServer` do `build.gradle`). Mundo do teste: `run/gametestserver/gametestworld`. O EULA é aceito automaticamente.
- `GameTestHelper`: `getLevel()`, `absolutePos(rel)`, `makeMockServerPlayerInLevel()`, `makeMockPlayer(GameType)`, `succeed()`, `succeedWhen(Runnable)`, `succeedOnTickWhen(tick, Runnable)`, `runAfterDelay(ticks, Runnable)`, `fail(String|Component)`, `assertTrue` etc. Extensões Forge em `IForgeGameTestHelper`.
- **Morte/volta do End em GameTest [runtime ✔ Tarefa 7]:** `makeMockServerPlayerInLevel()` (marcado `@Deprecated(forRemoval = true)` em 26.3, mas é o único mock que entra na `PlayerList`; use `@SuppressWarnings("removal")`) + `player.kill(level)` + `server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED)` executa o caminho real de morte (`Clone` com `isWasDeath=true`); `respawn(player, true, Entity.RemovalReason.CHANGED_DIMENSION)` é exatamente o que `ServerGamePacketListenerImpl` faz ao sair do End (`isWasDeath=false`). Ambos retornam um **novo** `ServerPlayer`. Limpeza: `getPlayerList().remove(novo)`.

```java
public static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS = DeferredRegister.create(Registries.TEST_FUNCTION, MODID);
public static final RegistryObject<Consumer<GameTestHelper>> SMOKE = TEST_FUNCTIONS.register("smoke", () -> MyTests::smoke);
// construtor do @Mod de teste (VpmGameTestsMod, source set gametest): TEST_FUNCTIONS.register(context.getModBusGroup());

public static void smoke(GameTestHelper helper) {
    ServerLevel level = helper.getLevel();
    // ... asserts ...
    helper.succeed();
}
```
Saída real sem filtro: `2 tests are now running…`, `SMOKE: pool injection ok 87 -> 90; gameTime=11521`, `All 2 required tests passed :)`, `BUILD SUCCESSFUL in 53s` (o 2º teste não é deste mod; origem não investigada — sem o smoke test, o run executa só ele: `All 1 required tests passed :)`, exit 0).

Filtro por namespace (testado): no `build.gradle`, `register('gameTestServer') { args '--tests', 'vpmissions:*' }` → `1 tests are now running…`, `All 1 required tests passed :)`. **Atenção:** se nenhum teste casar, o servidor loga `Test selection matcher (vpmissions:*) found no tests` e a task **falha (exit 1)**. O filtro foi adicionado ao `build.gradle` na Tarefa 7, junto com os primeiros `test_instance` do mod.

**Tarefa 10:** em `vpmissions:empty3x3x3` o bloco em `relative(x, 0, z)` **não** é sólido no momento do teste (um clique de colocação nele o substituiu). Para colocar blocos via `useItemOn`, ponha antes um bloco de apoio (`level.setBlockAndUpdate(below, STONE)`).

### Source set `gametest` — testes fora do jar de release **[runtime ✔ fix final I1]**

Fontes lidas: `forgegradle-7.0.40.jar` (`javap`): `MinecraftExtensionImpl$ForProjectImpl.finish`, `MinecraftDependencyImpl.handle`, `SlimeLauncherExec.register/exec`, `SlimeLauncherRunHelper.getDefaultSourceSets`; `bootstrap-2.1.8.jar` (`ForgeBootstrap.selectRuntimeModules`).

- `net.minecraftforge.gradle.merge-source-sets=true` manda classes **e** recursos de cada source set para `build/sourceSets/<nome>` (um diretório por source set).
- O FG registra as runs para **todo** source set cujo classpath contém a dependência do Minecraft (`gametestImplementation.extendsFrom implementation` basta): aparecem `runGametestGameTestServer`, `runGametestClient` etc. O classpath do `JavaExec` de cada run é `<sourceSet>.runtimeClasspath` (+ o Slime Launcher). `SlimeLauncherOptions.classpath(...)` **substitui** o classpath inteiro do `JavaExec` (quebra com `ClassNotFoundException: net.minecraftforge.launcher.Main`) — não usar. O bloco `mods { x { source ... } }` **não** agrupa diretórios no Forge 66 (nenhuma variável `MOD_CLASSES` é passada; a opção é ignorada).
- O `ForgeBootstrap` trata cada entrada do classpath que tem `META-INF/mods.toml` como um mod; uma pasta sem `mods.toml` vira módulo comum (não enxerga o MC). Por isso o source set `gametest` é um **mod próprio, só de desenvolvimento**: `vpmissions_gametest` (`src/gametest/resources/META-INF/mods.toml` + `pack.mcmeta`, `@Mod` = `VpmGameTestsMod`, que registra `VpmGameTests.TEST_FUNCTIONS`). As funções continuam no namespace `vpmissions` (um `DeferredRegister` aceita qualquer namespace; o Forge não reclamou no log) e os dados de teste (`test_instance/*.json`, `structure/empty3x3x3.nbt`) ficam em `src/gametest/resources/data/vpmissions/`, então o filtro `--tests vpmissions:*` não mudou.
- `build.gradle`: `sourceSets { gametest { compileClasspath += main.output; runtimeClasspath += main.output } }`, `configurations { gametestImplementation.extendsFrom implementation; gametestRuntimeOnly.extendsFrom runtimeOnly }` e, como o FG cria as tasks de run depois da avaliação (`tasks.named('runGameTestServer')` falha com "not found"), `tasks.withType(JavaExec).matching { it.name == 'runGameTestServer' }.configureEach { classpath(sourceSets.gametest.output) }`. Resultado: `./gradlew runGameTestServer` → `All 50 required tests passed :)`; `jar` usa só `main.output` → nenhum arquivo de teste no jar (verificado com `unzip -l`).
- Captura de payloads S→C sem gancho no mod: `SentPayloads` (gametest) põe um `ChannelOutboundHandlerAdapter` no `EmbeddedChannel` do jogador mock (`player.connection.getConnection().channel().pipeline().addLast(...)`). Em `GameTestHelper.makeMockServerPlayerInLevel` o canal não tem encoder, então o handler vê o `ClientboundCustomPayloadPacket` com um `net.minecraftforge.network.ForgePayload` (`@ApiStatus.Internal`; `id()` = nome do canal, `write(buf)` grava `varint discriminador + mensagem`). Os discriminadores do `SimpleChannel` são sequenciais na ordem dos `addMain` (`nextIndex()`); `Channel.encode(FriendlyByteBuf, msg)` é público e serve para conferir o índice. `PacketDistributor.PLAYER` envia por `player.connection.getConnection().send(packet)` de forma síncrona (o `EmbeddedEventLoop` está sempre `inEventLoop`).

- **Idioma no GameTest:** o `GameTestServer` não chama `ServerLifecycleHooks.handleServerStarting`, então o `LanguageHook.loadLanguagesOnServer` do Forge (que põe os `assets/<mod>/lang/en_us.json` dos mods no `Language` de um servidor dedicado) **não roda**: no GameTest, `Language.getInstance()` só tem o en_us vanilla. Para testar nomes do mod, injete temporariamente um `Language` que soma o `en_us.json` do mod (`Language.loadFromJson`, `Language.inject(...)` e restaure no `finally`) — ver `NetGameTests.withModLanguage`. No servidor dedicado real e no integrado (cliente) as chaves do mod existem. Vanilla 26.3 e o Forge 66 **não** consultam chaves `tag.*` em lugar nenhum (busca nos fontes), por isso os nomes de tags/estruturas usam chaves do mod (`core.model.TargetKeys`).

## 15. Injeção nas pools de jigsaw das vilas — DECISÃO **[runtime ✔]**

Fontes: `net/minecraft/world/level/levelgen/structure/pools/{StructureTemplatePool,StructurePoolElement}.java`, `access_transformer.cfg` do Forge, `net/minecraftforge/registries/ForgeRegistries.java` (`STRUCTURE_MODIFIER_SERIALIZERS`), JSONs e NBTs de `data/minecraft/worldgen/template_pool/village/*` e `data/minecraft/structure/village/plains/town_centers/*` no `client.jar`, `javap` de `ObfuscationReflectionHelper` e do FG 7.0.40.

**Evidência:**
- Nenhuma classe `net.minecraftforge.*` referencia `StructureTemplatePool`/jigsaw. `StructureModifier` do Forge altera spawns/configurações de estrutura, não pools. → **Não existe API do Forge 66 para pools.**
- `StructureTemplatePool` tem `private final List<Pair<StructurePoolElement,Integer>> rawTemplates` (só usado por codec/`getTemplates()`) e `private final ObjectArrayList<StructurePoolElement> templates` (**mutável**; usado por `getRandomTemplate`/`getShuffledTemplates`/`size()` na geração). O AT do Forge não os abre.
- As pools são registro de datapack `Registries.TEMPLATE_POOL` (JSON em `data/minecraft/worldgen/template_pool/village/<tipo>/...`). Sobrescrever o JSON vanilla não é aditivo (conflita com outros mods) → rejeitado.
- **Centro da vila:** as peças `town_centers/*meeting_point*` só têm jigsaws para `village/<tipo>/streets`, `villagers`, `common/iron_golem`, `common/cats`, `common/well_bottoms` — **não há jigsaw de decoração no centro**. Nenhuma injeção em pool coloca o quadro exatamente no centro; o alvo prático é `minecraft:village/<tipo>/houses` (peças ligadas às ruas que saem do centro).

**Decisão:** sem mixin. No `ServerAboutToStartEvent`, obter a pool em `server.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL).getValue(id)` e adicionar `weight` cópias de `StructurePoolElement.single("vpmissions:village/<tipo>/mission_board").apply(Projection.RIGID)` ao campo `templates` por reflexão (`ObfuscationReflectionHelper.findField(StructureTemplatePool.class, "templates")` — o nome em runtime é o do fonte, pois o 26.3 não é ofuscado). Pools alvo: `minecraft:village/{plains,desert,savanna,taiga,snowy}/houses`. Provado em runtime (GameTest): `pool injection ok 87 -> 90` (peso 3), sem `InaccessibleObjectException`.
- **Implementado na Tarefa 18 [runtime ✔]** (`mc/worldgen/VillageBoardInjector`, GameTests `village_board_pools_injected` e `village_board_piece_gets_fresh_salt`). As casas se ligam às ruas por jigsaw `minecraft:building_entrance` (nome = alvo, `joint: aligned`), não `bottom`. Ruas são `terrain_matching`: a peça rígida filha fica com o jigsaw na primeira altura livre (`getFirstFreeHeight`), ou seja, y=0 da peça = primeira camada de ar se o jigsaw está em y=0.
  - **Peso:** o mínimo possível (peso 1 = 1 cópia em ~68–87) já dá **1,4–2,2 quadros/vila** (medido): uma peça pequena cabe nos lotes onde nenhuma casa coube, e a vila tem ~15 lotes de casa. Por isso a pool de casas recebe um **slot** (`vpmissions:village/<tipo>/mission_board_slot`, 2×1×1: jigsaw de entrada virado para a rua + jigsaw para a pool `vpmissions:village/<tipo>/mission_board`), e essa pool do datapack (aditiva, nosso namespace) sorteia a peça do quadro ou `empty_pool_element`. Pesos quadro:vazio afinados por tipo: plains 3:1, desert 2:1, savanna 9:1, taiga 1:1, snowy 5:1. Medição (GameTest temporário, não commitado: `Structure.generate(...)` de `minecraft:village_<tipo>` em 1000 chunks, bioma ignorado, mundo do gametest): **0,98 / 0,99 / 0,94 / 0,99 / 1,03 quadros por vila**, 57–60 % das vilas com ≥1 quadro (Poisson-like). Slots colocados por vila: 1,4–2,3; ~25 % deles não geram o quadro mesmo sem vazio (profundidade máxima 6 → só a fallback `minecraft:empty`, ou não coube). Vilas zumbi usam `village/<tipo>/zombie/houses` (não injetadas).
  - **Peça do quadro** (`vpmissions:village/<tipo>/mission_board`, 1×2×1): jigsaw `vpmissions:mission_board` com `final_state` = tora `[axis=y]` (estado invariante à rotação — o `JigsawReplacementProcessor` **não** rotaciona o `final_state`) e o quadro `face=floor` virado para a rua em cima. O quadro fica na 3ª célula depois da borda da peça de rua (slot ocupa as 2 primeiras, sem blocos). **Sem dados de block entity** no `.nbt`: o BE é criado na colocação com sal aleatório novo (R14).
  - `StructurePoolElement.single(...)` (não `legacy_single`) basta: só difere no tratamento de ar, e as peças não listam ar.
  - Idempotência: a injeção pula uma pool que já contém o slot (`SinglePoolElement.getTemplateLocation()`); pools de worldgen não são recarregadas por `/reload`, e cada carga de mundo cria pools novas. Falha de reflexão → 1 WARN e segue sem quadros.
  - Gerador dos `.nbt` (script Python de uso único, não commitado): gzip + NBT big-endian, raiz `{DataVersion:5023, size, palette:[{id, properties}], blocks:[{pos, state, nbt?}], entities:[]}`; jigsaw com `nbt {id:"minecraft:jigsaw", name, target, pool, joint, final_state}`.
- Alternativas se a reflexão quebrar: (a) Access Transformer — FG7 suporta `minecraft { accessTransformer = 'src/main/resources/META-INF/accesstransformer.cfg' }` (ou `accessTransformer = true` para o caminho padrão `META-INF/accesstransformer.cfg`; interface `MinecraftAccessTransformersContainer`), linha `public net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool templates`; força re-decompilação no Mavenizer; (b) mixin accessor — Mixin 0.8.7 + MixinExtras 0.5.4 vêm com o Forge; o FML lê o atributo de manifesto `MixinConfigs` do jar do mod (constante `MIXIN_CONFIGS_ATTR` em `JarInJarDependencyLocator`) e em dev precisa do arg `--mixin.config <arquivo>` (`ModDirTransformerDiscoverer` reconhece `-mixin/--mixin`); sem ofuscação não há refmap. Nenhuma das duas foi testada em runtime nesta tarefa.

```java
public static void injectIntoPool(MinecraftServer server, Identifier poolId, String pieceId, int weight) {
    StructureTemplatePool pool = server.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL).getValue(poolId);
    if (pool == null) return;
    StructurePoolElement element = StructurePoolElement.single(pieceId).apply(StructureTemplatePool.Projection.RIGID);
    try {
        Field f = ObfuscationReflectionHelper.findField(StructureTemplatePool.class, "templates");
        @SuppressWarnings("unchecked")
        List<StructurePoolElement> templates = (List<StructurePoolElement>) f.get(pool);
        for (int i = 0; i < weight; i++) templates.add(element);
    } catch (IllegalAccessException e) {
        throw new IllegalStateException(e);
    }
}
ServerAboutToStartEvent.BUS.addListener(e ->
    injectIntoPool(e.getServer(), Identifier.withDefaultNamespace("village/plains/houses"), "vpmissions:village/plains/mission_board", 2));
```

---

## 16. Diversos (fix final da revisão)

Fontes: `net/minecraft/server/MinecraftServer.java`, `net/minecraft/server/players/PlayerList.java`.

- `MinecraftServer.getTickCount()` → `int`, contador de ticks do servidor desde que ele iniciou (recomeça em cada servidor; não é o `gameTime` do mundo). Usado no `PayloadThrottle` (cooldown C→S por jogador/tipo).
- `PlayerList.getPlayer(UUID)` → `ServerPlayer` ou `null` (jogador online com esse UUID; após respawn devolve o objeto novo).
- Para adiar trabalho até o fim de um tick: `TickEvent.ServerTickEvent.Post.BUS.addListener(e -> ... e.server() ...)` (mesmo padrão do `MissionSync`).

## Build / testes

- `./gradlew build` → compila + roda JUnit. JUnit 5 configurado com BOM `org.junit:junit-bom:5.13.4` + `junit-jupiter` + `testRuntimeOnly 'org.junit.platform:junit-platform-launcher'` (Gradle 9 exige o launcher explícito) e `tasks.named('test', Test) { useJUnitPlatform() }`. Verificado: 1 teste JUnit temporário rodou e passou sob ForgeGradle 7.0.40 / Gradle 9.7.1.
- Use JUnit para o core puro (sem `net.minecraft`). Não foi verificado se classes do MC funcionam em JUnit (exigiriam `Bootstrap`); para lógica que toca o jogo use GameTest.
- `./gradlew runGameTestServer` → GameTests (tópico 14).
- `./gradlew runClient` → manual (ver `docs/manual-qa.md`).
- Mod id/nome/grupo ficam em: `build.gradle` (`group`, `forge.enabledGameTestNamespaces`, `--mod` do run `data`), `settings.gradle` (`rootProject.name`), `src/main/resources/META-INF/mods.toml` (`modId`, `displayName`, `authors`). As versões do MC/Forge e os intervalos do `mods.toml` ficam em `gradle.properties` e são expandidos no `mods.toml` pelo `processResources` (ver `docs/porting.md`).
