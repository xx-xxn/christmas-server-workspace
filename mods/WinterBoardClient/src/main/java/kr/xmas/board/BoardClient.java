package kr.xmas.board;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.world.*;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

public final class BoardClient implements ClientModInitializer {
    private final Map<String, Board> boards = new LinkedHashMap<>();
    private final ExecutorService decoder = Executors.newSingleThreadExecutor(task -> {
        var thread = new Thread(task, "WinterBoard GIF decoder");
        thread.setDaemon(true);
        return thread;
    });
    private long nextRequest, nextHello;
    private boolean synced;

    record Payload(byte[] data) implements CustomPacketPayload {
        static final Type<Payload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("winterboard", "screen_v1"));
        static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.of(
            (buffer, packet) -> buffer.writeBytes(packet.data),
            buffer -> {
                int length = buffer.readableBytes();
                if (length > 32766) throw new IllegalArgumentException("WinterBoard payload too large");
                byte[] data = new byte[length];
                buffer.readBytes(data);
                return new Payload(data);
            });
        @Override public Type<Payload> type() { return TYPE; }
    }

    private static final class Board {
        final String id;
        final long rev;
        final int x, y, z, nx, nz, w, h;
        long origin, lastRequest;
        ByteArrayOutputStream transfer;
        int expected, frame = -1;
        boolean decoding, failed;
        Gif.Animation animation;
        DynamicTexture texture;
        final Identifier key;

        Board(String id, long rev, DataInputStream in) throws IOException {
            this.id = id;
            this.rev = rev;
            x = in.readInt(); y = in.readInt(); z = in.readInt();
            nx = in.readByte(); nz = in.readByte();
            w = in.readUnsignedByte(); h = in.readUnsignedByte();
            if (Math.abs(nx) + Math.abs(nz) != 1 || w < 1 || h < 1 || w > 16 || h > 16)
                throw new IOException("Invalid board dimensions");
            key = Identifier.fromNamespaceAndPath("winterboard", id);
        }
        double distance(Vec3 pos) {
            return pos.distanceToSqr(x + .5 + nz * (w - 1) / 2.0, y + h / 2.0, z + .5 - nx * (w - 1) / 2.0);
        }
        void release(Minecraft mc) {
            if (texture != null) mc.getTextureManager().release(key);
        }
    }

    @Override public void onInitializeClient() {
        PayloadTypeRegistry.playC2S().register(Payload.TYPE, Payload.CODEC);
        PayloadTypeRegistry.playS2C().register(Payload.TYPE, Payload.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Payload.TYPE, (packet, ctx) ->
            ctx.client().execute(() -> receive(ctx.client(), packet.data)));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> send(1, null, null, 0));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(() -> {
            boards.values().forEach(b -> b.release(mc));
            boards.clear();
            nextRequest = 0;
            nextHello = 0;
            synced = false;
        }));
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(this::render);
    }

    private void receive(Minecraft mc, byte[] packet) {
        try (var in = new DataInputStream(new ByteArrayInputStream(packet))) {
            int type = in.readUnsignedByte();
            if (type == 1) {
                int count = in.readUnsignedByte();
                if (count > 8) return;
                var updated = new LinkedHashMap<String, Board>();
                for (int i = 0; i < count; i++) {
                    String id = UUID.fromString(in.readUTF()).toString();
                    long rev = in.readLong(), elapsed = in.readLong();
                    var geometry = new Board(id, rev, in);
                    Board existing = boards.get(id);
                    Board b = existing != null && existing.rev == rev ? existing : geometry;
                    b.origin = System.nanoTime() - TimeUnit.MILLISECONDS.toNanos(Math.clamp(elapsed, 0, 31536000000L));
                    updated.put(id, b);
                }
                boards.forEach((id, board) -> {
                    if (updated.get(id) != board) board.release(mc);
                });
                boards.clear();
                boards.putAll(updated);
                synced = true;
            } else if (type == 2) {
                mc.setScreen(new BoardScreen(in.readUTF(), in.readUTF()));
            } else if (type == 3) {
                receiveGif(mc, in);
            } else if (type == 4) {
                String id = in.readUTF(), message = in.readUTF();
                if (mc.screen instanceof BoardScreen view && view.id.equals(id)) view.status = message;
                else if (mc.player != null) mc.player.displayClientMessage(Component.literal(message), true);
            }
        } catch (IOException | IllegalArgumentException ignored) {}
    }

    private void receiveGif(Minecraft mc, DataInputStream in) throws IOException {
        Board b = boards.get(in.readUTF());
        long rev = in.readLong();
        int total = in.readInt(), offset = in.readInt();
        if (b == null || b.rev != rev || b.animation != null || b.decoding || b.failed ||
            total < 13 || total > Gif.MAX_BYTES) return;
        byte[] chunk = in.readAllBytes();
        if (offset < 0 || offset >= total || chunk.length == 0 || chunk.length > total - offset) return;
        if (offset == 0) {
            b.transfer = new ByteArrayOutputStream(total);
            b.expected = total;
        }
        if (b.transfer == null || b.expected != total || b.transfer.size() != offset) return;
        b.transfer.writeBytes(chunk);
        if (b.transfer.size() != total) return;
        byte[] bytes = b.transfer.toByteArray();
        b.transfer = null;
        b.decoding = true;
        decoder.execute(() -> {
            Gif.Animation animation;
            try { animation = Gif.decode(bytes); }
            catch (IOException | RuntimeException e) { animation = null; }
            Gif.Animation result = animation;
            mc.execute(() -> {
                b.decoding = false;
                if (boards.get(b.id) == b) {
                    b.animation = result;
                    b.failed = result == null;
                }
            });
        });
    }

    private void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        long now = System.nanoTime();
        if (!synced && (nextHello == 0 || now >= nextHello)) {
            send(1, null, null, 0);
            nextHello = now + TimeUnit.SECONDS.toNanos(2);
        }
        if (nextRequest > now) return;
        for (Board b : boards.values()) {
            if (b.animation == null && !b.decoding && !b.failed && b.distance(mc.player.position()) <= 63 * 63 &&
                (b.lastRequest == 0 || now - b.lastRequest >= TimeUnit.SECONDS.toNanos(3))) {
                b.lastRequest = now;
                nextRequest = now + TimeUnit.MILLISECONDS.toNanos(600);
                send(4, b.id, null, b.rev);
                break;
            }
        }
    }

    private void render(WorldRenderContext context) {
        var mc = Minecraft.getInstance();
        var camera = mc.gameRenderer.getMainCamera().position();
        long now = System.nanoTime();
        for (Board b : boards.values()) {
            if (b.animation == null || b.distance(camera) > 64 * 64 ||
                (camera.x - b.x - .5) * b.nx + (camera.z - b.z - .5) * b.nz < .502)
                continue;
            renderBoard(mc, context, camera, now, b);
        }
    }

    private static void renderBoard(Minecraft mc, WorldRenderContext context, Vec3 camera, long now, Board b) {
        Gif.Animation animation = b.animation;
        int position = (int) Math.floorMod(TimeUnit.NANOSECONDS.toMillis(now - b.origin), animation.duration());
        int frame = 0;
        while (position >= animation.frames().get(frame).endMs()) frame++;
        int w = animation.width(), h = animation.height();
        if (b.texture == null) {
            b.texture = new DynamicTexture("WinterBoard " + b.id, w + 2, h + 2, true);
            mc.getTextureManager().register(b.key, b.texture);
        }
        if (b.frame != frame) {
            var image = animation.frames().get(frame).image();
            NativeImage dest = Objects.requireNonNull(b.texture.getPixels());
            dest.fillRect(0, 0, w + 2, h + 2, 0xff0d1218);
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                int pixel = image.getRGB(x, y);
                if ((pixel >>> 24) != 0) dest.setPixel(x + 1, y + 1, pixel | 0xff000000);
            }
            b.texture.upload();
            b.frame = frame;
        }

        float scale = Math.min((float) b.w / w, (float) b.h / h);
        float iw = w * scale, ih = h * scale;
        float left = (b.w - iw) / 2f, bottom = (b.h - ih) / 2f;
        PoseStack.Pose pose = context.matrices().last();
        var layer = RenderTypes.entityCutoutNoCull(b.key);
        var consumers = context.consumers();
        var vertices = consumers.getBuffer(layer);
        float blackU = .5f / (w + 2), blackV = .5f / (h + 2);
        if (left > 0) {
            quad(vertices, pose, b, camera, 0, 0, left, b.h, blackU, blackV, blackU, blackV);
            quad(vertices, pose, b, camera, left + iw, 0, b.w, b.h, blackU, blackV, blackU, blackV);
        }
        if (bottom > 0) {
            quad(vertices, pose, b, camera, 0, 0, b.w, bottom, blackU, blackV, blackU, blackV);
            quad(vertices, pose, b, camera, 0, bottom + ih, b.w, b.h, blackU, blackV, blackU, blackV);
        }
        quad(vertices, pose, b, camera, left, bottom, left + iw, bottom + ih,
            1f / (w + 2), 1f / (h + 2), (w + 1f) / (w + 2), (h + 1f) / (h + 2));
        if (consumers instanceof MultiBufferSource.BufferSource buffers) buffers.endBatch(layer);
    }
    private static void quad(VertexConsumer buf, PoseStack.Pose pose, Board b, Vec3 cam,
            float l, float bot, float r, float top, float u0, float v0, float u1, float v1) {
        vertex(buf, pose, b, cam, l, top, u0, v0);
        vertex(buf, pose, b, cam, l, bot, u0, v1);
        vertex(buf, pose, b, cam, r, bot, u1, v1);
        vertex(buf, pose, b, cam, r, top, u1, v0);
    }
    private static void vertex(VertexConsumer buf, PoseStack.Pose pose, Board b, Vec3 cam, float x, float y, float u, float v) {
        float px = (float) (b.x + .5 + b.nx * .503 + b.nz * (x - .5) - cam.x);
        float py = (float) (b.y + y - cam.y);
        float pz = (float) (b.z + .5 + b.nz * .503 - b.nx * (x - .5) - cam.z);
        buf.addVertex(pose, px, py, pz).setColor(0xffffffff).setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00f000f0).setNormal(pose, b.nx, 0, b.nz);
    }

    private static void send(int action, String id, String url, long revision) {
        if (!ClientPlayNetworking.canSend(Payload.TYPE)) return;
        try (var bytes = new ByteArrayOutputStream(); var out = new DataOutputStream(bytes)) {
            out.writeByte(action);
            if (id != null) out.writeUTF(id);
            if (url != null) out.writeUTF(url);
            if (action == 4) out.writeLong(revision);
            ClientPlayNetworking.send(new Payload(bytes.toByteArray()));
        } catch (IOException ignored) {}
    }

    private static final class BoardScreen extends Screen {
        final String id, initial;
        String status = "";
        EditBox input;
        int panelWidth, left, top;
        BoardScreen(String id, String initial) {
            super(Component.literal("전광판 설정"));
            this.id = id;
            this.initial = initial;
        }
        @Override protected void init() {
            String url = input == null ? initial : input.getValue();
            panelWidth = Math.min(332, width - 16);
            left = (width - panelWidth) / 2;
            top = (height - 124) / 2;
            input = new EditBox(font, left + 12, top + 43, panelWidth - 24, 20, Component.literal("GIF 주소"));
            input.setMaxLength(2048);
            input.setValue(url);
            input.setSuggestion(url.isEmpty() ? "https://" : null);
            input.setResponder(value -> input.setSuggestion(value.isEmpty() ? "https://" : null));
            addRenderableWidget(input);
            setInitialFocus(input);
            int button = (panelWidth - 36) / 3;
            addRenderableWidget(Button.builder(Component.literal("재생"),
                clicked -> send(2, id, input.getValue(), 0)).bounds(left + 12, top + 91, button, 20).build());
            addRenderableWidget(Button.builder(Component.literal("정지"),
                clicked -> send(3, id, null, 0)).bounds(left + 18 + button, top + 91, button, 20).build());
            addRenderableWidget(Button.builder(Component.literal("닫기"), clicked -> onClose())
                .bounds(left + 24 + 2 * button, top + 91, button, 20).build());
        }
        @Override public boolean isPauseScreen() { return false; }
        @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.fill(0, 0, width, height, 0x66000000);
            g.fill(left, top, left + panelWidth, top + 124, 0xff416683);
            g.fill(left + 1, top + 1, left + panelWidth - 1, top + 123, 0xff101f30);
            g.drawString(font, "전광판 설정", left + 12, top + 12, 0xffd7f2ff);
            g.drawString(font, "GIF 직접 링크", left + 12, top + 31, 0xffadc6d6);
            g.drawString(font, font.plainSubstrByWidth(status, panelWidth - 24), left + 12, top + 72, 0xffd7f2ff);
            super.render(g, mouseX, mouseY, partialTick);
        }
    }
}
