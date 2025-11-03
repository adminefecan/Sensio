package com.efecand.cizimsel;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

public class MyAccessibilityService extends AccessibilityService {

    private static final String TAG = "Cizimsel/Service";
    private static final int JEST_ARASI_BEKLEME = 8;
    private static final int JEST_SURESI = 160;

    private static MyAccessibilityService instance;

    private Handler handler;
    private List<Path> drawingPaths = new ArrayList<>();
    private int currentPathIndex = 0;
    private boolean paused = false;
    private boolean running = false;

    private WindowManager wm;
    private View overlay;
    private Button btnStart, btnPause, btnResume;
    private ImageView btnClose;
    private TextView infoText;

    public static MyAccessibilityService getInstance() {
        return instance;
    }

    @Override
    public void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        handler = new Handler(Looper.getMainLooper());
        showOverlay();
        Toast.makeText(this, "Sensio servisi aktif ✅", Toast.LENGTH_SHORT).show();
    }

    public void ensureOverlayVisible() {
        if (overlay == null) {
            Log.d(TAG, "Kontrol paneli kapalıydı, yeniden oluşturuluyor...");
            showOverlay();
            Toast.makeText(this, "Sensio paneli yeniden açıldı", Toast.LENGTH_SHORT).show();
        }
    }


    @Override public void onAccessibilityEvent(AccessibilityEvent event) {}
    @Override public void onInterrupt() {}
    @Override public void onDestroy() { super.onDestroy(); removeOverlay(); instance = null; }

    /** Dışarıdan çizim yollarını ayarlama (MainActivity'den) */
    public void setDrawingPaths(List<Path> paths) {
        this.drawingPaths = paths;
        Log.d(TAG, "Çizim path sayısı: " + paths.size());
    }

    /** Overlay UI */
    private void showOverlay() {
        if (overlay != null) return; // zaten varsa tekrar ekleme

        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.x = 20;
        lp.y = 150;

        LayoutInflater inflater = LayoutInflater.from(this);
        overlay = inflater.inflate(R.layout.overlay_controls, null);

        btnStart = overlay.findViewById(R.id.btnStart);
        btnPause = overlay.findViewById(R.id.btnPause);
        btnResume = overlay.findViewById(R.id.btnResume);
        btnClose = overlay.findViewById(R.id.btnClose);
        infoText = overlay.findViewById(R.id.infoText);

        btnClose.setOnClickListener(v -> removeOverlay());

        btnStart.setOnClickListener(v -> {
            startCountdownAndDraw(10);
            btnStart.setBackgroundTintList(ContextCompat.getColorStateList(this, android.R.color.holo_green_light));
        });

        btnPause.setOnClickListener(v -> {
            paused = true;
            infoText.setText("Duraklatıldı ⏸");
            btnPause.setBackgroundTintList(ContextCompat.getColorStateList(this, android.R.color.holo_red_light));
            updateButtons();
        });

        btnResume.setOnClickListener(v -> {
            paused = false;
            infoText.setText("Devam ediyor ▶️");
            btnResume.setBackgroundTintList(ContextCompat.getColorStateList(this, android.R.color.holo_blue_light));
            updateButtons();
            performStroke();
        });

        // Overlay taşınabilir hale getirildi
        overlay.setOnTouchListener(new View.OnTouchListener() {
            private int initialX, initialY;
            private float initialTouchX, initialTouchY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = lp.x;
                        initialY = lp.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        lp.x = initialX - (int) (event.getRawX() - initialTouchX);
                        lp.y = initialY + (int) (event.getRawY() - initialTouchY);
                        wm.updateViewLayout(overlay, lp);
                        return true;
                }
                return false;
            }
        });

        updateButtons();
        wm.addView(overlay, lp);
    }

    private void removeOverlay() {
        try {
            if (wm != null && overlay != null) {
                wm.removeView(overlay);
                overlay = null;
                Toast.makeText(this, "Sensio kontrol paneli kapatıldı", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Log.e(TAG, "Overlay kaldırılamadı: " + e.getMessage());
        }
    }

    private void updateButtons() {
        if (btnStart == null || btnPause == null || btnResume == null) return;
        btnStart.setEnabled(!running);
        btnPause.setEnabled(running && !paused);
        btnResume.setEnabled(running && paused);
    }

    private void startCountdownAndDraw(int seconds) {
        if (running) return;
        running = true;
        paused = false;
        currentPathIndex = 0;

        if (drawingPaths == null || drawingPaths.isEmpty()) {
            drawingPaths = PathFactory.heartPaths();
        }

        infoText.setText("Başlıyor: " + seconds + " sn…");
        updateButtons();

        for (int i = 1; i <= seconds; i++) {
            final int left = seconds - i;
            handler.postDelayed(() -> infoText.setText("Başlıyor: " + left + " sn…"), i * 1000L);
        }

        handler.postDelayed(() -> {
            infoText.setText("Çizim başladı ✍️");
            performStroke();
        }, seconds * 1000L);
    }

    private void performStroke() {
        if (paused || !running) return;
        if (currentPathIndex >= drawingPaths.size()) {
            running = false;
            infoText.setText("Bitti ✅");
            updateButtons();
            return;
        }

        Path p = drawingPaths.get(currentPathIndex);
        GestureDescription.StrokeDescription stroke =
                new GestureDescription.StrokeDescription(p, 0, JEST_SURESI);

        GestureDescription.Builder builder = new GestureDescription.Builder();
        builder.addStroke(stroke);

        boolean ok = dispatchGesture(builder.build(), new GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription gestureDescription) {
                currentPathIndex++;
                handler.postDelayed(MyAccessibilityService.this::performStroke, JEST_ARASI_BEKLEME);
            }
        }, null);

        if (!ok) {
            Toast.makeText(this, "Hata: dispatchGesture başarısız.", Toast.LENGTH_SHORT).show();
            running = false;
            updateButtons();
        }
    }

    static class PathFactory {
        static List<Path> heartPaths() {
            List<Path> paths = new ArrayList<>();
            Path p = new Path();
            p.moveTo(540, 800);
            p.cubicTo(340, 600, 140, 900, 540, 1200);
            p.cubicTo(940, 900, 740, 600, 540, 800);
            paths.add(p);
            return paths;
        }
    }
}
