package app.leggo.reader;

import android.content.Context;
import android.util.Base64;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * Leggo's own Capacitor plugin: the web app tells it which book is open (title, author, chapter,
 * progress and, when the book changes, the cover as base64) and it refreshes the "In lettura" widget.
 * Called from JavaScript as Capacitor.Plugins.LeggoWidget.update({...}).
 */
@CapacitorPlugin(name = "LeggoWidget")
public class LeggoWidgetPlugin extends Plugin {

    @PluginMethod
    public void update(PluginCall call) {
        Context context = getContext();
        try {
            String cover = call.getString("cover"); // absent = keep the current cover
            if (cover != null) LeggoWidget.saveCover(context, cover.isEmpty() ? null : Base64.decode(cover, Base64.DEFAULT));
            Integer progress = call.getInt("progress", 0);
            context
                .getSharedPreferences(LeggoWidget.PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString("bookId", call.getString("bookId", ""))
                .putString("title", call.getString("title", ""))
                .putString("author", call.getString("author", ""))
                .putString("detail", call.getString("detail", ""))
                .putInt("progress", progress == null ? 0 : progress)
                .commit();
            JSObject result = new JSObject();
            result.put("widgets", LeggoWidget.updateAll(context));
            call.resolve(result);
        } catch (Exception e) {
            call.reject("Widget update failed", e);
        }
    }
}
