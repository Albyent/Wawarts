package app.dats

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import app.dats.ui.DatsApp
import app.dats.ui.DatsViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as DatsApplication
        setContent {
            val vm: DatsViewModel = viewModel(factory = DatsViewModel.Factory(app.repository))
            DatsApp(viewModel = vm)
        }
    }
}
