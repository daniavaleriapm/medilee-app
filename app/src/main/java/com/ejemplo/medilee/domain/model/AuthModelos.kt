package com.ejemplo.medilee.domain.model

/** Motivos por los que puede fallar el registro o el inicio de sesión. */
enum class AuthError {
    CAMPOS_VACIOS,
    CORREO_INVALIDO,
    CLAVE_CORTA,
    CLAVES_DISTINTAS,
    CORREO_EN_USO,
    CREDENCIALES_INCORRECTAS,
    SIN_CONEXION,
    DESCONOCIDO
}

sealed interface AuthResultado {
    data class Exito(val uid: String) : AuthResultado
    data class Error(val tipo: AuthError) : AuthResultado
}