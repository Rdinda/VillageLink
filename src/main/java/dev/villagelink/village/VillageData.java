package dev.villagelink.village;

import dev.villagelink.VillageLink;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.saveddata.SavedData;

/** A vila guardada com o mundo, em um arquivo separado do companheiro e das missões. */
public final class VillageData extends SavedData {
    public static final String FILE = "villagelink_village";
    public static final Factory<VillageData> FACTORY = new Factory<>(VillageData::new, (tag, registries) -> load(tag));
    private static final int MAX_EVENTS = 50;

    /** Quem veio morar na vila. Um zumbi ainda pode ser curado. */
    public record Resident(UUID id, String name, long day) {}

    public enum Kind {
        ARRIVED, DIED, TURNED, CURED,
        /** A reputação mudou de nível. */
        REPUTATION;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** @param value o nome do morador ou o nível */
    public record Event(Kind kind, String value, long day) {}

    /** Nulo até o companheiro ser visto pela primeira vez. */
    GlobalPos center;
    Reputation reputation = new Reputation();
    Market market = new Market();
    /** O último dia em que o mercado se acomodou. */
    long marketDay = -1;
    /** Negativo se ninguém chegou ainda. */
    long arrivalDay = -1;
    boolean open = true;
    private final List<Resident> residents = new ArrayList<>();
    private final List<Event> events = new ArrayList<>();

    public Reputation reputation() {
        return reputation;
    }

    public Market market() {
        return market;
    }

    public Optional<GlobalPos> center() {
        return Optional.ofNullable(center);
    }

    public boolean isOpen() {
        return open;
    }

    public List<Resident> residents() {
        return List.copyOf(residents);
    }

    /** Do mais antigo ao mais recente. */
    public List<Event> events() {
        return List.copyOf(events);
    }

    public Optional<Resident> resident(UUID id) {
        return residents.stream().filter(resident -> resident.id().equals(id)).findFirst();
    }

    /** Põe um no lugar do outro. Nulo entra ou sai da lista. */
    void replace(Resident before, Resident after) {
        residents.remove(before);
        if (after != null) {
            residents.add(after);
        }
        setDirty();
    }

    void record(Kind kind, String value, long day) {
        events.add(new Event(kind, value, day));
        if (events.size() > MAX_EVENTS) {
            events.removeFirst();
        }
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (center != null) {
            tag.putString("dimension", center.dimension().location().toString());
            tag.putLong("center", center.pos().asLong());
        }
        tag.putInt("reputation", reputation.points());
        tag.putLong("reputation_day", reputation.day());
        tag.putBoolean("traded", reputation.traded());
        tag.putInt("defenses", reputation.defenses());
        CompoundTag goods = new CompoundTag();
        market.pressures().forEach(goods::putInt);
        tag.put("market", goods);
        tag.putLong("market_day", marketDay);
        tag.putLong("arrival_day", arrivalDay);
        tag.putBoolean("open", open);

        ListTag residentList = new ListTag();
        for (Resident resident : residents) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("id", resident.id());
            entry.putString("name", resident.name());
            entry.putLong("day", resident.day());
            residentList.add(entry);
        }
        tag.put("residents", residentList);

        ListTag eventList = new ListTag();
        for (Event event : events) {
            CompoundTag entry = new CompoundTag();
            entry.putString("kind", event.kind().name());
            entry.putString("value", event.value());
            entry.putLong("day", event.day());
            eventList.add(entry);
        }
        tag.put("events", eventList);
        return tag;
    }

    public static VillageData load(CompoundTag tag) {
        VillageData data = new VillageData();
        if (tag.contains("dimension")) {
            data.center = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(tag.getString("dimension"))),
                    BlockPos.of(tag.getLong("center")));
        }
        data.reputation = new Reputation(tag.getInt("reputation"), tag.getLong("reputation_day"),
                tag.getBoolean("traded"), tag.getInt("defenses"));
        CompoundTag goods = tag.getCompound("market");
        Map<String, Integer> pressures = new HashMap<>();
        goods.getAllKeys().forEach(item -> pressures.put(item, goods.getInt(item)));
        data.market = new Market(pressures);
        data.marketDay = tag.getLong("market_day");
        data.arrivalDay = tag.getLong("arrival_day");
        data.open = tag.getBoolean("open");
        for (Tag entry : tag.getList("residents", Tag.TAG_COMPOUND)) {
            CompoundTag resident = (CompoundTag) entry;
            data.residents.add(new Resident(resident.getUUID("id"), resident.getString("name"), resident.getLong("day")));
        }
        for (Tag entry : tag.getList("events", Tag.TAG_COMPOUND)) {
            CompoundTag event = (CompoundTag) entry;
            try {
                data.events.add(new Event(Kind.valueOf(event.getString("kind")), event.getString("value"), event.getLong("day")));
            } catch (IllegalArgumentException e) {
                // De uma versão mais nova do mod.
                VillageLink.LOGGER.warn("Skipped an unknown village event: {}", event);
            }
        }
        return data;
    }
}
