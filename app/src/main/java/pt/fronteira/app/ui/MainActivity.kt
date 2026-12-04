package pt.fronteira.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import pt.fronteira.app.AppVisibility
import pt.fronteira.app.monitor.Notifications
import pt.fronteira.app.ui.theme.FronteiraTheme

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()
    private var enableAfterPermission = false

    private val basePermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.onResume()
        if (enableAfterPermission) {
            enableAfterPermission = false
            vm.setMonitoring(true)
        }
    }

    private val backgroundPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.onResume()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        setContent {
            FronteiraTheme {
                MainScreen(
                    vm = vm,
                    onToggleMonitoring = { on ->
                        if (!vm.setMonitoring(on)) {
                            enableAfterPermission = true
                            requestBasePermissions()
                        }
                    },
                    actions = PermissionActions(
                        requestBase = ::requestBasePermissions,
                        requestBackground = ::requestBackground,
                        requestBattery = ::requestBattery,
                        requestInstall = ::requestInstall,
                        openSimSettings = { startActivity(Intent(this, SimSwitchActivity::class.java)) },
                    ),
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** Aberto pelo botão "Ver eSIMs" do aviso: mostra as eSIMs guardadas no ecrã principal. */
    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(Notifications.EXTRA_SHOW_ESIMS, false) == true) {
            vm.screen = MainViewModel.Screen.HOME
            vm.highlightEsims = true
        }
    }

    override fun onStart() {
        super.onStart()
        AppVisibility.visible = true
    }

    override fun onStop() {
        AppVisibility.visible = false
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        vm.onResume()
    }

    private fun requestBasePermissions() {
        val list = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.READ_PHONE_STATE,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) list += Manifest.permission.POST_NOTIFICATIONS
        basePermissions.launch(list.toTypedArray())
    }

    /** No Android 11+ isto leva ao ecrã onde se escolhe "Permitir sempre". */
    private fun requestBackground() {
        if (!vm.perms.location) {
            requestBasePermissions()
            return
        }
        backgroundPermission.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
    }

    @SuppressLint("BatteryLife")
    private fun requestBattery() {
        val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
        try {
            startActivity(direct)
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
    }

    private fun requestInstall() {
        startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
    }
}

class PermissionActions(
    val requestBase: () -> Unit,
    val requestBackground: () -> Unit,
    val requestBattery: () -> Unit,
    val requestInstall: () -> Unit,
    val openSimSettings: () -> Unit,
)
