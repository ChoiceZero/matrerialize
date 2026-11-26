package dev.materialize

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/** What launchers find when they look for icon packs; opening it shows the editor. */
class IconPackActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
