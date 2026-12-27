package com.retrocam.app

import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.retrocam.app.assistant.AssistantSession
import com.retrocam.app.settings.SettingsStore
import com.retrocam.app.touch.PhoneTouch
import com.retrocam.app.ui.DoubleExposure
import com.retrocam.app.ui.film.FilmSession
import com.retrocam.app.ui.gallery.GallerySession
import com.retrocam.app.ui.layout.LayoutSessions
import com.retrocam.app.ui.theme.Finish
import com.retrocam.app.ui.theme.RetroCamTheme
import kotlinx.coroutines.flow.MutableSharedFlow

class MainActivity : ComponentActivity() {

    private val layoutSessions: LayoutSessions by viewModels()
    private val assistantSession: AssistantSession by viewModels()
    private val filmSession: FilmSession by viewModels()
    private val doubleExposure: DoubleExposure by viewModels()
    private val gallerySession: GallerySession by viewModels()
    private val touch by lazy { PhoneTouch(applicationContext) }
    private val shutterKeys = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** True while the volume keys take photos; otherwise they change the volume as usual. */
    private var volumeKeysTakePhotos = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always dark, so the system bar icons must stay light even on a phone in light mode.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val store = SettingsStore(applicationContext)
        // Known before the first picture, so the app never starts in the wrong finish.
        Finish.current = store.load().settings.finish
        val host = AppHost(
            owner = this,
            store = store,
            layouts = layoutSessions,
            assistant = assistantSession,
            filming = filmSession,
            exposures = doubleExposure,
            gallery = gallerySession,
            touch = touch,
            shutterKeys = shutterKeys,
            onVolumeKeys = { volumeKeysTakePhotos = it },
        )
        setContent { RetroCamTheme { RetroCamApp(host) } }
    }

    override fun onDestroy() {
        touch.release()
        super.onDestroy()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (!isShutterKey(keyCode)) return super.onKeyDown(keyCode, event)
        // Holding the key repeats the event; one press is one photo.
        if (event.repeatCount == 0) shutterKeys.tryEmit(Unit)
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        isShutterKey(keyCode) || super.onKeyUp(keyCode, event)

    private fun isShutterKey(keyCode: Int): Boolean =
        volumeKeysTakePhotos && (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
}
