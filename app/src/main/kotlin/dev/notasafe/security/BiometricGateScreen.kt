/**
 * Módulo `:app` — Tela de bloqueio biométrico (Cofre Protegido).
 *
 * Exibida sobre o conteúdo do aplicativo somente quando o usuário ativa a proteção
 * biométrica nas preferências e o dispositivo suporta autenticação.
 *
 * Conteúdo:
 * - [BiometricGateScreen]: interface Material 3 com disparo automático e botão manual.
 */
package dev.notasafe.security

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private val SCREEN_PADDING = 24.dp
private val ELEMENT_SPACING = 16.dp
private val LOCK_ICON_SIZE = 56.dp

/**
 * Renderiza a tela de cofre bloqueado aguardando validação biométrica ou PIN do usuário.
 *
 * @param authError Mensagem opcional exibida caso o usuário cancele ou falhe na tentativa.
 * @param onUnlockClick Callback disparado automaticamente ao abrir e ao clicar no botão.
 * @param modifier Modificador Compose opcional.
 * @return Sem retorno (componente visual Composable).
 */
@Composable
fun BiometricGateScreen(
    authError: String?,
    onUnlockClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(Unit) {
        onUnlockClick()
    }

    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(SCREEN_PADDING),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ELEMENT_SPACING, Alignment.CenterVertically),
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(LOCK_ICON_SIZE),
            )
            Text(
                text = "NotaSafe Protegido",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Desbloqueie com sua biometria ou PIN do aparelho para acessar seus gastos.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (authError != null) {
                Text(
                    text = authError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }
            Button(onClick = onUnlockClick) {
                Text("Desbloquear")
            }
        }
    }
}
