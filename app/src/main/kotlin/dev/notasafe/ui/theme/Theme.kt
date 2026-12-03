/**
 * Módulo `:app` — Tema Material 3 com suporte a Modo Escuro e Dynamic Color.
 *
 * Seleciona dinamicamente o esquema de cores apropriado ao aparelho (Material You
 * no Android 12+ ou paleta azul/slate do NotaSafe).
 *
 * Conteúdo:
 * - [NotaSafeTheme]: Composable raiz de estilização da aplicação.
 */
package dev.notasafe.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val LightColorScheme = lightColorScheme(
    primary = BluePrimaryLight,
    onPrimary = WhiteOnPrimaryLight,
    primaryContainer = BlueContainerLight,
    onPrimaryContainer = DarkBlueOnContainerLight,
    secondary = SlateSecondaryLight,
    onSecondary = WhiteOnSecondaryLight,
    secondaryContainer = SlateContainerLight,
    onSecondaryContainer = DarkSlateOnContainerLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = BluePrimaryDark,
    onPrimary = DarkBlueOnPrimaryDark,
    primaryContainer = BlueContainerDark,
    onPrimaryContainer = LightBlueOnContainerDark,
    secondary = SlateSecondaryDark,
    onSecondary = DarkSlateOnSecondaryDark,
    secondaryContainer = SlateContainerDark,
    onSecondaryContainer = LightSlateOnContainerDark,
)

/**
 * Aplica o tema Material 3 da aplicação NotaSafe aos componentes filhos.
 *
 * @param darkTheme Indica se o tema escuro do sistema está ativo.
 * @param dynamicColor Habilita Dynamic Color em dispositivos Android 12+.
 * @param content Árvore Composable encapsulada pelo tema.
 * @return Sem retorno (componente visual Composable).
 */
@Composable
fun NotaSafeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NotaSafeTypography,
        content = content,
    )
}
