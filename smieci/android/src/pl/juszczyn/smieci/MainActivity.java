package pl.juszczyn.smieci;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebView;

/** Pokazuje index.html z pliku APK. Bez internetu i bez uprawnien. */
public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        WebView w = new WebView(this);
        w.setBackgroundColor(getColor(R.color.tlo));
        w.getSettings().setJavaScriptEnabled(true);
        w.getSettings().setDomStorageEnabled(true);
        setContentView(w);
        w.loadUrl("file:///android_asset/index.html");
    }
}
