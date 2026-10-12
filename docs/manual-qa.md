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
