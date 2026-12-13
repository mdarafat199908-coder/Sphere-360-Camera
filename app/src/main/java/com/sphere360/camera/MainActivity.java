
package com.sphere360.camera;

import android.Manifest;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.widget.Button;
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
    private Button captureButton;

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
        root.setPadding(12, 15, 12, 12);

        TextView title = new TextView(this);
        title.setText("SPHERE 360");
        title.setTextSize(27);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 10, 0, 5);

        TextView subtitle = new TextView(this);
        subtitle.setText("Spherical Panorama Camera");
        subtitle.setTextSize(15);
        subtitle.setTextColor(Color.LTGRAY);
        subtitle.setGravity(Gravity.CENTER);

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

        previewParams.setMargins(0, 15, 0, 10);

        statusText = new TextView(this);
        statusText.setText("Starting camera...");
        statusText.setTextSize(16);
        statusText.setTextColor(Color.GREEN);
        statusText.setGravity(Gravity.CENTER);
        statusText.setPadding(0, 10, 0, 10);

        captureButton = new Button(this);
        captureButton.setText("TAKE PHOTO");
        captureButton.setTextSize(18);
        captureButton.setTextColor(Color.WHITE);
        captureButton.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                        Color.rgb(105, 65, 220)
                )
        );

        captureButton.setOnClickListener(v -> takePhoto());

        root.addView(title);
        root.addView(subtitle);
        root.addView(previewView, previewParams);
        root.addView(statusText);

        root.addView(captureButton,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        60
                ));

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
