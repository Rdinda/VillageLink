package dev.villagelink.companion;

import dev.villagelink.companion.Memories.Kind;
import dev.villagelink.companion.Memories.Memory;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Tudo o que o companheiro é, fora o corpo, que é um aldeão comum. Fica com o mundo, em
 * {@code data/villagelink_companion.dat}, e o acompanha em cópias.
 */
public final class Companion extends SavedData {
    public static final String FILE = "villagelink_companion";
    public static final Factory<Companion> FACTORY = new Factory<>(Companion::new, (tag, registries) -> load(tag));
    private static final int MAX_LINES = 50;

    /** @param player se quem falou foi o jogador */
    public record Line(boolean player, String text, long time) {}

    /** Vazio até o jogador dar um nome. */
    String name = "";
    /** O aldeão que ele é. Nulo antes do encontro e depois de uma morte de verdade. O cliente o lê de outra thread. */
    volatile UUID body;
    List<Trait> traits;
    Friendship friendship = new Friendship();
    Memories memories = new Memories();
    /** A última posição conhecida, para quando o chunk dele não está carregado. */
    ResourceKey<Level> dimension = Level.OVERWORLD;
    BlockPos position = BlockPos.ZERO;
    String profession = "minecraft:none";
    /** Quando o jogador esteve por perto pela última vez: no relógio real e no dia do jogo. */
    long seenMillis;
    long seenDay;
    /** Até quando, no tempo do jogo, um ferimento, um presente ou uma missão recusada pesam no humor. */
    long hurtUntil;
    long giftUntil;
    long disappointedUntil;
    private final List<Line> lines = new ArrayList<>();

    public Companion() {
        this(new Random());
    }

    Companion(Random random) {
        traits = Trait.draw(random);
    }

    public boolean exists() {
        return !name.isEmpty();
    }

    public String name() {
        return name;
    }

    public List<Trait> traits() {
        return traits;
    }

    public Friendship friendship() {
        return friendship;
    }

    public List<Memory> memories() {
        return memories.all();
    }

    /** Da mais antiga à mais recente. */
    public List<Line> lines() {
        return List.copyOf(lines);
    }

    public ResourceKey<Level> dimension() {
        return dimension;
    }

    public BlockPos position() {
        return position;
    }

    /** O ID da profissão, que pode vir de um mod. */
    public String profession() {
        return profession;
    }

    public boolean isBody(UUID id) {
        return id.equals(body);
    }

    public boolean hasBody() {
        return body != null;
    }

    void addLine(boolean player, String text) {
        lines.add(new Line(player, text, System.currentTimeMillis()));
        if (lines.size() > MAX_LINES) {
            lines.removeFirst();
        }
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("name", name);
        if (body != null) {
            tag.putUUID("body", body);
        }
        tag.putString("traits", String.join(",", traits.stream().map(Trait::name).toList()));
        tag.putInt("friendship", friendship.points());
        tag.putLong("friendship_day", friendship.day());
        tag.putBoolean("talked", friendship.talked());
        tag.putInt("gifts", friendship.gifts());
        tag.putString("dimension", dimension.location().toString());
        tag.putLong("position", position.asLong());
        tag.putString("profession", profession);
        tag.putLong("seen_millis", seenMillis);
        tag.putLong("seen_day", seenDay);
        tag.putLong("hurt_until", hurtUntil);
        tag.putLong("gift_until", giftUntil);
        tag.putLong("disappointed_until", disappointedUntil);

        ListTag memoryList = new ListTag();
        for (Memory memory : memories.all()) {
            CompoundTag entry = new CompoundTag();
            entry.putString("kind", memory.kind().name());
            entry.putString("value", memory.value());
            entry.putLong("day", memory.day());
            memoryList.add(entry);
        }
        tag.put("memories", memoryList);

        ListTag lineList = new ListTag();
        for (Line line : lines) {
            CompoundTag entry = new CompoundTag();
            entry.putBoolean("player", line.player());
            entry.putString("text", line.text());
            entry.putLong("time", line.time());
            lineList.add(entry);
        }
        tag.put("lines", lineList);
        return tag;
    }

    public static Companion load(CompoundTag tag) {
        Companion companion = new Companion();
        companion.name = tag.getString("name");
        companion.body = tag.hasUUID("body") ? tag.getUUID("body") : null;
        companion.traits = List.of(tag.getString("traits").split(",")).stream().map(Trait::valueOf).toList();
        companion.friendship = new Friendship(tag.getInt("friendship"), tag.getLong("friendship_day"),
                tag.getBoolean("talked"), tag.getInt("gifts"));
        companion.dimension = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(tag.getString("dimension")));
        companion.position = BlockPos.of(tag.getLong("position"));
        companion.profession = tag.getString("profession");
        companion.seenMillis = tag.getLong("seen_millis");
        companion.seenDay = tag.getLong("seen_day");
        companion.hurtUntil = tag.getLong("hurt_until");
        companion.giftUntil = tag.getLong("gift_until");
        companion.disappointedUntil = tag.getLong("disappointed_until");

        List<Memory> memories = new ArrayList<>();
        for (Tag entry : tag.getList("memories", Tag.TAG_COMPOUND)) {
            CompoundTag memory = (CompoundTag) entry;
            memories.add(new Memory(Kind.valueOf(memory.getString("kind")), memory.getString("value"), memory.getLong("day")));
        }
        companion.memories = new Memories(memories);
        for (Tag entry : tag.getList("lines", Tag.TAG_COMPOUND)) {
            CompoundTag line = (CompoundTag) entry;
            companion.lines.add(new Line(line.getBoolean("player"), line.getString("text"), line.getLong("time")));
        }
        return companion;
    }
}
