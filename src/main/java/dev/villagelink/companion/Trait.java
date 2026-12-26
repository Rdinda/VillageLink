package dev.villagelink.companion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Traços de personalidade. Cada companheiro tem dois. */
public enum Trait {
    CURIOUS, FEARFUL, AMBITIOUS, CHEERFUL, GRUMPY;

    public static final int PER_COMPANION = 2;

    static List<Trait> draw(Random random) {
        List<Trait> traits = new ArrayList<>(List.of(values()));
        Collections.shuffle(traits, random);
        return List.copyOf(traits.subList(0, PER_COMPANION));
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
