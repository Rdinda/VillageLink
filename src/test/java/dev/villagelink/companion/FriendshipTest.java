package dev.villagelink.companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FriendshipTest {
    private final Friendship friendship = new Friendship();

    @Test
    void countsOneTalkPerDay() {
        friendship.talk(1);
        friendship.talk(1);
        assertEquals(11, friendship.points());
        friendship.talk(2);
        assertEquals(12, friendship.points());
    }

    @Test
    void limitsGiftsPerDay() {
        for (int i = 0; i < 3; i++) {
            assertTrue(friendship.acceptsGift(1));
            friendship.gift(1);
        }
        assertFalse(friendship.acceptsGift(1));
        assertEquals(19, friendship.points());
        assertTrue(friendship.acceptsGift(2));
    }

    @Test
    void staysWithinTheScale() {
        friendship.hurt();
        friendship.hurt();
        assertEquals(0, friendship.points());
        assertEquals(100, new Friendship(150, 0, false, 0).points());
    }

    @Test
    void growsInLevels() {
        assertEquals(Friendship.Level.STRANGER, new Friendship(19, 0, false, 0).level());
        assertEquals(Friendship.Level.ACQUAINTANCE, new Friendship(20, 0, false, 0).level());
        assertEquals(Friendship.Level.FRIEND, new Friendship(50, 0, false, 0).level());
        assertEquals(Friendship.Level.BEST_FRIEND, new Friendship(80, 0, false, 0).level());
    }
}
