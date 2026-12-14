package kr.xmas.board;
public final class SelectionCheck {
    public static void main(String[] args) {
        int count=0;
        for(int[] normal:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) {
            int nx=normal[0],nz=normal[1];
            int ax=100,az=-120,bx=ax+nz*5,bz=az-nx*5;
            for(boolean swap:new boolean[]{false,true}) {
                SelectionRegion r=swap?SelectionRegion.between(bx,76,bz,ax,70,az,nx,nz):SelectionRegion.between(ax,70,az,bx,76,bz,nx,nz);
                if(r.x()!=ax||r.y()!=70||r.z()!=az||r.width()!=6||r.height()!=7)throw new AssertionError(r);
                count++;
            }
        }
        if(SelectionRegion.between(0,0,0,15,15,0,0,1).width()!=16)throw new AssertionError();
        if(SelectionRegion.between(0,0,0,0,0,0,1,0).height()!=1)throw new AssertionError();
        reject(()->SelectionRegion.between(0,0,0,16,0,0,0,1));
        reject(()->SelectionRegion.between(0,0,0,0,16,0,1,0));
        reject(()->SelectionRegion.between(0,0,0,1,1,1,1,0));
        reject(()->SelectionRegion.between(0,0,0,0,1,0,1,1));
        System.out.println("SELECTION_GEOMETRY_OK four directions, reversed corners, inclusive sizes and invalid regions "+count);
    }
    private static void reject(Runnable r){try{r.run();throw new AssertionError("accepted invalid region");}catch(IllegalArgumentException expected){}}
}
