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
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.app.AlertDialog;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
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
import java.util.Locale;
import java.util.concurrent.ExecutionException;

public class MainActivity extends AppCompatActivity {

    private static final int CAMERA_PERMISSION = 100;

    private PreviewView previewView;
    private TextView statusText;
    private TextView captureButton;

    private ImageCapture imageCapture;
    private ProcessCameraProvider cameraProvider;
    private MediaActionSound shutterSound;

    private boolean frontCamera = false;

    private final int[] qualities = {100, 95, 90, 85};
    private int selectedQuality = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        createInterface();

        shutterSound = new MediaActionSound();
        shutterSound.load(MediaActionSound.SHUTTER_CLICK);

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

    private int dp(float value) {
        return (int) (value *
                getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable roundedBackground(
            int color, int radius) {

        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));

        return drawable;
    }

    private TextView makeTopButton(String text) {

        TextView button = new TextView(this);

        button.setText(text);
        button.setTextColor(Color.WHITE);
        button.setTextSize(14);
        button.setGravity(Gravity.CENTER);
        button.setBackground(
                roundedBackground(Color.rgb(42, 45, 60), 22)
        );

        button.setPadding(dp(8), dp(10), dp(8), dp(10));

        return button;
    }

    private void createInterface() {

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(15, 18, 28));
        root.setPadding(dp(8), dp(8), dp(8), dp(8));

        // TOP TOOLBAR

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);

        TextView settingsButton = makeTopButton("⚙ Settings");
        TextView galleryButton = makeTopButton("▣ Gallery");
        TextView switchButton = makeTopButton("↻ Switch");

        LinearLayout.LayoutParams topParams =
                new LinearLayout.LayoutParams(
                        0,
                        dp(48),
                        1
                );

        topParams.setMargins(dp(3), 0, dp(3), 0);

        toolbar.addView(settingsButton, topParams);
        toolbar.addView(galleryButton, topParams);
        toolbar.addView(switchButton, topParams);

        settingsButton.setOnClickListener(v -> showSettings());
        galleryButton.setOnClickListener(v -> openGallery());
        switchButton.setOnClickListener(v -> switchCamera());

        // CAMERA PREVIEW

        previewView = new PreviewView(this);

        previewView.setImplementationMode(
                PreviewView.ImplementationMode.COMPATIBLE
        );

        LinearLayout.LayoutParams previewParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        0,
                        1
                );

        previewParams.setMargins(0, dp(8), 0, dp(5));

        // CAMERA STATUS

        statusText = new TextView(this);

        statusText.setText("Starting camera...");
        statusText.setTextColor(Color.GREEN);
        statusText.setTextSize(15);
        statusText.setGravity(Gravity.CENTER);
        statusText.setPadding(0, dp(8), 0, dp(8));

        // ROUND SHUTTER BUTTON

        captureButton = new TextView(this);

        captureButton.setGravity(Gravity.CENTER);
        captureButton.setEnabled(false);
        captureButton.setContentDescription("Take Photo");

        GradientDrawable shutter = new GradientDrawable();
        shutter.setShape(GradientDrawable.OVAL);
        shutter.setColor(Color.WHITE);
        shutter.setStroke(dp(5), Color.rgb(105, 65, 220));

        captureButton.setBackground(shutter);
        captureButton.setElevation(dp(8));

        captureButton.setOnClickListener(v -> takePhoto());

        LinearLayout buttonContainer = new LinearLayout(this);
        buttonContainer.setGravity(Gravity.CENTER);
        buttonContainer.setPadding(0, dp(4), 0, dp(4));

        // 2 cm approximately 126 dp

        buttonContainer.addView(
                captureButton,
                new LinearLayout.LayoutParams(
                        dp(126),
                        dp(126)
                )
        );

        root.addView(toolbar);
        root.addView(previewView, previewParams);
        root.addView(statusText);
        root.addView(buttonContainer);

        setContentView(root);
    }

    // START CAMERA

    private void startCamera() {

        statusText.setText("Starting camera...");

        ListenableFuture<ProcessCameraProvider> future =
                ProcessCameraProvider.getInstance(this);

        future.addListener(() -> {

            try {

                cameraProvider = future.get();
                bindCamera();

            } catch (ExecutionException | InterruptedException e) {

                statusText.setText("Camera error");

                Toast.makeText(
                        this,
                        e.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }

        }, ContextCompat.getMainExecutor(this));
    }

    // BIND CAMERA

    private void bindCamera() {

        if (cameraProvider == null) return;

        try {

            Preview preview = new Preview.Builder().build();

            preview.setSurfaceProvider(
                    previewView.getSurfaceProvider()
            );

            imageCapture = new ImageCapture.Builder()
                    .setCaptureMode(
                            ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
                    )
                    .setJpegQuality(qualities[selectedQuality])
                    .build();

            CameraSelector selector = frontCamera
                    ? CameraSelector.DEFAULT_FRONT_CAMERA
                    : CameraSelector.DEFAULT_BACK_CAMERA;

            cameraProvider.unbindAll();

            cameraProvider.bindToLifecycle(
                    this,
                    selector,
                    preview,
                    imageCapture
            );

            statusText.setText("● CAMERA READY");
            captureButton.setEnabled(true);
            captureButton.setAlpha(1f);

        } catch (Exception e) {

            statusText.setText("Camera unavailable");

            captureButton.setEnabled(false);

            Toast.makeText(
                    this,
                    e.getMessage(),
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    // CAMERA SWITCH

    private void switchCamera() {

        frontCamera = !frontCamera;

        if (cameraProvider != null) {
            bindCamera();
        }
    }

    // SETTINGS

    private void showSettings() {

        String[] options = {
                "100% - Maximum quality",
                "95% - High quality",
                "90% - Good quality",
                "85% - Smaller file"
        };

        new AlertDialog.Builder(this)
                .setTitle("Photo Quality")
                .setSingleChoiceItems(
                        options,
                        selectedQuality,
                        (dialog, which) -> {

                            selectedQuality = which;

                            if (cameraProvider != null) {
                                bindCamera();
                            }

                            Toast.makeText(
                                    this,
                                    "Quality: " +
                                    qualities[selectedQuality] + "%",
                                    Toast.LENGTH_SHORT
                            ).show();

                            dialog.dismiss();
                        }
                )
                .setNegativeButton("Cancel", null)
                .show();
    }

    // OPEN GALLERY

    private void openGallery() {

        try {

            Intent intent = new Intent(Intent.ACTION_VIEW);

            intent.setDataAndType(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    "image/*"
            );

            intent.addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
            );

            startActivity(intent);

        } catch (Exception e) {

            try {

                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.setType("image/*");
                startActivity(intent);

            } catch (Exception ex) {

                Toast.makeText(
                        this,
                        "Gallery not available",
                        Toast.LENGTH_SHORT
                ).show();
            }
        }
    }

    // TAKE PHOTO

    private void takePhoto() {

        if (imageCapture == null) {

            Toast.makeText(
                    this,
                    "Camera is not ready",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        captureButton.setEnabled(false);
        captureButton.setAlpha(0.5f);

        statusText.setText("Taking photo...");

        shutterSound.play(
                MediaActionSound.SHUTTER_CLICK
        );

        String filename = "Sphere360_" +
                new SimpleDateFormat(
                        "yyyyMMdd_HHmmss",
                        Locale.US
                ).format(System.currentTimeMillis());

        ContentValues values = new ContentValues();

        values.put(
                MediaStore.Images.Media.DISPLAY_NAME,
                filename
        );

        values.put(
                MediaStore.Images.Media.MIME_TYPE,
                "image/jpeg"
        );

        values.put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "Pictures/Sphere360"
        );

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

                        statusText.setText("● CAMERA READY");

                        captureButton.setEnabled(true);
                        captureButton.setAlpha(1f);

                        Toast.makeText(
                                MainActivity.this,
                                "Photo saved to Gallery!",
                                Toast.LENGTH_SHORT
                        ).show();
                    }

                    @Override
                    public void onError(
                            @NonNull ImageCaptureException error) {

                        statusText.setText("Capture failed");

                        captureButton.setEnabled(true);
                        captureButton.setAlpha(1f);

                        Toast.makeText(
                                MainActivity.this,
                                error.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                }
        );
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
                grantResults
        );

        if (requestCode == CAMERA_PERMISSION) {

            if (grantResults.length > 0 &&
                    grantResults[0] == PackageManager.PERMISSION_GRANTED) {

                startCamera();

            } else {

                statusText.setText("Camera permission required");
            }
        }
    }

    @Override
    protected void onDestroy() {

        if (shutterSound != null) {
            shutterSound.release();
        }

        super.onDestroy();
    }
                }
