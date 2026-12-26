# VillageLink: design

Status: **aprovado em 2026-12-26**

## Objetivo

Dar história e companhia a quem joga modpack em singleplayer: um aldeão com memória e personalidade conversa, propõe missões tiradas do conteúdo real do pack e faz a vila crescer. A IA propõe, o jogador aprova, e nada pula o progresso do pack.

## Decidido

- NeoForge 21.1.268+, Minecraft 1.21.1, Java 21, singleplayer, MIT, inglês e português. A mesma base e a mesma organização do [BuildLink](https://github.com/Rdinda/BuildLink).
- Sem IA conectada, o mod funciona em modo clássico, com falas e regras locais.
- A IA não aprova as próprias propostas, não entrega itens e não altera o mundo.
- Recompensas proporcionais ao esforço. Recusar uma missão só muda o humor por um tempo.
- **Fora do MVP:** eleições, famílias, guerras entre vilas, multiplayer e voz falada.

## Abordagens

### Como a IA conversa

No MCP, quem chama é sempre a IA: o jogo não consegue acordá-la quando o jogador fala.

1. **Ferramenta de escuta (escolhida):** `listen` espera a próxima mensagem. O jogador pede "seja o companheiro" e a IA repete a escuta. Usa a conta do jogador enquanto estiver ligada.
2. **Só a pedido no terminal:** mais barato, mas o aldeão nunca responde com IA no chat.
3. **Chave de API dentro do mod:** responderia sozinho, mas o mod passaria a guardar credenciais e a gerar custo por conta própria.

### O que é o companheiro

1. **Aldeão comum marcado pelo mod (escolhida):** já dorme, trabalha, negocia e foge. Continua no mundo se o mod for removido e aceita profissões de outros mods.
2. **Entidade própria:** controle total, mas refaz a rotina do jogo e pode conflitar com mods de aldeões.

### Construções

O BuildLink é opcional. Com ele, as obras viram prévias que o jogador aprova; sem ele, não há missões de construir. O BuildLink não muda.

## Arquitetura

```
IA (cliente MCP) ──┐
                   ├── HTTP em 127.0.0.1:25581 ── mod VillageLink ── mundo aberto
Navegador (web) ───┘
```

- Porta, chave e pasta (`~/.villagelink`) próprias, para rodar junto com o BuildLink.
- O companheiro vive em um `SavedData` do mundo e funciona mesmo se a porta estiver ocupada.
- O mundo só é acessado na thread do servidor. A escuta espera fora dela.

## Companheiro

- **Encontro:** perto de um aldeão adulto, ele se apresenta uma vez por sessão e pede um nome. `/villagelink name <nome>` o torna companheiro; depois disso, muda o nome.
- **Personalidade:** dois traços sorteados entre curioso, medroso, ambicioso, alegre e ranzinza.
- **Humor:** calculado de tempestade, chuva, noite, ferimento recente e presente recente.
- **Amizade:** de 0 a 100, começando em 10. A primeira conversa do dia vale 1 e um presente, 3, até três por dia. Ferir o companheiro tira 10.
- **Presente:** clique direito agachado com o item na mão. Sem agachar, o comércio continua normal.
- **Memória:** até 100 lembranças, primeiro esquecendo as automáticas mais antigas. Entram sozinhas: o encontro, presentes, ferimentos, quase morrer, mortes do jogador e a primeira visita a cada dimensão. A IA acrescenta notas de até 200 caracteres.
- **Ausência:** conta pelo relógio real e pelos dias do jogo, e vale a maior.
- **Morte:** um golpe fatal o faz desmaiar e voltar para casa, sem morrer nem virar zumbi ou bruxa. `/kill` e o vazio o removem de verdade; a memória fica, e dar nome a outro aldeão a traz de volta.

## Conversa

- Ele ouve o que o jogador escreve no chat a até 16 blocos. Pela página, a qualquer distância.
- Se há uma IA ouvindo, a mensagem vai para ela. Sem resposta em 30 segundos, ele responde com uma fala local e a mensagem é descartada.
- A escuta espera 45 segundos, porque o Claude Code desiste de um pedido sem resposta em 60. Só há uma escuta por vez: uma nova encerra a anterior. A IA conta como presente até 90 segundos depois da última escuta.
- Falas da IA têm até 500 caracteres e entram como texto puro, sem formatação nem comandos.

### Ferramentas da IA

| Ferramenta | Função | Etapa |
|---|---|---|
| `companion_state` | Nome, traços, humor, amizade, profissão, lembranças e posição | 1 |
| `listen` | Espera o jogador falar | 1 |
| `say` | O companheiro fala | 1 |
| `remember` | Grava uma lembrança | 1 |
| `search_content` | Busca itens, blocos, biomas, dimensões, estruturas e entidades do pack | 2 |
| `player_progress` | Conquistas, itens craftados, dimensões e FTB Quests | 2 |
| `propose_quest` | Propõe uma missão: coletar, craftar, explorar ou construir | 2 |
| `village_info` | População, profissões, reputação e eventos | 3 |

## Missões

- Uma proposta por vez e até 3 aceitas. O jogador aceita, recusa ou pede outra, no chat ou na página.
- Tipos: entregar itens, fabricar, visitar uma dimensão, um bioma ou uma estrutura, e construir com o BuildLink.
- A recompensa é calculada pelo mod, pelo esforço: amizade, reputação e experiência, nunca itens.
- Sem IA, as ideias vêm de receitas com ingredientes que o jogador já teve, dos itens que o jogador já consegue, dos biomas por perto e das dimensões ao alcance.
- O FTB Quests é opcional: com ele, a IA vê os capítulos e as missões disponíveis.

## Vila

- São os 48 blocos em volta da cama do companheiro. Não depende de uma vila gerada pelo jogo, para servir também a mundos de uma ilha só.
- **Reputação:** de 0 a 100, em cinco níveis. Muda com missões, comércio, defesa e violência, e define os preços e o ritmo das chegadas.
- **Moradores:** aldeões comuns, com nome, que chegam se houver uma cama livre. A profissão vem da bancada livre, como no jogo, o que inclui as de outros mods. O jogador pode fechar a vila.
- **Preços:** o que o jogador compra fica em falta, e o que ele vende, em sobra. Usam o desconto temporário do jogo, só com a tela de comércio aberta, para não alterar os aldeões.
- A IA só lê, com `village_info`.
- Os números estão no [plano da etapa 3](../plans/2026-12-26-vila.md).

## Segurança

A mesma do BuildLink: só `127.0.0.1`, validação de `Origin`, e chaves separadas para a IA e para a página.

## Etapas

1. Base do repositório, companheiro, memória e conversa.
2. Leitura do pack, progresso e missões.
3. Reputação, chegada de moradores e preços dinâmicos.
4. Jornal da cidade no navegador.
