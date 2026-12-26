package dev.villagelink.village;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MarketTest {
    private static final String EMERALD = "minecraft:emerald";
    private static final String BREAD = "minecraft:bread";
    private static final String WHEAT = "minecraft:wheat";

    @Test
    void whatTheVillageSellsGetsScarceAndWhatItBuysPilesUp() {
        Market market = new Market();
        for (int i = 0; i < 3; i++) {
            market.trade(BREAD, EMERALD);
            market.trade(EMERALD, WHEAT);
        }
        assertEquals(6, market.percent(BREAD, EMERALD));
        // Vender trigo rende menos: é preciso entregar mais.
        assertEquals(6, market.percent(EMERALD, WHEAT));
        // Vender pão, que está em falta, rende mais.
        assertEquals(-6, market.percent(EMERALD, BREAD));
        assertEquals(0, market.percent("minecraft:apple", EMERALD));
        assertEquals(Map.of(BREAD, 6, WHEAT, -6), market.percents());
    }

    @Test
    void hasALimit() {
        Market market = new Market();
        for (int i = 0; i < 100; i++) {
            market.trade(BREAD, WHEAT);
        }
        assertEquals(24, market.percent(BREAD, EMERALD));
        assertEquals(24, market.percent(BREAD, WHEAT));
    }

    @Test
    void settlesWithTheDays() {
        Market market = new Market(Map.of(BREAD, 6, WHEAT, -5));
        market.relax(1);
        assertEquals(Map.of(BREAD, 2, WHEAT, -1), market.pressures());
        market.relax(1);
        assertEquals(Map.of(), market.pressures());
        market = new Market(Map.of(BREAD, 12));
        market.relax(Long.MAX_VALUE / 8);
        assertEquals(Map.of(), market.pressures());
    }

    @Test
    void showsTheBiggestChangesFirst() {
        assertEquals(List.of(WHEAT, BREAD), List.copyOf(new Market(Map.of(BREAD, 2, WHEAT, -9)).percents().keySet()));
    }
}
