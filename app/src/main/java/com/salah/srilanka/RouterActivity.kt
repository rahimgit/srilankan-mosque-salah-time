package com.salah.srilanka

import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity

/**
 * App entry point. Opens the TV board on a television and the phone
 * view on a phone, so the muazzin's phone gets the portrait screen
 * with a visible Settings button instead of the squeezed TV board.
 */
class RouterActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uiMode = getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
        val isTv = uiMode.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        startActivity(Intent(this, if (isTv) TvDisplayActivity::class.java else MainActivity::class.java))
        finish()
    }
}
