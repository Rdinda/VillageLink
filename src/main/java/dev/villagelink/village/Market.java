package dev.villagelink.village;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/** O que falta e o que sobra na vila, pelas trocas do jogador. Positivo é falta. */
public final class Market {
    static final int MAX = 12;
    static final int PERCENT = 2;
    static final int RELAX_PER_DAY = 4;
    /** Se a moeda também faltasse ou sobrasse, uma troca mudaria o preço de tudo. */
    private static final String CURRENCY = "minecraft:emerald";

    private final Map<String, Integer> pressures = new TreeMap<>();

    Market() {}

    Market(Map<String, Integer> pressures) {
        pressures.forEach(this::put);
    }

    Map<String, Integer> pressures() {
        return Map.copyOf(pressures);
    }

    /** @param sold o que a vila entregou
     *  @param bought o que ela recebeu */
    void trade(String sold, String bought) {
        put(sold, pressure(sold) + 1);
        put(bought, pressure(bought) - 1);
    }

    /** A cada dia, a vila se abastece do que falta e gasta o que sobra. */
    void relax(long days) {
        int change = (int) Math.clamp(days * RELAX_PER_DAY, 0, MAX);
        Map.copyOf(pressures).forEach((item, pressure) ->
                put(item, pressure > 0 ? Math.max(0, pressure - change) : Math.min(0, pressure + change)));
    }

    /** Quanto muda o preço de trocar um item pelo outro, em porcentagem. */
    int percent(String sold, String bought) {
        return Math.clamp(pressure(sold) - pressure(bought), -MAX, MAX) * PERCENT;
    }

    /** Em porcentagem, das maiores diferenças às menores. */
    public Map<String, Integer> percents() {
        Map<String, Integer> percents = new LinkedHashMap<>();
        pressures.entrySet().stream()
                .sorted(Comparator.comparingInt((Map.Entry<String, Integer> entry) -> -Math.abs(entry.getValue())))
                .forEach(entry -> percents.put(entry.getKey(), entry.getValue() * PERCENT));
        return percents;
    }

    private int pressure(String item) {
        return pressures.getOrDefault(item, 0);
    }

    private void put(String item, int pressure) {
        if (pressure == 0 || item.equals(CURRENCY)) {
            pressures.remove(item);
        } else {
            pressures.put(item, Math.clamp(pressure, -MAX, MAX));
        }
    }
}
