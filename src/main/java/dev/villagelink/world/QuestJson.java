package dev.villagelink.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import dev.villagelink.quest.Goals;
import dev.villagelink.quest.Quest;
import dev.villagelink.quest.Quests;
import java.util.function.Function;

final class QuestJson {
    private QuestJson() {}

    static JsonObject forAi(Quests quests) {
        return describe(quests, QuestJson::describe);
    }

    /** O objetivo vai por extenso, no idioma do jogo. */
    static JsonObject forPage(Quests quests) {
        JsonObject json = describe(quests, quest -> {
            JsonObject entry = new JsonObject();
            String objective = Goals.objective(quest.type(), quest.target(), quest.count()).getString();
            entry.addProperty("id", quest.id());
            entry.addProperty("title", Goals.title(quest).getString());
            entry.addProperty("objective", quest.title().isEmpty() ? "" : objective);
            entry.addProperty("story", quest.story());
            entry.addProperty("progress", quest.progress());
            entry.addProperty("count", quest.type().countsItems() ? quest.count() : 0);
            Quests.Reward reward = Quests.reward(quest);
            entry.addProperty("friendship", reward.friendship());
            entry.addProperty("reputation", reward.reputation());
            entry.addProperty("experience", reward.experience());
            return entry;
        });
        json.addProperty("canAsk", quests.canAsk());
        json.addProperty("asked", quests.isAsked());
        return json;
    }

    static JsonObject describe(Quest quest) {
        JsonObject json = new JsonObject();
        json.addProperty("id", quest.id());
        json.addProperty("type", quest.type().key());
        json.addProperty("target", quest.target());
        json.addProperty("name", Goals.name(quest.type(), quest.target()).getString());
        if (quest.type().countsItems()) {
            json.addProperty("count", quest.count());
            json.addProperty("progress", quest.progress());
        }
        if (!quest.title().isEmpty()) {
            json.addProperty("title", quest.title());
        }
        return json;
    }

    private static JsonObject describe(Quests quests, Function<Quest, JsonObject> describe) {
        JsonObject json = new JsonObject();
        json.add("proposed", quests.proposal().<JsonElement>map(describe).orElse(JsonNull.INSTANCE));
        JsonArray accepted = new JsonArray();
        quests.accepted().forEach(quest -> accepted.add(describe.apply(quest)));
        json.add("accepted", accepted);
        return json;
    }
}
