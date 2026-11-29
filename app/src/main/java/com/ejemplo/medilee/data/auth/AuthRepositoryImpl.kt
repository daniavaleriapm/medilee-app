package com.ejemplo.medilee.data.auth

import android.util.Log
import com.ejemplo.medilee.domain.model.AuthError
import com.ejemplo.medilee.domain.model.AuthResultado
import com.ejemplo.medilee.domain.repository.AuthRepository
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class AuthRepositoryImpl(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : AuthRepository {

    override fun uidActual(): String? = auth.currentUser?.uid

    override fun correoActual(): String? = auth.currentUser?.email

    override suspend fun registrar(correo: String, clave: String): AuthResultado =
        ejecutar { auth.createUserWithEmailAndPassword(correo, clave).esperar() }

    override suspend fun iniciarSesion(correo: String, clave: String): AuthResultado =
        ejecutar { auth.signInWithEmailAndPassword(correo, clave).esperar() }

    override fun cerrarSesion() {
        auth.signOut()
    }

    /** Ejecuta la llamada a Firebase y traduce sus excepciones a errores propios. */
    private suspend fun ejecutar(llamada: suspend () -> AuthResult): AuthResultado =
        try {
            val uid = llamada().user?.uid
            if (uid != null) AuthResultado.Exito(uid) else AuthResultado.Error(AuthError.DESCONOCIDO)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthWeakPasswordException) {
            AuthResultado.Error(AuthError.CLAVE_CORTA)
        } catch (e: FirebaseAuthUserCollisionException) {
            AuthResultado.Error(AuthError.CORREO_EN_USO)
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            AuthResultado.Error(AuthError.CREDENCIALES_INCORRECTAS)
        } catch (e: FirebaseAuthInvalidUserException) {
            AuthResultado.Error(AuthError.CREDENCIALES_INCORRECTAS)
        } catch (e: FirebaseNetworkException) {
            AuthResultado.Error(AuthError.SIN_CONEXION)
        } catch (e: Exception) {
            Log.d("MediLee", "Error de autenticación", e)
            AuthResultado.Error(AuthError.DESCONOCIDO)
        }
}

/** Convierte una Task de Firebase en una función suspendida. */
private suspend fun <T> Task<T>.esperar(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { resultado -> cont.resume(resultado) }
    addOnFailureListener { error -> cont.resumeWithException(error) }
}