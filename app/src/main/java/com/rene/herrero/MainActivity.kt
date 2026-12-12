package com.rene.herrero

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.rene.herrero.data.AppStore
import com.rene.herrero.ui.HerreroRoot
import com.rene.herrero.ui.VolumeKeys

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = AppStore.get(this)
        setContent { HerreroRoot(store) }
    }

    /** En modo taller, los botones de volumen avanzan o regresan de paso. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val h = VolumeKeys.handler
        if (h != null) {
            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP && h(1)) return true
            if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN && h(-1)) return true
        }
        return super.onKeyDown(keyCode, event)
    }
}
