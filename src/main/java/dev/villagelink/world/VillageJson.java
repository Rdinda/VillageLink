package dev.villagelink.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import dev.villagelink.village.Village;
import dev.villagelink.village.Village.Person;
import dev.villagelink.village.VillageData;
import java.util.List;

final class VillageJson {
    private VillageJson() {}

    static JsonObject forAi(Village village) {
        VillageData data = village.data();
        JsonObject json = new JsonObject();
        JsonObject reputation = new JsonObject();
        reputation.addProperty("points", data.reputation().points());
        reputation.addProperty("level", data.reputation().level().key());
        json.add("reputation", reputation);
        data.center().ifPresent(center -> {
            JsonObject place = new JsonObject();
            place.addProperty("dimension", center.dimension().location().toString());
            place.addProperty("x", center.pos().getX());
            place.addProperty("y", center.pos().getY());
            place.addProperty("z", center.pos().getZ());
            place.addProperty("radius", Village.RADIUS);
            json.add("center", place);
        });
        if (village.people().isPresent()) {
            List<Person> people = village.people().get();
            json.addProperty("population", people.size());
            json.addProperty("free_beds", village.freeBeds());
            JsonArray list = new JsonArray();
            for (Person person : people) {
                JsonObject entry = new JsonObject();
                if (!person.name().isEmpty()) {
                    entry.addProperty("name", person.name());
                }
                entry.addProperty("profession", person.profession());
                if (person.companion()) {
                    entry.addProperty("companion", true);
                }
                if (person.baby()) {
                    entry.addProperty("child", true);
                }
                if (person.day() >= 0) {
                    entry.addProperty("arrived_on_day", person.day());
                }
                list.add(entry);
            }
            json.add("residents", list);
        } else {
            json.add("population", JsonNull.INSTANCE);
        }
        JsonObject next = new JsonObject();
        next.addProperty("status", village.next().key());
        next.addProperty("explanation", village.describeNext().getString());
        json.add("next_resident", next);

        JsonObject prices = new JsonObject();
        prices.addProperty("reputation_percent", data.reputation().level().price());
        JsonObject goods = new JsonObject();
        data.market().percents().forEach(goods::addProperty);
        prices.add("scarce_or_plentiful_percent", goods);
        json.add("prices", prices);

        JsonArray events = new JsonArray();
        data.events().forEach(event -> {
            JsonObject entry = new JsonObject();
            entry.addProperty("day", event.day());
            entry.addProperty("kind", event.kind().key());
            entry.addProperty("value", event.value());
            events.add(entry);
        });
        json.add("events", events);
        return json;
    }

    /** Os textos vão prontos, no idioma do jogo. */
    static JsonObject forPage(Village village) {
        VillageData data = village.data();
        JsonObject json = new JsonObject();
        json.addProperty("reputation", data.reputation().points());
        json.addProperty("level", village.levelName().getString());
        json.addProperty("price", data.reputation().level().price());
        json.addProperty("open", data.isOpen());
        json.addProperty("next", village.describeNext().getString());
        json.addProperty("beds", village.freeBeds());
        if (village.people().isPresent()) {
            JsonArray people = new JsonArray();
            for (Person person : village.people().get()) {
                JsonObject entry = new JsonObject();
                entry.addProperty("name", person.name());
                entry.addProperty("profession", Village.professionName(person.profession()).getString());
                entry.addProperty("day", person.day());
                people.add(entry);
            }
            json.add("people", people);
        } else {
            json.add("people", JsonNull.INSTANCE);
        }
        JsonArray goods = new JsonArray();
        data.market().percents().forEach((item, percent) -> {
            JsonObject entry = new JsonObject();
            entry.addProperty("name", Village.goodsName(item).getString());
            entry.addProperty("percent", percent);
            goods.add(entry);
        });
        json.add("goods", goods);
        return json;
    }
}
