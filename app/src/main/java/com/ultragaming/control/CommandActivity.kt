package com.ultragaming.control

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.ultragaming.control.core.Command
import com.ultragaming.control.device.Actions

/** Porta de entrada do widget e da barra flutuante. Não é exportada: outros apps não a acionam. */
class CommandActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Command.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA) }?.let { Actions.run(this, it) }
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        finish()
    }

    companion object {
        private const val EXTRA = "command"
        fun intent(c: Context, command: Command): Intent =
            Intent(c, CommandActivity::class.java).putExtra(EXTRA, command.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
