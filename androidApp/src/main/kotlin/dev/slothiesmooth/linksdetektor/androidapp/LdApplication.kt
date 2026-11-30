package dev.slothiesmooth.linksdetektor.androidapp

import android.app.Application
import dev.zacsweers.metro.createGraph

/** Owns the app graph for the process lifetime. */
class LdApplication : Application() {
    val graph: AndroidAppGraph by lazy { createGraph<AndroidAppGraph>() }
}
