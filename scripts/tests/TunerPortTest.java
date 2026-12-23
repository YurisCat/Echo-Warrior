import com.yuriscat.echowarrior.config.TunerConfig;
import com.yuriscat.echowarrior.config.TunerJson;
import com.yuriscat.echowarrior.config.TunerSchema;
import com.yuriscat.echowarrior.config.TunerStore;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Runs against a single packaged mod in a fresh JVM, with no game instance or player files. */
public final class TunerPortTest {
    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        Path directory = Files.createDirectory(root.resolve("config"));
        TunerConfig.load(directory);
        check(TunerSchema.FIELDS.size() == 42 && TunerSchema.keys().size() == 89, "Setting count");
        check(TunerConfig.server().overrides().isEmpty(), "Nonempty defaults");
        check(TunerConfig.fuels().equals(TunerSchema.DEFAULT_FUELS), "Default fuels");
        check(TunerConfig.value("weaponWear") == 50 && TunerConfig.value("armorWear") == 50, "Wear defaults");
        var custom = TunerSchema.withFuels(Map.of("weaponWear", 0d), Map.of("example:essence", 25, "minecraft:soul_soil", 7));
        TunerStore.save(custom);
        TunerConfig.load(directory);
        check(TunerConfig.fuels().equals(Map.of("example:essence", 25, "minecraft:soul_soil", 7)), "Fuel table reload");
        TunerConfig.receiveRemote(11, TunerSchema.withFuels(Map.of(), Map.of()));
        check(TunerConfig.fuels().isEmpty(), "Explicit empty fuel table");
        TunerConfig.disconnect();
        check(TunerConfig.fuels().equals(TunerSchema.fuels(custom)), "Remote fuels leaked");
        check(TunerJson.importSettings(TunerJson.exportSettings(custom)).equals(custom), "Custom preset");
        String defaults = TunerJson.exportSettings(Map.of());
        check(TunerJson.importSettings(defaults).isEmpty(), "Default preset");
        Files.writeString(root.resolve("defaults.json"), defaults);
        Files.writeString(root.resolve("fields.txt"), TunerSchema.FIELDS.toString());

        var all = new HashMap<String, Double>();
        int independent = 0;
        for (var key : TunerSchema.KEYS) {
            var field = key.field();
            double value = field.start() == field.max() ? field.min() : field.max();
            if (key.hero() != TunerSchema.ALL) value = (10_000 + ++independent) / 10_000.0;
            all.put(key.name(), value);
        }
        check(independent == 48 && all.size() == 89, "Missing or duplicate hero keys");
        String preset = TunerJson.exportSettings(all);
        check(TunerJson.importSettings(preset).equals(all), "Preset round trip");
        Files.writeString(root.resolve("preset.json"), preset);
        TunerStore.save(all);
        TunerConfig.load(directory);
        check(TunerConfig.server().overrides().equals(all), "Disk round trip");
        check(TunerConfig.integer("maxLevel") == 1_000_000 && TunerConfig.integer("pvpStyle") == 2,
                "Local level cap or PvP");
        var gear = EchoGearConfig.get();
        check(gear.armor() == 10 && gear.weapon() == 10 && gear.accessories() == 10
                && gear.weaponSpeedInheritance == 1_000 && gear.weaponAreaEffectMode.equals("balanced")
                && !gear.equipmentEnchantments && !gear.modSpecialEffects, "Equipment settings");
        TunerConfig.receiveRemote(12, Map.of("maxLevel", 2_000d, "pvpStyle", 0d, "accessoryEffect", 300d));
        check(TunerConfig.integer("maxLevel") == 2_000 && TunerConfig.integer("pvpStyle") == 0,
                "Remote level cap or PvP");
        check(EchoGearConfig.get().combCostPercent(100) == 40 && EchoGearConfig.get().combCostPercent(85) == 34,
                "Antler comb rounding");
        TunerConfig.disconnect();
        check(TunerConfig.integer("maxLevel") == 1_000_000 && EchoGearConfig.get().accessories() == 10,
                "Local state did not survive disconnect");
        check(TunerStore.load(directory).equals(all), "Remote sync changed local files");
        TunerStore.save(Map.of());
        TunerConfig.load(directory);
        check(TunerConfig.server().overrides().isEmpty(), "Restore defaults");
    }
}
