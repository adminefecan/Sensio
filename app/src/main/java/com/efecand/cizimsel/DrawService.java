package com.efecand.cizimsel;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

public class DrawService extends AccessibilityService {

    private WindowManager windowManager;
    private DrawView drawView;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {}

    @Override
    public void onInterrupt() {}

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        Toast.makeText(this, "Sensio çizim servisi aktif!", Toast.LENGTH_SHORT).show();

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        drawView = new DrawView(this, null);

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );

        windowManager.addView(drawView, params);

        new Handler().postDelayed(() -> {
            Bitmap bitmap = EdgeDataHolder.getInstance().getEdgeBitmap();
            if (bitmap != null) drawView.drawEdges(bitmap);
        }, 10000);
    }
}
