<p align="center">
  <!-- PLACEHOLDER: banner/logo (recomendado PNG 1280×400) — mesma imagem do README em inglês -->
  <img src="docs/images/banner.png" alt="Village Commissions" width="100%">
</p>

<h1 align="center">Village Commissions</h1>

<p align="center">
  Villagers e quadros das vilas oferecem missões (de minerar ferro a derrotar o Ender Dragon) recompensadas com XP e itens.
</p>

<p align="center">
  <a href="README.md">English</a> · <b>Português (Brasil)</b>
</p>

<p align="center">
  <img alt="Minecraft" src="https://img.shields.io/badge/Minecraft-26.3-62B47A">
  <img alt="Forge" src="https://img.shields.io/badge/Forge-66.0.x-1E2D3D">
  <img alt="Status" src="https://img.shields.io/badge/status-em%20desenvolvimento-orange">
</p>

> **Status:** em desenvolvimento ativo. As funcionalidades abaixo descrevem a versão 1.0 planejada.

---

## O que o mod faz

No Minecraft vanilla, as vilas são lugares onde você troca itens e vai embora. O Village Commissions dá motivos para voltar. Os villagers pedem ajuda com tarefas ligadas à profissão deles, um **Quadro de Missões** no centro da vila publica trabalhos, e cada missão concluída rende XP, itens e uma reputação crescente como aventureiro.

Tudo foi pensado para parecer parte do jogo base: fonte, sprites de interface, toasts e sons são os do vanilla.

<p align="center">
  <img src="docs/images/village-board.png" alt="Quadro de Missões numa vila" width="75%">
</p>

## Funcionalidades

### Missões de quadros e villagers
- **Quadro de Missões.** Bloco novo que aparece nas vilas geradas e também pode ser criado na bancada. Ele publica missões gerais, renovadas a cada alguns dias de jogo.
- **Missões de villagers.** Use Shift + clique direito num villager com profissão para ver os pedidos dele. O armeiro quer minérios, o pescador quer peixes, o cartógrafo quer que você explore. Villagers de nível mais alto oferecem trabalhos mais difíceis.
- **Interface familiar.** As ofertas abrem numa tela no mesmo formato da tela de trocas dos villagers.

<p align="center">
  <img src="docs/images/board-screen.png" alt="Tela de ofertas do Quadro de Missões" width="48%">
  <img src="docs/images/missao_villager_cartographer.png" alt="Tela de missões de um villager" width="48%">
</p>

### Vários tipos de objetivo

<p align="center">
  <img src="docs/images/mission-objectives.png" alt="Tipos de objetivos de missões" width="90%">
</p>

| Objetivo | Exemplo |
|---|---|
| Coletar / entregar | Trazer 20 trigos |
| Minerar | Minerar 32 minérios de ferro |
| Caçar | Derrotar 15 mortos-vivos |
| Chefe | Derrotar o Ender Dragon, o Wither, o Warden ou um Guardião Ancião |
| Explorar | Visitar uma selva ou encontrar um monumento oceânico |
| Criar | Criar 4 estantes de livros |
| Pescar | Pescar 5 salmões |
| Reproduzir | Reproduzir 6 vacas |

As missões são **geradas proceduralmente** a partir de modelos, então raramente o mesmo pedido aparece duas vezes com os mesmos números.

### Recompensas e níveis de dificuldade
Toda missão dá **XP**, além de itens sorteados conforme o nível:

<p align="center">
  <img src="docs/images/reward-tiers.png" alt="Níveis de dificuldade e recompensas" width="90%">
</p>

| Nível | XP base | Exemplos de recompensa |
|---|---|---|
| Comum | 50–100 | Pão, ferro, esmeraldas |
| Incomum | 150–300 | Ouro, ferramentas, mais esmeraldas |
| Raro | 400–700 | Diamantes, livros encantados |
| Épico | 1000–1500 | Fragmentos de netherite, encantamentos raros |
| Lendário | 3000–5000 | Netherite, Totem da Imortalidade, Élitros |

Ao terminar o trabalho, você **volta à vila** para entregá-lo. É essa volta que faz as vilas importarem.

### Rank de aventureiro
Cada missão concluída dá pontos de rank. Um rank mais alto permite manter mais missões ao mesmo tempo e aceitar níveis mais difíceis. As caçadas lendárias a chefes só ficam disponíveis para heróis experientes.

<p align="center">
  <img src="docs/images/adventurer-ranks.png" alt="Ranks de aventureiro" width="90%">
</p>

| Rank | Pontos | Missões ativas | Libera |
|---|---|---|---|
| Novato | 0 | 2 | Comum |
| Aprendiz | 10 | 3 | Incomum |
| Aventureiro | 40 | 4 | Raro |
| Veterano | 120 | 5 | Épico |
| Herói | 300 | 6 | Lendário |
| Lendário | 600 | 6 | Só título |

As ofertas acima do seu rank continuam aparecendo no quadro, bloqueadas, para você ver o que vem pela frente.

### Prazos
Algumas missões precisam ser concluídas em um número de dias de jogo. Dormir ou usar `/time set` não faz o prazo vencer antes da hora.

### Um HUD que combina com o jogo
As missões ativas aparecem na tela no mesmo estilo da barra lateral do scoreboard vanilla. Toasts avisam quando um trabalho está pronto para entrega ou quando você sobe de rank.

- Pode ser desligado a qualquer momento ou usado em modo compacto.
- **Arraste para qualquer lugar** no editor de HUD. Ele se encaixa na âncora mais próxima, entre 9 opções, e continua visível em qualquer escala de interface.
- Some automaticamente com F1, com a tela de debug e com menus abertos.

<p align="center">
  <!-- PLACEHOLDER: screenshot in-game com o HUD mostrando 2–3 missões ativas (uma verde / pronta) -->
  <img src="docs/images/hud.png" alt="HUD de missões" width="80%">
</p>

<!-- <p align="center">
 PLACEHOLDER: GIF curto arrastando o HUD no editor de HUD
  <img src="docs/images/hud-editor.gif" alt="Editor de HUD" width="70%">
</p> -->

### Diário de Missões
Aperte **J** para abrir o diário. Ele tem abas no estilo da tela de Progressos:

- **Ativas:** progresso, tempo restante, quem deu a missão e onde.
- **Concluídas:** recompensas recebidas, dia do jogo e data real, e onde foi entregue (dimensão, coordenadas, bioma, quadro ou villager).
- **Canceladas / Expiradas.**
- **Estatísticas:** seu rank, progresso até o próximo, totais por tipo e chefes derrotados.

<p align="center">
  <img src="docs/images/missoes_aceitas.png" alt="Diário de Missões - Aba de missões ativas" width="48%">
  <img src="docs/images/estatisticas.png" alt="Diário de Missões - Aba de estatísticas" width="48%">
</p>

### Multiplayer
Feito para servidores desde o início. O servidor controla todo o progresso. Em lutas contra chefes, todos os jogadores que ajudaram recebem crédito na própria missão.

---

## Instalação

1. Instale o **Minecraft Forge 66.0.x** para **Minecraft 26.3**.
2. Coloque o `.jar` na pasta `mods`.
3. Em servidores, o mod é necessário **tanto no servidor quanto em todos os clientes**.

<!-- PLACEHOLDER: links do CurseForge / Modrinth quando as páginas existirem -->
Downloads: *em breve* (CurseForge · Modrinth)

## Receita do Quadro de Missões

<p align="center">
  <img src="docs/images/commission-board-crafting.png" alt="Criação do Quadro de Missões" width="85%">
</p>

```
Papel   Papel   Papel
Tábua   Livro   Tábua
Tábua   Tábua   Tábua
```
Funciona com qualquer tipo de tábua de madeira.

<!-- PLACEHOLDER (opcional): screenshot da receita na bancada -->

## Controles

| Tecla | Ação |
|---|---|
| `J` | Abrir o Diário de Missões |
| *(sem atalho)* | Mostrar/ocultar o HUD |
| Shift + clique direito no villager | Ver as missões daquele villager |
| Clique direito no Quadro de Missões | Ver as missões do quadro |

Todas as teclas podem ser alteradas em *Opções → Controles*.

## Configuração

**Cliente** (`config/villagecommissions-client.toml`): ligar/desligar o HUD, âncora, deslocamento, modo compacto, máximo de linhas, título.

**Servidor** (`villagecommissions-server.toml`):

| Opção | Padrão | Descrição |
|---|---|---|
| `boardOfferCount` | 4 | Ofertas por quadro |
| `offerRefreshDays` | 2 | Dias de jogo até as ofertas se renovarem |
| `xpMultiplier` | 1.0 | Multiplicador de todo o XP de recompensa |
| `maxHistory` | 200 | Missões encerradas guardadas por jogador |
| `ignorePlayerPlaced` | true | Blocos colocados por jogadores não contam para mineração |
| `enableBossMissions` | true | Permite missões de chefe |
| `bossParticipationRadius` | 128 | Distância em que quem ajudou recebe crédito no chefe |

## Criando suas próprias missões (datapacks)

As missões são arquivos JSON simples. Coloque os arquivos em `data/<seu_namespace>/villagecommissions/missions/` num datapack e rode `/reload`:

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

Tipos de objetivo: `collect_item`, `mine_block`, `kill_entity`, `kill_boss`, `visit`, `craft_item`, `fish_item`, `breed_animal`. Os alvos aceitam IDs (`minecraft:iron_ore`) ou tags (`#minecraft:iron_ores`). As loot tables de recompensa podem ser sobrescritas como qualquer outra loot table.

## Comandos

Exigem nível de permissão 2.

| Comando | Descrição |
|---|---|
| `/villagecommissions give <jogador> <modelo>` | Dá uma missão |
| `/villagecommissions complete <jogador> <id>` | Marca uma missão como pronta para entrega |
| `/villagecommissions reset <jogador>` | Apaga as missões e o histórico do jogador |
| `/villagecommissions rank set <jogador> <pontos>` | Define os pontos de rank |
| `/villagecommissions refresh <pos>` | Sorteia novamente as ofertas de um quadro |

## Compilando a partir do código-fonte

Requer o JDK na versão usada pelo Forge 66.

```bash
git clone https://github.com/<seu-usuario>/village-commissions.git
cd village-commissions
./gradlew build               # jar em build/libs
./gradlew test                # testes unitários
./gradlew runGameTestServer   # testes dentro do jogo
```

As versões alvo do Minecraft/Forge ficam em `gradle.properties`. Para portar para uma nova versão do Minecraft, veja [docs/porting.md](docs/porting.md).

## Traduções

Disponível em inglês e português (Brasil). Traduções são bem-vindas: copie `src/main/resources/assets/villagecommissions/lang/en_us.json` e abra um pull request.

## Licença

Este projeto está licenciado sob **MIT**. Veja [`LICENSE`](LICENSE.txt).

---

<sub>Não é um produto oficial do Minecraft. Não é aprovado nem associado à Mojang ou à Microsoft.</sub>
