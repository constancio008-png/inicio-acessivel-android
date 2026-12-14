package br.com.arquivosacessiveis

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import br.com.arquivosacessiveis.ui.AndroidSpaceApp
import br.com.arquivosacessiveis.ui.theme.AndroidSpaceTheme

/** Nova Activity de entrada do Android Space 5.4, construída integralmente com Compose. */
class ComposeLauncherActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        DailyBriefingScheduler.schedule(this)
    }

    companion object { const val EXTRA_OPEN_UPDATES = "open_updates" }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 48, 37)
        window.navigationBarColor = android.graphics.Color.rgb(8, 48, 37)
        setContent {
            AndroidSpaceTheme {
                AndroidSpaceApp(
                    openUpdatesOnStart = intent.getBooleanExtra(EXTRA_OPEN_UPDATES, false)
                )
            }
        }
    }
}
