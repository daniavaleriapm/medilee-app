package com.ejemplo.medilee.presentation.auth

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ejemplo.medilee.domain.model.AuthError
import com.ejemplo.medilee.domain.model.AuthResultado
import com.ejemplo.medilee.domain.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AuthViewModel(
    private val repositorio: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AuthUiState(uid = repositorio.uidActual(), correo = repositorio.correoActual())
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun iniciarSesion(correo: String, clave: String) {
        val c = correo.trim()
        validar(c, clave, confirmar = null, registro = false)?.let { fallar(it); return }
        lanzar(AuthExito.SESION_INICIADA) { repositorio.iniciarSesion(c, clave) }
    }

    fun registrar(correo: String, clave: String, confirmar: String) {
        val c = correo.trim()
        validar(c, clave, confirmar, registro = true)?.let { fallar(it); return }
        lanzar(AuthExito.CUENTA_CREADA) { repositorio.registrar(c, clave) }
    }

    fun cerrarSesion() {
        repositorio.cerrarSesion()
        _uiState.update { it.copy(uid = null, correo = null, error = null, exito = null) }
    }

    /** La pantalla ya mostró el mensaje de éxito. */
    fun exitoMostrado() {
        _uiState.update { it.copy(exito = null) }
    }

    private fun validar(
        correo: String,
        clave: String,
        confirmar: String?,
        registro: Boolean
    ): AuthError? = when {
        correo.isBlank() || clave.isBlank() -> AuthError.CAMPOS_VACIOS
        !Patterns.EMAIL_ADDRESS.matcher(correo).matches() -> AuthError.CORREO_INVALIDO
        registro && clave.length < 6 -> AuthError.CLAVE_CORTA
        registro && confirmar != clave -> AuthError.CLAVES_DISTINTAS
        else -> null
    }

    private fun fallar(tipo: AuthError) {
        _uiState.update { it.copy(cargando = false, error = tipo, errorId = it.errorId + 1) }
    }

    private fun lanzar(exito: AuthExito, accion: suspend () -> AuthResultado) {
        _uiState.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            when (val resultado = accion()) {
                is AuthResultado.Exito -> _uiState.update {
                    it.copy(
                        cargando = false,
                        uid = resultado.uid,
                        correo = repositorio.correoActual(),
                        exito = exito
                    )
                }
                is AuthResultado.Error -> fallar(resultado.tipo)
            }
        }
    }

    companion object {
        fun fabrica(repositorio: AuthRepository): ViewModelProvider.Factory =
            viewModelFactory { initializer { AuthViewModel(repositorio) } }
    }
}