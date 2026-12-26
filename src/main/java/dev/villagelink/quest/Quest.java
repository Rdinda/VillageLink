package dev.villagelink.quest;

import java.util.Locale;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;

/**
 * Uma missão do companheiro.
 *
 * @param target o ID do item ou do lugar, ou o número da prévia no BuildLink
 * @param title o nome dado pela IA. Vazio nas missões do próprio mod, que mostram o objetivo no idioma do jogo
 * @param story o pedido, nas palavras da IA. Vazio nas missões do próprio mod
 * @param baseline quantos o jogador já tinha fabricado ao aceitar
 */
public record Quest(int id, Type type, String target, int count, String title, String story, int baseline, int progress) {
    public static final int MAX_COUNT = 256;

    public enum Type {
        COLLECT, CRAFT, VISIT_DIMENSION, VISIT_BIOME, VISIT_STRUCTURE, BUILD;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public boolean countsItems() {
            return this == COLLECT || this == CRAFT;
        }

        public static Optional<Type> of(String key) {
            for (Type type : values()) {
                if (type.key().equals(key)) {
                    return Optional.of(type);
                }
            }
            return Optional.empty();
        }
    }

    Quest accepted(int newBaseline) {
        return new Quest(id, type, target, count, title, story, newBaseline, 0);
    }

    Quest advanced(int newProgress) {
        return new Quest(id, type, target, count, title, story, baseline, Math.clamp(newProgress, 0, count));
    }

    boolean sameGoal(Type otherType, String otherTarget) {
        return type == otherType && target.equals(otherTarget);
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("id", id);
        tag.putString("type", type.name());
        tag.putString("target", target);
        tag.putInt("count", count);
        tag.putString("title", title);
        tag.putString("story", story);
        tag.putInt("baseline", baseline);
        tag.putInt("progress", progress);
        return tag;
    }

    static Quest load(CompoundTag tag) {
        return new Quest(tag.getInt("id"), Type.valueOf(tag.getString("type")), tag.getString("target"),
                Math.clamp(tag.getInt("count"), 1, MAX_COUNT), tag.getString("title"), tag.getString("story"),
                tag.getInt("baseline"), tag.getInt("progress"));
    }
}
