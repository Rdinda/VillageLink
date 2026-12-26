package dev.villagelink.companion;

import java.util.List;
import java.util.Locale;

/** O humor do momento. Nunca é guardado: depende só do que está acontecendo. */
public enum Mood {
    HURT, SCARED, HAPPY, SLEEPY, GLOOMY, CALM;

    /** O que mais pesa vem primeiro. Um alegre não se abate com a chuva; um medroso a teme à noite. */
    static Mood of(boolean hurtRecently, boolean giftedRecently, boolean disappointed, boolean thunder, boolean rain, boolean night,
                   List<Trait> traits) {
        if (hurtRecently) {
            return HURT;
        }
        if (thunder || rain && night && traits.contains(Trait.FEARFUL)) {
            return SCARED;
        }
        if (giftedRecently) {
            return HAPPY;
        }
        if (disappointed) {
            return GLOOMY;
        }
        if (night) {
            return SLEEPY;
        }
        if (rain && !traits.contains(Trait.CHEERFUL)) {
            return GLOOMY;
        }
        return traits.contains(Trait.CHEERFUL) ? HAPPY : CALM;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
