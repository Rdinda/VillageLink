# Etapa 1: companheiro, memória e conversa

**Objetivo:** um aldeão ganha nome, lembra do que aconteceu e conversa, com ou sem IA.

**Design:** [2026-12-26-villagelink-design.md](../specs/2026-12-26-villagelink-design.md)

## Decisões

- A base vem do BuildLink, sem schematics, chave, prévia e Three.js. A página é HTML e TypeScript puros.
- As regras sem Minecraft (`Inbox`, `Memories`, `Friendship`, `Mood`) têm testes unitários. O resto é testado no jogo.
- `Companions` recebe o servidor e os dados, para que cada teste no jogo tenha o próprio companheiro.
- Lembranças guardam tipo e valor, não texto pronto: aparecem no idioma do jogo e a IA recebe os IDs.

## Tarefas

- [x] Base: pacote `dev.villagelink`, porta 25581, build, workflows e modelos de issue.
- [x] `companion/Inbox`: escuta única, espera, fila, presença da IA e mensagens sem resposta. Teste: `InboxTest`.
- [x] `companion/Memories`, `Friendship`, `Mood`, `Trait`. Testes: `MemoriesTest`, `FriendshipTest`, `MoodTest`.
- [x] `companion/Companion`: `SavedData` com ida e volta em NBT. Teste no jogo.
- [x] `companion/Companions`: encontro, nome, presentes, ferimentos, desmaio, ausência e falas. Teste no jogo: `CompanionGameTests`.
- [x] `world/`: `companion_state`, `listen`, `say`, `remember` e a API da página. Teste no jogo por HTTP: `ConnectionGameTests`.
- [x] `/villagelink` e `web/`: conexão, nome, estado, lembranças e conversa.
- [x] README em inglês e português.

## Casos que costumam falhar

- A IA recebe a mensagem e não responde: vem a fala local.
- Um cliente é fechado durante a escuta: a próxima escuta o substitui e a página continua respondendo.
- O mundo fecha durante a escuta: ela termina na hora.
- O companheiro está em um chunk descarregado: nome, memória e última posição continuam disponíveis.
- Um golpe fatal de zumbi: ele desmaia e continua aldeão.
