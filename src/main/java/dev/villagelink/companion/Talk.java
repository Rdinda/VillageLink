package dev.villagelink.companion;

import dev.villagelink.companion.Memories.Kind;
import dev.villagelink.companion.Memories.Memory;
import dev.villagelink.quest.Goals;
import dev.villagelink.village.Reputation;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/** As falas locais, usadas quando não há IA. Os textos são as chaves {@code villagelink.talk.*}. */
public final class Talk {
    /** Quantas variações cada assunto tem nos arquivos de idioma. */
    public static final int VARIATIONS = 2;

    private final Random random;
    private String last = "";

    Talk(Random random) {
        this.random = random;
    }

    Component hello(String mood) {
        return pick(List.of("hello", "mood." + mood));
    }

    Component welcomeBack(long days) {
        return days == 1 ? line("back.one") : line("back.many", days);
    }

    public Component about(String event, Object... details) {
        return line(event, details);
    }

    /** Uma resposta qualquer que combine com quem ele é e com o que está acontecendo. */
    Component reply(Companion companion, Mood mood, Reputation.Level reputation) {
        List<String> subjects = new ArrayList<>(List.of("mood." + mood.key(), "friendship." + companion.friendship.level().key(),
                "reputation." + reputation.key()));
        companion.traits.forEach(trait -> subjects.add("trait." + trait.key()));
        List<Memory> events = companion.memories.all().stream()
                .filter(memory -> memory.kind() != Kind.MET && memory.kind() != Kind.NOTE).toList();
        if (!events.isEmpty() && random.nextInt(3) == 0) {
            return line("memory", describe(events.get(random.nextInt(events.size()))));
        }
        return pick(subjects);
    }

    /** Uma lembrança por extenso, no idioma do jogo. */
    public static MutableComponent describe(Memory memory) {
        Object value = switch (memory.kind()) {
            case GIFT -> {
                ResourceLocation id = ResourceLocation.tryParse(memory.value());
                yield id != null && BuiltInRegistries.ITEM.containsKey(id)
                        ? BuiltInRegistries.ITEM.get(id).getDescription() : memory.value();
            }
            case QUEST -> Goals.describeNote(memory.value());
            default -> memory.value();
        };
        return Component.translatable("villagelink.memory." + memory.kind().key(), value);
    }

    private Component pick(List<String> subjects) {
        List<String> fresh = subjects.stream().filter(subject -> !subject.equals(last)).toList();
        last = fresh.get(random.nextInt(fresh.size()));
        return line(last);
    }

    private Component line(String subject, Object... details) {
        return Component.translatable("villagelink.talk." + subject + "." + (random.nextInt(VARIATIONS) + 1), details);
    }
}
