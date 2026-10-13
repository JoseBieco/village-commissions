# QA manual

Passos que exigem jogo/GUI e não podem ser executados por agentes (ruling R1). Marque quando conferir.

## Tarefa 0 — Setup do projeto

- [ ] `./gradlew runClient` abre o jogo (MC 26.3 / Forge 66.0.9) sem crash.
- [ ] Na tela "Mods", "Vanilla Plus Missions" (`vpmissions`, versão 1.0.0, autor José Bieco) aparece listado.

## Tarefa 6 — Bootstrap, configs e registro

- [ ] `./gradlew runClient` abre o jogo e um mundo sem crash.
- [ ] Aba criativa "Blocos funcionais": o item "Mission Board" / "Quadro de Missões" aparece (não existe aba própria). Nome correto em en_us e pt_br.
- [ ] O bloco pode ser colocado e quebrado (provisório, sem interação até a Tarefa 8).
- [ ] `config/vpmissions-client.toml` é gerado com os padrões: hudEnabled=true, hudAnchor=TOP_RIGHT, hudOffsetX/Y=0, hudCompact=false, hudMaxLines=5, hudShowTitle=true.
- [ ] `saves/<mundo>/serverconfig/vpmissions-server.toml` é gerado com os padrões (boardOfferCount=4, offerRefreshDays=2, xpMultiplier=1.0, maxHistory=200, ignorePlayerPlaced=true, enableBossMissions=true, bossParticipationRadius=128).

## Tarefa 7 — Carregador de modelos e dados anexados

- [ ] Com uma missão ativa (via `ServerMissions`; comando `/vpmissions give` chega na Tarefa 15), entrar no End, derrotar/pular e voltar pelo portal de saída → as missões ativas, o histórico e o rank continuam lá. (O caminho de código `respawn(..., true, CHANGED_DIMENSION)` já é coberto pelo GameTest `state_survives_death`.)
- [ ] Sair e entrar de novo no mundo → as missões ativas continuam lá (persistência em disco da capability do jogador).
- [ ] `/reload` com um modelo inválido num datapack → log `WARN` "Ignoring mission template <id> from <arquivo> ...: <motivo>" e os demais modelos continuam carregados.

## Tarefa 8 — Quadro de Missões e ofertas

- [ ] Craftar o Quadro pela receita `PPP / WBW / WWW` (papel, livro, qualquer tábua) na mesa de trabalho.
- [ ] Colocar o Quadro na parede (clicando na lateral de um bloco): fica encostado, frente com os papéis voltada para o jogador; nas 4 direções.
- [ ] Colocar o Quadro no chão (clicando no topo de um bloco): fica em pé com os pés, frente voltada para o jogador.
- [ ] Quebrar o bloco de apoio (parede ou chão) → o Quadro cai como item. Quebrar com machado é mais rápido e dropa o item.
- [ ] Textura (madeira + papéis) aparece no bloco, no item (inventário/mão) e nas partículas; nome correto em en_us e pt_br.
- [ ] Clique direito no Quadro: nenhum erro/crash (a tela chega na Tarefa 9).
- [ ] Villager com profissão: clique normal abre as trocas; Shift + clique direito NÃO abre as trocas (tela de missões na Tarefa 9). Nitwit/desempregado/filhote com Shift + clique: comportamento vanilla.


## Tarefa 9 — Rede e cache do cliente

- [ ] `./gradlew runServer` (servidor dedicado; aceitar o EULA) sobe sem `ClassNotFoundException`/`NoClassDefFoundError` de classes de cliente (`net.minecraft.client.*`, `ClientPayloadHandler`).
- [ ] Servidor dedicado + 2 clientes (`runClient` com nomes diferentes, ex. `--username Alice` / `--username Bob`): os dois abrem o mesmo Quadro e clicam Aceitar na mesma oferta → só um recebe a missão; o outro vê "This offer is no longer available." / "Esta oferta não está mais disponível." (a tela do Quadro chega na Tarefa 13; até lá, testar com um cliente de debug ou repetir após a Tarefa 13).
- [ ] Aceitar a 20 blocos (pacote forjado ou após a Tarefa 13 afastando-se com a tela aberta) → mensagem "You are too far away." e nenhuma missão.
- [ ] Entrar no mundo, morrer e renascer, ir ao Nether e voltar → o HUD (Tarefa 14) mostra as missões ativas e o rank corretos depois de cada evento (sync completo no login, respawn e troca de dimensão).
- [ ] Sair do servidor e entrar em outro mundo → nenhuma missão do mundo anterior aparece (cache do cliente limpo no logout).
