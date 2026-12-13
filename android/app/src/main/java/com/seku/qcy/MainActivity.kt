package com.seku.qcy

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.seku.qcy.core.EarbudsController
import com.seku.qcy.core.FakeEarbudsController
import com.seku.qcy.ui.QcyApp
import com.seku.qcy.ui.theme.QcyTheme

/**
 * Uygulama giriş noktası.
 * Gerçek bağlantı [QcyHub] üzerinden widget'larla paylaşılır;
 * `adb shell am start -n com.seku.qcy/.MainActivity --ez demo true` ile sahte (tasarım) verisiyle açılır.
 */
class MainActivity : ComponentActivity() {
    private val demo by lazy { intent?.getBooleanExtra("demo", false) == true }

    private val controller: EarbudsController by lazy {
        if (demo) FakeEarbudsController() else QcyHub.controller(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            QcyTheme {
                QcyApp(controller = controller)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (!demo) QcyHub.uiStarted()
    }

    override fun onStop() {
        super.onStop()
        if (!demo) QcyHub.uiStopped()
    }
}
