package kr.xmas.winterfarming;

import java.util.List;
import java.util.Locale;
import java.util.random.RandomGenerator;

enum Crop {
    RADISH("겨울무", 55, 30, 12, 3),
    CABBAGE("배추", 65, 25, 8, 2),
    FROST_BERRY("서리열매", 65, 25, 8, 1.8, .2),
    AURORA_BERRY("오로라열매", 65, 25, 8, 1.8, .2),
    CRYSTAL_ROOT("빙정근", 65, 25, 8, 1.8, .2);

    enum Grade {
        COMMON("일반", 0xa4aeb5), UNCOMMON("고급", 0xdae7ee), RARE("희귀", 0x5aaffe),
        HEROIC("영웅", 0xba73f1), LEGENDARY("전설", 0xffc847), MYTHIC("신화", 0xff79ae);

        private final String label;

        private final int color;

        Grade(String label, int color) {
            this.label = label;
            this.color = color;
        }

        int color() {
            return color;
        }

        String label() {
            return label;
        }

        String itemId(Crop crop) {
            return crop.id() + "_grade_" + name().toLowerCase(Locale.ROOT);
        }
    }

    private static final List<Grade> STANDARD_GRADES =
            List.of(Grade.COMMON, Grade.UNCOMMON, Grade.HEROIC, Grade.LEGENDARY);
    private static final List<Grade> FANTASY_GRADES =
            List.of(Grade.COMMON, Grade.RARE, Grade.HEROIC, Grade.LEGENDARY, Grade.MYTHIC);

    private final String label;
    private final double[] odds;

    Crop(String label, double... odds) {
        this.label = label;
        this.odds = odds;
    }

    String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    String label() {
        return label;
    }

    boolean fantasy() {
        return odds.length == 5;
    }

    List<Grade> grades() {
        return fantasy() ? FANTASY_GRADES : STANDARD_GRADES;
    }

    Grade quality(RandomGenerator random) {
        List<Grade> grades = grades();
        double roll = random.nextDouble(100);
        for (int index = 0; index < odds.length - 1; index++) {
            roll -= odds[index];
            if (roll < 0) return grades.get(index);
        }
        return grades.getLast();
    }

    int harvestCount(int stage, RandomGenerator random) {
        if (stage < 3) return 0;
        if (!fantasy()) return 1;
        int roll = random.nextInt(100);
        return roll < 50 ? 2 : roll < 85 ? 3 : 4;
    }

    float height(int stage) {
        return switch (this) {
            case RADISH -> stage == 3 ? .75f : .25f + stage * .09f;
            case CABBAGE -> .25f + stage * .09f;
            case FROST_BERRY, CRYSTAL_ROOT -> .76f;
            case AURORA_BERRY -> .96f;
        };
    }
}
