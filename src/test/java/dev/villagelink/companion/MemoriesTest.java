package dev.villagelink.companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.villagelink.companion.Memories.Kind;
import org.junit.jupiter.api.Test;

class MemoriesTest {
    private final Memories memories = new Memories();

    @Test
    void keepsTheSameFactOncePerDay() {
        memories.add(Kind.GIFT, "minecraft:bread", 1);
        memories.add(Kind.GIFT, "minecraft:bread", 1);
        memories.add(Kind.GIFT, "minecraft:bread", 2);
        assertEquals(2, memories.all().size());
    }

    @Test
    void forgetsAutomaticMemoriesFirst() {
        memories.add(Kind.MET, "", 0);
        memories.add(Kind.NOTE, "gosta de torres", 0);
        memories.add(Kind.PLAYER_DIED, "", 0);
        for (int day = 1; day < Memories.MAX; day++) {
            memories.add(Kind.NOTE, "nota " + day, day);
        }
        assertEquals(Memories.MAX, memories.all().size());
        assertFalse(memories.knows(Kind.PLAYER_DIED, ""));
        assertFalse(memories.knows(Kind.NOTE, "gosta de torres"), "sem automáticas, sai a nota mais antiga");
        assertTrue(memories.knows(Kind.MET, ""));
        assertTrue(memories.knows(Kind.NOTE, "nota " + (Memories.MAX - 1)));
    }
}
