package com.sphere360.camera;

import android.Manifest;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaActionSound;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.ScaleGestureDetector;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutionException;

public class MainActivity extends AppCompatActivity {

    private static final int CAMERA_PERMISSION = 100;
    private static final int GALLERY_REQUEST = 200;

    private PreviewView previewView;
    private TextView statusText;
    private TextView zoomText;
    private SeekBar zoomBar;

    // Latest photo thumbnail
    private ImageView galleryPreview;
    private Uri lastPhotoUri;

    private ImageCapture imageCapture;
    private Camera camera;
    private ProcessCameraProvider cameraProvider;

    private int lensFacing =
            CameraSelector.LENS_FACING_BACK;

    private int jpegQuality = 95;

    private float currentZoom = 1f;
    private float maxZoom = 4f;

    private boolean cameraReady = false;

    private MediaActionSound shutterSound;

    private final int BG = Color.rgb(5, 5, 8);
    private final int PURPLE = Color.rgb(112, 65, 255);
    private final int WHITE = Color.WHITE;

    private int dp(float value) {
        return (int) (value *
                getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);

        shutterSound = new MediaActionSound();

        try {
            shutterSound.load(
                    MediaActionSound.SHUTTER_CLICK);
        } catch (Exception ignored) {}

        createInterface();

        if (ContextCompat.checkSelfPermission(
                this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {

            startCamera();

        } else {

            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.CAMERA},
                    CAMERA_PERMISSION
            );
        }
    }

    private GradientDrawable shape(
            int color, int radius,
            int strokeWidth, int strokeColor) {

        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));

        if (strokeWidth > 0) {
            d.setStroke(dp(strokeWidth), strokeColor);
        }

        return d;
    }

    private TextView text(
            String value, int size, int color) {

        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);

        return t;
    }

    // MAIN INTERFACE

    private void createInterface() {

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        // TOP BAR

        FrameLayout top = new FrameLayout(this);

        top.setPadding(
                dp(16), dp(5), dp(16), dp(5));

        TextView settings = text("⚙", 30, WHITE);

        FrameLayout.LayoutParams settingParams =
                new FrameLayout.LayoutParams(
                        dp(50),
                        dp(50),
                        Gravity.RIGHT | Gravity.CENTER_VERTICAL);

        top.addView(settings, settingParams);

        settings.setOnClickListener(
                v -> showSettings());

        root.addView(top,
                new LinearLayout.LayoutParams(
                        -1, dp(58)));

        // CAMERA PREVIEW

        FrameLayout previewFrame = new FrameLayout(this);

        previewView = new PreviewView(this);

        previewView.setImplementationMode(
                PreviewView.ImplementationMode.COMPATIBLE);

        previewView.setScaleType(
                PreviewView.ScaleType.FILL_CENTER);

        previewFrame.addView(previewView,
                new FrameLayout.LayoutParams(-1, -1));

        // ZOOM CONTROLS

        LinearLayout zoomLayout = new LinearLayout(this);

        zoomLayout.setOrientation(
                LinearLayout.HORIZONTAL);

        zoomLayout.setGravity(Gravity.CENTER);

        zoomLayout.setPadding(
                dp(10), dp(5), dp(10), dp(5));

        zoomLayout.setBackground(
                shape(Color.argb(190, 25, 25, 30),
                        30, 1, Color.DKGRAY));

        TextView minus = text("−", 25, WHITE);
        TextView plus = text("+", 25, WHITE);

        zoomText = text("1.0x", 15, WHITE);

        zoomLayout.addView(minus,
                new LinearLayout.LayoutParams(
                        dp(48), dp(42)));

        zoomLayout.addView(zoomText,
                new LinearLayout.LayoutParams(
                        dp(65), dp(42)));

        zoomLayout.addView(plus,
                new LinearLayout.LayoutParams(
                        dp(48), dp(42)));

        FrameLayout.LayoutParams zoomParams =
                new FrameLayout.LayoutParams(
                        -2, -2,
                        Gravity.CENTER_HORIZONTAL |
                                Gravity.BOTTOM);

        zoomParams.bottomMargin = dp(15);

        previewFrame.addView(zoomLayout, zoomParams);

        minus.setOnClickListener(
                v -> changeZoom(currentZoom - 0.5f));

        plus.setOnClickListener(
                v -> changeZoom(currentZoom + 0.5f));

        // PINCH TO ZOOM

        ScaleGestureDetector scaleDetector =
                new ScaleGestureDetector(
                        this,
                        new ScaleGestureDetector.SimpleOnScaleGestureListener() {

                            @Override
                            public boolean onScale(
                                    ScaleGestureDetector detector) {

                                changeZoom(
                                        currentZoom *
                                                detector.getScaleFactor());

                                return true;
                            }
                        });

        previewView.setOnTouchListener((v, event) -> {
            scaleDetector.onTouchEvent(event);
            return true;
        });

        root.addView(previewFrame,
                new LinearLayout.LayoutParams(
                        -1, 0, 1f));

        // CAMERA STATUS

        statusText = text(
                "● CAMERA STARTING",
                17, Color.GREEN);

        statusText.setTypeface(
                null,
                android.graphics.Typeface.BOLD);

        root.addView(statusText,
                new LinearLayout.LayoutParams(
                        -1, dp(48)));

        // ZOOM SLIDER

        zoomBar = new SeekBar(this);

        zoomBar.setMax(100);
        zoomBar.setProgress(0);

        zoomBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

                    @Override
                    public void onProgressChanged(
                            SeekBar seekBar,
                            int progress,
                            boolean fromUser) {

                        if (fromUser && cameraReady) {

                            float z = 1f +
                                    (maxZoom - 1f) *
                                            progress / 100f;

                            changeZoom(z);
                        }
                    }

                    @Override
                    public void onStartTrackingTouch(
                            SeekBar seekBar) {}

                    @Override
                    public void onStopTrackingTouch(
                            SeekBar seekBar) {}
                });

        LinearLayout.LayoutParams barParams =
                new LinearLayout.LayoutParams(
                        -1, dp(25));

        barParams.setMargins(
                dp(20), 0, dp(20), dp(5));

        root.addView(zoomBar, barParams);

        // BOTTOM PANEL

        LinearLayout bottom = new LinearLayout(this);

        bottom.setOrientation(
                LinearLayout.HORIZONTAL);

        bottom.setGravity(Gravity.CENTER);

        bottom.setBackgroundColor(
                Color.rgb(12, 13, 22));

        // LATEST PHOTO THUMBNAIL

        galleryPreview = new ImageView(this);

        galleryPreview.setImageResource(
                android.R.drawable.ic_menu_gallery);

        galleryPreview.setColorFilter(WHITE);

        galleryPreview.setScaleType(
                ImageView.ScaleType.CENTER_CROP);

        galleryPreview.setBackground(
                shape(Color.rgb(35, 35, 42),
                        100, 2, Color.GRAY));

        galleryPreview.setClipToOutline(true);

        bottom.addView(galleryPreview,
                new LinearLayout.LayoutParams(
                        dp(64), dp(64)));

        galleryPreview.setOnClickListener(v -> {

            if (lastPhotoUri != null) {
                openImage(lastPhotoUri);
            } else {
                openGallery();
            }
        });

        ViewSpace(bottom);

        // ROUND CAPTURE BUTTON

        FrameLayout shutter = new FrameLayout(this);

        shutter.setBackground(
                shape(Color.TRANSPARENT,
                        100, 4, WHITE));

        android.view.View inner =
                new android.view.View(this);

        inner.setBackground(
                shape(WHITE, 100, 0, WHITE));

        FrameLayout.LayoutParams innerParams =
                new FrameLayout.LayoutParams(
                        dp(76), dp(76),
                        Gravity.CENTER);

        shutter.addView(inner, innerParams);

        bottom.addView(shutter,
                new LinearLayout.LayoutParams(
                        dp(100), dp(100)));

        shutter.setOnClickListener(
                v -> takePhoto());

        ViewSpace(bottom);

        // SWITCH CAMERA

        TextView switchCamera =
                circleButton("↻", 34);

        bottom.addView(switchCamera,
                new LinearLayout.LayoutParams(
                        dp(64), dp(64)));

        switchCamera.setOnClickListener(
                v -> switchCamera());

        root.addView(bottom,
                new LinearLayout.LayoutParams(
                        -1, dp(125)));

        setContentView(root);
    }

    private void ViewSpace(LinearLayout parent) {

        android.view.View space =
                new android.view.View(this);

        parent.addView(space,
                new LinearLayout.LayoutParams(
                        0, 1, 1));
    }

    private TextView circleButton(
            String symbol, int size) {

        TextView button =
                text(symbol, size, WHITE);

        button.setBackground(
                shape(Color.rgb(28, 29, 38),
                        100, 2, Color.GRAY));

        return button;
    }

    // START CAMERA

    private void startCamera() {

        statusText.setText(
                "● CAMERA STARTING");

        ListenableFuture<ProcessCameraProvider> future =
                ProcessCameraProvider.getInstance(this);

        future.addListener(() -> {

            try {

                cameraProvider = future.get();
                bindCamera();

            } catch (ExecutionException |
                     InterruptedException e) {

                statusText.setText(
                        "CAMERA ERROR");

                Toast.makeText(
                        this,
                        e.getMessage(),
                        Toast.LENGTH_LONG).show();
            }

        }, ContextCompat.getMainExecutor(this));
    }

    // BIND CAMERA

    private void bindCamera() {

        if (cameraProvider == null) return;

        try {

            Preview preview =
                    new Preview.Builder().build();

            preview.setSurfaceProvider(
                    previewView.getSurfaceProvider());

            imageCapture =
                    new ImageCapture.Builder()
                            .setCaptureMode(
                                    ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                            .setJpegQuality(jpegQuality)
                            .build();

            CameraSelector selector =
                    new CameraSelector.Builder()
                            .requireLensFacing(lensFacing)
                            .build();

            cameraProvider.unbindAll();

            camera = cameraProvider.bindToLifecycle(
                    this,
                    selector,
                    preview,
                    imageCapture
            );

            cameraReady = true;
            currentZoom = 1f;

            camera.getCameraInfo()
                    .getZoomState()
                    .observe(this, state -> {

                        if (state != null) {

                            maxZoom =
                                    state.getMaxZoomRatio();

                            updateZoomUI();
                        }
                    });

            camera.getCameraControl()
                    .setZoomRatio(1f);

            statusText.setText(
                    "● CAMERA READY");

        } catch (Exception e) {

            cameraReady = false;

            statusText.setText(
                    "CAMERA ERROR");

            Toast.makeText(
                    this,
                    "Camera unavailable: " +
                            e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    // ZOOM

    private void changeZoom(float value) {

        if (camera == null || !cameraReady)
            return;

        currentZoom = Math.max(
                1f,
                Math.min(value, maxZoom));

        camera.getCameraControl()
                .setZoomRatio(currentZoom);

        updateZoomUI();
    }

    private void updateZoomUI() {

        if (zoomText != null) {

            zoomText.setText(
                    String.format(
                            Locale.US,
                            "%.1fx",
                            currentZoom));
        }

        if (zoomBar != null && maxZoom > 1f) {

            int progress = (int) (
                    (currentZoom - 1f) /
                            (maxZoom - 1f) * 100);

            zoomBar.setProgress(progress);
        }
    }

    // SWITCH CAMERA

    private void switchCamera() {

        if (cameraProvider == null)
            return;

        int newFacing =
                lensFacing ==
                        CameraSelector.LENS_FACING_BACK
                        ? CameraSelector.LENS_FACING_FRONT
                        : CameraSelector.LENS_FACING_BACK;

        boolean available =
                getPackageManager().hasSystemFeature(
                        newFacing ==
                                CameraSelector.LENS_FACING_BACK
                                ? PackageManager.FEATURE_CAMERA_ANY
                                : PackageManager.FEATURE_CAMERA_FRONT);

        if (!available) {

            Toast.makeText(
                    this,
                    "Camera not available",
                    Toast.LENGTH_SHORT).show();

            return;
        }

        lensFacing = newFacing;

        currentZoom = 1f;

        bindCamera();
    }

    // TAKE PHOTO

    private void takePhoto() {

        if (imageCapture == null || !cameraReady) {

            Toast.makeText(
                    this,
                    "Camera is not ready",
                    Toast.LENGTH_SHORT).show();

            return;
        }

        statusText.setText(
                "● CAPTURING...");

        try {
            shutterSound.play(
                    MediaActionSound.SHUTTER_CLICK);
        } catch (Exception ignored) {}

        String filename =
                "Sphere360_" +
                        new SimpleDateFormat(
                                "yyyyMMdd_HHmmss",
                                Locale.US)
                                .format(new Date());

        ContentValues values =
                new ContentValues();

        values.put(
                MediaStore.Images.Media.DISPLAY_NAME,
                filename + ".jpg");

        values.put(
                MediaStore.Images.Media.MIME_TYPE,
                "image/jpeg");

        values.put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "Pictures/Sphere360");

        ImageCapture.OutputFileOptions options =
                new ImageCapture.OutputFileOptions.Builder(
                        getContentResolver(),
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        values
                ).build();

        imageCapture.takePicture(
                options,
                ContextCompat.getMainExecutor(this),

                new ImageCapture.OnImageSavedCallback() {

                    @Override
                    public void onImageSaved(
                            @NonNull ImageCapture.OutputFileResults result) {

                        lastPhotoUri = result.getSavedUri();

                        if (lastPhotoUri != null &&
                                galleryPreview != null) {

                            galleryPreview.setImageURI(
                                    lastPhotoUri);

                            galleryPreview.clearColorFilter();
                        }

                        statusText.setText(
                                "● CAMERA READY");

                        Toast.makeText(
                                MainActivity.this,
                                "Photo saved to Gallery!",
                                Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(
                            @NonNull ImageCaptureException error) {

                        statusText.setText(
                                "● CAPTURE FAILED");

                        Toast.makeText(
                                MainActivity.this,
                                error.getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    // OPEN SELECTED IMAGE

    private void openImage(Uri uri) {

        try {

            Intent intent =
                    new Intent(Intent.ACTION_VIEW);

            intent.setDataAndType(
                    uri, "image/*");

            intent.addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION);

            startActivity(intent);

        } catch (Exception e) {

            Toast.makeText(
                    this,
                    "Cannot open image",
                    Toast.LENGTH_SHORT).show();
        }
    }

    // OPEN GALLERY

    private void openGallery() {

        Intent intent =
                new Intent(Intent.ACTION_GET_CONTENT);

        intent.setType("image/*");

        intent.addCategory(
                Intent.CATEGORY_OPENABLE);

        try {

            startActivityForResult(
                    intent,
                    GALLERY_REQUEST);

        } catch (Exception e) {

            Toast.makeText(
                    this,
                    "Gallery not available",
                    Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(
            int requestCode,
            int resultCode,
            Intent data) {

        super.onActivityResult(
                requestCode,
                resultCode,
                data);

        if (requestCode == GALLERY_REQUEST &&
                resultCode == RESULT_OK &&
                data != null) {

            Uri uri = data.getData();

            if (uri != null) {
                openImage(uri);
            }
        }
    }

    // SETTINGS

    private void showSettings() {

        String[] qualities = {
                "Standard - 80%",
                "High - 90%",
                "Maximum - 100%"
        };

        int selected =
                jpegQuality == 80 ? 0 :
                        jpegQuality == 90 ? 1 : 2;

        new AlertDialog.Builder(this)
                .setTitle("Photo Quality")
                .setSingleChoiceItems(
                        qualities,
                        selected,
                        (dialog, which) -> {

                            if (which == 0)
                                jpegQuality = 80;

                            if (which == 1)
                                jpegQuality = 90;

                            if (which == 2)
                                jpegQuality = 100;

                            dialog.dismiss();

                            if (cameraProvider != null) {
                                bindCamera();
                            }

                            Toast.makeText(
                                    this,
                                    "Quality updated",
                                    Toast.LENGTH_SHORT).show();
                        })
                .setNegativeButton(
                        "CLOSE", null)
                .show();
    }

    // PERMISSION

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            @NonNull String[] permissions,
            @NonNull int[] grantResults) {

        super.onRequestPermissionsResult(
                requestCode,
                permissions,
                grantResults);

        if (requestCode == CAMERA_PERMISSION) {

            if (grantResults.length > 0 &&
                    grantResults[0] ==
                            PackageManager.PERMISSION_GRANTED) {

                startCamera();

            } else {

                statusText.setText(
                        "CAMERA PERMISSION REQUIRED");
            }
        }
    }

    // RELEASE SOUND

    @Override
    protected void onDestroy() {

        super.onDestroy();

        if (shutterSound != null) {
            shutterSound.release();
        }
    }
    }
