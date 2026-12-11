package kr.xmas.winternpc;

import java.util.Locale;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

final class ShopTitle {
    static final TextColor GREEN = TextColor.color(0x65ed95);
    static final TextColor RED = TextColor.color(0xff7474);
    static final TextColor MUTED = TextColor.color(0xb0ccd2);
    private static final Key SPACE = Key.key("wintershop", "space");
    private Component title = Component.empty();
    private int cursor = 8;

    ShopTitle(String panel) {
        move(0);
        title = title.append(Component.text("\ue100", NamedTextColor.WHITE).font(Key.key("wintershop", panel)));
        cursor = 177;
    }

    ShopTitle line(int x, int y, String value, TextColor color, int pixels) {
        move(x);
        StringBuilder rendered = new StringBuilder();
        for (int index = 0, length = 0; index < value.length(); index++) {
            char ch = value.charAt(index);
            if (ch < 32 || (ch > 126 && (ch < 0xac00 || ch > 0xd7a3))) ch = '?';
            int width = ch <= 126 ? 6 : 9;
            if (length + width > pixels) break;
            rendered.append(ch);
            length += width;
            cursor += width;
        }
        title = title.append(Component.text(rendered.toString(), color).font(Key.key("wintershop", "line_" + y)));
        return this;
    }

    Component build() { return title; }

    private void move(int position) {
        int offset = position - cursor;
        if (offset == 0) return;
        title = title.append(Component.text(String.valueOf((char) (0xe200 + 300 + offset))).font(SPACE));
        cursor = position;
    }

    static String won(long amount) { return String.format(Locale.KOREA, "%,d원", amount); }
}
