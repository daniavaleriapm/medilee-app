package com.ejemplo.medilee.domain.repository

import com.ejemplo.medilee.domain.model.AuthResultado

interface AuthRepository {
    fun uidActual(): String?
    fun correoActual(): String?
    suspend fun registrar(correo: String, clave: String): AuthResultado
    suspend fun iniciarSesion(correo: String, clave: String): AuthResultado
    fun cerrarSesion()
}