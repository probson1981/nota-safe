/**
 * Módulo `:app` — Activity principal da aplicação NotaSafe.
 *
 * Estende [FragmentActivity] para suportar [androidx.biometric.BiometricPrompt], ativa
 * proteção anti-Tapjacking (`filterTouchesWhenObscured`), aplica dinamicamente `FLAG_SECURE`
 * conforme preferência DataStore e exibe o cofre biométrico quando habilitado.
 *
 * Conteúdo:
 * - [MainActivity]: ponto de entrada visual único da aplicação.
 */
package dev.notasafe

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.notasafe.core.database.preferences.SecurityPreferencesRepository
import dev.notasafe.core.model.SecurityPreferencesState
import dev.notasafe.navigation.AppNavHost
import dev.notasafe.security.BiometricAuthenticator
import dev.notasafe.security.BiometricGateScreen
import dev.notasafe.ui.theme.NotaSafeTheme
import javax.inject.Inject

/**
 * Activity única hospedando navegação, proteção de tela (`FLAG_SECURE`) e cofre biométrico.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var securityPreferencesRepository: SecurityPreferencesRepository

    /**
     * Configura edge-to-edge, anti-Tapjacking, observação de `FLAG_SECURE` e `BiometricGate`.
     *
     * @param savedInstanceState Estado restaurado após recriação de processo.
     * @return Sem retorno.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.filterTouchesWhenObscured = true
        enableEdgeToEdge()

        setContent {
            val preferences by securityPreferencesRepository
                .observePreferences()
                .collectAsStateWithLifecycle(initialValue = SecurityPreferencesState())

            val isBiometricAvailable = remember {
                BiometricAuthenticator.canAuthenticate(this@MainActivity)
            }
            var isSessionUnlocked by remember { mutableStateOf(false) }
            var authError by remember { mutableStateOf<String?>(null) }

            LaunchedEffect(preferences.isScreenProtectionEnabled) {
                if (preferences.isScreenProtectionEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            NotaSafeTheme {
                val shouldLock = preferences.isBiometricLockEnabled &&
                    isBiometricAvailable &&
                    !isSessionUnlocked

                if (shouldLock) {
                    BiometricGateScreen(
                        authError = authError,
                        onUnlockClick = {
                            authError = null
                            BiometricAuthenticator.authenticate(
                                activity = this@MainActivity,
                                onSuccess = { isSessionUnlocked = true },
                                onError = { message -> authError = message },
                            )
                        },
                    )
                } else {
                    AppNavHost(isBiometricAvailable = isBiometricAvailable)
                }
            }
        }
    }
}
