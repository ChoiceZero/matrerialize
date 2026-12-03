package dev.materialize.keep

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import dev.materialize.pack.SavedTheme
import dev.materialize.pack.message
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The notification's Reapply action. An invisible activity rather than a receiver: Android 12+
 * won't let a notification action start the Themes app from a broadcast receiver or service.
 */
class ReapplyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            val message = try {
                withContext(Dispatchers.IO) { SavedTheme.reapply(applicationContext) }
                    ?.message(reapplied = true)
                    ?: "Send the theme from Materialize first."
            } catch (e: Exception) {
                "Couldn't reapply the theme: ${e.message ?: e.javaClass.simpleName}"
            }
            Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show()
            finish()
        }
    }
}
