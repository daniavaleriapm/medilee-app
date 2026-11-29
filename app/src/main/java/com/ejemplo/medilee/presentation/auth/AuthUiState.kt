package com.ejemplo.medilee.presentation.auth

import com.ejemplo.medilee.domain.model.AuthError

enum class AuthExito { CUENTA_CREADA, SESION_INICIADA }

/**
 * Estado de la sesión. [uid] distinto de null significa que hay sesión iniciada.
 * [errorId] sube con cada error para poder leerlo en voz alta aunque se repita.
 */
data class AuthUiState(
    val cargando: Boolean = false,
    val uid: String? = null,
    val correo: String? = null,
    val error: AuthError? = null,
    val errorId: Int = 0,
    val exito: AuthExito? = null
)