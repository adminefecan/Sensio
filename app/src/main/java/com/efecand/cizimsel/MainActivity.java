package com.efecand.cizimsel;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Path;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.Log;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import org.opencv.android.OpenCVLoader;
import org.opencv.android.Utils;
import org.opencv.core.Mat;
import org.opencv.core.MatOfPoint;
import org.opencv.core.Point;
import org.opencv.imgproc.Imgproc;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "Cizimsel/MainActivity";
    private static final int OVERLAY_PERMISSION_REQUEST_CODE = 1001;

    private Button btnRequestPermission, btnPickImage, btnStartDrawing;
    private ImageView imageViewPreview;

    private Bitmap originalBitmap;
    private List<Path> drawingPaths;

    private ActivityResultLauncher<Intent> imagePickerLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        if (!OpenCVLoader.initDebug()) {
            Log.e(TAG, "OpenCV yüklenemedi!");
            Toast.makeText(this, "OpenCV yüklenemedi", Toast.LENGTH_LONG).show();
        } else {
            Log.d(TAG, "OpenCV başarıyla yüklendi.");
        }

        btnRequestPermission = findViewById(R.id.btnRequestPermission);
        btnPickImage = findViewById(R.id.btnPickImage);
        btnStartDrawing = findViewById(R.id.btnStartDrawing);
        imageViewPreview = findViewById(R.id.imageViewPreview);

        checkOverlayPermission();

        btnRequestPermission.setOnClickListener(v -> {
            Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            startActivity(intent);
            Toast.makeText(this, "Listeden 'Otomatik Çizim Servisi'ni bulun ve açın.", Toast.LENGTH_LONG).show();
        });

        imagePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                new ActivityResultCallback<ActivityResult>() {
                    @Override
                    public void onActivityResult(ActivityResult result) {
                        if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                            Uri imageUri = result.getData().getData();
                            try {
                                originalBitmap = MediaStore.Images.Media.getBitmap(getContentResolver(), imageUri);
                                processImage();
                            } catch (IOException e) {
                                e.printStackTrace();
                                Toast.makeText(MainActivity.this, "Fotoğraf yüklenemedi", Toast.LENGTH_SHORT).show();
                            }
                        }
                    }
                });

        btnPickImage.setOnClickListener(v -> {
            if (!checkOverlayPermission()) {
                Toast.makeText(this, "Üzerine Çizim izni gereklidir.", Toast.LENGTH_LONG).show();
                return;
            }
            Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            imagePickerLauncher.launch(intent);
        });

        btnStartDrawing.setOnClickListener(v -> {
            if (!checkOverlayPermission()) {
                Toast.makeText(this, "Önce 'Diğer Uygulamaların Üzerine Çiz' iznini açın.", Toast.LENGTH_LONG).show();
                return;
            }

            if (drawingPaths == null || drawingPaths.isEmpty()) {
                Toast.makeText(this, "Önce bir fotoğraf seçip şablon oluşturun.", Toast.LENGTH_SHORT).show();
                return;
            }

            // ✅ Artık getInstance() yok — veriyi statik setter ile iletiyoruz:
            MyAccessibilityService serviceInstance = MyAccessibilityService.getInstance();
                    if (serviceInstance != null) {
                        serviceInstance.ensureOverlayVisible();
                    serviceInstance.setDrawingPaths(drawingPaths);
            }

            Toast.makeText(this, "Hazır! Servis aktifse 'Başlat' butonu overlay üzerinde belirecek.", Toast.LENGTH_LONG).show();
        });
    }

    private boolean checkOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(intent, OVERLAY_PERMISSION_REQUEST_CODE);

            Toast.makeText(this, "Lütfen 'Üzerine Çizim' iznini açın.", Toast.LENGTH_LONG).show();
            return false;
        }
        return true;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == OVERLAY_PERMISSION_REQUEST_CODE) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Üzerine Çizim izni verildi ✅", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Hata: Bu izin olmadan çalışmaz.", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void processImage() {
        if (originalBitmap == null) return;

        Mat originalMat = new Mat();
        Utils.bitmapToMat(originalBitmap, originalMat);

        Mat grayMat = new Mat();
        Imgproc.cvtColor(originalMat, grayMat, Imgproc.COLOR_BGR2GRAY);

        Mat edgeMat = new Mat();
        Imgproc.Canny(grayMat, edgeMat, 80, 100);

        // Çizgileri kalınlaştır
        Mat kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, new org.opencv.core.Size(3, 3));
        Imgproc.dilate(edgeMat, edgeMat, kernel);

        Bitmap edgeBitmap = Bitmap.createBitmap(edgeMat.cols(), edgeMat.rows(), Bitmap.Config.ARGB_8888);
        Utils.matToBitmap(edgeMat, edgeBitmap);
        imageViewPreview.setImageBitmap(edgeBitmap);

        convertEdgesToPath(edgeMat);
    }

    private void convertEdgesToPath(Mat edgeMat) {
        List<MatOfPoint> contours = new ArrayList<>();
        Mat hierarchy = new Mat();

        Imgproc.findContours(edgeMat, contours, hierarchy, Imgproc.RETR_TREE, Imgproc.CHAIN_APPROX_SIMPLE);

        DisplayMetrics displayMetrics = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getMetrics(displayMetrics);

        int screenWidth = displayMetrics.widthPixels;
        int screenHeight = displayMetrics.heightPixels;

        float scaleX = (float) screenWidth / originalBitmap.getWidth();
        float scaleY = (float) screenHeight / originalBitmap.getHeight();
        float scale = Math.min(scaleX, scaleY) * 0.9f;

        float offsetX = (screenWidth - (originalBitmap.getWidth() * scale)) / 2;
        float offsetY = (screenHeight - (originalBitmap.getHeight() * scale)) / 2;

        drawingPaths = new ArrayList<>();

        for (MatOfPoint contour : contours) {
            Point[] points = contour.toArray();
            if (points.length > 1) {
                Path path = new Path();
                path.moveTo((float) points[0].x * scale + offsetX, (float) points[0].y * scale + offsetY);
                for (int i = 1; i < points.length; i++) {
                    path.lineTo((float) points[i].x * scale + offsetX, (float) points[i].y * scale + offsetY);
                }
                drawingPaths.add(path);
            }
        }

        Log.d(TAG, "Toplam " + drawingPaths.size() + " path oluşturuldu.");
    }
}
