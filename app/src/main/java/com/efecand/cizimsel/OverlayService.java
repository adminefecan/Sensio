package com.efecand.cizimsel;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.Nullable;

public class OverlayService extends Service {

    public static final String ACTION_START = "com.efecand.cizimsel.ACTION_START";
    public static final String ACTION_STOP = "com.efecand.cizimsel.ACTION_STOP";

    // MainActivity'den şablonu tutacak statik Bitmap
    public static Bitmap templateBitmap;

    private WindowManager windowManager;
    private LinearLayout overlayView;
    private ImageView templateImageView;

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String action = intent.getAction();
            if (ACTION_START.equals(action)) {
                if (templateBitmap != null && overlayView == null) {
                    showOverlay();
                } else if (overlayView != null) {
                    Toast.makeText(this, "Şablon zaten gösteriliyor.", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Hata: Önce bir fotoğraf seçin.", Toast.LENGTH_LONG).show();
                    stopSelf();
                }
            } else if (ACTION_STOP.equals(action)) {
                removeOverlay();
                Toast.makeText(this, "Yansıtma durduruldu.", Toast.LENGTH_SHORT).show();
                stopSelf();
            }
        }
        return START_NOT_STICKY;
    }

    private void showOverlay() {
        // Overlay View'i oluştur
        overlayView = new LinearLayout(this);
        overlayView.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT));

        // ImageView oluştur ve Bitmap'i yerleştir
        templateImageView = new ImageView(this);
        templateImageView.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT));
        templateImageView.setImageBitmap(templateBitmap);

        // Görüntüyü ölçeklendir (MainActivity'deki gibi)
        templateImageView.setScaleType(ImageView.ScaleType.FIT_CENTER);

        // Ana view'e ImageView'i ekle
        overlayView.addView(templateImageView);

        // WindowManager Parametreleri:
        int layoutFlag;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            layoutFlag = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        } else {
            layoutFlag = WindowManager.LayoutParams.TYPE_PHONE;
        }

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                layoutFlag,
                // KRİTİK FLAGLAR:
                // FLAG_NOT_FOCUSABLE: Dokunmaları altındaki uygulamaya ilet. (Çizim yapmayı sağlar)
                // FLAG_NOT_TOUCH_MODAL: Başka bir yere dokununca kapanmasını engeller.
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);

        params.gravity = Gravity.TOP | Gravity.LEFT;

        try {
            windowManager.addView(overlayView, params);
            Toast.makeText(this, "Şablon Yansıtma Başlatıldı. Çizmeye başlayabilirsiniz.", Toast.LENGTH_LONG).show();
        } catch (WindowManager.BadTokenException e) {
            Toast.makeText(this, "Hata: Üzerine Çizim İzni Verilmedi.", Toast.LENGTH_LONG).show();
            stopSelf();
        }
    }

    private void removeOverlay() {
        if (overlayView != null) {
            windowManager.removeView(overlayView);
            overlayView = null;
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        removeOverlay();
    }
}