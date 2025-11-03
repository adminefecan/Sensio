package com.efecand.cizimsel;

import android.graphics.Bitmap;

public class EdgeDataHolder {
    private static EdgeDataHolder INST;
    private Bitmap edgeBitmap;

    private EdgeDataHolder() {}

    public static EdgeDataHolder getInstance() {
        if (INST == null) INST = new EdgeDataHolder();
        return INST;
    }

    public void setEdgeBitmap(Bitmap b) { edgeBitmap = b; }
    public Bitmap getEdgeBitmap() { return edgeBitmap; }
}
