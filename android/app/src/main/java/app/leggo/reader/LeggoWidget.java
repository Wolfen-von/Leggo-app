package app.leggo.reader;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.os.Bundle;
import android.util.SizeF;
import android.view.View;
import android.widget.RemoteViews;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Home-screen widget "In lettura": the cover and the progress of the book open in Leggo.
 * The web app sends the data through {@link LeggoWidgetPlugin}; it is kept in the app's private
 * storage and never leaves the phone. Narrow widgets show the cover only, wider ones add title and progress.
 */
public class LeggoWidget extends AppWidgetProvider {

    static final String PREFS = "leggo_widget";
    private static final String COVER_FILE = "leggo_widget_cover.img";
    /** From this width (dp, about 3 cells) the widget shows title, author and progress next to the cover. */
    private static final int WIDE_DP = 220;
    /** Covers are decoded at most this tall or wide (px), to keep the widget light. */
    private static final int MAX_COVER_PX = 600;

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] appWidgetIds) {
        for (int id : appWidgetIds) render(context, manager, id);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int appWidgetId, Bundle newOptions) {
        render(context, manager, appWidgetId);
    }

    /** Redraws every Leggo widget on the home screen and returns how many there are. */
    static int updateAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, LeggoWidget.class));
        for (int id : ids) render(context, manager, id);
        return ids.length;
    }

    /** Saves the cover image (JPEG or PNG bytes); null or empty removes it. */
    static void saveCover(Context context, byte[] bytes) throws IOException {
        File file = new File(context.getFilesDir(), COVER_FILE);
        if (bytes == null || bytes.length == 0) {
            if (file.exists() && !file.delete()) throw new IOException("Cannot remove the widget cover");
            return;
        }
        File tmp = new File(context.getFilesDir(), COVER_FILE + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(bytes);
        }
        if (!tmp.renameTo(file)) {
            file.delete();
            if (!tmp.renameTo(file)) throw new IOException("Cannot save the widget cover");
        }
    }

    private static void render(Context context, AppWidgetManager manager, int id) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        RemoteViews views;
        if (prefs.getString("title", "").isEmpty()) {
            // first day: nothing read yet, the widget invites to open a book
            views = new RemoteViews(context.getPackageName(), R.layout.leggo_widget_empty);
            views.setOnClickPendingIntent(android.R.id.background, openApp(context));
        } else {
            Bitmap cover = loadCover(context);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Android 12+: the launcher picks the largest layout that fits the widget's current size
                Map<SizeF, RemoteViews> sizes = new HashMap<>();
                sizes.put(new SizeF(40f, 40f), build(context, false, prefs, cover));
                sizes.put(new SizeF(WIDE_DP, 40f), build(context, true, prefs, cover));
                views = new RemoteViews(sizes);
            } else {
                Bundle options = manager.getAppWidgetOptions(id);
                int minWidth = options == null ? 0 : options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
                views = build(context, minWidth == 0 || minWidth >= WIDE_DP, prefs, cover);
            }
        }
        manager.updateAppWidget(id, views);
    }

    private static RemoteViews build(Context context, boolean wide, SharedPreferences prefs, Bitmap cover) {
        RemoteViews v = new RemoteViews(context.getPackageName(), wide ? R.layout.leggo_widget : R.layout.leggo_widget_small);
        String title = prefs.getString("title", "");
        int progress = Math.max(0, Math.min(100, prefs.getInt("progress", 0)));
        if (cover != null) {
            v.setImageViewBitmap(R.id.widget_cover, cover);
            v.setViewVisibility(R.id.widget_cover, View.VISIBLE);
        } else {
            v.setViewVisibility(R.id.widget_cover, View.GONE);
        }
        v.setContentDescription(R.id.widget_cover, context.getString(R.string.leggo_widget_cover_desc, title));
        v.setTextViewText(R.id.widget_pct, progress + "%");
        v.setProgressBar(R.id.widget_bar, 100, progress, false);
        if (wide) {
            String author = prefs.getString("author", "");
            v.setTextViewText(R.id.widget_title, shorten(title, 80));
            v.setTextViewText(R.id.widget_author, author);
            v.setViewVisibility(R.id.widget_author, author.isEmpty() ? View.GONE : View.VISIBLE);
            v.setTextViewText(R.id.widget_detail, prefs.getString("detail", ""));
        }
        v.setOnClickPendingIntent(android.R.id.background, openApp(context));
        return v;
    }

    /** Cuts a long title at a space, so a word is never split. */
    private static String shorten(String s, int max) {
        if (s.length() <= max) return s;
        int cut = s.lastIndexOf(' ', max - 1);
        return (cut > max / 2 ? s.substring(0, cut) : s.substring(0, max - 1)).trim() + "…";
    }

    private static Bitmap loadCover(Context context) {
        File file = new File(context.getFilesDir(), COVER_FILE);
        if (!file.exists()) return null;
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
        int sample = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / sample > MAX_COVER_PX) sample *= 2;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        return BitmapFactory.decodeFile(file.getPath(), options);
    }

    private static PendingIntent openApp(Context context) {
        Intent intent = new Intent(context, MainActivity.class)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
