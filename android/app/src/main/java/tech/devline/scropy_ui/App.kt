package tech.devline.scropy_ui

import android.app.Application
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

class App : Application() {

    override fun onCreate() {
        app = this
        installCrashHandler()
        writeDiag("App.onCreate: started, SDK=${android.os.Build.VERSION.SDK_INT}")
        super.onCreate()
        UiLanguageState.load(this)
        PuckEditionState.load(this)
        writeDiag("App.onCreate: finished")
    }

    private fun installCrashHandler() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            writeDiag("CRASH on thread ${thread.name}:\n$sw")
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        private var app: App? = null
        private const val MAX_DIAG_LOG_BYTES = 256 * 1024L
        private const val KEEP_DIAG_LOG_BYTES = 64 * 1024

        @Synchronized
        fun writeDiag(msg: String) {
            android.util.Log.i("ScropyApp", msg)
            try {
                val dir = app?.filesDir ?: return
                val file = File(dir, "diag.log")
                if (file.exists() && file.length() > MAX_DIAG_LOG_BYTES) {
                    val bytes = file.readBytes()
                    val start = (bytes.size - KEEP_DIAG_LOG_BYTES).coerceAtLeast(0)
                    file.writeBytes(bytes.copyOfRange(start, bytes.size))
                }
                file.appendText("[${System.currentTimeMillis()}] $msg\n")
            } catch (_: Exception) {}
        }
    }
}
