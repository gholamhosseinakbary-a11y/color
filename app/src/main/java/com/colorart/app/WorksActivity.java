package com.colorart.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** In-app gallery of the user's saved coloring works. */
public class WorksActivity extends Activity {

    private GridView grid;
    private TextView empty;
    private WorksAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LocaleHelper.apply(this);
        setContentView(R.layout.activity_works);

        grid = findViewById(R.id.gridWorks);
        empty = findViewById(R.id.txtEmpty);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        adapter = new WorksAdapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((parent, view, position, id) ->
                showViewer(adapter.files.get(position)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        adapter.reload();
    }

    private class WorksAdapter extends BaseAdapter {
        private final List<File> files = new ArrayList<>();

        void reload() {
            files.clear();
            for (File f : ImageUtils.listWorks(WorksActivity.this)) {
                if (f.isFile() && f.getName().endsWith(".png")) files.add(f);
            }
            empty.setVisibility(files.isEmpty() ? View.VISIBLE : View.GONE);
            grid.setVisibility(files.isEmpty() ? View.GONE : View.VISIBLE);
            notifyDataSetChanged();
        }

        @Override public int getCount() { return files.size(); }
        @Override public Object getItem(int position) { return files.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView;
            if (v == null) {
                v = getLayoutInflater().inflate(R.layout.item_work, parent, false);
            }
            ImageView img = v.findViewById(R.id.imgWork);
            Bitmap b = ImageUtils.decodeFileSampled(files.get(position).getAbsolutePath(), 512);
            if (b != null) img.setImageBitmap(b);
            else img.setImageDrawable(null);
            return v;
        }
    }

    private void showViewer(final File file) {
        Bitmap b = ImageUtils.decodeFileSampled(file.getAbsolutePath(), 1024);
        if (b == null) return;
        ImageView view = new ImageView(this);
        view.setImageBitmap(b);
        view.setPadding(24, 24, 24, 24);
        new AlertDialog.Builder(this)
                .setTitle(file.getName())
                .setView(view)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    b.recycle();
                    if (file.delete()) {
                        Toast.makeText(this, R.string.deleted, Toast.LENGTH_SHORT).show();
                        adapter.reload();
                    }
                })
                .setNegativeButton(R.string.cancel, (d, w) -> b.recycle())
                .show();
    }
}
