package dev.materialize.pack;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** Entry point that launchers look for. Opening it shows the Materialize app instead. */
public final class IconPackActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent open = getPackageManager().getLaunchIntentForPackage("dev.materialize");
        if (open != null) {
            startActivity(open);
        }
        finish();
    }
}
