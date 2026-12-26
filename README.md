<div align="center">

<img src="src/main/resources/villagelink.png" width="112" alt="VillageLink icon: a village house with a heart over the chimney">

# VillageLink

**A companion villager who remembers you.**

![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-3c8527)
![NeoForge 21.1.268+](https://img.shields.io/badge/NeoForge-21.1.268%2B-d7742f)
![Java 21](https://img.shields.io/badge/Java-21-437291)
![MCP](https://img.shields.io/badge/protocol-MCP-59c3dd)

**English** · [Português](README.pt-BR.md)

[Install](#install) · [Meet your companion](#meet-your-companion) · [Connect your AI](#connect-your-ai) · [Roadmap](#roadmap)

</div>

<br>

VillageLink is a mod for singleplayer worlds. You name a villager, and from then on they have a personality, moods and memories that are saved with the world. They talk to you in the chat with lines of their own or, if you connect an AI through [MCP](https://modelcontextprotocol.io), in real conversations.

It is a sibling of [BuildLink](https://github.com/Rdinda/BuildLink), and both can be installed together.

> [!NOTE]
> The project is in its first stage and has no release yet. Quests, the growing village and the town journal are in the [roadmap](#roadmap).

## Features

- **A resident, not a menu:** your companion is a regular villager who sleeps, works, trades and runs from monsters.
- **Memory:** gifts, injuries, your deaths, the dimensions you visited and how long you were away.
- **Personality and mood:** two traits out of five, and a mood that follows the weather, the time of day and how you treat them.
- **Friendship:** from 0 to 100, it goes up with conversations and gifts and down when you hurt them.
- **Works without an AI:** connecting one is optional.
- **English and Portuguese:** the mod and the page follow the language you chose in Minecraft.

## Install

You need Minecraft 1.21.1 with [NeoForge](https://neoforged.net) 21.1.268 or newer in the 21.1 line.

There is no release yet. To try it, build the mod with [JDK 21](https://adoptium.net/temurin/releases/?version=21) and [Node.js 22](https://nodejs.org), and put the `.jar` from `build/libs` in the `mods` folder:

```
./gradlew build
```

## Meet your companion

1. Walk up to an adult villager. One of them introduces themselves in the chat.
2. Click **[Give a name]** and finish the command, for example `/villagelink name Tito`.
3. Talk in the chat while you are within 16 blocks.

| To | Do this |
|---|---|
| Give a gift | Sneak and right-click with the item in your hand. Up to 3 gifts a day |
| Trade | Right-click as usual |
| Change the name | `/villagelink name <new name>`, or a name tag |
| See memories and the conversation | `/villagelink`, then **[Open the companion's page]** |

A fatal blow makes your companion faint and, if they have a bed, wake up at home. Only `/kill`, the void or another mod can remove them. Even then the memories stay: name another villager to bring them back.

## Connect your AI

1. Open a singleplayer world with the mod installed.
2. Type `/villagelink` in the chat and click **[Copy Claude Code command]**.
3. Paste the command into a terminal. You only need to do this once: the same setup works for every world and modpack.
4. With the world open, start Claude Code and ask:

> Be my companion in the village.

The AI then waits for you to talk in the game and answers as your companion, until you ask it to stop.

> [!IMPORTANT]
> The copied command includes your access key. Do not share it, or the `.villagelink/connection.json` file in your user folder.

> [!NOTE]
> Waiting also uses your AI plan: each round of about 45 seconds without a message is one more call. Stop the AI when you are done talking. Without it, your companion goes back to their own lines.

<details>
<summary><b>Other MCP clients</b></summary>

Use the HTTP transport with the address shown by `/villagelink` and the header `Authorization: Bearer <token>`. The client must support version `2025-06-18` or `2025-11-25` of the protocol and wait at least 50 seconds for an answer. The port and token are in `.villagelink/connection.json`.

</details>

<details>
<summary><b>Change the access key</b></summary>

Delete `.villagelink/connection.json`, reopen the world, remove the old connection with the command below and repeat steps 2 and 3.

```powershell
claude mcp remove --scope user villagelink
```

</details>

<details>
<summary><b>Tools the AI gets</b></summary>

| Tool | Purpose |
|---|---|
| `companion_state` | Name, profession, traits, mood, friendship, memories, recent conversation and position |
| `listen` | Waits for you to talk to the companion |
| `say` | The companion speaks in the chat |
| `remember` | Saves a fact to the companion's memory |

</details>

## Roadmap

1. **Companion, memory and conversation:** this version.
2. **Quests:** made from the items, dimensions and progress of your modpack. You accept or refuse each one.
3. **A living village:** reputation, new residents and prices that change.
4. **Town journal:** what happened while you were away, on the page.

Builds for the village will use BuildLink, with its preview and your approval.

## Security

- The mod only accepts connections from your own computer (`127.0.0.1`).
- The AI's access key cannot speak or decide for you, give items or change the world. The page uses a different one, which changes every time the game starts and is only handed out through the `/villagelink` link.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md).

## License

VillageLink is available under the [MIT License](LICENSE). The project started from BuildLink and the NeoForge MDK, also under MIT: see [`TEMPLATE_LICENSE.txt`](TEMPLATE_LICENSE.txt).

VillageLink is not an official Minecraft product and is not affiliated with Mojang or Microsoft.
