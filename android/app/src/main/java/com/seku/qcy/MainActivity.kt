package com.seku.qcy

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.seku.qcy.ble.RealEarbudsController
import com.seku.qcy.core.EarbudsController
import com.seku.qcy.core.FakeEarbudsController
import com.seku.qcy.ui.QcyApp
import com.seku.qcy.ui.theme.QcyTheme

/**
 * Uygulama giriş noktası.
 * Gerçek BLE controller kullanılır; `adb shell am start -n com.seku.qcy/.MainActivity --ez demo true`
 * ile sahte (tasarım) verisiyle açılır.
 */
class MainActivity : ComponentActivity() {
    private val controller: EarbudsController by lazy {
        if (intent?.getBooleanExtra("demo", false) == true) FakeEarbudsController()
        else RealEarbudsController(applicationContext)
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
}
