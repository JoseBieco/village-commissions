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

## Tarefa 10 — Rastreadores de objetivos

- [ ] Missão `mine_block` de minério de ferro: minerar minério natural conta 1 por bloco; colocar um minério de ferro e minerá-lo não conta (com `ignorePlayerPlaced = true`); com `ignorePlayerPlaced = false` conta.
- [ ] Missão `kill_entity` (zumbi): matar com espada e com flecha do próprio arco conta; zumbi morto pelo lobo domado ou por lava/queda não conta.
- [ ] Missão `collect_item` (diamante): o progresso sobe ao pegar diamantes (até ~1 s de atraso), cai ao jogá-los fora e a missão volta de "pronta" para ativa; diamantes dentro de uma shulker no inventário ou no slot de armadura não contam; mão secundária conta.
- [ ] Missão `craft_item` (tábuas): shift-click no resultado com 4 troncos na grade conta 16.
- [ ] Missão `fish_item` (bacalhau): pescar um bacalhau conta 1; pescar outro item não conta.
- [ ] Missão `breed_animal` (vaca): alimentar duas vacas com trigo e o filhote nascer conta 1 para quem alimentou.
- [ ] Missão `visit` de bioma (ex. `minecraft:desert`) completa até ~2 s depois de entrar no bioma; `visit` de estrutura (ex. `#minecraft:village`) completa só dentro de uma peça da vila (casa/rua), não no espaço vazio do bounding box.
- [ ] `kill_boss` (Wither) em servidor com 2 clientes: os dois acertam o Wither nos últimos 30 s e estão perto na morte → ambos recebem progresso; um terceiro jogador a mais de 128 blocos não recebe.
- [ ] `kill_boss` (Dragão do Fim) em grupo: todos que acertaram o dragão (inclusive por explosão de cristal) e estão no raio recebem crédito no golpe final.
- [ ] O HUD/delta (Tarefa 14) mostra o progresso atualizado logo após cada evento acima.

## Tarefa 11 — Entrega, recompensas e expiração

- [ ] Entregar uma missão pronta num Quadro: a barra de XP sobe pelo valor da missão em **pontos** (com `xpMultiplier = 2.0` o dobro), os itens aparecem no inventário, ouve-se o som de orbe de XP.
- [ ] Entregar com o inventário cheio: os itens excedentes caem aos pés do jogador e podem ser pegos na hora (só por ele).
- [ ] Missão `collect_item` (5 diamantes) com 3 no inventário: "Entregar" mostra a mensagem de itens faltando e nada é removido; com 7 (inclusive na mão secundária) a entrega remove exatamente 5.
- [ ] Missão de villager: entregar em outro villager é recusado com a mensagem de emissor errado; no próprio villager funciona.
- [ ] Subir de rank numa entrega: som de desafio concluído (toast de rank na Tarefa 14).
- [ ] Missão com prazo: avançar com `/time add` até passar o prazo → expira em até 5 s (100 ticks) e some do HUD; dormir não acelera o prazo.
- [ ] Sair do servidor com uma missão perto do prazo, esperar (outro jogador mantém o mundo rodando) e voltar após o prazo → a missão expira no login e o Diário mostra a data do prazo.
- [ ] Diário (Tarefa 16): a missão entregue lista as recompensas recebidas, o local (dimensão, coordenadas, bioma) e as datas.

## Tarefa 12 — Comandos de administração

- [ ] Em um servidor com 2 jogadores (um OP nível 2, outro sem OP): o jogador sem OP não vê nem executa `/vpmissions`; o OP vê o autocomplete de `give <player> <template>` (ids dos modelos carregados) e de `complete <player> <missionId>` (ids das missões ativas do alvo).
- [ ] `/vpmissions give <player> <template>` ignora limite de vagas/rank; o HUD do alvo mostra a missão na hora. `complete` marca como pronta (o HUD mostra o toast); numa missão `collect_item` sem os itens ela volta a ativa em até 1 s (esperado). `reset` zera HUD/Diário/rank; `rank set` muda o rank mostrado. `refresh <x y z>` num Quadro regenera as ofertas (reabrir o Quadro); fora de um Quadro mostra a mensagem de erro (em pt_br e en_us).

## Tarefa 13 — Tela do Quadro / Villager

- [ ] Clicar com o botão direito num Quadro de Missões → abre a tela no layout da tela de trocas (mesmo tamanho/textura; os slots da direita não aparecem). Título "Mission Board" / "Quadro de Missões"; rótulo "Missions" / "Missões" sobre a lista.
- [ ] Interagir (agachado, conforme a Tarefa 8) com um villager com profissão → mesma tela; título = nome customizado do villager ou a profissão (ex.: "Armorer" / "Armeiro").
- [ ] Lista à esquerda: ícone do alvo + nome na cor do tier (Comum branco, Incomum verde, Raro aqua, Épico roxo claro, Lendário dourado). Ícones: item/bloco = o próprio; entidade = ovo de spawn (Dragão/Wither sem ovo = crânio de esqueleto); bioma = bússola; estrutura = mapa preenchido; tag = primeiro item da tag.
- [ ] Passar o mouse numa oferta → tooltip com descrição ("Mine 16 × Iron Ore" / "Minerar 16 × Minério de Ferro") e tier.
- [ ] Painel direito: descrição, tier colorido, prazo em dias ("Deadline: 2 days" / "Prazo: 2 dias"; "No time limit" / "Sem prazo" quando 0), XP, "Possible rewards:" com a grade de itens; tooltip vanilla do item ao passar o mouse nos slots.
- [ ] Oferta com rank acima do jogador (ex.: `/vpmissions rank set` baixo + quadro com oferta rara): cadeado vanilla na linha, tooltip e linha vermelha "Requires rank …" / "Requer o rank …"; botão Aceitar desabilitado com o mesmo tooltip.
- [ ] Com todas as vagas ocupadas: Aceitar desabilitado com tooltip "You have no free mission slot…" / "Você não tem vaga…".
- [ ] Aceitar uma oferta → a oferta some da lista **sem fechar nem piscar a tela** (refresh R17), a seleção passa para a oferta seguinte e a rolagem se mantém.
- [ ] Dois jogadores (runServer + 2 clientes) com a mesma tela aberta: o primeiro aceita → o segundo, ao clicar Aceitar, recebe "This offer is no longer available." e a oferta some da tela dele.
- [ ] Seção "Turn in" / "Entregar" no fim da lista com as missões entregáveis neste emissor (verde = pronta; cinza = em andamento). Selecionar uma pronta → Entregar habilitado; clicar → a missão sai da seção e a recompensa chega. Em andamento → Entregar desabilitado com tooltip "Not ready yet (x/y)" / "Ainda não está pronta (x/y)".
- [ ] Missão de villager cujo villager morreu: aparece na seção Entregar de um Quadro com a nota "Its villager can't be found…" / "O villager dela não foi encontrado…".
- [ ] Missão de coleta: largar os itens com a tela aberta (Q no inventário antes) → a linha fica cinza e Entregar desabilita quando o servidor sincroniza.
- [ ] Mais de 7 linhas (quadro com `boardOfferCount` alto + missões a entregar): rolagem pela roda do mouse e arrastando o scroller vanilla.
- [ ] Quadro sem ofertas e sem missões a entregar → "No missions available right now." / "Nenhuma missão disponível no momento.".
- [ ] GUI scale 1, 2, 3, 4 e Auto, e redimensionar a janela com a tela aberta: tudo dentro da textura, textos sem sobrepor botões/slots, seleção mantida.
- [ ] Repetir a verificação de textos com o idioma em en_us e em pt_br (nenhuma chave crua `vpmissions.*` visível).

## Tarefa 14 — HUD de missões, toasts e teclas

- [ ] Com 1–3 missões ativas: painel no canto superior direito (padrão), fundo preto translúcido igual ao do scoreboard, título "Missions" / "Missões" com faixa um pouco mais escura; cada linha = ícone 16 px do alvo + descrição + `atual/total`.
- [ ] Cores: ativa branca; pronta (`/vpmissions complete`) verde; missão com menos de 1 dia de jogo até o prazo (`/time add` até faltar < 24000 ticks) amarela; pronta continua verde mesmo perto do prazo.
- [ ] `hudMaxLines` = 2 com 4 missões → 2 linhas + linha `+2`. `hudShowTitle=false` some o título. `hudCompact=true` → ícone 8 px + só o contador.
- [ ] Descrição longa (ex.: alvo de tag com nome comprido) é cortada com "..." e o contador continua alinhado à direita.
- [ ] As 9 âncoras (`hudAnchor` no `vpmissions-client.toml`) com deslocamento 0 e com deslocamentos enormes (±10000): painel sempre inteiro dentro da tela; GUI scale 1, 2, 3, 4 e Auto; redimensionar a janela pequena/grande.
- [ ] Oculto com F1, com F3 (tela de debug), com qualquer tela aberta (inventário, chat, pausa, Quadro) e com `hudEnabled=false`; volta ao fechar.
- [ ] Com um scoreboard na sidebar (`/scoreboard objectives setdisplay sidebar …`) e uma bossbar (`/bossbar add …`): o scoreboard é desenhado por cima do painel quando se sobrepõem (camada logo abaixo do scoreboard); a bossbar fica por baixo.
- [ ] Controles → categoria "Vanilla Plus Missions": "Mission Journal" = J, "Toggle Mission HUD" sem atalho; atribuir uma tecla ao toggle → alterna o HUD e o valor persiste em `vpmissions-client.toml` após reiniciar. J ainda não abre nada (Diário na Tarefa 16).
- [ ] Toasts no visual do toast de advancement (ícone do alvo à esquerda): aceitar oferta no Quadro → "Mission Accepted!" com a descrição; ficar pronta → "Mission Ready!"; entregar → "Mission Complete!"; expirar → "Mission Expired" (título vermelho); subir de rank na entrega → "Rank Up!" (título roxo, frasco de XP, "You are now Apprentice"). Só o som de entrada/saída do toast toca no cliente; o som de level-up / desafio vem do servidor (uma vez só).
- [ ] Login, morte/respawn e voltar do End com missões ativas **não** mostram "Mission Accepted!"; `/vpmissions give` mostra (esperado).
- [ ] Repetir os textos em pt_br (nenhuma chave crua visível).

## Tarefa 15 — Tela de edição do HUD

- [ ] Lista de mods → Vanilla Plus Missions → botão Config abre a tela "HUD Position"; "Done"/Esc volta à lista de mods.
- [ ] Sem missões ativas: painel com 3 linhas de exemplo (minério de ferro 12/32 branca, pão 8/8 verde, zumbi 3/10 amarela). Com missões ativas: mostra as reais.
- [ ] Arrastar o painel com o botão esquerdo: ele segue o mouse sem sair da tela; ao soltar, o HUD no jogo fica exatamente onde foi solto. Testar os 4 cantos e o centro; fechar e reiniciar o jogo → a posição persiste (`vpmissions-client.toml`).
- [ ] "Compact" e "Title" alternam o painel na hora, com o texto On/Off, e persistem; "Reset to Default" volta ao canto superior direito com deslocamento 0.
- [ ] Mudar a GUI scale (1–4, Auto) depois de salvar uma posição em um canto/borda → o painel continua inteiro visível, tanto na tela de edição quanto no HUD.
- [ ] Textos em en_us e pt_br (nenhuma chave crua). O botão "Editar HUD" do Diário é da Tarefa 16 (usar `HudEditScreen.open(parentScreen)`).

## Tarefa 16 — Diário de Missões

- [ ] `J` abre o Diário (janela e abas laterais dos Advancements, sem pausar); `J` (com a busca sem foco) ou Esc fecha. A aba aberta por último é lembrada.
- [ ] Ativas: com `/vpmissions give` (2–3 missões, uma com prazo < 1 dia): ícone, descrição na cor do tier, progresso (verde "Pronta para entregar" quando pronta), tempo restante em dias/horas de jogo (amarelo se < 1 dia; `/time set` não muda), emissor (Quadro de Missões / nome customizado / profissão) e origem (dimensão + XYZ). Roda do mouse rola a lista com barra à direita.
- [ ] Cancelar: abre o ConfirmScreen vanilla; "Não" volta ao Diário sem mudanças; "Sim" volta ao Diário e a missão some quando o sync chega (aparece em Canceladas/Expiradas).
- [ ] Concluídas: após `complete` + entrega em quadro e villager: ícones das recompensas com contagem e tooltip, "+N XP", "Dia N · data real" no formato do idioma (en_us vs pt_br), local (dimensão + XYZ + bioma traduzido) e emissor.
- [ ] Canceladas/Expiradas: status (Cancelada vermelho / Expirada dourado), dia + data, progresso, origem e emissor.
- [ ] Paginação com mais de 20 entradas (`<`/`>`, rótulo "1 / 2"; botões desativados nas pontas). Busca: digitar "iron"/"ferro" filtra ~300 ms após parar de digitar, volta à página 1; resultado vazio mostra "Nenhuma missão corresponde à busca".
- [ ] Estatísticas: rank, barra de XP até o próximo rank com "pontos / próximo", totais por status, por tipo e chefes derrotados; atualiza após entrega/cancelamento/expiração (R18); "Lenda" mostra a barra cheia.
- [ ] "Editar HUD" abre a tela de edição; Done/Esc volta ao Diário na mesma aba.
- [ ] Todos os textos em en_us e pt_br (nenhuma chave crua; títulos longos cortados com reticências) e GUI scale 1–4 sem sobreposição da janela com os botões de baixo.

## Tarefa 18 — Quadro gerado nas vilas

- [ ] Em 5 mundos novos (um por tipo), `/locate structure minecraft:village_plains`, `village_desert`, `village_savanna`, `village_taiga`, `village_snowy` e ir até a vila: procurar o Quadro de Missões em pé sobre uma tora da madeira da vila (carvalho / selva / acácia / abeto / abeto descascado), virado para a rua, a poucos blocos dela. Em média ~1 por vila (algumas vilas não têm nenhum, algumas têm 2–3); se a primeira vila não tiver, testar a próxima (`/locate` de outro ponto).
- [ ] O quadro gerado funciona: clique direito abre a tela com ofertas; aceitar uma oferta funciona. Dois quadros gerados (na mesma vila ou em vilas diferentes) mostram ofertas diferentes (sal próprio, R14).
- [ ] Nenhum bloco jigsaw visível perto do quadro; nada flutuando; a tora e o quadro não ficam enterrados em terreno inclinado.
- [ ] Log do servidor ao criar o mundo: sem `WARN` "Vanilla Plus Missions: ..." nem "Empty or non-existent pool".

## Tarefa 19 — Release QA (spec §12)

Ambiente: servidor dedicado (`./gradlew runServer`, EULA aceito só em `run/`) + 2 clientes (`runClient`, o segundo com `--username` diferente). Nada abaixo foi executado por agente (R1).

- [ ] Aceitar: em um Quadro de Missões, os 2 clientes veem as mesmas ofertas; aceitar a mesma oferta quase ao mesmo tempo: só um recebe, o outro vê a mensagem `offer_taken`. Aceitar também em um villager com profissão.
- [ ] Entregar: cumprir um objetivo (ex.: `collect_item`), a missão vira "Pronta para entregar" com toast + som; entregar no Quadro (e no villager emissor); XP + itens no inventário; inventário cheio dropa o excedente aos pés.
- [ ] Cancelar: pelo Diário, com ConfirmScreen; a missão vai para Canceladas/Expiradas.
- [ ] Expirar: missão com prazo curto (`/vpmissions give` de um modelo com `time_limit_days`) expira após avançar `gameTime`; `/time set` e dormir NÃO alteram o prazo; expira também no próximo login se o jogador estava offline.
- [ ] Dragão em grupo: os 2 clientes com a missão `boss_ender_dragon`, ambos causam dano; ao matar o Dragão, ambos recebem crédito (dentro de 128 blocos); um terceiro jogador longe/sem dano não recebe.
- [ ] Morte e volta do End: morrer e respawnar; voltar do End pelo portal de saída; missões ativas, histórico, rank e HUD continuam e são ressincronizados.
- [ ] `/reload` removendo um modelo com missão ativa: remover o JSON do datapack, `/reload`; a missão continua rastreando, aparece no HUD/Diário com o texto de fallback e pode ser entregue.
- [ ] HUD nas 9 âncoras (TOP_LEFT, TOP_CENTER, TOP_RIGHT, MIDDLE_LEFT, CENTER, MIDDLE_RIGHT, BOTTOM_LEFT, BOTTOM_CENTER, BOTTOM_RIGHT): sem sobreposição problemática com chat/hotbar/efeitos; F1 oculta; F3 não quebra o layout; tecla de alternar o HUD.
- [ ] pt_br / en_us: trocar o idioma e conferir HUD, toasts, Quadro, Diário, comandos e tooltips (nenhuma chave crua `vpmissions.*`).
- [ ] GUI scale 1, 2, 3 e 4 (e redimensionar a janela): HUD sempre dentro da tela, Quadro e Diário sem textos cortados/sobrepostos.
- [ ] Mundo vanilla existente (brief, passo 3): copiar um mundo single player vanilla existente para `saves`, abrir com o mod, jogar alguns minutos, sair e reabrir: sem crash, sem erro do mod no log; o Quadro de Missões funciona; fechar e reabrir mantém as missões.
- [ ] Servidor dedicado com mundo existente: iniciar `runServer` sobre um mundo vanilla antigo, 2 clientes entram e saem; o log sem `ERROR`/exceções de `vpmissions`.
- [ ] Config: editar `serverconfig/vpmissions-server.toml` e `config/vpmissions-client.toml`, reiniciar, e conferir os efeitos (`boardOfferCount`, `xpMultiplier`, `enableBossMissions=false` sem ofertas de chefe, `hudAnchor` etc.).
- [ ] Comandos (permissão 2): `/vpmissions give|complete|reset|rank set|refresh` funcionam para OP e são negados a jogador comum.
- [ ] Receita do Quadro e drop do bloco; Quadro gerado em vilas (ver Tarefa 18).
- [ ] README: seguir os passos (criar um modelo por datapack, `/reload`, `/vpmissions give`) em um mundo novo e confirmar que o exemplo funciona.

### Proxy automatizado da Tarefa 19 (executado por agente, não substitui os itens acima)

- `runServer --nogui` inicia ("Loaded 74 mission templates", "Done (3.301s)") e para limpo via `stop` no stdin. Sem ERROR/exceção do mod no log.

## Correções da revisão final (I1–I3, M1–M9, T13)

Nada abaixo foi executado por agente (R1).

- [ ] I2: em en_us e pt_br, abrir o Quadro e o Diário com missões de tag/estrutura (ex.: `board_chop_logs`, `board_explore_ancient_city`, `cartographer_visit_village`) e conferir nomes traduzidos ("Troncos", "Cidade Antiga", "Vila"), não "Logs"/"Ancient City" gerados do id em pt_br.
- [ ] I3: Diário com a aba Ativas vazia mostra a dica de Shift + clique direito; a tela do Quadro mostra a mesma dica abaixo do painel (não aparece na tela de um aldeão).
- [ ] M1: missão de coletar pronta → soltar os itens (volta a Ativa) → pegar de novo: o toast "Pronta" aparece só na primeira vez.
- [ ] M2: com uma missão ativa de um modelo, a mesma missão em outro Quadro fica com Aceitar desativado e tooltip "já tem uma missão ativa igual"; `/vpmissions give` ainda permite.
- [ ] M3: clicar rápido nas páginas/abas do Histórico do Diário: a última página/aba pedida sempre aparece (nada fica "carregando").
- [ ] M4: com `xpMultiplier = 2.0` no servidor dedicado, a tela do Quadro mostra o XP dobrado e a entrega dá esse valor.
- [ ] M5/T13: renomear um aldeão com nome muito longo (`/data merge entity ... {CustomName:...}`), Shift + clique direito: a tela abre, o título é cortado com "...", aceitar e entregar funcionam sem desconectar.
- [ ] M6: `/vpmissions give` repetido para além de 50 missões ativas mostra o erro traduzido.
