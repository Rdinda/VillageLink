package dev.villagelink.companion;

import dev.villagelink.Problem;
import dev.villagelink.companion.Memories.Kind;
import dev.villagelink.quest.QuestLog;
import dev.villagelink.quest.Quests;
import dev.villagelink.village.Village;
import dev.villagelink.village.VillageData;
import dev.villagelink.world.Players;
import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.StringUtil;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;

/** A vida do companheiro no mundo aberto. Só pode ser usada na thread do servidor. */
public final class Companions {
    public static final int HEARING_DISTANCE = 16;
    public static final int MAX_NAME = 32;
    public static final int MAX_SPEECH = 500;
    public static final int MAX_NOTE = 200;
    /** O que o jogador escreve na página. O chat do jogo já limita a 256. */
    public static final int MAX_MESSAGE = 256;

    private static final int MEETING_DISTANCE = 8;
    private static final long DAY_TICKS = 24_000;
    private static final long DAY_MILLIS = 24 * 60 * 60 * 1000L;
    private static final int MOOD_TICKS = 6_000;
    private static final int FAINT_TICKS = 30 * 20;
    /** Verificações seguidas sem achar o corpo onde ele deveria estar até dá-lo como perdido. */
    private static final int MISSING_CHECKS = 10;

    private final MinecraftServer server;
    private final Companion companion;
    private final Inbox inbox;
    private final Talk talk;
    private final Quests quests;
    private final Village village;
    private final Supplier<Optional<ServerPlayer>> owner;

    /** O aldeão que se apresentou e espera um nome. */
    private UUID candidate;
    private boolean near;
    private boolean greeted;
    private boolean owesReply;
    private int missing;

    public Companions(MinecraftServer server, Companion companion, QuestLog quests, VillageData village, Inbox inbox) {
        this(server, companion, quests, village, inbox, () -> Players.owner(server));
    }

    /** @param owner o jogador com quem ele fala, que nos testes não é o dono do mundo */
    public Companions(MinecraftServer server, Companion companion, QuestLog quests, VillageData village, Inbox inbox,
                      Supplier<Optional<ServerPlayer>> owner) {
        this.owner = owner;
        this.server = server;
        this.companion = companion;
        this.inbox = inbox;
        this.talk = new Talk(new Random());
        this.quests = new Quests(server, this, quests);
        this.village = new Village(server, this, village, owner);
    }

    public Companion companion() {
        return companion;
    }

    public Inbox inbox() {
        return inbox;
    }

    public Quests quests() {
        return quests;
    }

    public Village village() {
        return village;
    }

    public Talk talk() {
        return talk;
    }

    /** O jogador está perto o bastante para conversar. */
    public boolean isNear() {
        return near && body().isPresent();
    }

    public ServerPlayer requireOwner() {
        return owner.get().orElseThrow(() -> Problem.unavailable("no_player"));
    }

    /** O aldeão, se estiver em uma área carregada. */
    public Optional<Villager> body() {
        UUID id = companion.body;
        if (id != null) {
            for (ServerLevel level : server.getAllLevels()) {
                if (level.getEntity(id) instanceof Villager villager && !villager.isRemoved()) {
                    return Optional.of(villager);
                }
            }
        }
        return Optional.empty();
    }

    public Mood mood() {
        ServerLevel level = body().map(villager -> (ServerLevel) villager.level()).orElseGet(server::overworld);
        long now = server.overworld().getGameTime();
        return Mood.of(now < companion.hurtUntil, now < companion.giftUntil,
                now < companion.disappointedUntil, level.isThundering(), level.isRaining(), level.isNight(), companion.traits);
    }

    public long today() {
        return server.overworld().getDayTime() / DAY_TICKS;
    }

    /** Uma vez por segundo. */
    public void tick() {
        Optional<ServerPlayer> player = owner.get();
        if (!companion.hasBody()) {
            player.ifPresent(this::introduce);
            return;
        }
        // Antes do encontro, para o pedido não atropelar a saudação.
        player.ifPresent(quests::tick);
        Optional<Villager> body = body();
        if (body.isEmpty()) {
            near = false;
            checkMissing();
        } else {
            missing = 0;
            follow(body.get());
            player.ifPresent(found -> meet(body.get(), found));
        }
        village.tick();
        answerIfDue();
    }

    /**
     * A fala local, quando a IA não está ou não respondeu. A página também chama, porque o jogo para de contar os ticks
     * quando pausa, e ele pausa justamente quando o jogador vai para o navegador.
     */
    public void answerIfDue() {
        if (!companion.hasBody()) {
            return;
        }
        boolean late = inbox.giveUp();
        if (late && owner.get().filter(quests::giveUp).isPresent()) {
            return;
        }
        if (late || owesReply) {
            owesReply = false;
            speak(talk.reply(companion, mood(), village.data().reputation().level()));
        }
    }

    /** Um aldeão por perto pede um nome, uma vez por sessão. */
    private void introduce(ServerPlayer player) {
        if (candidate != null) {
            return;
        }
        nearestVillager(player).ifPresent(villager -> {
            candidate = villager.getUUID();
            String known = companion.name;
            Component button = Component.translatable("villagelink.meet.name").withStyle(style -> style
                    .withColor(ChatFormatting.GREEN).withUnderlined(true)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/villagelink name " + known)));
            player.sendSystemMessage(Component.translatable("villagelink.talk.line", villager.getDisplayName(),
                    known.isEmpty() ? Component.translatable("villagelink.meet") : Component.translatable("villagelink.meet.again", known))
                    .append("\n").append(button));
            villager.playSound(SoundEvents.VILLAGER_AMBIENT);
        });
    }

    private static Optional<Villager> nearestVillager(ServerPlayer player) {
        return player.serverLevel().getEntitiesOfClass(Villager.class, player.getBoundingBox().inflate(MEETING_DISTANCE),
                        villager -> villager.isAlive() && !villager.isBaby()).stream()
                .min(Comparator.comparingDouble(player::distanceToSqr));
    }

    /** Dá nome ao aldeão que se apresentou, ou ao mais próximo. Se já há um companheiro, muda o nome dele. */
    public void name(ServerPlayer player, String name) {
        if (companion.hasBody()) {
            rename(name);
            return;
        }
        Villager villager = candidate != null && player.serverLevel().getEntity(candidate) instanceof Villager found
                && found.isAlive() && found.closerThan(player, HEARING_DISTANCE)
                ? found
                : nearestVillager(player).orElseThrow(() -> Problem.unavailable("no_villager"));
        adopt(villager, name);
    }

    public void rename(String name) {
        String clean = clean(name, MAX_NAME);
        Villager villager = body().orElseThrow(() -> Problem.unavailable("too_far", companion.name));
        companion.name = clean;
        villager.setCustomName(Component.literal(clean));
        companion.setDirty();
    }

    /** O aldeão passa a ser o companheiro. Se já houve um, herda as memórias dele. */
    public void adopt(Villager villager, String name) {
        String clean = clean(name, MAX_NAME);
        companion.name = clean;
        companion.body = villager.getUUID();
        villager.setCustomName(Component.literal(clean));
        villager.setPersistenceRequired();
        candidate = null;
        // Acabou de conhecer o jogador: a saudação é esta.
        greeted = true;
        near = true;
        seen();
        follow(villager);
        if (companion.memories.all().stream().noneMatch(memory -> memory.kind() == Kind.MET)) {
            companion.memories.add(Kind.MET, "", today());
        }
        quests.startDay();
        speak(talk.about("met"));
    }

    /** Sem isto, um teleporte para uma área descarregada pareceria um sumiço. */
    public void locate(Entity villager) {
        companion.dimension = villager.level().dimension();
        companion.position = villager.blockPosition();
        companion.setDirty();
    }

    private void follow(Villager villager) {
        locate(villager);
        companion.profession = BuiltInRegistries.VILLAGER_PROFESSION.getKey(villager.getVillagerData().getProfession()).toString();
        // Uma etiqueta usada nele também muda o nome.
        if (villager.getCustomName() != null && !villager.getCustomName().getString().isBlank()) {
            companion.name = StringUtil.truncateStringIfNecessary(villager.getCustomName().getString(), MAX_NAME, false);
        }
        companion.setDirty();
    }

    private void meet(Villager villager, ServerPlayer player) {
        boolean close = hears(villager, player);
        if (close) {
            long days = daysAway();
            boolean arrived = !near && (!greeted || days > 0);
            seen();
            if (arrived) {
                greeted = true;
                if (!inbox.offer("(The player arrived. Days away: " + days + ")")) {
                    speak(days > 0 ? talk.welcomeBack(days) : talk.hello(mood().key()));
                }
            }
        }
        near = close;
    }

    private void seen() {
        companion.seenMillis = System.currentTimeMillis();
        companion.seenDay = today();
        companion.setDirty();
    }

    /** Pelo relógio real, que anda com o mundo fechado, ou pelos dias do jogo: vale o maior. */
    public long daysAway() {
        return Math.max(0, Math.max((System.currentTimeMillis() - companion.seenMillis) / DAY_MILLIS, today() - companion.seenDay));
    }

    private static boolean hears(Entity villager, Entity player) {
        return villager.level() == player.level() && villager.closerThan(player, HEARING_DISTANCE);
    }

    /** Sumiu sem aviso, por exemplo com o chunk apagado: a área está carregada e ele não está nela. */
    private void checkMissing() {
        ServerLevel level = server.getLevel(companion.dimension);
        boolean loaded = level != null && ChunkPos.rangeClosed(new ChunkPos(companion.position), 1)
                .allMatch(chunk -> level.areEntitiesLoaded(chunk.toLong()));
        missing = loaded ? missing + 1 : 0;
        if (missing >= MISSING_CHECKS) {
            lost();
        }
    }

    /** O que o jogador escreveu no chat do jogo. */
    public void chat(ServerPlayer player, String text) {
        if (!companion.hasBody()) {
            return;
        }
        if (body().filter(villager -> hears(villager, player)).isPresent()) {
            hear(text);
        } else if (text.toLowerCase(Locale.ROOT).contains(companion.name.toLowerCase(Locale.ROOT))) {
            player.displayClientMessage(Component.translatable("villagelink.problem.too_far", companion.name), true);
        }
    }

    /** O jogador fala com ele. A resposta vem da IA ou, sem ela, no próximo segundo. */
    public void hear(String text) {
        requireBody();
        String clean = clean(text, MAX_MESSAGE);
        companion.addLine(true, clean);
        companion.friendship.talk(today());
        if (!inbox.offer(clean)) {
            owesReply = true;
        }
    }

    /** Fala da IA, sempre como texto puro. */
    public void say(String text) {
        requireBody();
        speak(Component.literal(clean(text, MAX_SPEECH)));
        inbox.answered();
        quests.answered();
        owesReply = false;
    }

    public void speak(Component text) {
        companion.addLine(false, text.getString());
        Optional<ServerPlayer> listener = owner.get();
        listener.ifPresent(player -> player.sendSystemMessage(Component.translatable("villagelink.talk.line",
                Component.literal(companion.name).withStyle(ChatFormatting.GREEN), text)));
        body().filter(villager -> !villager.isSleeping()).ifPresent(villager -> {
            villager.playSound(SoundEvents.VILLAGER_AMBIENT);
            listener.ifPresent(player -> villager.getLookControl().setLookAt(player));
        });
    }

    public void remember(String note) {
        requireBody();
        companion.memories.add(Kind.NOTE, clean(note, MAX_NOTE), today());
        companion.setDirty();
    }

    public void remember(Kind kind, String value) {
        companion.memories.add(kind, value, today());
        companion.setDirty();
    }

    /** Fica com um item da pilha, que perde uma unidade. Falso quando já ganhou o bastante hoje. */
    public boolean receive(ItemStack stack) {
        if (!companion.friendship.acceptsGift(today())) {
            speak(talk.about("enough"));
            return false;
        }
        String item = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        stack.shrink(1);
        companion.friendship.gift(today());
        companion.giftUntil = server.overworld().getGameTime() + MOOD_TICKS;
        companion.hurtUntil = 0;
        companion.memories.add(Kind.GIFT, item, today());
        companion.setDirty();
        react("The player gave you a gift: " + item, "gift");
        return true;
    }

    /** O jogador o feriu. Golpes seguidos contam como um só. */
    public void hurt() {
        long now = server.overworld().getGameTime();
        boolean first = companion.hurtUntil - now < MOOD_TICKS - 5 * 20;
        companion.hurtUntil = now + MOOD_TICKS;
        companion.giftUntil = 0;
        if (first) {
            companion.friendship.hurt();
            companion.memories.add(Kind.HURT, "", today());
            react("The player hurt you", "hurt");
        }
        companion.setDirty();
    }

    /** No lugar de morrer, desmaia e acorda em casa, se tiver uma neste mundo. */
    public void faint(Villager villager) {
        villager.setHealth(villager.getMaxHealth() / 2);
        villager.clearFire();
        villager.stopRiding();
        villager.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, FAINT_TICKS, 4));
        villager.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, FAINT_TICKS));
        villager.getBrain().getMemory(MemoryModuleType.HOME)
                .filter(home -> home.dimension() == villager.level().dimension())
                .map(GlobalPos::pos)
                .ifPresent(bed -> villager.teleportTo(bed.getX() + 0.5, bed.getY() + 0.6, bed.getZ() + 0.5));
        locate(villager);
        companion.memories.add(Kind.FAINTED, "", today());
        companion.setDirty();
        speak(talk.about("fainted"));
    }

    /** Morreu de verdade ou foi removido. As memórias ficam para o próximo. */
    public void lost() {
        companion.body = null;
        companion.setDirty();
        missing = 0;
        near = false;
        owesReply = false;
        candidate = null;
        owner.get().ifPresent(player -> player.sendSystemMessage(
                Component.translatable("villagelink.lost", companion.name).withStyle(ChatFormatting.GOLD)));
    }

    public void playerDied() {
        if (companion.hasBody()) {
            companion.memories.add(Kind.PLAYER_DIED, "", today());
            companion.setDirty();
        }
    }

    /** Só a primeira visita a cada dimensão é lembrada. */
    public void playerEntered(String dimension) {
        if (companion.hasBody() && !companion.memories.knows(Kind.DIMENSION, dimension)) {
            companion.memories.add(Kind.DIMENSION, dimension, today());
            companion.setDirty();
        }
    }

    /** Uma missão concluída. */
    public void thank(int effort, String quest) {
        companion.friendship.quest(effort);
        village.helped(effort);
        companion.giftUntil = server.overworld().getGameTime() + MOOD_TICKS;
        companion.disappointedUntil = 0;
        companion.memories.add(Kind.QUEST, quest, today());
        companion.setDirty();
        react("The player finished the quest: " + quest, "quest.done");
    }

    /** Recusar uma missão não custa amizade, só o deixa abatido por um tempo. */
    public void disappoint() {
        companion.disappointedUntil = server.overworld().getGameTime() + MOOD_TICKS;
        companion.setDirty();
    }

    /** Conta à IA o que aconteceu ou, sem ela, comenta com uma fala local. */
    public void react(String event, String subject, Object... details) {
        if (!inbox.offer("(" + event + ")")) {
            speak(talk.about(subject, details));
        }
    }

    public void requireBody() {
        if (!companion.hasBody()) {
            throw Problem.unavailable("no_companion");
        }
    }

    /** Uma linha só, sem códigos de formatação nem caracteres de controle. */
    public static String clean(String text, int limit) {
        String clean = ChatFormatting.stripFormatting(text).replaceAll("[\\p{Cntrl}§\\s]+", " ").strip();
        if (clean.isEmpty()) {
            throw Problem.invalid("empty");
        }
        if (clean.length() > limit) {
            throw Problem.invalid("too_long", limit);
        }
        return clean;
    }
}
