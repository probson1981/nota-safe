/**
 * Módulo `:app` — Wrapper nativo de autenticação biométrica e credencial do aparelho.
 *
 * Verifica previamente a capacidade do dispositivo via [BiometricManager] para garantir
 * degradação graciosa em emuladores sem digital/PIN cadastrados e aciona [BiometricPrompt]
 * aceitando biometria forte ou PIN/padrão/senha do Android.
 *
 * Conteúdo:
 * - [BiometricAuthenticator]: utilitário stateless para checagem e prompt biométrico.
 */
package dev.notasafe.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Gerencia a verificação de suporte e exibição do diálogo biométrico do AndroidX.
 */
object BiometricAuthenticator {

    private const val ALLOWED_AUTHENTICATORS: Int =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

    /**
     * Verifica se o aparelho possui biometria forte ou bloqueio de tela (PIN/padrão/senha).
     *
     * @param context Contexto Android utilizado para consultar o [BiometricManager].
     * @return `true` se for possível autenticar o usuário; `false` caso não haja credencial.
     */
    fun canAuthenticate(context: Context): Boolean {
        val status = BiometricManager.from(context).canAuthenticate(ALLOWED_AUTHENTICATORS)
        return status == BiometricManager.BIOMETRIC_SUCCESS
    }

    /**
     * Exibe o prompt nativo do sistema solicitando biometria ou credencial do aparelho.
     *
     * @param activity Instância de [FragmentActivity] exigida pelo [BiometricPrompt].
     * @param onSuccess Callback executado quando a autenticação é validada pelo sistema.
     * @param onError Callback executado com mensagem amigável em erro ou cancelamento.
     * @return Sem retorno.
     */
    fun authenticate(
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(
                errorCode: Int,
                errString: CharSequence,
            ) {
                super.onAuthenticationError(errorCode, errString)
                onError(errString.toString())
            }
        }

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Desbloquear NotaSafe")
            .setSubtitle("Confirme sua biometria ou PIN do dispositivo")
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .build()

        BiometricPrompt(activity, executor, callback).authenticate(promptInfo)
    }
}
