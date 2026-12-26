<div align="center">

<img src="src/main/resources/villagelink.png" width="112" alt="Ícone do VillageLink: uma casa de vila com um coração sobre a chaminé">

# VillageLink

**Um aldeão companheiro que se lembra de você.**

![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-3c8527)
![NeoForge 21.1.268+](https://img.shields.io/badge/NeoForge-21.1.268%2B-d7742f)
![Java 21](https://img.shields.io/badge/Java-21-437291)
![MCP](https://img.shields.io/badge/protocolo-MCP-59c3dd)

**Português** · [English](README.md)

[Instalar](#instalar) · [Conhecer o companheiro](#conhecer-o-companheiro) · [Conectar a IA](#conectar-a-ia) · [Próximas etapas](#próximas-etapas)

</div>

<br>

VillageLink é um mod para mundos singleplayer. Você dá nome a um aldeão e, a partir daí, ele tem personalidade, humor e memórias salvas com o mundo. Ele conversa pelo chat com falas próprias ou, se você conectar uma IA por [MCP](https://modelcontextprotocol.io), em conversas de verdade.

É irmão do [BuildLink](https://github.com/Rdinda/BuildLink), e os dois podem ser instalados juntos.

> [!NOTE]
> O projeto está na primeira etapa e ainda não tem versão publicada. As missões, a vila que cresce e o jornal da cidade estão nas [próximas etapas](#próximas-etapas).

## Recursos

- **Um morador, não um menu:** seu companheiro é um aldeão comum, que dorme, trabalha, negocia e foge de monstros.
- **Memória:** presentes, ferimentos, suas mortes, as dimensões que você visitou e quanto tempo você ficou longe.
- **Personalidade e humor:** dois traços entre cinco, e um humor que acompanha o clima, a hora e o jeito como você o trata.
- **Amizade:** de 0 a 100, sobe com conversas e presentes e desce quando você o machuca.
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
| Negociar | Clique com o botão direito, como sempre |
| Mudar o nome | `/villagelink name <novo nome>` ou uma etiqueta |
| Ver as lembranças e a conversa | `/villagelink` e **[Abrir a página do companheiro]** |

Um golpe fatal faz seu companheiro desmaiar e, se ele tiver uma cama, acordar em casa. Só `/kill`, o vazio ou outro mod podem removê-lo. Mesmo assim, as memórias ficam: dê nome a outro aldeão para trazê-las de volta.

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
| `companion_state` | Nome, profissão, traços, humor, amizade, lembranças, conversa recente e posição |
| `listen` | Espera você falar com o companheiro |
| `say` | O companheiro fala no chat |
| `remember` | Grava um fato na memória do companheiro |

</details>

## Próximas etapas

1. **Companheiro, memória e conversa:** esta versão.
2. **Missões:** tiradas dos itens, das dimensões e do progresso do seu modpack. Você aceita ou recusa cada uma.
3. **Vila viva:** reputação, moradores novos e preços que mudam.
4. **Jornal da cidade:** o que aconteceu enquanto você estava fora, na página.

As obras da vila vão usar o BuildLink, com a prévia dele e a sua aprovação.

## Segurança

- O mod só aceita conexões do seu próprio computador (`127.0.0.1`).
- A chave da IA não fala nem decide por você, não entrega itens e não altera o mundo. A página usa outra, que muda a cada vez que o jogo abre e só é entregue pelo link de `/villagelink`.

## Contribuir

Veja o [CONTRIBUTING.md](CONTRIBUTING.md), em inglês.

## Licença

O VillageLink usa a [licença MIT](LICENSE). O projeto partiu do BuildLink e do MDK do NeoForge, também sob MIT: veja [`TEMPLATE_LICENSE.txt`](TEMPLATE_LICENSE.txt).

O VillageLink não é um produto oficial do Minecraft e não tem vínculo com a Mojang nem com a Microsoft.
