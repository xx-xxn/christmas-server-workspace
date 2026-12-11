package kr.xmas.winternpc;

import java.util.Locale;
import net.kyori.adventure.text.format.TextColor;

final class ShopTitle {
    static final TextColor GREEN = TextColor.color(0x65ed95);

    static String won(long amount) { return String.format(Locale.KOREA, "%,d원", amount); }
}
