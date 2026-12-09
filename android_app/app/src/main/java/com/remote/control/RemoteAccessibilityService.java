package com.remote.control;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.util.DisplayMetrics;
import android.view.accessibility.AccessibilityEvent;

public class RemoteAccessibilityService extends AccessibilityService {
    public static RemoteAccessibilityService instance;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {}

    @Override
    public void onInterrupt() {}

    public void performTap(float normX, float normY) {
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        float x = normX * metrics.widthPixels;
        float y = normY * metrics.heightPixels;

        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription.StrokeDescription stroke = new GestureDescription.StrokeDescription(path, 0, 50);
        GestureDescription.Builder builder = new GestureDescription.Builder();
        builder.addStroke(stroke);
        dispatchGesture(builder.build(), null, null);
    }

    public void performSwipe(float normX1, float normY1, float normX2, float normY2) {
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        float x1 = normX1 * metrics.widthPixels;
        float y1 = normY1 * metrics.heightPixels;
        float x2 = normX2 * metrics.widthPixels;
        float y2 = normY2 * metrics.heightPixels;

        Path path = new Path();
        path.moveTo(x1, y1);
        path.lineTo(x2, y2);
        GestureDescription.StrokeDescription stroke = new GestureDescription.StrokeDescription(path, 0, 300);
        GestureDescription.Builder builder = new GestureDescription.Builder();
        builder.addStroke(stroke);
        dispatchGesture(builder.build(), null, null);
    }

    public void triggerGlobalAction(String action) {
        if ("BACK".equals(action)) performGlobalAction(GLOBAL_ACTION_BACK);
        else if ("HOME".equals(action)) performGlobalAction(GLOBAL_ACTION_HOME);
        else if ("RECENTS".equals(action)) performGlobalAction(GLOBAL_ACTION_RECENTS);
    }
}
