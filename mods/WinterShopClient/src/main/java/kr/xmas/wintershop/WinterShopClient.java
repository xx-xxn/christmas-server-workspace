package kr.xmas.wintershop;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public final class WinterShopClient implements ClientModInitializer {
    record Product(int slot, String name, long buy, long sell, long held, ItemStack stack, long buyBase, long sellBase, int limit, int remaining) {
        int maximumOrder() { return limit == 0 ? 64 : Math.min(64, remaining); }
    }
    record View(UUID token, int page, int pages, long balance, String title,
                int selected, int quantity, long quote, List<Product> products) {}

    record Payload(byte[] data) implements CustomPacketPayload {
        static final Type<Payload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("wintershop", "screen_v3"));
        static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.of(
                (buffer, payload) -> buffer.writeBytes(payload.data()),
                buffer -> {
                    int length = buffer.readableBytes();
                    if (length > 32766) throw new IllegalArgumentException("Invalid WinterShop payload");
                    byte[] bytes = new byte[length];
                    buffer.readBytes(bytes);
                    return new Payload(bytes);
                });

        @Override
        public Type<Payload> type() { return TYPE; }
    }

    @Override
    public void onInitializeClient() {
        PayloadTypeRegistry.playS2C().register(Payload.TYPE, Payload.CODEC);
        PayloadTypeRegistry.playC2S().register(Payload.TYPE, Payload.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Payload.TYPE, (payload, context) ->
                context.client().execute(() -> receive(context.client(), payload.data())));
    }

    private static void receive(Minecraft client, byte[] bytes) {
        if (client.level == null) return;
        try (var in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            int type = in.readUnsignedByte();
            if (type == 0 && client.screen instanceof ShopScreen) {
                client.setScreen(null);
            } else if (type == 1) {
                client.setScreen(new ShopScreen(readView(in, client.level.registryAccess())));
            } else if (type == 2 && client.screen instanceof ShopScreen shop) {
                shop.feedback(in.readUTF());
            }
        } catch (IOException | RuntimeException exception) {
            if (client.screen instanceof ShopScreen shop) shop.feedback("상점 정보를 읽지 못했습니다.");
        }
    }

    private static View readView(DataInputStream in, RegistryAccess registries) throws IOException {
        UUID token = new UUID(in.readLong(), in.readLong());
        int page = in.readInt();
        int pages = in.readInt();
        long balance = in.readLong();
        String title = in.readUTF();
        int selected = in.readInt();
        int quantity = in.readUnsignedByte();
        long quote = in.readLong();
        int count = in.readUnsignedByte();
        if (count > 8 || page < 0 || pages <= page || quantity < 1 || quantity > 64) {
            throw new IOException("Invalid WinterShop page");
        }
        List<Product> products = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            int slot = in.readInt();
            String name = in.readUTF();
            long buy = in.readLong();
            long sell = in.readLong();
            long held = in.readLong();
            int length = in.readUnsignedShort();
            if (length > 3000) throw new IOException("Invalid item size");
            byte[] nbt = in.readNBytes(length);
            if (nbt.length != length) throw new IOException("Incomplete item");
            ItemStack stack;
            try {
                var tag = NbtIo.readCompressed(new ByteArrayInputStream(nbt), NbtAccounter.create(1_048_576));
                stack = ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag)
                        .result().orElse(ItemStack.EMPTY);
            } catch (IOException | RuntimeException exception) {
                stack = ItemStack.EMPTY;
            }
            products.add(new Product(slot, name, buy, sell, held, stack, 0, 0, 0, 0));
        }
        if (in.available() >= count * 2 * Long.BYTES) {
            for (int index = 0; index < count; index++) {
                Product product = products.get(index);
                products.set(index, new Product(product.slot(), product.name(), product.buy(), product.sell(),
                        product.held(), product.stack(), in.readLong(), in.readLong(), 0, 0));
            }
        }
        if (in.available() >= count * 2 * Integer.BYTES) {
            for (int index = 0; index < count; index++) {
                Product product = products.get(index);
                int limit = in.readInt(), remaining = in.readInt();
                if (limit < 0 || remaining < 0 || remaining > limit) throw new IOException("Invalid purchase limit");
                products.set(index, new Product(product.slot(), product.name(), product.buy(), product.sell(),
                        product.held(), product.stack(), product.buyBase(), product.sellBase(), limit, remaining));
            }
        }
        return new View(token, page, pages, balance, title, selected, quantity, quote, List.copyOf(products));
    }

    static void send(UUID token, int action, int value) {
        if (!ClientPlayNetworking.canSend(Payload.TYPE)) return;
        byte[] bytes = ByteBuffer.allocate(21).putLong(token.getMostSignificantBits())
                .putLong(token.getLeastSignificantBits()).put((byte) action).putInt(value).array();
        ClientPlayNetworking.send(new Payload(bytes));
    }
}
