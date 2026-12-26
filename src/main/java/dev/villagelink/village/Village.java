package dev.villagelink.village;

import dev.villagelink.companion.Companion;
import dev.villagelink.companion.Companions;
import dev.villagelink.companion.Memories;
import dev.villagelink.village.VillageData.Kind;
import dev.villagelink.village.VillageData.Resident;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/** A vila em volta do companheiro. Só pode ser usada na thread do servidor. */
public final class Village {
    public static final int RADIUS = 48;
    public static final int MAX_POPULATION = 20;

    private static final int CENSUS_SECONDS = 10;
    private static final int LOADED_CHUNKS = 2;
    private static final int TRADING_DISTANCE = 16;
    private static final int MIN_PRICE = -25;
    private static final int MAX_PRICE = 40;
    private static final int SAME_BEATING_TICKS = 5 * 20;
    /** Servem aos dois idiomas. */
    private static final List<String> NAMES = List.of("Alba", "Anita", "Beto", "Bento", "Bruno", "Cora", "Dalva", "Davi", "Dora", "Elias",
            "Elisa", "Enzo", "Flora", "Gil", "Greta", "Hugo", "Igor", "Ivo", "Jonas", "Lara", "Leo", "Lia", "Lino", "Lola", "Luna", "Malu",
            "Marta", "Milo", "Nara", "Nina", "Noel", "Olga", "Otto", "Pilar", "Raul", "Rita", "Rosa", "Simone", "Tomas", "Vera");

    /** @param day quando chegou, ou -1 se já morava aqui */
    public record Person(String name, String profession, boolean companion, boolean baby, long day) {}

    /** O que falta para chegar alguém. */
    public enum Next {
        CLOSED, REPUTATION,
        /** A vila ainda não foi vista desde que o mundo abriu. */
        UNSEEN,
        FULL, BED, DAYS, SOON;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final MinecraftServer server;
    private final Companions companions;
    private final VillageData data;
    private final Supplier<Optional<ServerPlayer>> owner;
    private final Random random = new Random();

    /** Nulo até a vila ser vista carregada. Longe dela, vale o último. */
    private List<Person> people;
    private int freeBeds;
    private int seconds;
    private Long lastHurt;
    /** Sumiram neste segundo. Quem só mudou de corpo sai daqui antes do próximo. */
    private final Set<Resident> gone = new HashSet<>();

    public Village(MinecraftServer server, Companions companions, VillageData data, Supplier<Optional<ServerPlayer>> owner) {
        this.server = server;
        this.companions = companions;
        this.data = data;
        this.owner = owner;
    }

    public VillageData data() {
        return data;
    }

    /** Vazio se a vila ainda não foi vista desde que o mundo abriu. */
    public Optional<List<Person>> people() {
        return Optional.ofNullable(people);
    }

    /** Com espaço ao lado, sem contar a do jogador. */
    public int freeBeds() {
        return freeBeds;
    }

    /** Uma vez por segundo, enquanto houver um companheiro. */
    public void tick() {
        mourn();
        startDay();
        companions.body().ifPresent(this::settle);
        if (seconds++ % CENSUS_SECONDS == 0) {
            update();
        }
    }

    /** Conta de novo quem mora aqui e recebe quem estiver para chegar. */
    public void update() {
        loadedLevel().ifPresent(level -> {
            count(level);
            if (next() == Next.SOON && level.isDay()) {
                arrive(level);
            }
        });
    }

    private void startDay() {
        long today = companions.today();
        // O relógio do jogo pode voltar com /time.
        if (data.arrivalDay > today) {
            data.arrivalDay = today;
            data.setDirty();
        }
        if (data.marketDay != today) {
            if (data.marketDay >= 0 && today > data.marketDay) {
                data.market.relax(today - data.marketDay);
            }
            data.marketDay = today;
            data.setDirty();
        }
    }

    /** O centro é a cama dele. Sem uma, só muda se ele for morar longe. */
    private void settle(Villager body) {
        GlobalPos here = GlobalPos.of(body.level().dimension(), body.blockPosition());
        GlobalPos center = body.getBrain().getMemory(MemoryModuleType.HOME)
                .orElseGet(() -> data.center == null || !isInside(body) ? here : data.center);
        if (!center.equals(data.center)) {
            data.center = center;
            data.setDirty();
        }
    }

    public boolean isInside(Entity entity) {
        return companions.companion().hasBody() && data.center != null && entity.level().dimension() == data.center.dimension()
                && entity.blockPosition().closerThan(data.center.pos(), RADIUS);
    }

    private Optional<ServerLevel> loadedLevel() {
        if (data.center == null) {
            return Optional.empty();
        }
        ServerLevel level = server.getLevel(data.center.dimension());
        return Optional.ofNullable(level).filter(found -> ChunkPos.rangeClosed(new ChunkPos(data.center.pos()), LOADED_CHUNKS)
                .allMatch(chunk -> found.areEntitiesLoaded(chunk.toLong())));
    }

    private void count(ServerLevel level) {
        Companion companion = companions.companion();
        List<Person> found = new ArrayList<>();
        for (Villager villager : level.getEntitiesOfClass(Villager.class, new AABB(data.center.pos()).inflate(RADIUS),
                villager -> villager.isAlive() && isInside(villager))) {
            boolean isCompanion = companion.isBody(villager.getUUID());
            String name = villager.getCustomName() == null ? "" : villager.getCustomName().getString();
            Optional<Resident> resident = data.resident(villager.getUUID());
            // Uma etiqueta também muda o nome de um morador.
            resident.filter(known -> !name.isEmpty() && !known.name().equals(name))
                    .ifPresent(known -> data.replace(known, new Resident(known.id(), name, known.day())));
            found.add(new Person(name, BuiltInRegistries.VILLAGER_PROFESSION.getKey(villager.getVillagerData().getProfession()).toString(),
                    isCompanion, villager.isBaby(), resident.map(Resident::day).orElse(-1L)));
        }
        // O companheiro primeiro, depois quem tem nome.
        found.sort(Comparator.comparing((Person person) -> !person.companion())
                .thenComparing(person -> person.name().isEmpty()).thenComparing(Person::name));
        people = List.copyOf(found);
        freeBeds = freeBeds(level).size();
    }

    /** Cada cama livre e onde um morador ficaria de pé ao lado dela, das mais próximas às mais distantes. */
    private Map<BlockPos, Vec3> freeBeds(ServerLevel level) {
        BlockPos center = data.center.pos();
        BlockPos own = owner.get().filter(player -> player.getRespawnDimension() == level.dimension())
                .map(ServerPlayer::getRespawnPosition).orElse(null);
        Map<BlockPos, Vec3> beds = new LinkedHashMap<>();
        level.getPoiManager().findAll(type -> type.is(PoiTypes.HOME), pos -> !pos.equals(own), center, RADIUS, PoiManager.Occupancy.HAS_SPACE)
                .sorted(Comparator.comparingDouble(center::distSqr))
                .forEach(pos -> standingSpot(level, pos).ifPresent(spot -> beds.put(pos, spot)));
        return beds;
    }

    private static Optional<Vec3> standingSpot(ServerLevel level, BlockPos bed) {
        // Ler um bloco distante obrigaria o jogo a carregá-lo.
        if (!level.isLoaded(bed)) {
            return Optional.empty();
        }
        BlockState state = level.getBlockState(bed);
        return state.getBlock() instanceof BedBlock && level.dimensionType().bedWorks()
                ? BedBlock.findStandUpPosition(EntityType.VILLAGER, level, bed, state.getValue(BedBlock.FACING), 0)
                : Optional.empty();
    }

    public Next next() {
        Reputation.Level level = data.reputation.level();
        if (!data.open) {
            return Next.CLOSED;
        }
        if (level.arrivalDays() == 0) {
            return Next.REPUTATION;
        }
        if (people == null) {
            return Next.UNSEEN;
        }
        if (people.size() >= MAX_POPULATION) {
            return Next.FULL;
        }
        if (freeBeds < (companionHasBed() ? 1 : 2)) {
            return Next.BED;
        }
        return daysLeft() > 0 ? Next.DAYS : Next.SOON;
    }

    private boolean companionHasBed() {
        // Longe, supõe que sim.
        return companions.body().map(body -> body.getBrain().hasMemoryValue(MemoryModuleType.HOME)).orElse(true);
    }

    private long daysLeft() {
        return data.arrivalDay < 0 ? 0 : data.arrivalDay + data.reputation.level().arrivalDays() - companions.today();
    }

    /** O que falta para chegar alguém, no idioma do jogo. */
    public Component describeNext() {
        Next next = next();
        String key = "villagelink.village.next." + next.key();
        return switch (next) {
            case REPUTATION -> Component.translatable(key, Reputation.Level.KNOWN.from());
            case FULL -> Component.translatable(key, MAX_POPULATION);
            case DAYS -> Component.translatable(key, daysLeft());
            case BED -> Component.translatable(companionHasBed() ? key : key + ".companion", companions.companion().name());
            case CLOSED, UNSEEN, SOON -> Component.translatable(key);
        };
    }

    private void arrive(ServerLevel level) {
        for (Map.Entry<BlockPos, Vec3> bed : freeBeds(level).entrySet()) {
            Villager villager = EntityType.VILLAGER.create(level);
            if (villager == null) {
                return;
            }
            villager.moveTo(bed.getValue().x, bed.getValue().y, bed.getValue().z, random.nextFloat() * 360, 0);
            villager.setVillagerData(villager.getVillagerData().setType(VillagerType.byBiome(level.getBiome(bed.getKey()))));
            EventHooks.finalizeMobSpawn(villager, level, level.getCurrentDifficultyAt(bed.getKey()), MobSpawnType.EVENT, null);
            String name = newName();
            villager.setCustomName(Component.literal(name));
            // Vale também para o zumbi que ele possa virar, que sem isto sumiria antes de uma cura.
            villager.setPersistenceRequired();
            if (!level.addFreshEntity(villager)) {
                return;
            }
            // Só depois de ele estar no mundo, para a cama não ficar presa a ninguém.
            level.getPoiManager().take(type -> type.is(PoiTypes.HOME), (type, pos) -> pos.equals(bed.getKey()), bed.getKey(), 1)
                    .ifPresent(pos -> villager.getBrain().setMemory(MemoryModuleType.HOME, GlobalPos.of(level.dimension(), pos)));
            long today = companions.today();
            data.arrivalDay = today;
            data.replace(null, new Resident(villager.getUUID(), name, today));
            data.record(Kind.ARRIVED, name, today);
            count(level);
            announce(Component.translatable("villagelink.village.arrived", name).withStyle(ChatFormatting.GREEN));
            companions.remember(Memories.Kind.NEIGHBOR, name);
            companions.react(name + " moved to the village", "village.arrived", name);
            return;
        }
    }

    private String newName() {
        Set<String> taken = data.residents().stream().map(Resident::name).collect(Collectors.toSet());
        taken.add(companions.companion().name());
        List<String> free = NAMES.stream().filter(name -> !taken.contains(name)).toList();
        List<String> names = free.isEmpty() ? NAMES : free;
        return names.get(random.nextInt(names.size()));
    }

    /** Um morador saiu do mundo de vez, ou está trocando de corpo. */
    public void left(UUID id) {
        data.resident(id).ifPresent(gone::add);
    }

    /** Virou zumbi ou foi curado. Uma bruxa não tem cura: o morador se foi. */
    public void converted(LivingEntity before, LivingEntity after) {
        if (!(after instanceof Villager || after instanceof ZombieVillager)) {
            return;
        }
        data.resident(before.getUUID()).ifPresent(resident -> {
            gone.remove(resident);
            data.replace(resident, new Resident(after.getUUID(), resident.name(), resident.day()));
            tell(after instanceof Villager ? Kind.CURED : Kind.TURNED, resident.name());
        });
    }

    private void mourn() {
        for (Resident resident : List.copyOf(gone)) {
            data.replace(resident, null);
            companions.remember(Memories.Kind.MOURNED, resident.name());
            tell(Kind.DIED, resident.name());
        }
        gone.clear();
    }

    private void tell(Kind kind, String name) {
        data.record(kind, name, companions.today());
        announce(Component.translatable("villagelink.village." + kind.key(), name)
                .withStyle(kind == Kind.CURED ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        companions.react(name + switch (kind) {
            case CURED -> " was cured and is back in the village";
            case TURNED -> " was turned into a zombie";
            default -> " died";
        }, "village." + kind.key(), name);
    }

    private void announce(Component text) {
        owner.get().ifPresent(player -> player.sendSystemMessage(text));
    }

    public void setOpen(boolean open) {
        companions.requireBody();
        data.open = open;
        data.setDirty();
    }

    /** Uma missão concluída. */
    public void helped(int effort) {
        change(() -> data.reputation.add(effort));
    }

    /** O jogador derrotou um monstro. */
    public void defended(Entity monster) {
        // Acabar com um morador que virou zumbi não é defender a vila.
        if (isInside(monster) && data.resident(monster.getUUID()).isEmpty()) {
            change(() -> data.reputation.defend(companions.today()));
        }
    }

    /** O jogador feriu um aldeão. Golpes seguidos contam como um só. */
    public void hurt(Entity villager) {
        if (!isInside(villager)) {
            return;
        }
        long now = server.overworld().getGameTime();
        boolean first = lastHurt == null || now - lastHurt > SAME_BEATING_TICKS;
        lastHurt = now;
        if (first) {
            change(() -> data.reputation.add(Reputation.HURT));
        }
    }

    public void killed(Entity villager) {
        if (isInside(villager)) {
            change(() -> data.reputation.add(Reputation.KILLED));
        }
    }

    private void change(Runnable action) {
        int points = data.reputation.points();
        Reputation.Level level = data.reputation.level();
        action.run();
        data.setDirty();
        Reputation.Level now = data.reputation.level();
        if (now != level) {
            data.record(Kind.REPUTATION, now.key(), companions.today());
            announce(Component.translatable("villagelink.village.level." + now.key())
                    .withStyle(now.compareTo(level) > 0 ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        } else if (data.reputation.points() < points) {
            owner.get().ifPresent(player -> player.displayClientMessage(
                    Component.translatable("villagelink.village.lost_points", points - data.reputation.points()), true));
        }
    }

    /**
     * Muda os preços de quem o jogador acabou de abrir, antes de o jogo os enviar à tela. Usa o desconto temporário da fama,
     * que o jogo desfaz ao fechar.
     */
    public void price(ServerPlayer player) {
        player.serverLevel().getEntitiesOfClass(Villager.class, player.getBoundingBox().inflate(TRADING_DISTANCE),
                villager -> villager.getTradingPlayer() == player && isInside(villager)).forEach(villager ->
                villager.getOffers().forEach(offer -> offer.addToSpecialPriceDiff(difference(offer))));
    }

    private int difference(MerchantOffer offer) {
        int percent = data.reputation.level().price() + data.market.percent(id(offer.getResult()), id(offer.getBaseCostA()));
        return Math.round(offer.getBaseCostA().getCount() * Math.clamp(percent, MIN_PRICE, MAX_PRICE) / 100F);
    }

    public void traded(Entity villager, MerchantOffer offer) {
        if (villager instanceof Villager && isInside(villager)) {
            data.market.trade(id(offer.getResult()), id(offer.getBaseCostA()));
            change(() -> data.reputation.trade(companions.today()));
        }
    }

    private static String id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    /** O nome de um item do mercado, ou o ID se o mod dele saiu. */
    public static Component goodsName(String id) {
        ResourceLocation item = ResourceLocation.tryParse(id);
        return item != null && BuiltInRegistries.ITEM.containsKey(item) ? BuiltInRegistries.ITEM.get(item).getDescription() : Component.literal(id);
    }

    /** A mesma chave que o jogo usa no título da tela de comércio. */
    public static Component professionName(String id) {
        ResourceLocation location = ResourceLocation.parse(id);
        String name = location.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)
                ? location.getPath() : location.getNamespace() + "." + location.getPath();
        return Component.translatableWithFallback(EntityType.VILLAGER.getDescriptionId() + "." + name, location.getPath());
    }

    /** O que o jogador vê em {@code /villagelink village}. */
    public Component overview() {
        companions.requireBody();
        loadedLevel().ifPresent(this::count);
        MutableComponent text = Component.translatable("villagelink.village.reputation", levelName(), data.reputation.points())
                .withStyle(ChatFormatting.GOLD).append("\n");
        text.append((people == null ? Component.translatable("villagelink.village.far")
                : Component.translatable("villagelink.village.people", people.size(), freeBeds)).withStyle(ChatFormatting.WHITE)).append("\n");
        text.append(describeNext().copy().withStyle(ChatFormatting.WHITE)).append("\n");
        goods("scarce", true).ifPresent(line -> text.append(line).append("\n"));
        goods("plenty", false).ifPresent(line -> text.append(line).append("\n"));
        String action = data.open ? "close" : "open";
        return text.append(Component.translatable("villagelink.village." + action).withStyle(style -> style.withColor(ChatFormatting.AQUA)
                .withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/villagelink village " + action))));
    }

    public Component levelName() {
        return Component.translatable("villagelink.reputation." + data.reputation.level().key());
    }

    private Optional<Component> goods(String kind, boolean scarce) {
        List<Component> items = data.market.percents().entrySet().stream().filter(entry -> entry.getValue() > 0 == scarce).limit(5)
                .<Component>map(entry -> goodsName(entry.getKey()).copy().append(String.format(" (%+d%%)", entry.getValue()))).toList();
        if (items.isEmpty()) {
            return Optional.empty();
        }
        MutableComponent list = Component.empty();
        for (Component item : items) {
            list.append(list.getSiblings().isEmpty() ? "" : ", ").append(item);
        }
        return Optional.of(Component.translatable("villagelink.village." + kind, list).withStyle(ChatFormatting.GRAY));
    }
}
