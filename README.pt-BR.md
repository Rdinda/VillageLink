<div align="center">

<img src="src/main/resources/villagelink.png" width="112" alt="Ícone do VillageLink: uma casa de vila com um coração sobre a chaminé">

# VillageLink

**Um aldeão companheiro que se lembra de você.**

![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-3c8527)
![NeoForge 21.1.268+](https://img.shields.io/badge/NeoForge-21.1.268%2B-d7742f)
![Java 21](https://img.shields.io/badge/Java-21-437291)
![MCP](https://img.shields.io/badge/protocolo-MCP-59c3dd)

**Português** · [English](README.md)

[Instalar](#instalar) · [Conhecer o companheiro](#conhecer-o-companheiro) · [Missões](#missões) · [A vila](#a-vila) · [Conectar a IA](#conectar-a-ia) · [Próximas etapas](#próximas-etapas)

</div>

<br>

VillageLink é um mod para mundos singleplayer. Você dá nome a um aldeão e, a partir daí, ele tem personalidade, humor e memórias salvas com o mundo. Ele pede ajuda em missões tiradas do seu modpack, a vila em volta dele cresce, e ele conversa pelo chat com falas próprias ou, se você conectar uma IA por [MCP](https://modelcontextprotocol.io), em conversas de verdade.

É irmão do [BuildLink](https://github.com/Rdinda/BuildLink), e os dois podem ser instalados juntos.

> [!NOTE]
> O projeto está na terceira etapa e ainda não tem versão publicada. O jornal da cidade está nas [próximas etapas](#próximas-etapas).

## Recursos

- **Um morador, não um menu:** seu companheiro é um aldeão comum, que dorme, trabalha, negocia e foge de monstros.
- **Memória:** presentes, ferimentos, suas mortes, as dimensões que você visitou e quanto tempo você ficou longe.
- **Personalidade e humor:** dois traços entre cinco, e um humor que acompanha o clima, a hora e o jeito como você o trata.
- **Missões:** pedidos que cabem no seu progresso, feitos com os itens, os biomas e as dimensões do seu modpack.
- **Amizade:** de 0 a 100, sobe com conversas, presentes e missões e desce quando você o machuca.
- **Uma vila viva:** sua reputação atrai moradores novos, e os preços mudam conforme o que você compra e vende.
- **Funciona sem IA:** conectar uma é opcional.
- **Em português e inglês:** o mod e a página seguem o idioma escolhido no Minecraft.

## Instalar

Você precisa do Minecraft 1.21.1 com o [NeoForge](https://neoforged.net) 21.1.268 ou mais novo da linha 21.1.

Ainda não há versão publicada. Para testar, compile o mod com o [JDK 21](https://adoptium.net/temurin/releases/?version=21) e o [Node.js 22](https://nodejs.org) e coloque o `.jar` de `build/libs` na pasta `mods`:

```
./gradlew build
```

## Conhecer o companheiro

1. Chegue perto de um aldeão adulto. Um deles se apresenta no chat.
2. Clique em **[Dar um nome]** e complete o comando, por exemplo `/villagelink name Tito`.
3. Converse pelo chat a até 16 blocos dele.

| Para | Faça isto |
|---|---|
| Dar um presente | Agache e clique com o botão direito com o item na mão. Até 3 por dia |
| Pedir ou ver as missões | `/villagelink quest` |
| Ver a vila | `/villagelink village` |
| Negociar | Clique com o botão direito, como sempre |
| Mudar o nome | `/villagelink name <novo nome>` ou uma etiqueta |
| Ver as lembranças, as missões, a vila e a conversa | `/villagelink` e **[Abrir a página do companheiro]** |

Um golpe fatal faz seu companheiro desmaiar e, se ele tiver uma cama, acordar em casa. Só `/kill`, o vazio ou outro mod podem removê-lo. Mesmo assim, as memórias ficam: dê nome a outro aldeão para trazê-las de volta.

## Missões

Quando você não tem missões, seu companheiro propõe uma por dia do jogo, e você pode pedir mais. Com uma IA ouvindo, ela decide quando propor. Cada uma chega com os botões **[Aceitar]**, **[Recusar]** e **[Pedir outra]**, no chat e na página. Dá para ter até 3 ao mesmo tempo.

| Missão | Como concluir |
|---|---|
| Entregar itens | Agache e clique no companheiro com o botão direito, com os itens na mão. Pode ser aos poucos |
| Fabricar | Faça os itens depois de aceitar, na bancada, na fornalha, no cortador de pedras ou na bancada de ferraria |
| Visitar uma dimensão, um bioma ou uma estrutura | Chegue lá |
| Construir | Aprove a prévia no [BuildLink](https://github.com/Rdinda/BuildLink) |

A recompensa é amizade, reputação na vila e experiência, calculada pelo mod conforme o esforço. Nunca são itens, para não adiantar o progresso do modpack. Recusar só deixa seu companheiro abatido por um tempo.

Com uma IA conectada, as missões seguem a sua história e podem envolver estruturas e construções. Se o modpack tiver o FTB Quests, a IA também vê os capítulos e as missões que você já pode fazer.

## A vila

A vila são os 48 blocos em volta da cama do seu companheiro ou, se ele não tem uma, de onde ele vive. Não precisa ser uma vila gerada pelo jogo: uma ilha com duas camas já serve.

**Reputação.** Vai de 0 a 100 e começa em 20. Sobe com missões, com a primeira troca do dia e com até 3 monstros derrotados na vila por dia. Cai quando você fere ou mata um aldeão.

| Reputação | Preços | Moradores novos |
|---|---|---|
| 0 a 14 | 20% mais caros | Ninguém vem |
| 15 a 29 | Os de sempre | Ninguém vem |
| 30 a 54 | 5% mais baratos | Um a cada 3 dias do jogo |
| 55 a 79 | 10% mais baratos | Um a cada 2 dias |
| 80 a 100 | 15% mais baratos | Um por dia |

**Moradores.** Cada um chega de dia, com nome e casa: é preciso haver uma cama livre, com espaço ao lado. A cama em que você dorme não conta, e a primeira livre é do seu companheiro. Coloque uma bancada de trabalho, como um atril ou um alto-forno, e o morador aprende a profissão dela. A vila recebe gente até ter 20 aldeões. Para não receber ninguém, clique em **[Fechar a vila a moradores novos]** em `/villagelink village`.

**Preços.** O que você compra fica em falta: custa mais, e a vila paga melhor por ele. O que você vende sobra e vale menos. Cada troca muda 2%, até 24%, e a diferença some em até 3 dias. Como o jogo só cobra itens inteiros, uma mudança pequena pode não aparecer em um preço baixo. O preço novo aparece quando você abre o comércio de novo. Só valem os aldeões da vila, e nada fica alterado neles se você remover o mod.

## Conectar a IA

1. Abra um mundo singleplayer com o mod instalado.
2. Digite `/villagelink` no chat e clique em **[Copiar comando do Claude Code]**.
3. Cole o comando em um terminal. Só é preciso fazer isso uma vez: a mesma configuração vale para todos os mundos e modpacks.
4. Com o mundo aberto, inicie o Claude Code e peça:

> Seja meu companheiro na vila.

A IA passa a esperar você falar no jogo e responde como seu companheiro, até você pedir para parar.

> [!IMPORTANT]
> O comando copiado inclui sua chave de acesso. Não o compartilhe, nem o arquivo `.villagelink/connection.json`, que fica na sua pasta de usuário.

> [!NOTE]
> Esperar também usa seu plano de IA: cada rodada de cerca de 45 segundos sem mensagem é mais uma chamada. Pare a IA quando terminar de conversar. Sem ela, seu companheiro volta às falas próprias.

<details>
<summary><b>Outros clientes MCP</b></summary>

Use o transporte HTTP com o endereço mostrado por `/villagelink` e o cabeçalho `Authorization: Bearer <token>`. O cliente precisa da versão `2025-06-18` ou `2025-11-25` do protocolo e de esperar ao menos 50 segundos por uma resposta. A porta e o token ficam em `.villagelink/connection.json`.

</details>

<details>
<summary><b>Trocar a chave de acesso</b></summary>

Apague `.villagelink/connection.json`, reabra o mundo, remova a conexão antiga com o comando abaixo e repita os passos 2 e 3.

```powershell
claude mcp remove --scope user villagelink
```

</details>

<details>
<summary><b>Ferramentas que a IA recebe</b></summary>

| Ferramenta | Função |
|---|---|
| `companion_state` | Nome, profissão, traços, humor, amizade, lembranças, missões, conversa recente e posição |
| `listen` | Espera você falar com o companheiro |
| `say` | O companheiro fala no chat |
| `remember` | Grava um fato na memória do companheiro |
| `search_content` | Busca itens, blocos, biomas, dimensões, estruturas e criaturas do seu modpack |
| `player_progress` | Seu inventário, o que você fabricou, onde esteve, suas conquistas e o FTB Quests |
| `propose_quest` | O companheiro propõe uma missão, que só você pode aceitar |
| `village_info` | Reputação, moradores, camas livres, preços e acontecimentos da vila |

</details>

## Próximas etapas

1. **Companheiro, memória e conversa:** pronto.
2. **Missões:** pronto.
3. **Vila viva:** pronto.
4. **Jornal da cidade:** o que aconteceu enquanto você estava fora, na página.

As obras da vila vão usar o BuildLink, com a prévia dele e a sua aprovação.

## Segurança

- O mod só aceita conexões do seu próprio computador (`127.0.0.1`).
- A chave da IA não fala nem decide por você, não entrega itens, não traz moradores, não muda preços e não altera o mundo. A página usa outra, que muda a cada vez que o jogo abre e só é entregue pelo link de `/villagelink`.

## Contribuir

Veja o [CONTRIBUTING.md](CONTRIBUTING.md), em inglês.

## Licença

O VillageLink usa a [licença MIT](LICENSE). O projeto partiu do BuildLink e do MDK do NeoForge, também sob MIT: veja [`TEMPLATE_LICENSE.txt`](TEMPLATE_LICENSE.txt).

O VillageLink não é um produto oficial do Minecraft e não tem vínculo com a Mojang nem com a Microsoft.
