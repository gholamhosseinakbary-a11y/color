package com.colorart.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.TextView;

/** Grid of built-in coloring pages with category filter chips. */
public class GalleryActivity extends Activity {

    private static final String CAT_ALL = "all";

    private static final String[][] PAGES = {
            {"cat", "animals"}, {"fish", "animals"}, {"butterfly", "animals"}, {"owl", "animals"},
            {"mountains", "landscape"}, {"sea", "landscape"}, {"garden", "landscape"},
            {"cottage", "house"}, {"house", "house"},
            {"car", "objects"}, {"rocket", "objects"}, {"icecream", "objects"}
    };

    private static final int[] PAGE_NAMES = {
            R.string.page_cat, R.string.page_fish, R.string.page_butterfly, R.string.page_owl,
            R.string.page_mountains, R.string.page_sea, R.string.page_garden,
            R.string.page_cottage, R.string.page_house,
            R.string.page_car, R.string.page_rocket, R.string.page_icecream
    };

    private static final int[] CHIPS = {
            R.id.chipAll, R.id.chipAnimals, R.id.chipLandscape, R.id.chipHouse, R.id.chipObjects
    };

    private String filter = CAT_ALL;
    private GridView grid;
    private PagesAdapter adapter;
    private TextView[] chipViews;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LocaleHelper.apply(this);
        setContentView(R.layout.activity_gallery);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        chipViews = new TextView[CHIPS.length];
        for (int i = 0; i < CHIPS.length; i++) {
            final TextView chip = findViewById(CHIPS[i]);
            chipViews[i] = chip;
            chip.setOnClickListener(v -> {
                filter = (String) chip.getTag();
                styleChips();
                adapter.refresh();
            });
        }
        findViewById(R.id.chipAll).setTag(CAT_ALL);
        findViewById(R.id.chipAnimals).setTag("animals");
        findViewById(R.id.chipLandscape).setTag("landscape");
        findViewById(R.id.chipHouse).setTag("house");
        findViewById(R.id.chipObjects).setTag("objects");

        grid = findViewById(R.id.grid);
        adapter = new PagesAdapter();
        grid.setAdapter(adapter);
        styleChips();
    }

    private void styleChips() {
        for (TextView c : chipViews) {
            boolean active = filter.equals(c.getTag());
            c.setBackgroundResource(active ? R.drawable.chip_active : R.drawable.chip_inactive);
            c.setTextColor(getResources().getColor(active ? R.color.white : R.color.text));
        }
    }

    private int[] filtered() {
        if (CAT_ALL.equals(filter)) {
            int[] all = new int[PAGES.length];
            for (int i = 0; i < all.length; i++) all[i] = i;
            return all;
        }
        int count = 0;
        for (String[] p : PAGES) if (p[1].equals(filter)) count++;
        int[] idx = new int[count];
        int k = 0;
        for (int i = 0; i < PAGES.length; i++) if (PAGES[i][1].equals(filter)) idx[k++] = i;
        return idx;
    }

    private class PagesAdapter extends BaseAdapter {
        private int[] items = filtered();

        void refresh() {
            items = filtered();
            notifyDataSetChanged();
        }

        @Override public int getCount() { return items.length; }
        @Override public Object getItem(int position) { return PAGES[items[position]][0]; }
        @Override public long getItemId(int position) { return items[position]; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView;
            if (v == null) {
                v = getLayoutInflater().inflate(R.layout.item_page, parent, false);
            }
            int i = items[position];
            ImageView img = v.findViewById(R.id.imgPage);
            TextView name = v.findViewById(R.id.txtName);
            String file = PAGES[i][0] + ".png";
            Bitmap b = ImageUtils.decodeAssetSampled(GalleryActivity.this, "coloring/" + file, 512);
            if (b != null) {
                img.setImageBitmap(b);
            }
            name.setText(PAGE_NAMES[i]);
            v.setOnClickListener(view -> {
                Intent it = new Intent(GalleryActivity.this, ColoringActivity.class);
                it.putExtra("asset", PAGES[i][0] + ".png");
                it.putExtra("name", getString(PAGE_NAMES[i]));
                startActivity(it);
            });
            return v;
        }
    }
}
