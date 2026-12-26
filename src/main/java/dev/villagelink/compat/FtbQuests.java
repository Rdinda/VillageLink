package dev.villagelink.compat;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.villagelink.VillageLink;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

/**
 * Os capítulos e as missões do FTB Quests, se ele estiver instalado. Por reflexão, para o VillageLink não depender dele
 * nem para compilar. Uma versão incompatível só some do progresso.
 */
public final class FtbQuests {
    private static final String PACKAGE = "dev.ftb.mods.ftbquests.quest.";
    private static final int MAX_CHAPTERS = 60;
    private static final int MAX_QUESTS = 60;
    /** Para o primeiro capítulo não ocupar a lista inteira. */
    private static final int MAX_PER_CHAPTER = 4;
    private static final int MAX_TASKS = 6;

    private static boolean incompatible;

    private FtbQuests() {}

    public static Optional<JsonObject> describe(ServerPlayer player) {
        if (incompatible || !ModList.get().isLoaded("ftbquests")) {
            return Optional.empty();
        }
        try {
            return read(player);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            incompatible = true;
            VillageLink.LOGGER.error("Could not read FTB Quests, so its progress will be left out", e);
            return Optional.empty();
        }
    }

    private static Optional<JsonObject> read(ServerPlayer player) throws ReflectiveOperationException {
        Class<?> teamType = Class.forName(PACKAGE + "TeamData");
        Class<?> objectType = Class.forName(PACKAGE + "QuestObject");
        Class<?> questType = Class.forName(PACKAGE + "Quest");
        Method visible = objectType.getMethod("isVisible", teamType);
        Method title = objectType.getMethod("getTitle");
        Method percent = teamType.getMethod("getRelativeProgress", objectType);
        Method completed = teamType.getMethod("isCompleted", objectType);
        // E não canStartTasks, que em alguns packs é verdadeiro para todas.
        Method ready = teamType.getMethod("areDependenciesComplete", questType);
        Method tasksOf = questType.getMethod("getTasks");
        Method questsOf = Class.forName(PACKAGE + "Chapter").getMethod("getQuests");

        Object file = Class.forName(PACKAGE + "ServerQuestFile").getField("INSTANCE").get(null);
        if (file == null) {
            return Optional.empty();
        }
        Optional<?> found = (Optional<?>) file.getClass().getMethod("getTeamData", Player.class).invoke(file, player);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Object team = found.get();
        JsonArray chapters = new JsonArray();
        JsonArray available = new JsonArray();
        int total = 0;
        for (Object chapter : (Collection<?>) file.getClass().getMethod("getVisibleChapters", teamType).invoke(file, team)) {
            String name = text(title.invoke(chapter));
            if (chapters.size() < MAX_CHAPTERS) {
                JsonObject entry = new JsonObject();
                entry.addProperty("title", name);
                entry.addProperty("percent", (int) percent.invoke(team, chapter));
                chapters.add(entry);
            }
            int listed = 0;
            for (Object quest : (Collection<?>) questsOf.invoke(chapter)) {
                if (!(boolean) visible.invoke(quest, team) || (boolean) completed.invoke(team, quest) || !(boolean) ready.invoke(team, quest)) {
                    continue;
                }
                total++;
                if (listed < MAX_PER_CHAPTER && available.size() < MAX_QUESTS) {
                    listed++;
                    JsonObject entry = new JsonObject();
                    entry.addProperty("chapter", name);
                    entry.addProperty("title", text(title.invoke(quest)));
                    entry.addProperty("percent", (int) percent.invoke(team, quest));
                    JsonArray tasks = new JsonArray();
                    for (Object task : (Collection<?>) tasksOf.invoke(quest)) {
                        if (tasks.size() < MAX_TASKS) {
                            tasks.add(text(title.invoke(task)));
                        }
                    }
                    entry.add("tasks", tasks);
                    available.add(entry);
                }
            }
        }
        JsonObject json = new JsonObject();
        json.add("chapters", chapters);
        json.addProperty("available_total", total);
        json.add("available", available);
        return Optional.of(json);
    }

    private static String text(Object component) {
        return ((Component) component).getString();
    }
}
