package net.marios271.material_island

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import net.marios271.material_island.ui.AppRoot
import net.marios271.material_island.ui.theme.MaterialIslandTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MaterialIslandTheme { AppRoot() } }
    }
}
