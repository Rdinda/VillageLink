package dev.villagelink.quest;

import dev.villagelink.Problem;
import dev.villagelink.companion.Companions;
import dev.villagelink.companion.Memories.Kind;
import dev.villagelink.compat.BuildLinkBuilds;
import dev.villagelink.quest.Quest.Type;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * As missões do companheiro. A IA ou o próprio mod propõe; só o jogador decide. Só pode ser usada na thread do
 * servidor.
 */
public final class Quests {
    public static final int MAX_ACCEPTED = 3;
    public static final int MAX_TITLE = 60;
    public static final int MAX_STORY = 300;
    private static final int EXPERIENCE_PER_EFFORT = 10;

    public record Reward(int friendship, int reputation, int experience) {}

    private final MinecraftServer server;
    private final Companions companions;
    private final QuestLog log;
    private final Recipes recipes;
    private final QuestIdeas ideas;

    /** O jogador pediu uma missão e a IA ainda não a propôs. */
    private boolean asked;
    /** A que o jogador trocou, para não voltar em seguida. */
    private Quest swapped;

    public Quests(MinecraftServer server, Companions companions, QuestLog log) {
        this.server = server;
        this.companions = companions;
        this.log = log;
        this.recipes = new Recipes(server);
        this.ideas = new QuestIdeas(recipes, new Random());
    }

    public Optional<Quest> proposal() {
        return log.proposal();
    }

    public List<Quest> accepted() {
        return log.accepted();
    }

    public Recipes recipes() {
        return recipes;
    }

    public static Reward reward(Quest quest) {
        int effort = Goals.effort(quest.type(), quest.target(), quest.count());
        return new Reward(effort, effort, effort * EXPERIENCE_PER_EFFORT);
    }

    /** Falso também enquanto a IA pensa em uma. */
    public boolean canAsk() {
        return !asked && hasRoom();
    }

    public boolean isAsked() {
        return asked;
    }

    private boolean hasRoom() {
        return companions.companion().hasBody() && log.proposal().isEmpty() && log.accepted().size() < MAX_ACCEPTED;
    }

    /** Uma missão da IA. O jogador ainda precisa aceitar. */
    public Quest propose(ServerPlayer player, Type type, String target, int count, String title, String story) {
        String cleanTitle = Companions.clean(title, MAX_TITLE);
        String cleanStory = Companions.clean(story, MAX_STORY);
        Quest quest = prepare(player, type, target, type.countsItems() ? count : 1, cleanTitle, cleanStory);
        companions.inbox().answered();
        announce(player, quest, Component.literal(cleanStory));
        return quest;
    }

    private Quest prepare(ServerPlayer player, Type type, String target, int count, String title, String story) {
        requireRoom();
        String id = type == Type.BUILD || target.contains(":") ? target : "minecraft:" + target;
        if (log.accepted().stream().anyMatch(quest -> quest.sameGoal(type, id))) {
            throw Problem.invalid("quest_repeated", id);
        }
        Goals.check(server, player, recipes, type, id, count);
        return new Quest(log.nextId(), type, id, count, title, story, 0, 0);
    }

    private void requireRoom() {
        companions.requireBody();
        if (log.proposal().isPresent()) {
            throw Problem.unavailable("quest_pending");
        }
        if (log.accepted().size() >= MAX_ACCEPTED) {
            throw Problem.unavailable("quest_full", MAX_ACCEPTED);
        }
    }

    private void announce(ServerPlayer player, Quest quest, Component story) {
        asked = false;
        swapped = null;
        log.propose(quest);
        log.startDay(companions.today());
        companions.speak(story);
        player.sendSystemMessage(offer(quest));
    }

    /** O jogador quer uma missão: a IA propõe ou, sem ela, o próprio mod. */
    public void ask(ServerPlayer player) {
        if (log.proposal().isPresent()) {
            player.sendSystemMessage(offer(log.proposal().get()));
            return;
        }
        requireRoom();
        if (companions.inbox().offer("(The player asks for a quest)")) {
            think(player);
        } else {
            proposeOwn(player);
        }
    }

    private void think(ServerPlayer player) {
        asked = true;
        player.sendSystemMessage(Component.translatable("villagelink.quest.thinking", companions.companion().name())
                .withStyle(ChatFormatting.GRAY));
    }

    /** A IA demorou demais. Verdadeiro se o que faltava era uma missão, que então vem do próprio mod. */
    public boolean giveUp(ServerPlayer player) {
        boolean owed = asked && hasRoom();
        asked = false;
        if (owed) {
            proposeOwn(player);
        }
        return owed;
    }

    /** A IA respondeu com uma fala, então não falta mais nada. */
    public void answered() {
        asked = false;
    }

    /** As dimensões em que o jogador já esteve, até onde o mod sabe. */
    public Set<String> visited() {
        Set<String> visited = new LinkedHashSet<>(log.visited());
        companions.companion().memories().stream().filter(memory -> memory.kind() == Kind.DIMENSION)
                .forEach(memory -> visited.add(memory.value()));
        return visited;
    }

    private void proposeOwn(ServerPlayer player) {
        QuestIdeas.Idea idea = ideas.pick(player, visited(), this::isTaken);
        Quest quest = prepare(player, idea.type(), idea.target(), idea.count(), "", "");
        announce(player, quest, companions.talk().about("quest." + idea.type().key(), idea.details()));
    }

    private boolean isTaken(Type type, String target) {
        return log.accepted().stream().anyMatch(quest -> quest.sameGoal(type, target))
                || swapped != null && swapped.sameGoal(type, target);
    }

    public void accept(ServerPlayer player, int id) {
        Quest quest = requireProposal(id);
        int baseline = quest.type() == Type.CRAFT ? Goals.item(quest.target()).map(item -> Goals.crafted(player, item)).orElse(0) : 0;
        log.accept(quest.accepted(baseline));
        companions.react("The player accepted the quest: " + Goals.note(quest), "quest.accepted");
        if (quest.type() == Type.COLLECT) {
            player.sendSystemMessage(Component.translatable("villagelink.quest.deliver", companions.companion().name())
                    .withStyle(ChatFormatting.GRAY));
        }
        update(player);
    }

    public void refuse(int id) {
        Quest quest = requireProposal(id);
        log.propose(null);
        companions.disappoint();
        companions.react("The player refused the quest: " + Goals.note(quest), "quest.refused");
    }

    /** Troca a proposta por outra, sem chatear ninguém. */
    public void another(ServerPlayer player, int id) {
        Quest quest = requireProposal(id);
        log.propose(null);
        swapped = quest;
        if (companions.inbox().offer("(The player wants a different quest instead of: " + Goals.note(quest) + ")")) {
            think(player);
        } else {
            proposeOwn(player);
        }
    }

    public void abandon(int id) {
        Quest quest = log.accepted().stream().filter(other -> other.id() == id).findFirst()
                .orElseThrow(() -> Problem.unavailable("quest_gone"));
        log.remove(quest);
        companions.disappoint();
        companions.react("The player gave up on the quest: " + Goals.note(quest), "quest.abandoned");
    }

    /** O número evita que um botão antigo decida sobre outra proposta. */
    private Quest requireProposal(int id) {
        companions.requireBody();
        return log.proposal().filter(quest -> quest.id() == id).orElseThrow(() -> Problem.unavailable("quest_gone"));
    }

    /** O dia do encontro não traz missão, a não ser que o jogador peça. */
    public void startDay() {
        log.startDay(companions.today());
    }

    /** Uma vez por segundo, mesmo com o companheiro longe. */
    public void tick(ServerPlayer player) {
        log.visit(player.level().dimension().location().toString());
        update(player);
        if (companions.isNear() && !companions.inbox().isAttended() && log.day() != companions.today()
                && log.proposal().isEmpty() && log.accepted().isEmpty()) {
            proposeOwn(player);
        }
    }

    private void update(ServerPlayer player) {
        log.proposal().filter(quest -> quest.type() == Type.BUILD && isGone(quest)).ifPresent(quest -> close(player, quest));
        for (Quest quest : log.accepted()) {
            switch (quest.type()) {
                case CRAFT -> Goals.item(quest.target())
                        .ifPresent(item -> advance(player, quest, Goals.crafted(player, item) - quest.baseline()));
                case BUILD -> {
                    if (BuildLinkBuilds.state(Goals.build(quest.target())) == BuildLinkBuilds.State.APPLIED) {
                        complete(player, quest);
                    } else if (isGone(quest)) {
                        close(player, quest);
                    }
                }
                case VISIT_DIMENSION, VISIT_BIOME, VISIT_STRUCTURE -> {
                    if (Goals.reached(player, quest.type(), quest.target())) {
                        complete(player, quest);
                    }
                }
                case COLLECT -> {}
            }
        }
    }

    private static boolean isGone(Quest quest) {
        return BuildLinkBuilds.state(Goals.build(quest.target())) == BuildLinkBuilds.State.GONE;
    }

    /** A prévia foi recusada no BuildLink. Não há o que concluir nem o que lamentar. */
    private void close(ServerPlayer player, Quest quest) {
        if (log.proposal().filter(quest::equals).isPresent()) {
            log.propose(null);
        }
        log.remove(quest);
        player.sendSystemMessage(Component.translatable("villagelink.quest.closed", Goals.title(quest)).withStyle(ChatFormatting.GRAY));
    }

    private void advance(ServerPlayer player, Quest quest, int progress) {
        Quest next = quest.advanced(progress);
        if (next.progress() >= next.count()) {
            complete(player, next);
        } else if (next.progress() != quest.progress()) {
            log.update(next);
            player.displayClientMessage(progress(next), true);
        }
    }

    private Optional<Quest> wanted(Item item) {
        return log.accepted().stream().filter(quest -> quest.type() == Type.COLLECT && Goals.item(quest.target()).orElse(null) == item)
                .findFirst();
    }

    /** O companheiro fica com o que ainda falta. Falso se nenhuma missão pede o item. */
    public boolean deliver(ServerPlayer player, ItemStack stack) {
        Optional<Quest> quest = wanted(stack.getItem());
        quest.ifPresent(found -> {
            int amount = Math.min(stack.getCount(), found.count() - found.progress());
            stack.shrink(amount);
            advance(player, found, found.progress() + amount);
        });
        return quest.isPresent();
    }

    private void complete(ServerPlayer player, Quest quest) {
        log.remove(quest);
        Reward reward = reward(quest);
        player.giveExperiencePoints(reward.experience());
        player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.2F);
        player.sendSystemMessage(Component.translatable("villagelink.quest.done", Goals.title(quest), reward.friendship(), reward.reputation(),
                        reward.experience())
                .withStyle(ChatFormatting.GREEN));
        companions.thank(reward.friendship(), Goals.note(quest));
    }

    private static MutableComponent progress(Quest quest) {
        return Component.translatable("villagelink.quest.progress", Goals.title(quest), quest.progress(), quest.count());
    }

    /** O que o jogador vê em {@code /villagelink quest}. */
    public Component overview() {
        MutableComponent text = Component.empty();
        log.proposal().ifPresent(quest -> text.append(offer(quest)).append("\n"));
        for (Quest quest : log.accepted()) {
            text.append(quest.type().countsItems() ? progress(quest) : Goals.title(quest).copy());
            if (!quest.title().isEmpty()) {
                text.append("\n  ").append(Goals.objective(quest.type(), quest.target(), quest.count()).withStyle(ChatFormatting.GRAY));
            }
            text.append(" ").append(button("abandon", quest.id(), ChatFormatting.GRAY)).append("\n");
        }
        if (canAsk()) {
            return text.append(button("ask", 0, ChatFormatting.GREEN));
        }
        if (asked) {
            return text.append(Component.translatable("villagelink.quest.thinking", companions.companion().name()).withStyle(ChatFormatting.GRAY));
        }
        return text.append(Component.translatable(log.proposal().isPresent() ? "villagelink.quest.decide" : "villagelink.problem.quest_full",
                MAX_ACCEPTED).withStyle(ChatFormatting.GRAY));
    }

    private static Component offer(Quest quest) {
        Reward reward = reward(quest);
        MutableComponent text = Component.translatable("villagelink.quest.offer", Goals.title(quest)).withStyle(ChatFormatting.GOLD);
        if (!quest.title().isEmpty()) {
            text.append("\n").append(Goals.objective(quest.type(), quest.target(), quest.count()).withStyle(ChatFormatting.GRAY));
        }
        return text.append("\n")
                .append(Component.translatable("villagelink.quest.reward", reward.friendship(), reward.reputation(), reward.experience()).withStyle(ChatFormatting.GRAY))
                .append("\n").append(button("accept", quest.id(), ChatFormatting.GREEN))
                .append(" ").append(button("refuse", quest.id(), ChatFormatting.RED))
                .append(" ").append(button("another", quest.id(), ChatFormatting.AQUA));
    }

    private static Component button(String action, int id, ChatFormatting color) {
        String command = "/villagelink quest " + action + (id > 0 ? " " + id : "");
        return Component.translatable("villagelink.quest." + action).withStyle(style -> style.withColor(color).withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)));
    }
}
