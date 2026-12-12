package qa.travel;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Drives the ordinary forward, sprint and jump keybindings on an isolated Forge 47.4.28 client. */
@Mod("follow_travel_qa")
@Mod.EventBusSubscriber(modid = "follow_travel_qa", value = Dist.CLIENT)
public final class TravelInput {
    private static final double[] frames = new double[12000];
    private static int sequence = 1, sign, ticks, frameCount;
    private static double goal, fromZ;
    private static long started, frameAt;
    private static JsonArray positions;

    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent event) {
        if (sign == 0 || event.phase != TickEvent.Phase.START) return;
        long now = System.nanoTime();
        if (frameAt != 0 && frameCount < frames.length) frames[frameCount++] = (now - frameAt) / 1e6;
        frameAt = now;
    }

    @SubscribeEvent
    public static void move(TickEvent.ClientTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.START || !Boolean.getBoolean("echo_warrior.acceptance_client")) return;
        Minecraft game = Minecraft.m_91087_();
        LocalPlayer player = game.f_91074_;
        Path folder = game.f_91069_.toPath().resolve("travel-queue");
        if (sign == 0) {
            if (player == null || game.f_91080_ != null) return;
            Path request = folder.resolve(sequence + ".json");
            if (!Files.isRegularFile(request)) return;
            goal = JsonParser.parseString(Files.readString(request)).getAsJsonObject().get("target_z").getAsDouble();
            fromZ = player.m_20189_();
            if (!Double.isFinite(goal) || Math.abs(goal - fromZ) > 205) throw new IllegalArgumentException("Invalid travel leg");
            sign = goal >= fromZ ? 1 : -1;
            ticks = frameCount = 0;
            started = System.nanoTime();
            frameAt = 0;
            positions = new JsonArray();
        }
        String failure = "";
        if (player == null || game.f_91080_ != null) failure = "Client left gameplay";
        else if (System.nanoTime() - started > 65_000_000_000L) failure = "Did not reach the endpoint in 65 seconds";
        else if (sign * (goal - player.m_20189_()) > 0) {
            player.m_146922_(sign > 0 ? 0f : 180f);
            player.m_146926_(0f);
            game.f_91066_.f_92085_.m_7249_(true);
            game.f_91066_.f_92091_.m_7249_(true);
            game.f_91066_.f_92089_.m_7249_(player.m_20069_() || (player.f_19862_ && player.m_20096_()));
            if (ticks++ % 10 == 0) {
                JsonArray point = new JsonArray();
                point.add(System.currentTimeMillis());
                point.add(player.m_20185_());
                point.add(player.m_20186_());
                point.add(player.m_20189_());
                positions.add(point);
            }
            return;
        }
        game.f_91066_.f_92085_.m_7249_(false);
        game.f_91066_.f_92091_.m_7249_(false);
        game.f_91066_.f_92089_.m_7249_(false);
        sign = 0;
        JsonObject result = new JsonObject();
        result.addProperty("failure", failure);
        result.addProperty("start_z", fromZ);
        if (player != null) result.addProperty("end_z", player.m_20189_());
        result.addProperty("seconds", (System.nanoTime() - started) / 1e9);
        result.addProperty("client_ticks", ticks);
        result.addProperty("frames", frameCount);
        result.add("positions", positions);
        if (frameCount > 0) {
            Arrays.sort(frames, 0, frameCount);
            for (int p : new int[]{50, 95, 99, 100})
                result.addProperty("frame_p" + p + "_ms", frames[(int)Math.ceil(frameCount * p / 100.0) - 1]);
        }
        Path tmp = folder.resolve("result.tmp");
        Files.writeString(tmp, result.toString());
        Files.move(tmp, folder.resolve(sequence++ + "-result.json"), StandardCopyOption.ATOMIC_MOVE);
    }
}
