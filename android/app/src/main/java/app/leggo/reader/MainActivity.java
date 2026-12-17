package app.leggo.reader;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Leggo's own plugin (it feeds the home-screen widget); it must be registered before the bridge starts.
        registerPlugin(LeggoWidgetPlugin.class);
        super.onCreate(savedInstanceState);
    }
}
