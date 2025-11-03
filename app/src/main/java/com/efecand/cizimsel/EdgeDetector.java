package com.efecand.cizimsel;

import android.graphics.Bitmap;
import android.graphics.Color;

public class EdgeDetector {

    public static Bitmap detectEdges(Bitmap src) {
        // 1) griye çevir
        int w = src.getWidth();
        int h = src.getHeight();
        int[] pixels = new int[w * h];
        src.getPixels(pixels, 0, w, 0, 0, w, h);

        double[] gray = new double[w * h];
        for (int i = 0; i < pixels.length; i++) {
            int c = pixels[i];
            int r = (c >> 16) & 0xff;
            int g = (c >> 8) & 0xff;
            int b = c & 0xff;
            gray[i] = (0.299*r + 0.587*g + 0.114*b);
        }

        // 2) Sobel kernels
        int[] gx = {-1,0,1,-2,0,2,-1,0,1};
        int[] gy = {-1,-2,-1,0,0,0,1,2,1};

        double[] mag = new double[w * h];
        double max = 0;
        for (int y = 1; y < h-1; y++) {
            for (int x = 1; x < w-1; x++) {
                double sx = 0, sy = 0;
                int idx = 0;
                for (int ky = -1; ky <= 1; ky++) {
                    for (int kx = -1; kx <= 1; kx++) {
                        double val = gray[(y+ky)*w + (x+kx)];
                        sx += gx[idx]*val;
                        sy += gy[idx]*val;
                        idx++;
                    }
                }
                double m = Math.hypot(sx, sy);
                mag[y*w + x] = m;
                if (m > max) max = m;
            }
        }

        // 3) normalize + threshold
        double thresh = Math.max(30, max * 0.15); // adaptif-ish
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            for (int x=0; x< w; x++) {
                double m = mag[y*w + x];
                if (m >= thresh) out.setPixel(x, y, Color.WHITE);
                else out.setPixel(x, y, Color.BLACK);
            }
        }
        return out;
    }
}
