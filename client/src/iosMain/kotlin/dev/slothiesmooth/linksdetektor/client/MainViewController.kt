package dev.slothiesmooth.linksdetektor.client

import androidx.compose.ui.window.ComposeUIViewController
import dev.zacsweers.metro.createGraph
import platform.UIKit.UIViewController

/** The Swift entry point. The name is camelCase because detekt's FunctionNaming rejects a capitalised one. */
fun mainViewController(): UIViewController {
    val graph = createGraph<IosAppGraph>()
    return ComposeUIViewController { App(graph) }
}
