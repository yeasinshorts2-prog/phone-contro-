package com.remote.control;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {
    private static final int REQUEST_MEDIA_PROJECTION = 1001;
    private MediaProjectionManager projectionManager;
    private EditText etIpAddress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        etIpAddress = findViewById(R.id.etIpAddress);
        Button btnAccessibility = findViewById(R.id.btnAccessibility);
        Button btnStart = findViewById(R.id.btnStart);

        projectionManager = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);

        btnAccessibility.setOnClickListener(v -> {
            Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            startActivity(intent);
            Toast.makeText(this, "তালিকা থেকে 'PC Remote Control' অন করুন", Toast.LENGTH_LONG).show();
        });

        btnStart.setOnClickListener(v -> {
            String ip = etIpAddress.getText().toString().trim();
            if (ip.isEmpty()) {
                Toast.makeText(this, "আগে পিসির IP অ্যাড্রেস লিখুন!", Toast.LENGTH_SHORT).show();
                return;
            }
            if (RemoteAccessibilityService.instance == null) {
                Toast.makeText(this, "দয়া করে আগে Accessibility পারমিশন অন করুন!", Toast.LENGTH_LONG).show();
                return;
            }
            startActivityForResult(projectionManager.createScreenCaptureIntent(), REQUEST_MEDIA_PROJECTION);
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_MEDIA_PROJECTION && resultCode == Activity.RESULT_OK) {
            Intent serviceIntent = new Intent(this, ScreenCaptureService.class);
            serviceIntent.putExtra("PC_IP", etIpAddress.getText().toString().trim());
            serviceIntent.putExtra("RESULT_CODE", resultCode);
            serviceIntent.putExtra("DATA", data);
            startForegroundService(serviceIntent);
            Toast.makeText(this, "সার্ভারের সাথে যুক্ত হচ্ছে...", Toast.LENGTH_SHORT).show();
        }
    }
}
