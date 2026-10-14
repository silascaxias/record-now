package com.silas.screenrecorder;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.format.Formatter;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import com.silas.screenrecorder.data.RecordingProvider;

import java.io.File;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

public final class GalleryActivity extends Activity {
    private final List<File> files = new ArrayList<>();
    private ListView list;
    private TextView empty;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("Minhas gravações");
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("Minhas gravações");
        title.setTextSize(26);
        root.addView(title);

        empty = new TextView(this);
        empty.setText("Nenhuma gravação salva.");
        empty.setTextSize(16);
        empty.setPadding(0, pad, 0, pad);
        root.addView(empty);

        list = new ListView(this);
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        Button back = new Button(this);
        back.setText("Voltar");
        back.setOnClickListener(v -> finish());
        root.addView(back);
        setContentView(root);

        list.setOnItemClickListener((parent, view, position, id) -> showActions(files.get(position)));
    }

    @Override protected void onResume() {
        super.onResume();
        reload();
    }

    private void reload() {
        files.clear();
        Log.d("GalleryActivity", "Path: " + ScreenRecordService.recordingsDir(this).getAbsolutePath());
        File[] found = ScreenRecordService.recordingsDir(this).listFiles(
                file -> file.isFile() && file.getName().endsWith(".mp4"));
        if (found != null) {
            Arrays.sort(found, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
            files.addAll(Arrays.asList(found));
        }
        List<String> labels = new ArrayList<>();
        DateFormat format = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
        for (File file : files) {
            labels.add(file.getName() + "\n" + format.format(new Date(file.lastModified()))
                    + " • " + Formatter.formatShortFileSize(this, file.length()));
        }
        list.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, labels));
        empty.setVisibility(files.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void showActions(File file) {
        new AlertDialog.Builder(this)
                .setTitle(file.getName())
                .setItems(new String[]{"Reproduzir", "Compartilhar", "Apagar"}, (dialog, which) -> {
                    if (which == 0) open(file);
                    else if (which == 1) share(file);
                    else confirmDelete(file);
                })
                .show();
    }

    private void open(File file) {
        Uri uri = RecordingProvider.uriFor(file);
        Intent intent = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/mp4")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { startActivity(intent); }
        catch (Exception error) { Toast.makeText(this, "Nenhum reprodutor disponível.", Toast.LENGTH_LONG).show(); }
    }

    private void share(File file) {
        Intent intent = new Intent(Intent.ACTION_SEND)
                .setType("video/mp4")
                .putExtra(Intent.EXTRA_STREAM, RecordingProvider.uriFor(file))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(intent, "Compartilhar gravação"));
    }

    private void confirmDelete(File file) {
        new AlertDialog.Builder(this)
                .setTitle("Apagar gravação?")
                .setMessage(file.getName())
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Apagar", (dialog, which) -> {
                    if (!file.delete()) Toast.makeText(this, "Não foi possível apagar.", Toast.LENGTH_LONG).show();
                    reload();
                }).show();
    }
}
