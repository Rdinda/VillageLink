package dev.villagelink.village;

import java.util.Locale;

/** O que a vila pensa do jogador, de 0 a 100, e o que já contou hoje. */
public final class Reputation {
    static final int START = 20;
    static final int TRADE = 1;
    static final int DEFENSE = 1;
    static final int DEFENSES_PER_DAY = 3;
    static final int HURT = -5;
    static final int KILLED = -15;

    public enum Level {
        DISTRUSTED(0, 20, 0), NEWCOMER(15, 0, 0), KNOWN(30, -5, 3), RESPECTED(55, -10, 2), HONORED(80, -15, 1);

        private final int from;
        private final int price;
        private final int arrivalDays;

        Level(int from, int price, int arrivalDays) {
            this.from = from;
            this.price = price;
            this.arrivalDays = arrivalDays;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public int from() {
            return from;
        }

        /** Quanto os preços mudam, em porcentagem. */
        public int price() {
            return price;
        }

        /** Dias entre um morador novo e outro. Zero se ninguém vem. */
        int arrivalDays() {
            return arrivalDays;
        }
    }

    private int points;
    private long day;
    private boolean traded;
    private int defenses;

    Reputation() {
        this(START, -1, false, 0);
    }

    Reputation(int points, long day, boolean traded, int defenses) {
        this.points = Math.clamp(points, 0, 100);
        this.day = day;
        this.traded = traded;
        this.defenses = defenses;
    }

    public int points() {
        return points;
    }

    long day() {
        return day;
    }

    boolean traded() {
        return traded;
    }

    int defenses() {
        return defenses;
    }

    public Level level() {
        Level level = Level.DISTRUSTED;
        for (Level next : Level.values()) {
            if (points >= next.from) {
                level = next;
            }
        }
        return level;
    }

    /** Só a primeira troca do dia conta. */
    void trade(long today) {
        startDay(today);
        if (!traded) {
            traded = true;
            add(TRADE);
        }
    }

    void defend(long today) {
        startDay(today);
        if (defenses < DEFENSES_PER_DAY) {
            defenses++;
            add(DEFENSE);
        }
    }

    void add(int change) {
        points = Math.clamp(points + change, 0, 100);
    }

    private void startDay(long today) {
        if (day != today) {
            day = today;
            traded = false;
            defenses = 0;
        }
    }
}
