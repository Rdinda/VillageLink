package dev.villagelink.village;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.villagelink.village.Reputation.Level;
import org.junit.jupiter.api.Test;

class ReputationTest {
    @Test
    void startsWithoutFavorsNorGrudges() {
        Reputation reputation = new Reputation();
        assertEquals(20, reputation.points());
        assertEquals(Level.NEWCOMER, reputation.level());
        assertEquals(0, reputation.level().price());
        assertEquals(0, reputation.level().arrivalDays());
    }

    @Test
    void onlySomeDeedsCountEachDay() {
        Reputation reputation = new Reputation();
        for (int i = 0; i < 10; i++) {
            reputation.trade(1);
            reputation.defend(1);
        }
        assertEquals(24, reputation.points());
        reputation.trade(2);
        reputation.defend(2);
        assertEquals(26, reputation.points());
    }

    @Test
    void changesLevelAtEachMark() {
        assertEquals(Level.DISTRUSTED, at(14));
        assertEquals(Level.NEWCOMER, at(15));
        assertEquals(Level.KNOWN, at(30));
        assertEquals(Level.RESPECTED, at(55));
        assertEquals(Level.HONORED, at(80));
    }

    @Test
    void staysBetweenZeroAndAHundred() {
        Reputation reputation = new Reputation();
        reputation.add(-50);
        assertEquals(0, reputation.points());
        reputation.add(500);
        assertEquals(100, reputation.points());
    }

    private static Level at(int points) {
        return new Reputation(points, 0, false, 0).level();
    }
}
