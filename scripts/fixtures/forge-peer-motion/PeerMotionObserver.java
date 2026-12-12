package qa.peer;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Test client only. Compiled against the installed Forge 47.4.28 SRG runtime. */
@Mod("peer_motion_qa")
@Mod.EventBusSubscriber(modid = "peer_motion_qa", value = Dist.CLIENT)
public final class PeerMotionObserver {
    private static int next = 1;

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent tick) throws Exception {
        if (tick.phase != TickEvent.Phase.END) return;
        String directory = System.getProperty("echo_warrior.acceptance_queue", "");
        if (directory.isEmpty() || !Boolean.getBoolean("echo_warrior.acceptance_client")) return;
        Path queue = Path.of(directory);
        String number = String.format("%05d", next);
        Path request = queue.resolve(number + ".json");
        if (!Files.isRegularFile(request)) return;
        JsonObject action = JsonParser.parseString(Files.readString(request)).getAsJsonObject();
        if (action.has("at_ms") && System.currentTimeMillis() < action.get("at_ms").getAsLong()) return;
        Minecraft game = Minecraft.m_91087_();
        String kind = action.get("action").getAsString();
        boolean connected = game.f_91074_ != null && game.f_91073_ != null;
        JsonObject result = new JsonObject();
        switch (kind) {
            case "snapshot", "stop" -> {}
            case "command" -> {
                if (!connected) return;
                game.f_91074_.f_108617_.m_246623_(action.get("command").getAsString());
            }
            default -> throw new IllegalArgumentException("Unexpected probe action " + kind);
        }
        result.addProperty("passed", true);
        result.addProperty("time_ms", System.currentTimeMillis());
        result.addProperty("connected", connected);
        result.addProperty("screen", game.f_91080_ == null ? "" : game.f_91080_.getClass().getName());
        JsonArray players = new JsonArray();
        if (connected) {
            result.addProperty("player", game.f_91074_.m_7755_().getString());
            for (var entity : game.f_91073_.m_104735_()) {
                if (!(entity instanceof Player)) continue;
                JsonObject sample = new JsonObject();
                sample.addProperty("type", "minecraft:player");
                sample.addProperty("uuid", entity.m_20148_().toString());
                sample.addProperty("x", entity.m_20185_());
                sample.addProperty("y", entity.m_20186_());
                sample.addProperty("z", entity.m_20189_());
                players.add(sample);
            }
        }
        result.add("entities", players);
        Path temporary = queue.resolve(number + "-result.tmp");
        Files.writeString(temporary, result.toString());
        Files.move(temporary, queue.resolve(number + "-result.json"), StandardCopyOption.ATOMIC_MOVE);
        next++;
        if (kind.equals("stop")) game.m_91395_();
    }
}
