package nl.hospimc.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nl.hospimc.HospiMC;
import nl.hospimc.world.Rooms.Room;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * What can be wrong with the patients of the {@link Spreekuur}. One file per complaint in data/hospimc/spreekuur/: the questions a
 * doctor can ask, and the causes, each with its own answers, test results and treatment. Players can add their own, see {@link #fromFriends}. Read when the server starts and on /reload.
 */
public final class PatientCases {
    /** Rooms that can examine a patient, and what the result is called in a case file. */
    public static final Map<Room, String> TESTS = new EnumMap<>(Map.of(Room.LAB, "lab", Room.RADIOLOGY, "radiology", Room.PAAZ, "paaz"));
    public static final int QUESTIONS = 3;
    private static final int MIN_CAUSES = 2, MAX_CAUSES = 4, MAX_TEXT = 120;
    private static final String FOLDER = "spreekuur", ADVICE = "advice", OPERATION = "operation";

    /** How much work a cause is, and what it pays. */
    public enum Kind {
        SIMPLE("Simple", 10, 8), TEST("Needs a test", 20, 15), RARE("Rare", 40, 25);

        public final String displayName;
        public final int euros, xp;

        Kind(String displayName, int euros, int xp) {
            this.displayName = displayName;
            this.euros = euros;
            this.xp = xp;
        }
    }

    /** item: what you hand over, null for advice or an operation. needs: the rooms without which nobody could know. */
    public record Cause(String diagnosis, Item item, boolean operation, List<Room> needs, List<String> answers, String listen, Map<Room, String> results) {
        public Kind kind() { return needs.isEmpty() ? Kind.SIMPLE : needs.size() == 1 ? Kind.TEST : Kind.RARE; }

        public String treatment() {
            return operation ? "Operation" : item == null ? "\"Come back if it's not better in a week\"" : new ItemStack(item).getHoverName().getString();
        }

        public String result(Room room) { return results.getOrDefault(room, "Nothing special. The bill is, though."); }
    }

    public record Case(String id, String complaint, List<String> questions, List<Cause> causes) {}

    private static List<Case> cases = List.of();

    private PatientCases() {}

    public static List<Case> all() { return cases; }

    public static void load(MinecraftServer server) {
        List<Case> out = new ArrayList<>();
        server.getResourceManager().listResources(FOLDER, id -> id.getPath().endsWith(".json")).forEach((id, resource) -> {
            try (Reader in = resource.openAsReader()) {
                out.add(read(id.toString(), JsonParser.parseReader(in).getAsJsonObject()));
            } catch (Exception e) {
                HospiMC.LOGGER.warn("Spreekuur: skipped patient {}: {}", id, e.getMessage());
            }
        });
        fromFriends(out);
        out.sort(Comparator.comparing(Case::id));   // the patients of a day are picked by number
        cases = List.copyOf(out);
    }

    /** Every .json file in config/hospimc_patients/, for who wants their own friends in the waiting room. Names that start with _ don't count. */
    private static void fromFriends(List<Case> out) {
        Path folder = FabricLoader.getInstance().getConfigDir().resolve("hospimc_patients");
        try {
            if (!Files.exists(folder)) {
                Files.createDirectories(folder);
                try (InputStream example = PatientCases.class.getResourceAsStream("/hospimc_patients_example.json")) {
                    Files.copy(Objects.requireNonNull(example), folder.resolve("_example.json"));
                }
            }
            try (Stream<Path> files = Files.list(folder)) {
                for (Path file : files.sorted().toList()) {
                    String name = file.getFileName().toString();
                    if (!name.endsWith(".json") || name.startsWith("_")) continue;
                    try (Reader in = Files.newBufferedReader(file)) {
                        out.add(read("friends:" + name, JsonParser.parseReader(in).getAsJsonObject()));
                    } catch (Exception e) {
                        HospiMC.LOGGER.warn("Spreekuur: skipped {}: {}", file, e.getMessage());
                    }
                }
            }
        } catch (IOException e) {
            HospiMC.LOGGER.warn("Spreekuur: can't read {}: {}", folder, e.toString());
        }
    }

    /** Throws an exception with a readable message if anything is missing. */
    static Case read(String id, JsonObject o) {
        List<String> questions = texts(o, "questions", QUESTIONS);
        List<Cause> causes = new ArrayList<>();
        for (JsonElement e : array(o, "causes")) causes.add(cause(e.getAsJsonObject()));
        if (causes.size() < MIN_CAUSES || causes.size() > MAX_CAUSES) throw new IllegalArgumentException("needs " + MIN_CAUSES + " to " + MAX_CAUSES + " causes, has " + causes.size());
        if (causes.stream().map(Cause::diagnosis).distinct().count() < causes.size()) throw new IllegalArgumentException("two causes have the same diagnosis");
        return new Case(id, text(o, "complaint"), questions, List.copyOf(causes));
    }

    private static Cause cause(JsonObject o) {
        String name = text(o, "diagnosis"), treatment = text(o, "treatment");
        try {
            Item item = null;
            if (!treatment.equals(ADVICE) && !treatment.equals(OPERATION)) {
                Identifier id = Identifier.tryParse(treatment);
                if (id == null || !BuiltInRegistries.ITEM.containsKey(id) || BuiltInRegistries.ITEM.getValue(id) == Items.AIR) throw new IllegalArgumentException("unknown treatment \"" + treatment + "\"");
                item = BuiltInRegistries.ITEM.getValue(id);
            }
            List<Room> needs = new ArrayList<>();
            if (o.has("needs")) for (JsonElement e : array(o, "needs")) needs.add(room(e.getAsString()));
            if (needs.size() > 2) throw new IllegalArgumentException("needs at most 2 tests");
            Map<Room, String> results = new EnumMap<>(Room.class);
            TESTS.forEach((room, key) -> { if (o.has(key)) results.put(room, text(o, key)); });
            for (Room r : needs) if (!results.containsKey(r)) throw new IllegalArgumentException("needs a result for \"" + TESTS.get(r) + "\"");
            return new Cause(name, item, treatment.equals(OPERATION), List.copyOf(needs), texts(o, "answers", QUESTIONS), text(o, "listen"), Map.copyOf(results));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(name + ": " + e.getMessage());
        }
    }

    private static Room room(String key) {
        for (var e : TESTS.entrySet()) if (e.getValue().equals(key)) return e.getKey();
        throw new IllegalArgumentException("unknown test \"" + key + "\", use lab, radiology or paaz");
    }

    private static JsonArray array(JsonObject o, String key) {
        if (!o.has(key) || !o.get(key).isJsonArray()) throw new IllegalArgumentException("\"" + key + "\" must be a list");
        return o.getAsJsonArray(key);
    }

    private static List<String> texts(JsonObject o, String key, int count) {
        List<String> out = new ArrayList<>();
        for (JsonElement e : array(o, key)) out.add(check(key, e.getAsString()));
        if (out.size() != count) throw new IllegalArgumentException("\"" + key + "\" needs exactly " + count + " texts, has " + out.size());
        return List.copyOf(out);
    }

    private static String text(JsonObject o, String key) {
        if (!o.has(key) || !o.get(key).isJsonPrimitive()) throw new IllegalArgumentException("\"" + key + "\" is missing");
        return check(key, o.get(key).getAsString());
    }

    private static String check(String key, String s) {
        if (s.isBlank()) throw new IllegalArgumentException("\"" + key + "\" is empty");
        if (s.length() > MAX_TEXT) throw new IllegalArgumentException("a text in \"" + key + "\" is longer than " + MAX_TEXT + " characters");
        return s.strip();
    }
}
