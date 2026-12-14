package kr.xmas.board;

/** Block-inclusive upright rectangle, anchored at its screen-relative lower left. */
record SelectionRegion(int x, int y, int z, int nx, int nz, int width, int height) {
    static SelectionRegion between(int ax, int ay, int az, int bx, int by, int bz, int nx, int nz) {
        if (Math.abs(nx) + Math.abs(nz) != 1)
            throw new IllegalArgumentException("첫 번째 지점은 수직면을 바라보고 선택해 주세요.");
        if ((long) ax * nx + (long) az * nz != (long) bx * nx + (long) bz * nz)
            throw new IllegalArgumentException("두 모서리는 같은 수직 평면 위에 있어야 합니다.");
        long ac = (long) ax * nz - (long) az * nx;
        long bc = (long) bx * nz - (long) bz * nx;
        long w = Math.abs(ac - bc) + 1, h = Math.abs((long) ay - by) + 1;
        if (w > 16 || h > 16)
            throw new IllegalArgumentException("선택한 영역은 " + w + "×" + h + "입니다. 가로·세로 각각 16블록 이내로 선택해 주세요.");
        return new SelectionRegion(ac <= bc ? ax : bx, Math.min(ay, by), ac <= bc ? az : bz,
                nx, nz, (int) w, (int) h);
    }
}
