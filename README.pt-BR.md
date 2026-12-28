<div align="center">
<img src="docs/assets/julia-banner.svg" alt="Julia: uma espada em pixel art acende o nome do projeto, ao lado de um slime com um anel de luz" width="100%">
<h3>Efeitos visuais e personalização para Minecraft 1.8.9.</h3>
<p>Céus animados, armas 3D, asas, rastros e um HUD do seu jeito. Só a sua tela muda.</p>

<a href="https://github.com/opZywl/JuliaVisuals/actions/workflows/build.yml?query=branch%3Amain"><img src="https://img.shields.io/github/actions/workflow/status/opZywl/JuliaVisuals/build.yml?branch=main&label=build&color=a78bfa&style=flat-square&labelColor=0b0e17" alt="Build"></a>
<img src="https://img.shields.io/badge/Minecraft-1.8.9-a78bfa?style=flat-square&labelColor=0b0e17" alt="Minecraft 1.8.9">
<img src="https://img.shields.io/badge/Forge-11.15.1.2318-a78bfa?style=flat-square&labelColor=0b0e17" alt="Forge 11.15.1.2318">
<img src="https://img.shields.io/badge/Kotlin-2.4.21-a78bfa?style=flat-square&labelColor=0b0e17" alt="Kotlin 2.4.21">

Site: <a href="https://lucas-lima.xyz">lucas-lima.xyz</a><br>
Última versão: <a href="https://github.com/opZywl/JuliaVisuals/releases/latest">Releases</a><br>
Discord: <a href="https://discord.gg/3XRFGeqEYD">discord.gg/3XRFGeqEYD</a><br>
Read in <a href="README.md">English</a><br>
</div>

## Demonstração
<p align="center">
<img src="docs/assets/demo.webp" alt="O céu, a arma na mão e o menu do Julia mudando em um mundo do Minecraft 1.8.9" width="100%">
</p>

<p align="center"><sub>Gravado no jogo com o mod, em um mundo singleplayer. O cursor foi desenhado sobre o vídeo para mostrar os cliques.</sub></p>

| Menu | Armas | HUD |
|:---:|:---:|:---:|
| <img src="docs/assets/menu.webp" alt="Página Dynamic Skies, com um card para cada céu e uma prévia ao vivo" width="290"> | <img src="docs/assets/weapons.webp" alt="Página Weapons, com os cards e os ajustes de uma arma 3D" width="290"> | <img src="docs/assets/hud.webp" alt="Mira, hotbar, placar, chat e ilha dinâmica redesenhados pelo Julia" width="290"> |

## A ideia
O Julia muda a aparência do Minecraft 1.8.9, não a jogabilidade. O céu, o item na sua mão, o rastro que você deixa e todo o HUD ganham estilos: você escolhe um card e ajusta os detalhes, quase sempre com uma prévia ao vivo no menu.

Cada seção é independente. Ligue só o que gostar: uma mira limpa e mais nada, ou um buraco negro em cima da sua base.

## O que dá para mudar
<table>
<tr><th width="33%">Céus</th><th width="33%">Armas</th><th width="33%">Movimento</th></tr>
<tr>
<td align="center"><img src="docs/assets/clip-skies.webp" alt="Vários céus animados, um depois do outro" width="260"></td>
<td align="center"><img src="docs/assets/clip-weapons.webp" alt="Várias armas 3D na mão do jogador, uma depois da outra" width="260"></td>
<td align="center"><img src="docs/assets/clip-movement.webp" alt="Um rastro de luz segue o jogador, e anéis se abrem onde ele cai" width="260"></td>
</tr>
<tr>
<td valign="top">35 céus animados, do mármore líquido à chuva de código, ou uma imagem sua.</td>
<td valign="top">36 armas, lisas ou em pixel art 3D, com animações de inspeção e uma em cada mão. Também dá para importar as suas.</td>
<td valign="top">24 rastros atrás de você e 24 efeitos onde você cai ou pula.</td>
</tr>
<tr><th>Contorno do bloco</th><th>Flechas e pérolas</th><th>Música</th></tr>
<tr>
<td align="center"><img src="docs/assets/clip-outline.webp" alt="A mira passa por seis blocos, e cada um acende com um contorno diferente" width="260"></td>
<td align="center"><img src="docs/assets/clip-shots.webp" alt="Uma flecha, uma poção, uma bola de neve e uma pérola voam, cada uma com um rastro diferente" width="260"></td>
<td align="center"><img src="docs/assets/clip-music.webp" alt="A ilha no alto da tela se abre em um cartão quando a música muda" width="260"></td>
</tr>
<tr>
<td valign="top">24 visuais para o bloco que você mira, do neon ao mel escorrendo. O contorno também mostra quanto falta para quebrar.</td>
<td valign="top">20 dos rastros também seguem o que você atira: flechas, pérolas, bolas de neve, ovos, poções e o anzol.</td>
<td valign="top">A ilha mostra o que toca no Spotify, com a capa e barras que seguem o som. Sem login: ela lê os controles de mídia do Windows 10 e 11.</td>
</tr>
</table>

<p align="center">
<img src="docs/assets/clip-cosmetics.webp" alt="A página Cosmetics do menu: asas, óculos, auréolas e capas escolhidos em cards, em um jogador visto na prévia ao vivo" width="100%">
</p>

31 asas, 15 óculos, 14 auréolas e 13 capas para o seu personagem. Tudo se move com você: as asas se abrem quando você voa e se fecham quando você agacha, e os óculos escorregam pelo nariz.

| Seção | O que faz |
|---|---|
| Dynamic Skies | Céus animados no lugar do céu do jogo |
| Weapons | Armas 3D no lugar de espadas, arcos ou qualquer item. Importa `.obj`, `.bbmodel`, `.json` e `.vox` |
| Cosmetics | Asas, óculos, auréolas e capas animadas no seu personagem. Só você vê |
| Trails | Fitas, cometas, pegadas e outros rastros que seguem você e o que você atira |
| Landing Impact | Um efeito no chão onde você cai ou pula |
| Hit Effect | 24 efeitos nos jogadores que você acerta |
| Kill Effects | 24 efeitos quando você derrota um jogador, feitos em uma cópia do corpo dele |
| Target Aura | 20 efeitos decorativos em volta do jogador para quem você olha |
| Ambience | Vento, neve, vaga-lumes, pétalas, aurora e mais 7 estilos no ar à sua volta |
| Glow | Um brilho em volta do item na sua mão, ou da mão vazia |
| Particles | Cor, quantidade e aparência das partículas de crítico e de afiação, até com imagens suas |
| Motion Blur | Rastro de quadros, desfoque de câmera ou os dois |
| Block Outline | Luz em volta do bloco que você mira, no lugar da linha preta fina |
| WaterMark | Uma ilha dinâmica com FPS, ping, hora, a música que toca no Spotify e mais |
| UI | Mira, placar, lista de jogadores, chat, nomes e hotbar |
| Misc | Skins, saturação, fullbright, a hora e o clima que você vê, e outras opções pequenas |

## Como usar

### No seu Minecraft
1. Instale o [Forge 1.8.9](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.8.9.html).
2. Baixe o `.jar` em [Releases](https://github.com/opZywl/JuliaVisuals/releases/latest) ou em [lucas-lima.xyz](https://lucas-lima.xyz/archives/julia-visuals).
3. Coloque o `.jar` na pasta `mods`. Vai atualizar? Apague antes o `.jar` anterior do Julia.
4. Abra o jogo, entre em um mundo e aperte **Shift direito**, ou digite `/zywl`.

Cosmetics, Block Outline, a música na ilha e os rastros nas flechas são mais novos que a release b2. Até a próxima release, baixe a build mais recente em [lucas-lima.xyz](https://lucas-lima.xyz/archives/julia-visuals) para ter tudo isso.

Na primeira vez, só a WaterMark vem ligada. Abra uma seção e use a chave dela para ligar.

Só o seu jogo precisa do mod. O servidor, não.

### No Lunar Client
O mesmo `.jar` roda no Lunar Client 1.8.9, carregado pelo [ZAVZ](https://github.com/opZywl/Zavz). Nele a tecla do menu é **Ctrl direito**, porque o Lunar já usa o Shift direito. Veja o [passo a passo](docs/INSTALLING.md#with-zavz), em inglês.

### No OneClient
O mesmo `.jar` roda no OneClient 1.8.9, que carrega mods de Forge 1.8.9 pelo ForgeCompat do pacote QoL. Nele a tecla do menu é **Ctrl direito**, porque o OneConfig já usa o Shift direito. Deixe o pacote QoL (ForgeCompat) ligado na instância. Veja o [passo a passo](docs/INSTALLING.md#with-oneclient), em inglês.

### Compile você mesmo
Você precisa do Windows com [Git](https://git-scm.com/download/win), [Python 3](https://www.python.org/downloads/) e [JDK 21](https://adoptium.net/temurin/releases/?version=21) (o 17 também serve).

```bat
git clone https://github.com/opZywl/JuliaVisuals.git
cd JuliaVisuals
.\build.cmd
```

O `build.cmd` confere o ambiente, roda os testes, compila o mod em `build\libs` e o copia para `%USERPROFILE%\.zywl\visuals\release.jar`, onde o ZAVZ o encontra. Na primeira vez, ele baixa o Minecraft e o Java 8 e leva alguns minutos. Use `.\build.cmd --no-install` para não copiar.

### Para se achar no menu
O menu é em inglês.

- **Busca:** `Ctrl+Shift+F` procura um ajuste em todas as seções de uma vez.
- **Presets:** salve tudo do jeito que está, ou copie como um código e mande para um amigo.
- **Move HUD:** arraste cada elemento para onde quiser.

## Como funciona
```mermaid
flowchart TD
  A[.jar do Julia] -- pasta mods --> B[Forge 1.8.9]
  A -- ZAVZ --> C[Lunar Client 1.8.9]
  B --> D[16 seções<br>em Kotlin]
  C --> D
  D --> E[Shaders GLSL<br>céus, brilho, vidro, desfoque]
  D --> F[Menu e HUD]
  D --> G[Seus ajustes<br>.zywl/visuals]
```

- **Um arquivo só:** Forge e Lunar Client carregam o mesmo `.jar`, que já traz a biblioteca do Kotlin.
- **Só no cliente:** o mod desenha na sua tela. Ele não abre conexão com a internet nem envia nada próprio ao servidor.
- **Shaders:** os céus, o brilho, o contorno do bloco, os painéis de vidro e o desfoque rodam na placa de vídeo, em 144 arquivos GLSL.
- **Seus ajustes:** tudo fica em `%USERPROFILE%\.zywl\visuals`, fora da pasta do jogo. O arquivo novo é escrito por inteiro antes de substituir o antigo, então uma queda do jogo não apaga a sua configuração.

## Desenvolvimento
O mod é escrito em Kotlin e compilado para Java 8. O projeto usa [Unimined](https://github.com/unimined/unimined) com Gradle 8.14.5 e MCP stable 20. O Gradle roda no JDK 17 ou 21 e baixa sozinho o Java 8 do jogo. Os detalhes estão no [guia do projeto](docs/WORKSPACE.md), em inglês.

| Comando | O que faz |
|---|---|
| `.\build.cmd` | Confere, testa, compila e instala o mod |
| `.\gradlew.bat clean build` | Testes unitários, o `.jar` e a verificação dele, como no CI |
| `.\gradlew.bat test` | Só os testes unitários |
| `python tools/smoke/run_smoke.py --help` | Testes que abrem o jogo de verdade em uma pasta separada |

```
build.cmd                              confere, compila e instala tudo
src/main/kotlin/xyz/zywl/visuals/      o mod
src/main/resources/assets/julia/       shaders, sons e armas
src/zavz/                              entrada usada pelo ZAVZ
src/test/                              testes unitários
tools/smoke/                           testes que rodam dentro do jogo
docs/                                  instalação, projeto e contribuição
```

Para publicar uma versão, atualize `mod_version` no `gradle.properties` e envie a tag com o mesmo nome. O workflow compila, testa e cria a release com o SHA-256.

## Se algo não funcionar
- **O menu não abre:** a tecla é Shift direito no Forge e Ctrl direito no Lunar Client. Você sempre pode digitar `/zywl`, e trocar a tecla em Opções > Controles.
- **Nada mudou depois de atualizar:** feche o jogo antes de trocar o `.jar`. O jogo aberto continua com o antigo.
- **O mod carregou duas vezes:** use a pasta `mods` ou o ZAVZ, nunca os dois.
- **Um efeito não aparece:** confira a chave no topo da seção. Com shaders do OptiFine ligados, alguns efeitos não funcionam.
- **A compilação para em `AccessDeniedException`:** o Windows bloqueou o Java 8 baixado. Instale um JDK 8 em `%USERPROFILE%\.jdks` e rode de novo.

## Contribuindo
Bugs e ideias são bem-vindos nas [issues](https://github.com/opZywl/JuliaVisuals/issues). Para enviar código, comece por [como contribuir](docs/NOTECONTRIBUTIONS.md), em inglês. Há também algumas [curiosidades](docs/FUNFACTS.md).

## Licença
Copyright © 2026 Lucas Lima (Zywl). **Todos os direitos reservados.**

Você pode baixar as builds oficiais, jogar de graça e gravar ou transmitir o seu jogo. Não pode publicar, vender nem reaproveitar o Julia, ou qualquer parte dele, sem permissão por escrito. Leia a [licença completa](docs/LICENSE.pt-BR.md).

As poucas partes feitas por outras pessoas, como a biblioteca do Kotlin, mantêm as próprias licenças: veja os [avisos de terceiros](THIRD_PARTY_NOTICES.md).

O Julia não é um produto oficial do Minecraft e não tem vínculo com a Mojang, a Microsoft nem o Lunar Client.

<p align="center">
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/assets/julia-dark.gif">
  <img src="docs/assets/julia.gif" alt="Logo do Julia alternando entre oito estilos de letra" width="160" height="80">
</picture><br>
<sub>Feito por <a href="https://lucas-lima.xyz">Lucas Lima (Zywl)</a> · <a href="https://github.com/opZywl">@opZywl</a></sub>
</p>
