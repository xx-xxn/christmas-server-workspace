package kr.xmas.wintershop;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import kr.xmas.wintershop.WinterShopClient.Product;
import kr.xmas.wintershop.WinterShopClient.View;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

final class ShopScreen extends Screen {
    private static final int WIDTH = 420;
    private static final int HEIGHT = 318;
    private static final int FROST = 0xfface2f3;
    private static final int PAPER = 0xfff0f8ff;
    private static final int MUTED = 0xffb0c9d9;
    private static final int BUY = 0xff84dfa2;
    private static final int SELL = 0xffff8984;
    private final View view;
    private final List<Hit> hits = new ArrayList<>();
    private float scale;
    private float left;
    private float top;
    private int pointerX;
    private int pointerY;
    private long nextClick;
    private String feedback = "";

    private record Hit(int x, int y, int w, int h, int action, int value) {
        boolean contains(int px, int py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    ShopScreen(View view) {
        super(Component.literal(view.title()));
        this.view = view;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        scale = Math.min(1.4f, Math.min((width - 12f) / WIDTH, (height - 12f) / HEIGHT));
        if (scale <= 0) return;
        left = (width - WIDTH * scale) / 2;
        top = (height - HEIGHT * scale) / 2;
        pointerX = (int) Math.floor((mouseX - left) / scale);
        pointerY = (int) Math.floor((mouseY - top) / scale);
        hits.clear();
        graphics.fill(0, 0, width, height, 0x55091220);
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(left, top);
        pose.scale(scale);
        panel(graphics, 0, 0, WIDTH, HEIGHT, 0xd6122335, FROST);
        line(graphics, view.title(), 14, 12, FROST, WIDTH - 70);
        graphics.fill(1, 29, WIDTH - 1, 30, 0xff4e718c);
        action(graphics, WIDTH - 41, 6, 32, 18, "닫기", "", FROST, true, 0, 0);
        Product selected = view.products().stream().filter(item -> item.slot() == view.selected()).findFirst().orElse(null);
        if (selected == null) {
            if (view.products().isEmpty()) center(graphics, "거래할 상품이 없습니다.", WIDTH / 2, 145, MUTED);
            for (int index = 0; index < view.products().size(); index++) {
                card(graphics, view.products().get(index), 12 + index % 2 * 202, 38 + index / 2 * 59);
            }
        } else {
            purchase(graphics, selected);
        }
        graphics.fill(1, 276, WIDTH - 1, 277, 0xff4e718c);
        line(graphics, "잔액 " + won(view.balance()), 14, 289, BUY, 153);
        if (selected == null && view.pages() > 1) {
            action(graphics, 178, 284, 24, 19, "‹", "", FROST, view.page() > 0, 1, view.page() - 1);
            center(graphics, (view.page() + 1) + " / " + view.pages(), 228, 290, PAPER);
            action(graphics, 254, 284, 24, 19, "›", "", FROST, view.page() + 1 < view.pages(), 1, view.page() + 1);
        }
        if (!feedback.isEmpty()) line(graphics, feedback, 14, 305, SELL, WIDTH - 28);
        pose.popMatrix();
    }

    private void card(GuiGraphics graphics, Product product, int x, int y) {
        panel(graphics, x, y, 194, 54, 0xba24405a, 0xff5a7b94);
        graphics.fill(x + 1, y, x + 193, y + 1, FROST);
        panel(graphics, x + 8, y + 6, 43, 41, 0xde15283b, 0xff6d93ac);
        item(graphics, product.stack(), x + 14, y + 7, 1.9f);
        center(graphics, "보유 " + product.held() + "개", x + 29, y + 38, PAPER);
        line(graphics, product.name(), x + 59, y + 8, PAPER, 128);
        boolean dual = product.buy() > 0 && product.sell() > 0;
        boolean showBase = product.buyBase() > 0 || product.sellBase() > 0;
        int buttonY = y + (dual && showBase ? 28 : 22);
        int buttonHeight = dual && showBase ? 24 : 25;
        int right = x + 185;
        if (showBase) {
            String base = product.buyBase() > 0 ? (dual ? "구매 기준가 " : "기준가 ") + won(product.buyBase()) : "";
            if (product.sellBase() > 0) {
                String sellBase = (dual ? "판매 기준가 " : "기준가 ") + won(product.sellBase());
                base = base.isEmpty() ? sellBase : base + " · " + sellBase;
            }
            basePrice(graphics, base, x + 59, y + (dual ? 19 : 38), dual ? 126 : 46);
        }
        if (product.buy() > 0) {
            String label = product.maximumOrder() == 0 ? "한도 도달" : "구매";
            if (product.limit() > 0 && product.maximumOrder() > 0) {
                String stock = "구매 " + product.remaining() + "/" + product.limit();
                if (font.width(stock) <= (dual ? 54 : 71)) label = stock;
            }
            action(graphics, right - (dual ? 123 : 76), buttonY, dual ? 59 : 76, buttonHeight, label,
                    won(product.buy()), BUY, product.maximumOrder() > 0, 2, product.slot());
        }
        if (product.sell() > 0) {
            action(graphics, right - (dual ? 59 : 76), buttonY, dual ? 59 : 76, buttonHeight, "판매",
                    won(product.sell()), SELL, product.held() > 0, 6, product.slot());
        }
    }

    private void basePrice(GuiGraphics graphics, String text, int x, int y, int availableWidth) {
        float fit = Math.min(1f, (float) availableWidth / font.width(text));
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(fit);
        graphics.drawString(font, text, 0, 0, MUTED, false);
        pose.popMatrix();
    }

    private void purchase(GuiGraphics graphics, Product product) {
        panel(graphics, 35, 51, 350, 204, 0xc024405a, FROST);
        item(graphics, product.stack(), 178, 63, 4);
        center(graphics, product.name(), WIDTH / 2, 136, PAPER);
        int q = view.quantity();
        int maximum = product.maximumOrder();
        center(graphics, "수량 " + q + "개", WIDTH / 2, 160, PAPER);
        action(graphics, 111, 155, 37, 20, "-10", "", FROST, q > 1, 3, Math.max(1, q - 10));
        action(graphics, 151, 155, 32, 20, "-1", "", FROST, q > 1, 3, q - 1);
        action(graphics, 237, 155, 32, 20, "+1", "", FROST, q < maximum, 3, q + 1);
        action(graphics, 272, 155, 37, 20, "+10", "", FROST, q < maximum, 3, Math.min(maximum, q + 10));
        if (product.limit() > 0) {
            center(graphics, maximum == 0 ? "구매 한도에 도달했습니다."
                    : "남은 구매 가능 수량 " + product.remaining() + " / " + product.limit() + "개",
                    WIDTH / 2, 175, MUTED);
        }
        long total = view.quote();
        boolean overflow = total <= 0;
        center(graphics, maximum == 0 ? "구매 불가" : overflow ? "금액 한도 초과" : "총액 " + won(total), WIDTH / 2, 187, BUY);
        if (product.buyBase() > 0) {
            center(graphics, "개당 현재가 " + won(product.buy()) + " · 기준가 " + won(product.buyBase()),
                    WIDTH / 2, 200, MUTED);
        }
        action(graphics, 106, 213, 95, 25, "상품 목록", "", FROST, true, 5, 0);
        action(graphics, 219, 213, 95, 25, "구매 확정", "", BUY,
                !overflow && q <= maximum && total <= view.balance(), 4, product.slot());
    }

    private void item(GuiGraphics graphics, ItemStack stack, int x, int y, float size) {
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(size);
        graphics.renderItem(stack, 0, 0);
        pose.popMatrix();
    }

    private void action(GuiGraphics graphics, int x, int y, int w, int h, String label, String price,
                        int accent, boolean enabled, int action, int value) {
        Hit hit = new Hit(x, y, w, h, action, value);
        if (enabled) hits.add(hit);
        boolean hovered = enabled && hit.contains(pointerX, pointerY);
        panel(graphics, x, y, w, h, hovered ? 0xff3c6580 : 0xee1c354b, enabled ? FROST : 0xff546b7b);
        center(graphics, label, x + w / 2, y + (price.isEmpty() ? (h - 8) / 2 : 3), enabled ? accent : MUTED);
        if (!price.isEmpty()) {
            String text = font.plainSubstrByWidth(price, w - 5);
            center(graphics, text, x + w / 2, y + 14, enabled ? PAPER : MUTED);
        }
    }

    private static void panel(GuiGraphics graphics, int x, int y, int w, int h, int fill, int edge) {
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        graphics.fill(x, y, x + w, y + 1, edge);
        graphics.fill(x, y + h - 1, x + w, y + h, edge);
        graphics.fill(x, y + 1, x + 1, y + h - 1, edge);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, edge);
    }

    private void center(GuiGraphics graphics, String text, int x, int y, int color) {
        graphics.drawString(font, text, x - font.width(text) / 2, y, color, false);
    }

    private void line(GuiGraphics graphics, String text, int x, int y, int color, int maxWidth) {
        if (font.width(text) > maxWidth) text = font.plainSubstrByWidth(text, maxWidth - font.width("…")) + "…";
        graphics.drawString(font, text, x, y, color, false);
    }

    private static String won(long amount) { return String.format(Locale.KOREA, "%,d원", amount); }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0 || scale <= 0) return false;
        int x = (int) Math.floor((event.x() - left) / scale);
        int y = (int) Math.floor((event.y() - top) / scale);
        for (Hit hit : hits) {
            if (!hit.contains(x, y)) continue;
            if (hit.action() == 0) onClose();
            else if (System.currentTimeMillis() >= nextClick) {
                nextClick = System.currentTimeMillis() + 400;
                WinterShopClient.send(view.token(), hit.action(), hit.value());
            }
            return true;
        }
        return false;
    }

    void feedback(String feedback) { this.feedback = feedback; }

    @Override
    public void onClose() {
        WinterShopClient.send(view.token(), 0, 0);
        super.onClose();
    }
}
