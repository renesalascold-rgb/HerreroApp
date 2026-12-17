package com.rene.herrero

import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.rene.herrero.data.AppStore
import com.rene.herrero.ui.HerreroRoot
import com.rene.herrero.ui.ThemeMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = AppStore.get(this)
        com.rene.herrero.ui.Prueba3D.modo = intent.getIntExtra("modo3d", 0)
        // Con la apariencia oscura, que no destelle en blanco antes del primer cuadro
        val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val mode = ThemeMode.from(store.settings.value.theme)
        if (mode == ThemeMode.DARK || (mode == ThemeMode.SYSTEM && night)) window.setBackgroundDrawable(ColorDrawable(0xFF131618.toInt()))
        setContent { HerreroRoot(store) }
    }

    override fun onStop() {
        super.onStop()
        // Antes de que alguien la cierre o la desinstale, que la copia en la carpeta quede al día
        AppStore.get(this).backup.hurry()
    }
}
