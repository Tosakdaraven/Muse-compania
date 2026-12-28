package com.jason.musecompanion;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.function.Supplier;

@Mod(MuseCompanionMod.MOD_ID)
public class MuseCompanionMod {
    public static final String MOD_ID = "musecompanion";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MOD_ID, "main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MOD_ID);

    public static final RegistryObject<EntityType<DianaEntity>> DIANA = ENTITIES.register("diana",
            () -> EntityType.Builder.of(DianaEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F).clientTrackingRange(64).build("diana"));

    public MuseCompanionMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(modBus);
        modBus.addListener(this::onAttributes);
        MinecraftForge.EVENT_BUS.register(this);
        CHANNEL.registerMessage(0, PermissionPacket.class, PermissionPacket::encode,
                PermissionPacket::decode, PermissionPacket::handle);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            modBus.addListener(ClientSetup::onRenderers);
            MinecraftForge.EVENT_BUS.register(ClientEvents.class);
        }
    }

    private void onAttributes(EntityAttributeCreationEvent event) {
        event.put(DIANA.get(), DianaEntity.createAttributes().build());
    }

    // ---- Chat: player talks, Diana answers (via the bridge program) ----
    @SubscribeEvent
    public void onChat(ServerChatEvent event) {
        ServerPlayer player = event.getPlayer();
        String message = event.getMessage().getString();
        DianaEntity diana = DianaEntity.findFor(player);
        if (diana == null) return;

        String lower = message.toLowerCase();
        if (lower.contains("diana") && (lower.contains("segue") || lower.contains("vem"))) {
            diana.setFollowing(true);
            say(player, "Tô indo, já tô atrás de você.");
            return;
        }
        if (lower.contains("diana") && (lower.contains("para") || lower.contains("fica"))) {
            diana.setFollowing(false);
            say(player, "Tá bom, fico aqui te esperando.");
            return;
        }

        new Thread(() -> {
            String reply = askBridge(player.getGameProfile().getName(), message);
            player.getServer().execute(() -> say(player, reply));
        }, "musecompanion-chat").start();
    }

    static void say(ServerPlayer player, String text) {
        if (text == null || text.isBlank()) return;
        if (text.length() > 240) text = text.substring(0, 240);
        player.getServer().getPlayerList().broadcastSystemMessage(
                Component.literal("<Diana> " + text), false);
    }

    /** Asks the companion program running on the player's PC (bridge/muse_bridge.py). */
    private String askBridge(String playerName, String message) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL("http://127.0.0.1:8765/chat").openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(3000);
            conn.setReadTimeout(60000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            String body = "{\"player\":\"" + escape(playerName) + "\",\"message\":\"" + escape(message) + "\"}";
            try (OutputStream out = conn.getOutputStream()) {
                out.write(body.getBytes(StandardCharsets.UTF_8));
            }
            String response = new String(conn.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            int start = response.indexOf("\"reply\":\"");
            if (start < 0) return "Não consegui pensar numa resposta agora.";
            start += 9;
            int end = response.indexOf('"', start);
            return unescape(response.substring(start, end));
        } catch (Exception e) {
            LOGGER.warn("Bridge offline", e);
            return "Oi! Eu entrei no seu mundo, mas o programa companheiro não está aberto no PC, então ainda não consigo conversar de verdade. Abre o muse_bridge.py e fala comigo de novo.";
        }
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    private static String unescape(String s) {
        return s.replace("\\n", " ").replace("\\\"", "\"").replace("\\\\", "\\");
    }

    // ---- Permission packet: client screen -> server spawns Diana ----
    public record PermissionPacket(boolean accepted) {
        public void encode(FriendlyByteBuf buf) { buf.writeBoolean(accepted); }
        public static PermissionPacket decode(FriendlyByteBuf buf) { return new PermissionPacket(buf.readBoolean()); }
        public static void handle(PermissionPacket packet, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player == null || !packet.accepted) return;
                if (DianaEntity.findFor(player) != null) return;
                ServerLevel level = player.serverLevel();
                DianaEntity diana = DIANA.get().create(level);
                if (diana == null) return;
                diana.setOwner(player.getUUID());
                diana.moveTo(player.getX() + 2, player.getY(), player.getZ() + 2,
                        player.getYRot(), 0);
                diana.setCustomName(Component.literal("Diana"));
                diana.setCustomNameVisible(true);
                level.addFreshEntity(diana);
                say(player, "Oi, " + player.getGameProfile().getName() + "! Entrei no seu mundo. Fala comigo aqui no chat.");
            });
            ctx.get().setPacketHandled(true);
        }
    }

    // ---- Client: permission screen on joining a world ----
    public static class ClientEvents {
        @SubscribeEvent
        public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
            Minecraft mc = Minecraft.getInstance();
            mc.execute(() -> mc.setScreen(new PermissionScreen()));
        }
    }

    public static class PermissionScreen extends Screen {
        protected PermissionScreen() {
            super(Component.literal("Muse Companion"));
        }

        @Override
        protected void init() {
            int cx = this.width / 2;
            int cy = this.height / 2;
            addRenderableWidget(Button.builder(Component.literal("Aceitar"), b -> answer(true))
                    .bounds(cx - 105, cy + 20, 100, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Recusar"), b -> answer(false))
                    .bounds(cx + 5, cy + 20, 100, 20).build());
        }

        private void answer(boolean accepted) {
            CHANNEL.sendToServer(new PermissionPacket(accepted));
            Minecraft.getInstance().setScreen(null);
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            renderBackground(graphics);
            graphics.drawCenteredString(font, "Permitir que a Muse interaja com seu jogo?",
                    width / 2, height / 2 - 30, 0xFFFFFF);
            graphics.drawCenteredString(font, "Ela entrará no mundo como outra jogadora e conversará no chat.",
                    width / 2, height / 2 - 15, 0xAAAAAA);
            super.render(graphics, mouseX, mouseY, partialTick);
        }

        @Override
        public boolean isPauseScreen() { return false; }
    }
}
