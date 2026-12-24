package sd.potato.ews.fieldapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import sd.potato.ews.fieldapp.ui.navigation.FieldAppNavHost
import sd.potato.ews.fieldapp.ui.theme.AlMandoobAlZiraeiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as FieldAppApplication).container
        setContent {
            AlMandoobAlZiraeiTheme {
                FieldAppNavHost(container = appContainer)
            }
        }
    }
}
