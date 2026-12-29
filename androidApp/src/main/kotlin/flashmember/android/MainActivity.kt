package flashmember.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import flashmember.ui.FlashmemberApp
import flashmember.ui.rememberNavigator

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val navigator = rememberNavigator()
            BackHandler(enabled = navigator.canGoBack, onBack = navigator::back)
            FlashmemberApp(core, navigator)
        }
    }
}
