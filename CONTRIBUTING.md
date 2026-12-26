# Contributing to VillageLink

Thank you for helping! Issues and pull requests are welcome in English or Portuguese.

## Report a bug or suggest an idea

[Open an issue](https://github.com/Rdinda/VillageLink/issues/new/choose) and pick a template. For bigger changes, open an issue before writing code, so we can agree on the idea first.

> [!IMPORTANT]
> Never post your `.villagelink/connection.json` file, the command copied from `/villagelink` or the link to the companion's page. They give access to your game.

## What fits the project

VillageLink gives a singleplayer world a companion villager with quests and a village that grows. These rules do not change:

- The mod works without an AI. The AI adds a voice, not requirements.
- The AI's access key cannot speak or decide for the player, give items, bring residents, set prices or change the world.
- Nothing skips the progress of the modpack. Quest rewards are never items.
- The mod only accepts connections from the player's own computer.

## Set up the project

You need Git, [JDK 21](https://adoptium.net/temurin/releases/?version=21) and [Node.js 22](https://nodejs.org). On Windows, use `.\gradlew` instead of `./gradlew`.

| Command | What it does |
|---|---|
| `./gradlew build` | Builds the mod and the page, and runs the unit tests. The `.jar` goes to `build/libs` |
| `./gradlew runGameTestServer` | Runs the tests inside the game, without opening a window |
| `./gradlew runClient` | Opens the game with the mod |

The first run downloads Minecraft and NeoForge, so it takes longer. Close other games that have VillageLink before `runClient`, because they use the same port.

<details>
<summary><b>Work on the page with live reload</b></summary>

1. Open a world with `./gradlew runClient`.
2. In another terminal, run `npm ci` and then `npm run dev` inside the `web` folder.
3. Type `/villagelink` in the game, click **[Open the companion's page]** and choose to copy the link instead of opening it, because its code works only once and expires in 5 minutes.
4. Open the link with `127.0.0.1:25581` replaced by the address shown by `npm run dev`.

</details>

<details>
<summary><b>Test with BuildLink</b></summary>

Put the BuildLink `.jar` in `run-gametest/mods` before `./gradlew runGameTestServer`. Without it, the building quest test is skipped. FTB Quests does not work with the test players, so try it with `./gradlew runClient` and the `.jar` files in `run/mods`.

</details>

## Where things are

| Folder | Contents |
|---|---|
| `src/main/java/dev/villagelink/companion` | The companion: memories, friendship, mood, lines and conversation |
| `src/main/java/dev/villagelink/quest` | The quests: rules, goals and the ideas that work without an AI |
| `src/main/java/dev/villagelink/village` | The village: reputation, new residents and prices |
| `src/main/java/dev/villagelink/compat` | Optional FTB Quests and BuildLink support, through reflection |
| `src/main/java/dev/villagelink/mcp` and `world` | The MCP protocol, the tools the AI gets and the data for the page |
| `src/main/java/dev/villagelink/http` | Local server and access keys |
| `src/main/java/dev/villagelink/gametest` | Tests that run inside the game |
| `src/test` | Unit tests |
| `web` | The companion's page |
| `docs/superpowers` | Design and plans, in Portuguese |

## Send a pull request

1. Fork the repository and create a branch from `main`.
2. Keep each pull request about one thing.
3. Add or update tests when behavior changes. Tests that need a world go in `gametest`.
4. Run `./gradlew build runGameTestServer`.
5. Update every text in both languages: `en_us.json` and `pt_br.json` in the mod, `web/src/text.ts` on the page, and `README.md` and `README.pt-BR.md`.
6. Add screenshots when something changes on the screen.

Leave `mod_version` as it is: the release workflow updates it.

GitHub builds every pull request. If it is your first one, the build waits for a maintainer to allow it. A maintainer reviews and merges.

By contributing, you agree that your work is available under the [MIT License](LICENSE).
