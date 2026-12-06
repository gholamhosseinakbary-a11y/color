package com.colorart.app;

import android.app.Activity;
import android.view.View;

import java.util.Locale;

/** Bilingual support: Persian default (RTL) + English (LTR) based on device locale. */
public final class LocaleHelper {
    private LocaleHelper() {}

    public static boolean isRtl() {
        String lang = Locale.getDefault().getLanguage();
        return "fa".equals(lang) || "ar".equals(lang) || "he".equals(lang) || "ur".equals(lang)
                || "ps".equals(lang) || "sd".equals(lang);
    }

    public static void apply(Activity a) {
        int dir = isRtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR;
        a.getWindow().getDecorView().setLayoutDirection(dir);
    }
}
