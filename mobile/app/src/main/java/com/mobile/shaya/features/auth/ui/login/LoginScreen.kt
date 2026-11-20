package com.mobile.shaya.features.auth.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobile.shaya.core.designsystem.components.Notice
import com.mobile.shaya.core.designsystem.components.TextInput
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.designsystem.theme.ShayaTheme
import com.mobile.shaya.core.di.appViewModel
import java.time.Year

/** ≈ `AuthPage.tsx`: tarjeta con encabezado verde, usuario y contraseña. */
@Composable
fun LoginScreen(sessionMessage: String?) {
    val vm = appViewModel { LoginViewModel(it.authRepository) }
    val state by vm.state.collectAsStateWithLifecycle()

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(top = 48.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(ShayaTheme.status.sidebar)
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Coffee, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
                    Text("Shaya Café", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                }
            }

            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (sessionMessage != null && state.error == null) Notice(sessionMessage, Tone.Warning)

                TextInput(
                    label = "Usuario",
                    value = state.username,
                    onValueChange = vm::onUsername,
                    placeholder = "Ingrese su usuario",
                    error = state.usernameError,
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                )
                TextInput(
                    label = "Contraseña",
                    value = state.password,
                    onValueChange = vm::onPassword,
                    placeholder = "Ingrese su contraseña",
                    error = state.passwordError,
                    password = !state.showPassword,
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = vm::togglePassword) {
                            Icon(
                                if (state.showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (state.showPassword) "Ocultar contraseña" else "Mostrar contraseña",
                            )
                        }
                    },
                )

                if (state.error != null) Notice(state.error!!, Tone.Danger)

                Button(
                    onClick = vm::submit,
                    enabled = !state.submitting,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ShayaTheme.status.sidebar, contentColor = Color.White),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 14.dp),
                ) {
                    if (state.submitting) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text("Iniciar sesión")
                    }
                }
            }

            Box(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow).padding(14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "© ${Year.now().value} Shaya Café",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
