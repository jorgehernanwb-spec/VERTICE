package com.example.vertice.ui.home

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

/** Follow Android's animation preference, including changes while Inicio is visible. */
@Composable
internal fun rememberSystemAnimationsDisabled(): Boolean {
    val resolver = LocalContext.current.contentResolver
    fun systemAnimationsDisabled() = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    var disabled by remember(resolver) { mutableStateOf(systemAnimationsDisabled()) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { disabled = systemAnimationsDisabled() }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        disabled = systemAnimationsDisabled()
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return disabled
}
