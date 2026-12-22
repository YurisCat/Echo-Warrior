/*
 * Run with the repository JDK 25. Accepts one or more installed Pet Home JARs.
 * Reads class files only, including Fabric intermediary names. No Minecraft classes are loaded.
 */
import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.reflect.AccessFlag;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipFile;

public final class CheckPetHomeApi {
    private static final String ROOT = "com/github/yzqdev/pethome/";
    private static final String RECORD = "L" + ROOT + "server/misc/PetRecord;";
    private final ZipFile jar;

    private CheckPetHomeApi(ZipFile jar) { this.jar = jar; }

    private boolean present(String name) { return jar.getEntry(ROOT + name + ".class") != null; }

    private ClassModel read(String name) throws IOException {
        var entry = jar.getEntry(ROOT + name + ".class");
        if (entry == null) throw new IllegalStateException("Missing class " + name);
        try (var stream = jar.getInputStream(entry)) {
            return ClassFile.of().parse(stream.readAllBytes());
        }
    }

    private static void require(ClassModel type, String name, String... descriptors) {
        requireMethod(type, true, name, descriptors);
    }

    private static void requireMethod(ClassModel type, boolean isStatic, String name, String... descriptors) {
        var actual = type.methods().stream().filter(method -> method.flags().has(AccessFlag.STATIC) == isStatic
                && method.methodName().equalsString(name)).map(method -> method.methodType().stringValue()).toList();
        if (actual.size() != 1 || !Arrays.asList(descriptors).contains(actual.getFirst())) {
            throw new IllegalStateException(type.thisClass().asInternalName() + "." + name + " expected "
                    + Arrays.toString(descriptors) + ", found " + actual);
        }
    }

    private void audit() throws IOException {
        boolean legacy = present("server/entity/TameableUtils");
        String folder = legacy ? "server/entity/" : "util/";
        var utility = read(folder + "TameableUtils");
        var owner = present(folder + "PetOwnershipUtils") ? read(folder + "PetOwnershipUtils") : utility;
        var enchants = present(folder + "PetEnchantmentUtils") ? read(folder + "PetEnchantmentUtils") : utility;
        boolean intermediary = utility.methods().stream().anyMatch(m -> m.methodType().stringValue().contains("Lnet/minecraft/class_"));
        String entity = mc(intermediary, "world/entity/Entity", 1297);
        String living = mc(intermediary, "world/entity/LivingEntity", 1309);
        String player = mc(intermediary, "world/entity/player/Player", 1657);
        String server = mc(intermediary, "server/level/ServerPlayer", 3222);
        String tag = mc(intermediary, "nbt/CompoundTag", 2487);
        String enchantment = legacy ? mc(intermediary, "world/item/enchantment/Enchantment", 1887)
                : mc(intermediary, "resources/ResourceKey", 5321);
        require(owner, "hasSameOwnerAsOneWay", "(" + entity + entity + ")Z");
        require(owner, "isTamed", "(" + entity + ")Z");
        require(owner, "couldBeTamed", "(" + entity + ")Z");
        require(owner, "getOwnerOf", "(" + entity + ")" + entity);
        require(owner, "getOwnerUUIDOf", "(" + entity + ")Ljava/util/UUID;");
        require(owner, "isPetOf", "(" + player + entity + ")Z");
        require(utility, "hasSameOwnerAs", "(" + living + entity + ")Z");
        require(utility, "getOwnerOf", "(" + entity + ")" + entity);
        require(utility, "setHealingAuraTime", "(" + living + "I)V");
        require(enchants, "onUpdateEnchants", "(Ljava/util/Map;" + living + ")V");
        require(enchants, "getEnchantLevel", "(" + living + enchantment + ")I");
        // The ownership-deed and freedom-bell guards run before the third-party interaction.
        // 1.20.1 registers an instance listener, the newer releases use static callbacks.
        var interaction = read(legacy && !intermediary ? "server/handler/EntityInteractHandler"
                : "server/event/PlayerInteractEntityHandler");
        if (intermediary) {
            String hand = mc(true, "world/InteractionHand", 1268);
            String item = legacy ? mc(true, "world/item/ItemStack", 1799) : "";
            String result = mc(true, "world/InteractionResult", 1269);
            requireMethod(interaction, !legacy, "onInteractWithEntity", "(" + player + hand + entity + item + ")" + result);
        } else if (legacy) {
            requireMethod(interaction, false, "onInteractWithEntity",
                    "(Lnet/minecraftforge/event/entity/player/PlayerInteractEvent$EntityInteract;)V");
        } else {
            require(interaction, "onInteractWithEntity",
                    "(Lnet/neoforged/neoforge/event/entity/player/PlayerInteractEvent$EntityInteract;)V",
                    "(L" + ROOT + "server/event/EntityInteractContext;)V");
        }
        var compass = read("server/misc/PetCompassTeleport");
        require(compass, "teleportPlayerToPet", "(" + server + RECORD + ")V");
        require(compass, "teleportPetToPlayer", "(" + server + RECORD + ")V", "(" + server + RECORD + "Z)Z");
        var storage = read(folder + "CitadelEntityData");
        require(storage, "getCitadelTag", "(" + living + ")" + tag);
        require(storage, "setCitadelTag", "(" + living + tag + ")V");
        var world = read(legacy && present("server/misc/DIWorldData") ? "server/misc/DIWorldData" : "server/misc/PHWorldData");
        for (String method : List.of("addRespawnRequest", "addLanternRequest", "getRespawnRequestsFor",
                "getLanternRequestsFor", "getPetRecord")) {
            if (world.methods().stream().noneMatch(m -> m.methodName().equalsString(method))) {
                throw new IllegalStateException("Missing world operation " + method);
            }
        }
        String packet = present("network/EntityDataTagUpdatePacket") ? "network/EntityDataTagUpdatePacket" : "network/PropertiesMessage";
        String message = "L" + ROOT + packet + ";";
        var handler = read(present(packet + "$Handler") ? packet + "$Handler" : packet);
        if (legacy && !intermediary) {
            require(handler, "handle", "(" + message + "Ljava/util/function/Supplier;)V");
        } else if (legacy && handler.methods().stream().anyMatch(m -> m.methodName().equalsString("handleEntityTagUpdateFromClient"))) {
            require(handler, "handleEntityTagUpdateFromClient", "(" + server + tag + ")V");
        } else {
            require(handler, "handleServer", "(" + message + server + ")V", "(" + message + player + ")V",
                    "(" + message + "Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$Context;)V",
                    "(" + message + "Lnet/neoforged/neoforge/network/handling/IPayloadContext;)V");
        }
    }

    private static String mc(boolean intermediary, String named, int number) {
        return "Lnet/minecraft/" + (intermediary ? "class_" + number : named) + ";";
    }

    public static void main(String[] args) throws IOException {
        if (args.length == 0) throw new IllegalArgumentException("Supply at least one Pet Home JAR");
        for (String input : args) {
            try (var zip = new ZipFile(input)) {
                new CheckPetHomeApi(zip).audit();
                System.out.println("PASS Pet Home method contracts " + Path.of(input).getFileName());
            } catch (IllegalStateException invalid) {
                throw new IllegalStateException(input + " " + invalid.getMessage(), invalid);
            }
        }
    }
}
