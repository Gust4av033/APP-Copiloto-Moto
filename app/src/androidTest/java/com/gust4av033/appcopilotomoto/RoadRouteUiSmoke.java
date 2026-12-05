package com.gust4av033.appcopilotomoto;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import java.io.File;
import java.io.FileOutputStream;

/** Real device captures of Compose with explicitly labelled UI-only fixtures. */
public final class RoadRouteUiSmoke {
    private static Bitmap captureWindow(Instrumentation instrumentation) throws Exception {
        if (android.os.Build.VERSION.SDK_INT < 34) throw new IllegalStateException("Window capture requires API 34+");
        java.util.concurrent.CountDownLatch ready = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.atomic.AtomicReference<Bitmap> image = new java.util.concurrent.atomic.AtomicReference<>();
        instrumentation.runOnMainSync(() -> {
            android.view.View focused = null;
            for (android.view.View view : android.view.inspector.WindowInspector.getGlobalWindowViews())
                if (view.hasWindowFocus()) focused = view;
            if (focused == null) throw new IllegalStateException("No focused APP window");
            android.view.PixelCopy.request(android.view.PixelCopy.Request.Builder.ofWindow(focused).build(), Runnable::run,
                result -> { if (result.getStatus() == android.view.PixelCopy.SUCCESS) image.set(result.getBitmap()); ready.countDown(); });
        });
        if (!ready.await(15, java.util.concurrent.TimeUnit.SECONDS) || image.get() == null)
            throw new IllegalStateException("APP window capture failed");
        return image.get();
    }
    private static android.view.accessibility.AccessibilityNodeInfo findText(
            android.view.accessibility.AccessibilityNodeInfo node, String text) {
        if (node == null) return null;
        if (text.contentEquals(node.getText() == null ? "" : node.getText())) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            android.view.accessibility.AccessibilityNodeInfo found = findText(node.getChild(i), text);
            if (found != null) return found;
        }
        return null;
    }
    public static void run(Instrumentation instrumentation) {
        Bundle result = new Bundle();
        Activity activity = null;
        try {
            for (boolean dark : new boolean[]{true, false}) for (float scale : new float[]{1f, 2f}) {
                Intent intent = new Intent().setComponent(new ComponentName(instrumentation.getTargetContext().getPackageName(),
                    "com.gust4av033.appcopilotomoto.RoadRouteCaptureActivity"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("dark", dark).putExtra("scale", scale);
                activity = instrumentation.startActivitySync(intent);
                instrumentation.waitForIdleSync();
                Thread.sleep(1200);
                Bitmap screen = captureWindow(instrumentation);
                if (screen == null) throw new IllegalStateException("No screenshot");
                String name = "road-controls-" + (dark ? "night" : "day") + "-" + (scale == 2f ? "200" : "100") + ".png";
                try (FileOutputStream file = new FileOutputStream(new File(activity.getExternalFilesDir(null), name))) {
                    screen.compress(Bitmap.CompressFormat.PNG, 100, file);
                }
                screen.recycle();
                boolean clicked = false;
                // Compose publishes its virtual tree after UiAutomation connects; wait for that tree.
                for (int attempt = 0; attempt < 20 && !clicked; attempt++) {
                    android.view.accessibility.AccessibilityNodeInfo root = instrumentation.getUiAutomation().getRootInActiveWindow();
                    android.view.accessibility.AccessibilityNodeInfo clickable = findText(root, "Configurar motor propio");
                    while (clickable != null && !clickable.isClickable()) clickable = clickable.getParent();
                    if (clickable != null && clickable.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)) { clicked = true; break; }
                    Thread.sleep(150);
                }
                if (!clicked) throw new IllegalStateException("Configure control unreachable");
                instrumentation.waitForIdleSync();
                Thread.sleep(1000);
                Bitmap dialog = captureWindow(instrumentation);
                if (dialog == null) throw new IllegalStateException("No configuration screenshot");
                try (FileOutputStream file = new FileOutputStream(new File(activity.getExternalFilesDir(null), name.replace("controls", "configuration")))) {
                    dialog.compress(Bitmap.CompressFormat.PNG, 100, file);
                }
                dialog.recycle();
                final Activity target = activity;
                instrumentation.runOnMainSync(target::finish);
                activity = null;
            }
            result.putString("stream", "Eight real-device UI captures: controls and configuration, dark/light, font 100/200%. Configure reachable. UI fixture only; no GPS, route service or audio started.\n");
            instrumentation.finish(Activity.RESULT_OK, result);
        } catch (Throwable failure) {
            if (activity != null) { final Activity target = activity; instrumentation.runOnMainSync(target::finish); }
            result.putString("stream", "Road UI capture FAILED: " + failure);
            instrumentation.finish(Activity.RESULT_CANCELED, result);
        }
    }
}
