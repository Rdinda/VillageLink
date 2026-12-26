package dev.villagelink.quest;

import dev.villagelink.VillageLink;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** As missões guardadas com o mundo, em um arquivo separado do companheiro, para um problema não levar o outro junto. */
public final class QuestLog extends SavedData {
    public static final String FILE = "villagelink_quests";
    public static final Factory<QuestLog> FACTORY = new Factory<>(QuestLog::new, (tag, registries) -> load(tag));

    /** A que espera a decisão do jogador. */
    private Quest proposal;
    /** Imutável, porque o clique do cliente a lê de outra thread. */
    private volatile List<Quest> accepted = List.of();
    private int lastId;
    /** O dia do jogo da última proposta. */
    private long day = -1;
    private final Set<String> visited = new LinkedHashSet<>();
    /** A última obra recompensada, para a mesma prévia não valer duas vezes. */
    private int lastBuild;

    public Optional<Quest> proposal() {
        return Optional.ofNullable(proposal);
    }

    /** Da mais antiga à mais recente. */
    public List<Quest> accepted() {
        return accepted;
    }

    /** As dimensões em que o jogador esteve desde que o mod acompanha o mundo. */
    Set<String> visited() {
        return visited;
    }

    long day() {
        return day;
    }

    int lastBuild() {
        return lastBuild;
    }

    int nextId() {
        lastId++;
        setDirty();
        return lastId;
    }

    void propose(Quest quest) {
        proposal = quest;
        setDirty();
    }

    void accept(Quest quest) {
        proposal = null;
        List<Quest> next = new ArrayList<>(accepted);
        next.add(quest);
        accepted = List.copyOf(next);
        setDirty();
    }

    void update(Quest quest) {
        accepted = accepted.stream().map(other -> other.id() == quest.id() ? quest : other).toList();
        setDirty();
    }

    void remove(Quest quest) {
        accepted = accepted.stream().filter(other -> other.id() != quest.id()).toList();
        setDirty();
    }

    void startDay(long today) {
        day = today;
        setDirty();
    }

    void visit(String dimension) {
        if (visited.add(dimension)) {
            setDirty();
        }
    }

    void built(int build) {
        lastBuild = Math.max(lastBuild, build);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (proposal != null) {
            tag.put("proposal", proposal.save());
        }
        ListTag list = new ListTag();
        accepted.forEach(quest -> list.add(quest.save()));
        tag.put("accepted", list);
        tag.putInt("last_id", lastId);
        tag.putLong("day", day);
        tag.putInt("last_build", lastBuild);
        ListTag dimensions = new ListTag();
        visited.forEach(dimension -> dimensions.add(StringTag.valueOf(dimension)));
        tag.put("visited", dimensions);
        return tag;
    }

    public static QuestLog load(CompoundTag tag) {
        QuestLog log = new QuestLog();
        if (tag.contains("proposal")) {
            log.proposal = read(tag.getCompound("proposal")).orElse(null);
        }
        List<Quest> accepted = new ArrayList<>();
        for (Tag entry : tag.getList("accepted", Tag.TAG_COMPOUND)) {
            read((CompoundTag) entry).ifPresent(accepted::add);
        }
        log.accepted = List.copyOf(accepted);
        log.lastId = tag.getInt("last_id");
        log.day = tag.getLong("day");
        log.lastBuild = tag.getInt("last_build");
        tag.getList("visited", Tag.TAG_STRING).forEach(entry -> log.visited.add(entry.getAsString()));
        return log;
    }

    /** Uma missão ilegível não pode levar as outras junto. */
    private static Optional<Quest> read(CompoundTag tag) {
        try {
            return Optional.of(Quest.load(tag));
        } catch (RuntimeException e) {
            VillageLink.LOGGER.error("Skipped an unreadable quest", e);
            return Optional.empty();
        }
    }
}
