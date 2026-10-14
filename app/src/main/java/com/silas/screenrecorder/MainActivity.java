package com.silas.screenrecorder;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.projection.MediaProjectionManager;
import android.media.projection.MediaProjectionConfig;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

public final class MainActivity extends Activity {
    private static final String INTERNAL_PERMISSION = "com.silas.screenrecorder.permission.INTERNAL";
    private static final int REQUEST_CAPTURE = 10;
    private static final int REQUEST_AUDIO = 11;

    private Spinner resolution;
    private Spinner audio;
    private CheckBox overlay;
    private TextView status;
    private boolean pendingCapture;

    private final BroadcastReceiver stateReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { refreshStatus(); }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle(getString(R.string.app_name));
        setContentView(buildContent());
        requestNotificationPermission();
    }

    private View buildContent() {
        int pad = dp(20);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(pad, pad, pad, pad);

        TextView title = text("RecordNow", 28);
        title.setTextColor(Color.rgb(76, 29, 149));
        body.addView(title);
        TextView intro = text("Grave localmente, sem conta e sem enviar dados para servidores.", 16);
        intro.setPadding(0, dp(6), 0, dp(24));
        body.addView(intro);

        body.addView(text("Qualidade", 16));
        resolution = spinner(new String[]{"720p", "1080p", "Resolução da tela"});
        body.addView(resolution);

        body.addView(spacedLabel("Áudio"));
        audio = spinner(Build.VERSION.SDK_INT >= 29
                ? new String[]{"Sem áudio", "Microfone", "Áudio do dispositivo"}
                : new String[]{"Sem áudio", "Microfone"});
        body.addView(audio);

        overlay = new CheckBox(this);
        overlay.setText("Mostrar botão flutuante para parar");
        overlay.setPadding(0, dp(16), 0, dp(8));
        body.addView(overlay);

        status = text("Pronto", 16);
        status.setPadding(0, dp(12), 0, dp(12));
        body.addView(status);

        Button record = button("Iniciar gravação");
        record.setOnClickListener(v -> prepareCapture());
        body.addView(record);

        Button stop = button("Parar gravação atual");
        stop.setOnClickListener(v -> startService(ScreenRecordService.command(this, ScreenRecordService.ACTION_STOP)));
        body.addView(stop);

        Button gallery = button("Minhas gravações");
        gallery.setOnClickListener(v -> startActivity(new Intent(this, GalleryActivity.class)));
        body.addView(gallery);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        return scroll;
    }

    private void prepareCapture() {
        if (ScreenRecordService.isRecording()) {
            Toast.makeText(this, "Já existe uma gravação em andamento.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (audio.getSelectedItemPosition() > 0
                && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingCapture = true;
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_AUDIO);
            return;
        }
        if (overlay.isChecked() && !Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Autorize a sobreposição e toque em iniciar novamente.", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
            return;
        }
        requestScreenConsent();
    }

    private void requestScreenConsent() {
        MediaProjectionManager manager = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        Intent consent;
        if (Build.VERSION.SDK_INT >= 34) {
            consent = manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay());
        } else {
            consent = manager.createScreenCaptureIntent();
        }
        startActivityForResult(consent, REQUEST_CAPTURE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_CAPTURE) return;
        if (resultCode != RESULT_OK || data == null) {
            Toast.makeText(this, "Captura não autorizada.", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent start = ScreenRecordService.command(this, ScreenRecordService.ACTION_START)
                .putExtra(ScreenRecordService.EXTRA_RESULT_CODE, resultCode)
                .putExtra(ScreenRecordService.EXTRA_RESULT_DATA, data)
                .putExtra(ScreenRecordService.EXTRA_QUALITY, resolution.getSelectedItemPosition())
                .putExtra(ScreenRecordService.EXTRA_AUDIO_MODE, audio.getSelectedItemPosition())
                .putExtra(ScreenRecordService.EXTRA_OVERLAY, overlay.isChecked());
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(start); else startService(start);
        status.setText("Iniciando…");
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == REQUEST_AUDIO && pendingCapture) {
            pendingCapture = false;
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) requestScreenConsent();
            else Toast.makeText(this, "O modo de áudio selecionado precisa do microfone.", Toast.LENGTH_LONG).show();
        }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 12);
        }
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    @Override protected void onResume() {
        super.onResume();
        IntentFilter filter = new IntentFilter(ScreenRecordService.ACTION_STATE);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(stateReceiver, filter, INTERNAL_PERMISSION, null, RECEIVER_NOT_EXPORTED);
        } else {
            // Before API 33 there is no NOT_EXPORTED flag; a signature permission protects it.
            registerReceiver(stateReceiver, filter, INTERNAL_PERMISSION, null);
        }
        refreshStatus();
    }

    @Override protected void onPause() {
        unregisterReceiver(stateReceiver);
        super.onPause();
    }

    private void refreshStatus() {
        status.setText(ScreenRecordService.isRecording()
                ? (ScreenRecordService.isPaused() ? "Gravação pausada" : "Gravando agora")
                : "Pronto para gravar");
    }

    private TextView text(String value, int sp) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sp);
        return view;
    }

    private TextView spacedLabel(String value) {
        TextView view = text(value, 16);
        view.setPadding(0, dp(16), 0, 0);
        return view;
    }

    private Spinner spinner(String[] values) {
        Spinner view = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, values);
        view.setAdapter(adapter);
        return view;
    }

    private Button button(String value) {
        Button view = new Button(this);
        view.setText(value);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, dp(6), 0, dp(6));
        view.setLayoutParams(params);
        return view;
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
