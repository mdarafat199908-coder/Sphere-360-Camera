package com.sphere360.camera;

import android.Manifest;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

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
    private ImageCapture imageCapture;
    private TextView captureButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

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

    private void createInterface() {

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(15, 18, 28));
        root.setPadding(8, 8, 8, 12);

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

        previewParams.setMargins(0, 0, 0, 8);

        statusText = new TextView(this);
        statusText.setText("Starting camera...");
        statusText.setTextSize(15);
        statusText.setTextColor(Color.GREEN);
        statusText.setGravity(Gravity.CENTER);
        statusText.setPadding(0, 8, 0, 8);

        // Circular shutter button
        captureButton = new TextView(this);
        captureButton.setText("");
        captureButton.setGravity(Gravity.CENTER);
        captureButton.setEnabled(false);
        captureButton.setContentDescription("Take Photo");

        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(Color.WHITE);
        circle.setStroke(7, Color.rgb(105, 65, 220));

        captureButton.setBackground(circle);

        captureButton.setElevation(8);

        captureButton.setOnClickListener(v -> takePhoto());

        LinearLayout buttonContainer = new LinearLayout(this);
        buttonContainer.setGravity(Gravity.CENTER);
        buttonContainer.setPadding(0, 8, 0, 8);

        buttonContainer.addView(
                captureButton,
                new LinearLayout.LayoutParams(76, 76)
        );

        root.addView(previewView, previewParams);
        root.addView(statusText);
        root.addView(buttonContainer);

        setContentView(root);
    }

    private void startCamera() {

        statusText.setText("Starting camera...");

        ListenableFuture<ProcessCameraProvider> future =
                ProcessCameraProvider.getInstance(this);

        future.addListener(() -> {

            try {
                ProcessCameraProvider provider = future.get();

                Preview preview = new Preview.Builder().build();

                preview.setSurfaceProvider(
                        previewView.getSurfaceProvider()
                );

                imageCapture = new ImageCapture.Builder()
                        .setCaptureMode(
                                ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
                        )
                        .build();

                CameraSelector selector =
                        CameraSelector.DEFAULT_BACK_CAMERA;

                provider.unbindAll();

                provider.bindToLifecycle(
                        this,
                        selector,
                        preview,
                        imageCapture
                );

                statusText.setText("● CAMERA READY");
                captureButton.setEnabled(true);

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
                                Toast.LENGTH_LONG
                        ).show();
                    }

                    @Override
                    public void onError(
                            @NonNull ImageCaptureException error) {

                        statusText.setText("Photo capture failed");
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

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            @NonNull String[] permissions,
            @NonNull int[] grantResults) {

        super.onRequestPermissionsResult(
                requestCode, permissions, grantResults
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
    }
