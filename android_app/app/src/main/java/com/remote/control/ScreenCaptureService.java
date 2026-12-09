package com.remote.control;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.WindowManager;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okio.ByteString;

public class ScreenCaptureService extends Service {
    private MediaProjection mediaProjection;
    private VirtualDisplay virtualDisplay;
    private ImageReader imageReader;
    private WebSocket webSocket;
    private int width = 360;
    private int height = 720;
    private int density;
    private long lastFrameTime = 0;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        createNotificationChannel();
        Notification notification = new Notification.Builder(this, "ScreenCastChannel")
                .setContentTitle("PC Remote Control চালু আছে")
                .setContentText("পিসি থেকে ফোন কন্ট্রোল হচ্ছে...")
                .setSmallIcon(android.R.drawable.ic_menu_share)
                .build();
        startForeground(1, notification);

        String pcIp = intent.getStringExtra("PC_IP");
        int resultCode = intent.getIntExtra("RESULT_CODE", -1);
        Intent data = intent.getParcelableExtra("DATA");

        DisplayMetrics metrics = new DisplayMetrics();
        WindowManager wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        wm.getDefaultDisplay().getRealMetrics(metrics);
        density = metrics.densityDpi;
        
        // ফাস্ট স্ট্রিমিংয়ের জন্য রেজোলিউশন অপ্টিমাইজ করা হয়েছে
        float ratio = (float) metrics.heightPixels / metrics.widthPixels;
        width = 400;
        height = (int) (width * ratio);

        connectWebSocket(pcIp);

        MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        mediaProjection = mpm.getMediaProjection(resultCode, data);
        startCapture();

        return START_NOT_STICKY;
    }

    private void connectWebSocket(String ip) {
        OkHttpClient client = new OkHttpClient();
        Request request = new Request.Builder().url("ws://" + ip + ":8765").build();
        webSocket = client.newWebSocket(request, new WebSocketListener() {
            @Override
            public void onOpen(WebSocket ws, okhttp3.Response response) {
                ws.send("PHONE_CONNECTED");
            }

            @Override
            public void onMessage(WebSocket ws, String text) {
                try {
                    JSONObject json = new JSONObject(text);
                    String type = json.getString("type");
                    if (RemoteAccessibilityService.instance != null) {
                        if ("TAP".equals(type)) {
                            float x = (float) json.getDouble("x");
                            float y = (float) json.getDouble("y");
                            RemoteAccessibilityService.instance.performTap(x, y);
                        } else if ("SWIPE".equals(type)) {
                            float x1 = (float) json.getDouble("x1");
                            float y1 = (float) json.getDouble("y1");
                            float x2 = (float) json.getDouble("x2");
                            float y2 = (float) json.getDouble("y2");
                            RemoteAccessibilityService.instance.performSwipe(x1, y1, x2, y2);
                        } else if ("GLOBAL".equals(type)) {
                            RemoteAccessibilityService.instance.triggerGlobalAction(json.getString("action"));
                        }
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        });
    }

    private void startCapture() {
        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2);
        virtualDisplay = mediaProjection.createVirtualDisplay("ScreenCapture",
                width, height, density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader.getSurface(), null, null);

        imageReader.setOnImageAvailableListener(reader -> {
            long now = System.currentTimeMillis();
            if (now - lastFrameTime < 80) { // ~12 FPS কন্ট্রোল ও স্মুথনেসের জন্য
                Image img = reader.acquireLatestImage();
                if (img != null) img.close();
                return;
            }
            lastFrameTime = now;

            Image image = reader.acquireLatestImage();
            if (image != null) {
                Image.Plane[] planes = image.getPlanes();
                ByteBuffer buffer = planes[0].getBuffer();
                int pixelStride = planes[0].getPixelStride();
                int rowStride = planes[0].getRowStride();
                int rowPadding = rowStride - pixelStride * width;

                Bitmap bitmap = Bitmap.createBitmap(width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888);
                bitmap.copyPixelsFromBuffer(buffer);
                Bitmap croppedBitmap = Bitmap.createBitmap(bitmap, 0, 0, width, height);

                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                croppedBitmap.compress(Bitmap.CompressFormat.JPEG, 50, baos);
                byte[] jpegData = baos.toByteArray();

                if (webSocket != null) {
                    webSocket.send(ByteString.of(jpegData));
                }

                bitmap.recycle();
                croppedBitmap.recycle();
                image.close();
            }
        }, new Handler(Looper.getMainLooper()));
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel("ScreenCastChannel", "Remote Control", NotificationManager.IMPORTANCE_LOW);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
