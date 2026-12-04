package pt.fronteira.app.ui

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import pt.fronteira.app.monitor.MonitorService
import pt.fronteira.app.telephony.SimSettingsLauncher

/**
 * Atalho invisível: abre o ecrã de SIM do sistema e, quando o utilizador volta,
 * pede ao serviço para reavaliar (o aviso desaparece se o SIM certo já estiver nos dados).
 */
class SimSwitchActivity : ComponentActivity() {
    private var launched = false
    private var paused = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        launched = savedInstanceState?.getBoolean(KEY_LAUNCHED) ?: false
        if (!launched) {
            launched = SimSettingsLauncher.open(this)
            if (!launched) {
                Toast.makeText(this, "Não foi possível abrir as definições de SIM", Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }

    override fun onPause() {
        super.onPause()
        paused = true
    }

    override fun onResume() {
        super.onResume()
        if (launched && paused) {
            MonitorService.refresh(this)
            finish()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_LAUNCHED, launched)
    }

    private companion object {
        const val KEY_LAUNCHED = "launched"
    }
}
