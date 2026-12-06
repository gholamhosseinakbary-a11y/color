package com.colorart.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LocaleHelper.apply(this);
        setContentView(R.layout.activity_main);

        LinearLayout coloring = findViewById(R.id.btnColoring);
        LinearLayout camera = findViewById(R.id.btnCamera);
        LinearLayout works = findViewById(R.id.btnWorks);

        coloring.setOnClickListener(v -> startActivity(new Intent(this, GalleryActivity.class)));
        camera.setOnClickListener(v -> startActivity(new Intent(this, CameraActivity.class)));
        works.setOnClickListener(v -> startActivity(new Intent(this, WorksActivity.class)));
    }
}
