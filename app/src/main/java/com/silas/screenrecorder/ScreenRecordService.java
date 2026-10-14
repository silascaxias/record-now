package com.silas.screenrecorder;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.Toast;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class ScreenRecordService extends Service implements RecorderEngine.Listener {
    private static final String INTERNAL_PERMISSION = "com.silas.screenrecorder.permission.INTERNAL";
    static final String ACTION_START = "com.silas.screenrecorder.START";
    static final String ACTION_STOP = "com.silas.screenrecorder.STOP";
    static final String ACTION_PAUSE = "com.silas.screenrecorder.PAUSE";
    static final String ACTION_RESUME = "com.silas.screenrecorder.RESUME";
    static final String ACTION_STATE = "com.silas.screenrecorder.STATE";
    static final String EXTRA_RESULT_CODE = "resultCode";
    static final String EXTRA_RESULT_DATA = "resultData";
    static final String EXTRA_QUALITY = "quality";
    static final String EXTRA_AUDIO_MODE = "audioMode";
    static final String EXTRA_OVERLAY = "overlay";

    private static final String CHANNEL = "recording";
    private static final int NOTIFICATION_ID = 41;
    private static volatile boolean recording;
    private static volatile boolean paused;

    private RecorderEngine engine;
    private OverlayButton overlayButton;

    static Intent command(Context context, String action) {
        return new Intent(context, ScreenRecordService.class).setAction(action);
    }

    static boolean isRecording() { return recording; }
    static boolean isPaused() { return paused; }

    static File recordingsDir(Context context) {
        File base = context.getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES);
        if (base == null) base = new File(context.getFilesDir(), "movies");
        File dir = new File(base, "Recordings");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || intent.getAction() == null) return START_NOT_STICKY;
        switch (intent.getAction()) {
            case ACTION_START: startRecording(intent); break;
            case ACTION_STOP: if (engine != null) engine.requestStop(); break;
            case ACTION_PAUSE: setPaused(true); break;
            case ACTION_RESUME: setPaused(false); break;
        }
        return START_NOT_STICKY;
    }

    private void startRecording(Intent intent) {
        if (recording) return;
        createChannel();
        int audioMode = intent.getIntExtra(EXTRA_AUDIO_MODE, RecorderEngine.AUDIO_NONE);
        beginForeground(audioMode);

        Intent token;
        if (Build.VERSION.SDK_INT >= 33) token = intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent.class);
        else token = intent.getParcelableExtra(EXTRA_RESULT_DATA);
        int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0);
        if (token == null || resultCode == 0) {
            failStart("Autorização de captura ausente.");
            return;
        }

        MediaProjectionManager manager = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        MediaProjection projection = manager.getMediaProjection(resultCode, token);
        if (projection == null) {
            failStart("O sistema recusou a projeção.");
            return;
        }

        int quality = intent.getIntExtra(EXTRA_QUALITY, 0);
        int[] size = captureSize(quality);
        int bitrate = quality == 0 ? 5_000_000 : quality == 1 ? 8_000_000 : 12_000_000;
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        File output = new File(recordingsDir(this), "gravacao_" + stamp + ".mp4");

        try {
            engine = new RecorderEngine(this, projection, output, size[0], size[1],
                    getResources().getDisplayMetrics().densityDpi, bitrate, audioMode, this);
            engine.start();
            recording = true;
            paused = false;
            if (intent.getBooleanExtra(EXTRA_OVERLAY, false)
                    && Settings.canDrawOverlays(this)) {
                overlayButton = new OverlayButton(this);
                overlayButton.show();
            }
            notifyState();
        } catch (Throwable error) {
            if (engine != null) engine.abortStart(); else projection.stop();
            engine = null;
            if (output.exists()) output.delete();
            failStart("Falha ao iniciar: " + error.getMessage());
        }
    }

    private int[] captureSize(int quality) {
        DisplayMetrics metrics = new DisplayMetrics();
        WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        wm.getDefaultDisplay().getRealMetrics(metrics);
        int width = metrics.widthPixels;
        int height = metrics.heightPixels;
        int max = quality == 0 ? 1280 : quality == 1 ? 1920 : Math.max(width, height);
        int longest = Math.max(width, height);
        if (longest > max) {
            float scale = max / (float) longest;
            width = Math.round(width * scale);
            height = Math.round(height * scale);
        }
        width -= width % 2;
        height -= height % 2;
        return new int[]{Math.max(width, 2), Math.max(height, 2)};
    }

    private void setPaused(boolean value) {
        if (engine == null || !recording) return;
        engine.setPaused(value);
        paused = value;
        updateNotification();
        notifyState();
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL,
                    "Gravação de tela", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Controles da gravação em andamento");
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
    }

    private void beginForeground(int audioMode) {
        Notification notification = notification(false);
        if (Build.VERSION.SDK_INT >= 29) {
            int types = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION;
            if (audioMode != RecorderEngine.AUDIO_NONE && Build.VERSION.SDK_INT >= 30) {
                types |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
            }
            startForeground(NOTIFICATION_ID, notification, types);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private Notification notification(boolean isPaused) {
        PendingIntent open = PendingIntent.getActivity(this, 1,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        String toggleAction = isPaused ? ACTION_RESUME : ACTION_PAUSE;
        String toggleLabel = isPaused ? "Retomar" : "Pausar";
        PendingIntent toggle = PendingIntent.getService(this, 2, command(this, toggleAction),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop = PendingIntent.getService(this, 3, command(this, ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        return builder
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle(isPaused ? "Gravação pausada" : "Gravando a tela")
                .setContentText("O arquivo fica somente neste dispositivo")
                .setOngoing(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .setContentIntent(open)
                .addAction(new Notification.Action.Builder(null, toggleLabel, toggle).build())
                .addAction(new Notification.Action.Builder(null, "Parar", stop).build())
                .build();
    }

    private void updateNotification() {
        getSystemService(NotificationManager.class).notify(NOTIFICATION_ID, notification(paused));
    }

    private void failStart(String message) {
        recording = false;
        paused = false;
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        removeForeground();
        stopSelf();
        notifyState();
    }

    private void notifyState() {
        sendBroadcast(new Intent(ACTION_STATE).setPackage(getPackageName()), INTERNAL_PERMISSION);
    }

    @Override
    public void onFinished(File output, Throwable error) {
        recording = false;
        paused = false;
        engine = null;
        if (overlayButton != null) { overlayButton.hide(); overlayButton = null; }
        if (error != null || !output.exists() || output.length() == 0) {
            output.delete();
            Toast.makeText(this, "A gravação falhou" + (error == null ? "." : ": " + error.getMessage()),
                    Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, "Gravação salva: " + output.getName(), Toast.LENGTH_LONG).show();
        }
        notifyState();
        removeForeground();
        stopSelf();
    }

    @SuppressWarnings("deprecation")
    private void removeForeground() {
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE);
        else stopForeground(true);
    }

    @Override public void onProjectionStopped() { }

    @Override public void onDestroy() {
        if (engine != null) engine.requestStop();
        if (overlayButton != null) overlayButton.hide();
        super.onDestroy();
    }

    private final class OverlayButton implements View.OnTouchListener {
        private final WindowManager manager;
        private final Button view;
        private final WindowManager.LayoutParams params;
        private int startX, startY;
        private float touchX, touchY;
        private boolean moved;

        OverlayButton(Context context) {
            manager = (WindowManager) context.getSystemService(WINDOW_SERVICE);
            view = new Button(context);
            view.setText("■");
            view.setTextSize(22);
            view.setContentDescription("Parar gravação");
            int type = Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
            params = new WindowManager.LayoutParams(dp(60), dp(60), type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT);
            params.gravity = Gravity.TOP | Gravity.START;
            params.x = dp(16);
            params.y = dp(120);
            view.setOnTouchListener(this);
            view.setOnClickListener(v -> { if (engine != null) engine.requestStop(); });
        }

        void show() { manager.addView(view, params); }
        void hide() { try { manager.removeView(view); } catch (Exception ignored) { } }

        @Override public boolean onTouch(View ignored, MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    startX = params.x; startY = params.y;
                    touchX = event.getRawX(); touchY = event.getRawY(); moved = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    int dx = Math.round(event.getRawX() - touchX);
                    int dy = Math.round(event.getRawY() - touchY);
                    moved |= Math.abs(dx) > dp(4) || Math.abs(dy) > dp(4);
                    params.x = startX + dx; params.y = startY + dy;
                    manager.updateViewLayout(view, params);
                    return true;
                case MotionEvent.ACTION_UP:
                    if (!moved) view.performClick();
                    return true;
                default: return false;
            }
        }
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
