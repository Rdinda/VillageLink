package dev.villagelink;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.villagelink.companion.Friendship;
import dev.villagelink.companion.Memories;
import dev.villagelink.companion.Mood;
import dev.villagelink.companion.Talk;
import dev.villagelink.companion.Trait;
import dev.villagelink.quest.Quest;
import dev.villagelink.village.Reputation;
import dev.villagelink.village.Village;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Uma fala sem texto apareceria no chat como uma chave. */
class LanguageTest {
    private final JsonObject english = read("en_us");
    private final JsonObject portuguese = read("pt_br");

    @Test
    void bothLanguagesHaveTheSameTexts() {
        assertEquals(english.keySet(), portuguese.keySet());
        for (String key : english.keySet()) {
            assertEquals(details(english, key), details(portuguese, key), key);
        }
    }

    @Test
    void everyLineExists() {
        List<String> subjects = new ArrayList<>(List.of("met", "hello", "back.one", "back.many", "gift", "enough", "hurt", "fainted", "memory", "quest.accepted", "quest.refused",
                "quest.abandoned", "quest.done", "village.arrived", "village.died", "village.turned", "village.cured"));
        for (Mood mood : Mood.values()) {
            subjects.add("mood." + mood.key());
        }
        for (Trait trait : Trait.values()) {
            subjects.add("trait." + trait.key());
        }
        for (Friendship.Level level : Friendship.Level.values()) {
            subjects.add("friendship." + level.key());
        }
        for (Reputation.Level level : Reputation.Level.values()) {
            subjects.add("reputation." + level.key());
            assertTrue(english.has("villagelink.reputation." + level.key()), level.key());
            assertTrue(english.has("villagelink.village.level." + level.key()), level.key());
        }
        for (Village.Next next : Village.Next.values()) {
            assertTrue(english.has("villagelink.village.next." + next.key()), next.key());
        }
        for (Quest.Type type : Quest.Type.values()) {
            assertTrue(english.has("villagelink.quest.goal." + type.key()), type.key());
            // Estruturas e obras só vêm da IA, que escreve a própria história.
            if (type != Quest.Type.VISIT_STRUCTURE && type != Quest.Type.BUILD) {
                subjects.add("quest." + type.key());
            }
        }
        for (String subject : subjects) {
            for (int i = 1; i <= Talk.VARIATIONS; i++) {
                assertTrue(english.has("villagelink.talk." + subject + "." + i), subject);
            }
        }
        for (Memories.Kind kind : Memories.Kind.values()) {
            assertTrue(english.has("villagelink.memory." + kind.key()), kind.key());
        }
    }

    private static int details(JsonObject texts, String key) {
        return texts.get(key).getAsString().split("%s", -1).length;
    }

    private static JsonObject read(String language) {
        try (Reader file = new InputStreamReader(
                LanguageTest.class.getResourceAsStream("/assets/villagelink/lang/" + language + ".json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(file).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
