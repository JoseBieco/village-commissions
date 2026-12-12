# Portar para uma nova versão do Minecraft

## Modelo

- **`master` = versão mais nova do MC.** É onde entram os recursos novos.
- **`mc/<versão>` = manutenção** de uma versão antiga (ex.: `mc/26.3`). Só é criada no port, e só recebe
  correções (cherry-pick do `master` ou commit direto). Se não for lançar nada para a versão antiga, ela
  só serve de marco.
- **Versões alvo ficam só em `gradle.properties`** (`minecraft_version`, `forge_version` e os intervalos
  gravados no `mods.toml`). `build.gradle` e `mods.toml` leem de lá.
- **Jar e tag levam a versão do MC:** `vpmissions-<mod>+mc<mc>.jar`, tag `v<mod>+mc<mc>`
  (ex.: `v1.0.2+mc26.4`). O workflow de release falha se a parte `mc` da tag não bater com o
  `gradle.properties` do commit marcado.
- **`docs/api-notes.md` descreve a versão do branch onde está.** No port, atualize-o no lugar; o
  branch `mc/<antiga>` guarda a versão anterior. O que mudou fica no histórico no fim deste arquivo.
- **CI** (`.github/workflows/ci.yml`) roda `./gradlew build runGameTestServer` a cada push no
  `master` e em `mc/**`, então cada versão roda os próprios testes.

## Camadas

| Camada | Depende do MC? | No port |
|---|---|---|
| `core/` | Não (garantido pelo `CoreIsolationTest`) | Não deve precisar mudar |
| `mc/`, `client/`, `VpMissions` | Sim | É aqui que o port quebra |
| `src/gametest/` | Sim | Pode quebrar com mudanças na API de GameTest |
| `src/main/resources` (JSON, loot, estruturas `.nbt`, modelos) | Formato de dados do MC | Ver data pack / resource pack format da versão nova |

## Checklist (exemplo: 26.3 → 26.4)

1. **Partir de um working tree limpo** no `master`, com tudo commitado e o CI verde.
2. **Marcar a versão antiga:** `git branch mc/26.3` e `git push -u origin mc/26.3`.
3. **Criar o branch do port:** `git switch -c port/26.4`.
4. **Achar a versão do Forge** para a 26.4 em <https://files.minecraftforge.net> (e o changelog dela).
   Ver também se o MDK novo mudou o plugin do ForgeGradle, a versão do Gradle
   (`gradle/wrapper/gradle-wrapper.properties`) ou do Java (`java.toolchain` no `build.gradle` e
   `java-version` nos workflows).
5. **Editar `gradle.properties`:**
   ```properties
   minecraft_version=26.4
   forge_version=<versão do Forge 26.4>
   minecraft_version_range=[26.4,26.5)
   forge_version_range=[<major do Forge>,)
   loader_version_range=[<major do Forge>,)
   ```
6. **Compilar:** `./gradlew build`. Corrigir cada erro em `mc/`, `client/` e `src/gametest/`. Para cada
   API que mudou, ler os fontes novos (caminhos em `docs/api-notes.md` → "Onde estão os fontes", trocando
   `26.3-66.0.9` pela versão nova) e **atualizar a seção correspondente do `api-notes.md`** antes de usar.
7. **Testes:** `./gradlew build runGameTestServer` precisa passar com o mesmo número de testes de antes.
   Teste que sumiu é teste que não foi descoberto: conferir o tópico 14 do `api-notes.md`.
8. **Dados e recursos:** abrir o jogo (`./gradlew runClient`) e seguir `docs/manual-qa.md`. Conferir
   em especial modelos/blockstates do mural, loot tables, as estruturas `.nbt` das vilas (podem precisar
   ser salvas de novo no jogo se o formato mudar) e a injeção nas pools de jigsaw (tópico 15).
9. **Textos:** trocar 26.3 / Forge 66 pela versão nova nos badges e na seção de instalação de
   `README.md` e `README.pt-BR.md`, e no título do `docs/api-notes.md`.
10. **Registrar** o port no histórico abaixo e no `CHANGELOG.md`.
11. **Integrar:** merge de `port/26.4` no `master`, push, esperar o CI.
12. **Lançar:** subir `modVersion` (ou só usar a tag) e criar a tag `v<mod>+mc26.4`; o workflow de
    release gera e anexa `vpmissions-<mod>+mc26.4.jar`.

## Lançar uma correção para uma versão antiga

1. `git switch mc/26.3`
2. `git cherry-pick <commit do master>` (corrigir conflitos em `mc/`/`client/` se houver).
3. `./gradlew build runGameTestServer`, push (o CI roda no branch).
4. Tag `v<mod>+mc26.3` nesse branch.

## Histórico de ports

Para cada port: versões de origem/destino, Forge, e as APIs que mudaram (com a seção do
`api-notes.md` que foi atualizada).

| Data | De → Para | Forge | O que mudou |
|---|---|---|---|
| — | (versão inicial) 26.3 | 66.0.9 | — |
