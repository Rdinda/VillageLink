package dev.villagelink.companion;

import java.util.Locale;

/** Quanto o companheiro gosta do jogador, de 0 a 100, e o que já contou hoje. */
public final class Friendship {
    static final int START = 10;
    static final int TALK = 1;
    static final int GIFT = 3;
    static final int GIFTS_PER_DAY = 3;
    static final int HURT = -10;

    public enum Level {
        STRANGER(0), ACQUAINTANCE(20), FRIEND(50), BEST_FRIEND(80);

        private final int from;

        Level(int from) {
            this.from = from;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private int points;
    private long day;
    private boolean talked;
    private int gifts;

    Friendship() {
        this(START, -1, false, 0);
    }

    Friendship(int points, long day, boolean talked, int gifts) {
        this.points = Math.clamp(points, 0, 100);
        this.day = day;
        this.talked = talked;
        this.gifts = gifts;
    }

    public int points() {
        return points;
    }

    long day() {
        return day;
    }

    boolean talked() {
        return talked;
    }

    int gifts() {
        return gifts;
    }

    public Level level() {
        Level level = Level.STRANGER;
        for (Level next : Level.values()) {
            if (points >= next.from) {
                level = next;
            }
        }
        return level;
    }

    /** Só a primeira conversa do dia conta. */
    void talk(long today) {
        startDay(today);
        if (!talked) {
            talked = true;
            add(TALK);
        }
    }

    boolean acceptsGift(long today) {
        startDay(today);
        return gifts < GIFTS_PER_DAY;
    }

    void gift(long today) {
        startDay(today);
        gifts++;
        add(GIFT);
    }

    void quest(int effort) {
        add(effort);
    }

    void hurt() {
        add(HURT);
    }

    private void add(int change) {
        points = Math.clamp(points + change, 0, 100);
    }

    private void startDay(long today) {
        if (day != today) {
            day = today;
            talked = false;
            gifts = 0;
        }
    }
}
