package dev.mayurjain.saathi.desktop

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.mayurjain.saathi.App
import dev.mayurjain.saathi.di.desktopModule
import dev.mayurjain.saathi.di.initSaathi

fun main() {
    initSaathi(desktopModule())
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Saathi",
            state = rememberWindowState(width = 1180.dp, height = 780.dp),
        ) {
            App()
        }
    }
}
