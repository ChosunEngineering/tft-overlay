package com.xanfiend.tftoverlay;

/** Where the side list starts out and how many rows it can hold. Pixels in, pixels out. */
final class ListSpot {
    private ListSpot(){}
    /** The shop fills the top of a landscape screen down to about here. */
    static final float SHOP_BOTTOM = 0.44f;

    /** Left edge: right beside the board, never off the screen. */
    static int x(int w, int h, int listW, int gap){
        if(h>w) return gap;
        float[] a=HexGrid.standardAnchors(w,h);
        float boardLeft=a[3]-(a[4]-a[3])/12f;   // half a hex outside the front row
        return Math.max(gap, Math.round(boardLeft)-listW-gap);
    }
    /** Top edge: below the shop. */
    static int y(int w, int h){ return Math.round(h*(h>w ? 0.50f : SHOP_BOTTOM)); }
    /** Rows that fit between the top edge and the bottom of the screen, at least 3. */
    static int rows(int h, int y, int rowH, int fixed, int gap){
        return Math.max(3, (h-y-gap-fixed)/Math.max(1,rowH));
    }
}
