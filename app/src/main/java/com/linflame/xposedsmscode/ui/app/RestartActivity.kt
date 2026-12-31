package com.linflame.xposedsmscode.ui.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Messenger
import android.os.RemoteException
import androidx.core.content.IntentCompat
import com.linflame.xposedsmscode.ui.MainActivity
import kotlin.system.exitProcess

/** Private hand-off: restart only our own process, never a phone or system process. */
class RestartActivity : Activity() {
    companion object {
        private const val EXIT = "exit"

        fun restart(context: Context) {
            val exit = Messenger(Handler(Looper.getMainLooper()) { exitProcess(0) })
            context.startActivity(Intent(context, RestartActivity::class.java).putExtra(EXIT, exit))
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private val reopen = Runnable {
        if (!isFinishing && !isDestroyed) {
            startActivity(Intent.makeRestartActivityTask(android.content.ComponentName(this, MainActivity::class.java)))
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val exit = IntentCompat.getParcelableExtra(intent, EXIT, Messenger::class.java) ?: return finish()
        try {
            exit.binder.linkToDeath({ main.post(reopen) }, 0)
            exit.send(android.os.Message.obtain())
        } catch (_: RemoteException) {
            main.post(reopen)
        }
    }

    override fun onDestroy() {
        main.removeCallbacks(reopen)
        super.onDestroy()
    }
}
