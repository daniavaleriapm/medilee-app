package com.ejemplo.medilee.presentation.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.ejemplo.medilee.TarjetaAmarilla
import com.ejemplo.medilee.TarjetaVerde
import com.ejemplo.medilee.TextoSerif
import com.ejemplo.medilee.TextoVerde
import com.ejemplo.medilee.VerdeOscuro
import com.ejemplo.medilee.domain.model.AuthError

private val TextoOscuro = Color(0xFF2F5444)

fun mensajeAuth(tipo: AuthError, esEspanol: Boolean): String = when (tipo) {
    AuthError.CAMPOS_VACIOS ->
        if (esEspanol) "Escribe tu correo y tu contraseña." else "Enter your email and password."
    AuthError.CORREO_INVALIDO ->
        if (esEspanol) "El correo no tiene un formato válido." else "The email format is not valid."
    AuthError.CLAVE_CORTA ->
        if (esEspanol) "La contraseña debe tener al menos 6 caracteres." else "The password must have at least 6 characters."
    AuthError.CLAVES_DISTINTAS ->
        if (esEspanol) "Las contraseñas no coinciden." else "The passwords do not match."
    AuthError.CORREO_EN_USO ->
        if (esEspanol) "Ya existe una cuenta con ese correo. Inicia sesión." else "An account with this email already exists. Sign in."
    AuthError.CREDENCIALES_INCORRECTAS ->
        if (esEspanol) "Correo o contraseña incorrectos." else "Incorrect email or password."
    AuthError.SIN_CONEXION ->
        if (esEspanol) "Sin conexión a internet. Revisa tu conexión e intenta de nuevo." else "No internet connection. Check it and try again."
    AuthError.DESCONOCIDO ->
        if (esEspanol) "Ocurrió un problema. Intenta de nuevo." else "Something went wrong. Try again."
}

@Composable
fun PantallaAcceso(
    estado: AuthUiState,
    esEspanol: Boolean,
    deltaTamaño: Int,
    onIniciar: (String, String) -> Unit,
    onRegistrar: (String, String, String) -> Unit,
    onHablar: (String) -> Unit
) {
    var registrando by rememberSaveable { mutableStateOf(false) }
    var correo by rememberSaveable { mutableStateOf("") }
    var clave by rememberSaveable { mutableStateOf("") }
    var confirmar by rememberSaveable { mutableStateOf("") }

    val titulo = if (registrando) {
        if (esEspanol) "Crear cuenta" else "Create account"
    } else {
        if (esEspanol) "Iniciar sesión" else "Sign in"
    }

    // Al cambiar de modo, la voz explica qué hacer
    LaunchedEffect(registrando, esEspanol) {
        onHablar(
            if (esEspanol) "$titulo. Escribe tu correo y tu contraseña."
            else "$titulo. Enter your email and password."
        )
    }

    val colores = OutlinedTextFieldDefaults.colors(
        focusedTextColor = TextoOscuro,
        unfocusedTextColor = TextoOscuro,
        focusedBorderColor = VerdeOscuro,
        unfocusedBorderColor = VerdeOscuro,
        focusedLabelColor = TextoOscuro,
        unfocusedLabelColor = TextoOscuro,
        cursorColor = TextoOscuro,
        focusedContainerColor = Color.White,
        unfocusedContainerColor = Color.White
    )

    val accion: () -> Unit = {
        if (registrando) onRegistrar(correo, clave, confirmar) else onIniciar(correo, clave)
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TarjetaAmarilla(Modifier.fillMaxWidth()) {
            TextoSerif(titulo, TextoVerde, 18 + deltaTamaño, FontWeight.Bold)
        }

        OutlinedTextField(
            value = correo,
            onValueChange = { correo = it },
            label = { Text(if (esEspanol) "Correo electrónico" else "Email") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            colors = colores,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = clave,
            onValueChange = { clave = it },
            label = { Text(if (esEspanol) "Contraseña" else "Password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            colors = colores,
            modifier = Modifier.fillMaxWidth()
        )
        if (registrando) {
            OutlinedTextField(
                value = confirmar,
                onValueChange = { confirmar = it },
                label = { Text(if (esEspanol) "Confirmar contraseña" else "Confirm password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = colores,
                modifier = Modifier.fillMaxWidth()
            )
        }

        estado.error?.let { error ->
            TarjetaAmarilla(Modifier.fillMaxWidth()) {
                TextoSerif(mensajeAuth(error, esEspanol), TextoVerde, 14 + deltaTamaño)
            }
        }

        TarjetaVerde(
            modifier = Modifier.fillMaxWidth(),
            onClick = if (estado.cargando) null else accion
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextoSerif(
                    if (estado.cargando) {
                        if (esEspanol) "Un momento..." else "One moment..."
                    } else titulo,
                    size = 16 + deltaTamaño,
                    peso = FontWeight.Bold
                )
            }
        }

        TarjetaVerde(
            modifier = Modifier.fillMaxWidth(),
            onClick = { registrando = !registrando }
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextoSerif(
                    if (registrando) {
                        if (esEspanol) "¿Ya tienes cuenta? Inicia sesión" else "Already have an account? Sign in"
                    } else {
                        if (esEspanol) "¿No tienes cuenta? Crea una" else "No account? Create one"
                    },
                    size = 14 + deltaTamaño
                )
            }
        }
    }
}