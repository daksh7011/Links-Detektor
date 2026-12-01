package dev.slothiesmooth.linksdetektor.desktop

import androidx.compose.ui.graphics.toPainter
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.slothiesmooth.linksdetektor.client.APP_TITLE
import dev.slothiesmooth.linksdetektor.client.App
import dev.zacsweers.metro.createGraph
import javax.imageio.ImageIO

fun main() {
    val graph = createGraph<DesktopAppGraph>()
    val icon = object {}.javaClass.getResource("/app-icon.png")?.let(ImageIO::read)?.toPainter()
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = APP_TITLE,
            icon = icon,
            state = rememberWindowState(size = DpSize(1280.dp, 800.dp)),
        ) {
            App(graph)
        }
    }
}
