package dev.villagelink.companion;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * O que o companheiro lembra, do mais antigo ao mais recente. Guarda o tipo e o valor, e não uma frase pronta, para
 * aparecer sempre no idioma do jogo.
 */
public final class Memories {
    static final int MAX = 100;

    public enum Kind {
        MET, GIFT, HURT, FAINTED, PLAYER_DIED, DIMENSION,
        /** Uma missão concluída. */
        QUEST,
        /** Escrita pela IA. */
        NOTE,
        /** Um morador chegou à vila ou morreu. */
        NEIGHBOR, MOURNED;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** @param value o ID do item ou da dimensão, a missão, o texto da nota, ou vazio */
    public record Memory(Kind kind, String value, long day) {}

    private final List<Memory> entries;

    Memories() {
        this(List.of());
    }

    Memories(List<Memory> entries) {
        this.entries = new ArrayList<>(entries);
    }

    public List<Memory> all() {
        return List.copyOf(entries);
    }

    boolean knows(Kind kind, String value) {
        return entries.stream().anyMatch(memory -> memory.kind() == kind && memory.value().equals(value));
    }

    /** O mesmo fato no mesmo dia entra uma vez só. */
    void add(Kind kind, String value, long day) {
        Memory memory = new Memory(kind, value, day);
        if (entries.contains(memory)) {
            return;
        }
        entries.add(memory);
        if (entries.size() > MAX) {
            entries.remove(leastImportant());
        }
    }

    /** As automáticas saem antes das notas, e o primeiro encontro nunca sai. */
    private int leastImportant() {
        int note = -1;
        for (int i = 0; i < entries.size() - 1; i++) {
            Kind kind = entries.get(i).kind();
            if (kind != Kind.MET && kind != Kind.NOTE) {
                return i;
            }
            if (kind == Kind.NOTE && note < 0) {
                note = i;
            }
        }
        return note < 0 ? entries.size() - 1 : note;
    }
}
