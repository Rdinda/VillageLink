package dev.villagelink.companion;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class MoodTest {
    private static final List<Trait> PLAIN = List.of(Trait.CURIOUS, Trait.AMBITIOUS);

    @Test
    void theWorstComesFirst() {
        assertEquals(Mood.HURT, Mood.of(true, true, false, true, true, true, PLAIN));
        assertEquals(Mood.SCARED, Mood.of(false, true, false, true, true, true, PLAIN));
        assertEquals(Mood.HAPPY, Mood.of(false, true, false, false, true, true, PLAIN));
        assertEquals(Mood.SLEEPY, Mood.of(false, false, false, false, true, true, PLAIN));
        assertEquals(Mood.GLOOMY, Mood.of(false, false, false, false, true, false, PLAIN));
        assertEquals(Mood.CALM, Mood.of(false, false, false, false, false, false, PLAIN));
    }

    @Test
    void aRefusedQuestWeighsLessThanAGift() {
        assertEquals(Mood.GLOOMY, Mood.of(false, false, true, false, true, true, List.of(Trait.CHEERFUL)));
        assertEquals(Mood.HAPPY, Mood.of(false, true, true, false, false, false, PLAIN));
    }

    @Test
    void personalityChangesTheMood() {
        assertEquals(Mood.HAPPY, Mood.of(false, false, false, false, true, false, List.of(Trait.CHEERFUL)));
        assertEquals(Mood.SCARED, Mood.of(false, false, false, false, true, true, List.of(Trait.FEARFUL)));
    }

    @Test
    void drawsTwoDifferentTraits() {
        for (int seed = 0; seed < 50; seed++) {
            assertEquals(2, List.copyOf(new java.util.HashSet<>(Trait.draw(new Random(seed)))).size());
        }
    }
}
