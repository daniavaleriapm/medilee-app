package com.ejemplo.medilee

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ejemplo.medilee.data.AppDatabase
import com.ejemplo.medilee.data.MedicamentoEntity
import com.ejemplo.medilee.domain.model.Medicamento
import com.ejemplo.medilee.domain.usecase.DescripcionMedicamento
import com.ejemplo.medilee.presentation.analisis.AnalisisScreen
import com.ejemplo.medilee.presentation.camara.CamaraScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ejemplo.medilee.presentation.auth.AuthExito
import com.ejemplo.medilee.presentation.auth.AuthViewModel
import com.ejemplo.medilee.presentation.auth.PantallaAcceso
import com.ejemplo.medilee.presentation.auth.mensajeAuth
import com.ejemplo.medilee.util.TTSManager
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.draw.paint
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource

// ---------- Colores ----------
val VerdeOscuro = Color(0xFF6E9B84)
val VerdeMenta = Color(0xFF8FC1AA)
val Amarillo = Color(0xFFE0E3B0)
val FondoClaro = Color(0xFFDDF0E7)
val BordeAmarillo = Color(0xFFE6E0A0)
val TextoVerde = Color(0xFF5E8A74)

enum class Pantalla { Guia, Inicio, Historial, Ajustes, Camara, Analizando, Resultado }

// ---------- App principal ----------
@Composable
fun MediLeeApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("medilee", Context.MODE_PRIVATE) }

    // Sesión de usuario (Firebase Authentication)
    val authVm: AuthViewModel = viewModel(
        factory = AuthViewModel.fabrica(
            (context.applicationContext as MediLeeApplication).contenedor.authRepository
        )
    )
    val estadoAuth by authVm.uiState.collectAsStateWithLifecycle()

    var pantalla by remember { mutableStateOf(Pantalla.Inicio) }
    var pasoGuia by remember { mutableIntStateOf(0) }
    var rutaFoto by rememberSaveable { mutableStateOf<String?>(null) }
    var medicamentoDetectado by remember { mutableStateOf<Medicamento?>(null) }

    // Estados globales de ajustes
    var velocidadLectura by remember { mutableFloatStateOf(1.0f) }
    var multiplicadorTexto by remember { mutableIntStateOf(0) } // -2: Pequeño, 0: Normal, 3: Grande
    var idiomaEspanol by remember { mutableStateOf(true) }

    val ttsManager = remember { TTSManager(context) }
    val scope = rememberCoroutineScope()

    // Avisos: se muestran en pantalla (Snackbar) y se leen en voz alta
    val snackbarHostState = remember { SnackbarHostState() }

    fun avisar(texto: String) {
        ttsManager.speak(texto)
        scope.launch { snackbarHostState.showSnackbar(texto) }
    }

    // Frase que se lee al elegir una opción del menú
    fun frase(p: Pantalla): String = when (p) {
        Pantalla.Inicio -> if (idiomaEspanol) "Seleccionaste volver a inicio" else "You selected home"
        Pantalla.Historial -> if (idiomaEspanol) "Seleccionaste historial" else "You selected history"
        Pantalla.Ajustes -> if (idiomaEspanol) "Seleccionaste ajustes" else "You selected settings"
        Pantalla.Camara -> if (idiomaEspanol) "Seleccionaste tomar imagen" else "You selected take picture"
        else -> ""
    }

    fun terminarGuia() {
        prefs.edit().putBoolean("guia_vista", true).apply()
        ttsManager.stop()
        pasoGuia = 0
        pantalla = Pantalla.Inicio
    }

    val pasosGuia = if (idiomaEspanol) listOf(
        "Bienvenida a MediLee. Esta guía te enseña a usar la aplicación. Toca Siguiente para continuar.",
        "Para escanear un medicamento, toca la tarjeta grande de la cámara en la pantalla de inicio y toma una foto de la caja.",
        "La aplicación leerá en voz alta el nombre, la dosis y para qué sirve. Toca Repetir para escucharlo otra vez, o Guardar para añadirlo al historial.",
        "En el historial puedes tocar un medicamento para escucharlo de nuevo. En ajustes cambias la velocidad de la voz, el tamaño de letra y el idioma."
    ) else listOf(
        "Welcome to MediLee. This guide shows you how to use the app. Tap Next to continue.",
        "To scan a medication, tap the large camera card on the home screen and take a photo of the box.",
        "The app will read the name, dose and use out loud. Tap Repeat to hear it again, or Save to add it to your history.",
        "In the history you can tap a medication to hear it again. In settings you change the voice speed, text size and language."
    )

    // Al iniciar o cerrar sesión: la guía la primera vez, o el inicio
    LaunchedEffect(estadoAuth.uid) {
        pantalla = if (estadoAuth.uid != null && !prefs.getBoolean("guia_vista", false)) {
            Pantalla.Guia
        } else {
            Pantalla.Inicio
        }
    }

    // Errores de cuenta: se leen en voz alta
    LaunchedEffect(estadoAuth.errorId) {
        estadoAuth.error?.let { ttsManager.speak(mensajeAuth(it, idiomaEspanol)) }
    }

    // Mensajes de éxito de cuenta
    LaunchedEffect(estadoAuth.exito) {
        estadoAuth.exito?.let { exito ->
            avisar(
                when (exito) {
                    AuthExito.CUENTA_CREADA ->
                        if (idiomaEspanol) "Cuenta creada con éxito" else "Account created successfully"
                    AuthExito.SESION_INICIADA ->
                        if (idiomaEspanol) "Sesión iniciada" else "Signed in"
                }
            )
            authVm.exitoMostrado()
        }
    }

    // Actualizar configuración en TTSManager
    LaunchedEffect(velocidadLectura, idiomaEspanol) {
        ttsManager.setSpeechRate(velocidadLectura)
        val locale = if (idiomaEspanol) Locale("es", "ES") else Locale.US
        ttsManager.setLanguage(locale)
    }

    val database = remember { AppDatabase.getDatabase(context) }
    val medicamentoDao = database.medicamentoDao()
    val uid = estadoAuth.uid
    val historialList by remember(uid) { medicamentoDao.obtenerHistorial(uid ?: "") }
        .collectAsState(initial = emptyList())

    DisposableEffect(Unit) {
        onDispose {
            ttsManager.shutdown()
        }
    }

    Scaffold(
        modifier = Modifier.paint(painterResource(R.drawable.fondo_nubes), contentScale = ContentScale.Crop),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (estadoAuth.uid != null) {
                BarraInferior(
                    actual = pantalla,
                    onIr = { nuevaPantalla ->
                        ttsManager.stop()
                        ttsManager.speak(frase(nuevaPantalla))
                        pantalla = nuevaPantalla
                    }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .shadow(6.dp, RoundedCornerShape(20.dp))
                .background(FondoClaro, RoundedCornerShape(20.dp))
                .padding(12.dp)
        ) {
            Column(Modifier.fillMaxSize()) {
                Text(
                    "MediLee",
                    color = TextoVerde,
                    fontSize = (22 + multiplicadorTexto).sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
                Spacer(Modifier.height(8.dp))

                // Sin sesión: solo se muestra el acceso (iniciar sesión o crear cuenta)
                if (estadoAuth.uid == null) {
                    PantallaAcceso(
                        estado = estadoAuth,
                        esEspanol = idiomaEspanol,
                        deltaTamaño = multiplicadorTexto,
                        onIniciar = { c, p -> authVm.iniciarSesion(c, p) },
                        onRegistrar = { c, p, q -> authVm.registrar(c, p, q) },
                        onHablar = { ttsManager.speak(it) }
                    )
                    return@Column
                }

                when (pantalla) {
                    Pantalla.Guia -> {
                        LaunchedEffect(pasoGuia) { ttsManager.speak(pasosGuia[pasoGuia]) }
                        PantallaGuia(
                            texto = pasosGuia[pasoGuia],
                            paso = pasoGuia + 1,
                            total = pasosGuia.size,
                            esEspanol = idiomaEspanol,
                            deltaTamaño = multiplicadorTexto,
                            onSiguiente = {
                                if (pasoGuia < pasosGuia.lastIndex) pasoGuia++ else terminarGuia()
                            },
                            onOmitir = { terminarGuia() }
                        )
                    }
                    Pantalla.Inicio -> PantallaInicio(
                        historial = historialList,
                        esEspanol = idiomaEspanol,
                        deltaTamaño = multiplicadorTexto,
                        onCamara = {
                            ttsManager.speak(frase(Pantalla.Camara))
                            pantalla = Pantalla.Camara
                        },
                        onLeerUltimo = {
                            val ultimo = historialList.firstOrNull()
                            val texto = if (ultimo != null) {
                                "${ultimo.nombre} ${ultimo.dosis}. ${ultimo.descripcion}"
                            } else if (idiomaEspanol) {
                                "Aún no hay medicamentos guardados"
                            } else {
                                "No saved medications yet"
                            }
                            ttsManager.speak(texto)
                        }
                    )
                    Pantalla.Historial -> PantallaHistorial(
                        historial = historialList,
                        deltaTamaño = multiplicadorTexto,
                        onLeer = { med ->
                            ttsManager.speak("${med.nombre} ${med.dosis}. ${med.descripcion}")
                        }
                    )
                    Pantalla.Ajustes -> PantallaAjustes(
                        velocidad = velocidadLectura,
                        onVelocidadChange = { velocidadLectura = it },
                        multiplicadorTexto = multiplicadorTexto,
                        onTamañoChange = { multiplicadorTexto = it },
                        esEspanol = idiomaEspanol,
                        onIdiomaChange = { idiomaEspanol = it },
                        onProbarVoz = {
                            val demo = if (idiomaEspanol) "Prueba de velocidad de lectura" else "Speech rate test"
                            ttsManager.speak(demo)
                        },
                        onVerGuia = {
                            pasoGuia = 0
                            pantalla = Pantalla.Guia
                        },
                        correo = estadoAuth.correo,
                        onCerrarSesion = { authVm.cerrarSesion() }
                    )
                    Pantalla.Camara -> CamaraScreen(
                        onFotoCapturada = { ruta ->
                            rutaFoto = ruta
                            ttsManager.speak(
                                if (idiomaEspanol) "Foto tomada. Analizando el medicamento"
                                else "Photo taken. Analyzing the medication"
                            )
                            pantalla = Pantalla.Analizando
                        }
                    )
                    Pantalla.Analizando -> {
                        val ruta = rutaFoto
                        if (ruta != null) {
                            AnalisisScreen(
                                rutaFoto = ruta,
                                onResultado = { medicamentoDetectado = it; pantalla = Pantalla.Resultado },
                                onVolverACamara = { pantalla = Pantalla.Camara },
                                onMensaje = { ttsManager.speak(it) }
                            )
                        }
                    }
                    Pantalla.Resultado -> {
                        val medicamento = medicamentoDetectado
                        if (medicamento == null) {
                            LaunchedEffect(Unit) { pantalla = Pantalla.Inicio }
                        } else {
                            val nombreMed = medicamento.nombre.uppercase()
                            val dosisMed = medicamento.dosis.orEmpty()
                            var descMed by remember(medicamento, idiomaEspanol) { mutableStateOf<String?>(null) }

                            LaunchedEffect(medicamento, idiomaEspanol) {
                                val descripcion = DescripcionMedicamento.para(medicamento.nombre, idiomaEspanol)
                                descMed = descripcion
                                ttsManager.speak("$nombreMed $dosisMed. $descripcion")
                            }

                            val descripcionVisible = descMed
                                ?: if (idiomaEspanol) "Buscando descripción..." else "Searching description..."

                            PantallaResultado(
                                nombre = nombreMed,
                                dosis = dosisMed,
                                descripcion = descripcionVisible,
                                deltaTamaño = multiplicadorTexto,
                                onGuardar = {
                                    val descripcionFinal = descMed ?: return@PantallaResultado
                                    ttsManager.stop()
                                    scope.launch {
                                        try {
                                            val fechaActual = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
                                            medicamentoDao.insertarMedicamento(
                                                MedicamentoEntity(
                                                    nombre = nombreMed,
                                                    dosis = dosisMed,
                                                    descripcion = descripcionFinal,
                                                    fecha = fechaActual,
                                                    userId = uid ?: ""
                                                )
                                            )
                                            avisar(
                                                if (idiomaEspanol) "Medicamento guardado con éxito"
                                                else "Medication saved successfully"
                                            )
                                            pantalla = Pantalla.Historial
                                        } catch (e: Exception) {
                                            avisar(
                                                if (idiomaEspanol) "No se pudo guardar el medicamento"
                                                else "Could not save the medication"
                                            )
                                        }
                                    }
                                },
                                onRepetir = {
                                    descMed?.let { ttsManager.speak("$nombreMed $dosisMed. $it") }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------- Componentes reutilizables ----------
@Composable
fun TarjetaVerde(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val forma = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .shadow(4.dp, forma)
            .background(VerdeOscuro, forma)
            .border(2.dp, BordeAmarillo, forma)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(12.dp),
        content = content
    )
}

@Composable
fun TarjetaAmarilla(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val forma = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .shadow(4.dp, forma)
            .background(Amarillo, forma)
            .padding(12.dp),
        content = content
    )
}

@Composable
fun TextoSerif(
    texto: String,
    color: Color = Amarillo,
    size: Int = 15,
    peso: FontWeight = FontWeight.Normal,
    align: TextAlign = TextAlign.Start
) {
    Text(
        texto,
        color = color,
        fontSize = size.sp,
        fontWeight = peso,
        fontFamily = FontFamily.Serif,
        textAlign = align
    )
}

// ---------- Barra inferior ----------
@Composable
fun BarraInferior(actual: Pantalla, onIr: (Pantalla) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        ItemBarra(Icons.Filled.Home, actual != Pantalla.Historial && actual != Pantalla.Ajustes) {
            onIr(Pantalla.Inicio)
        }
        ItemBarra(Icons.Filled.History, actual == Pantalla.Historial) { onIr(Pantalla.Historial) }
        ItemBarra(Icons.Filled.Settings, actual == Pantalla.Ajustes) { onIr(Pantalla.Ajustes) }
    }
}

@Composable
fun ItemBarra(icono: ImageVector, seleccionado: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() }.padding(horizontal = 16.dp)
    ) {
        Icon(icono, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
        Box(
            Modifier
                .padding(top = 2.dp)
                .width(32.dp)
                .height(2.dp)
                .background(if (seleccionado) TextoVerde else Color.Transparent)
        )
    }
}

// ---------- Pantallas ----------
@Composable
fun PantallaInicio(
    historial: List<MedicamentoEntity>,
    esEspanol: Boolean,
    deltaTamaño: Int,
    onCamara: () -> Unit,
    onLeerUltimo: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Tarjeta principal de cámara (se adapta al alto sin dejar huecos vacíos)
        TarjetaVerde(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            onClick = onCamara
        ) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Filled.CameraAlt,
                    contentDescription = if (esEspanol) "Abrir cámara" else "Open camera",
                    tint = Color.White,
                    modifier = Modifier.size(84.dp)
                )
                Spacer(Modifier.height(10.dp))
                TextoSerif(
                    texto = if (esEspanol) "Escanear medicamento" else "Scan medication",
                    color = Color.White,
                    size = 20 + deltaTamaño,
                    peso = FontWeight.Bold,
                    align = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                TextoSerif(
                    texto = if (esEspanol) "Toca aquí para tomar una foto" else "Tap here to take a photo",
                    color = Amarillo,
                    size = 13 + deltaTamaño,
                    align = TextAlign.Center
                )
            }
        }

        // Tarjeta de recientes
        TarjetaAmarilla(Modifier.fillMaxWidth()) {
            TextoSerif(
                texto = if (esEspanol) "Medicamentos recientes:" else "Recent medications:",
                color = TextoVerde,
                size = 15 + deltaTamaño,
                peso = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            if (historial.isEmpty()) {
                TextoSerif(
                    texto = if (esEspanol) "• No hay medicamentos escaneados" else "• No scanned medications yet",
                    color = TextoVerde,
                    size = 13 + deltaTamaño
                )
            } else {
                historial.take(3).forEach { item ->
                    TextoSerif(
                        texto = "• ${item.nombre} ${item.dosis} (${item.fecha})",
                        color = TextoVerde,
                        size = 13 + deltaTamaño
                    )
                }
            }
        }

        // Botón grande para escuchar el último medicamento
        TarjetaVerde(
            modifier = Modifier.fillMaxWidth(),
            onClick = onLeerUltimo
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Filled.Mic,
                    contentDescription = if (esEspanol) "Leer último medicamento" else "Read last medication",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(10.dp))
                TextoSerif(
                    texto = if (esEspanol) "Escuchar último medicamento" else "Listen to last medication",
                    color = Color.White,
                    size = 15 + deltaTamaño,
                    peso = FontWeight.Bold
                )
            }
        }
    }
}
@Composable
fun PantallaHistorial(
    historial: List<MedicamentoEntity>,
    deltaTamaño: Int,
    onLeer: (MedicamentoEntity) -> Unit
) {
    if (historial.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            TextoSerif("Aún no tienes historial guardado", TextoVerde, 16 + deltaTamaño, FontWeight.Bold)
        }
    } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(historial) { med ->
                TarjetaVerde(Modifier.fillMaxWidth(), onClick = { onLeer(med) }) {
                    Column {
                        TextoSerif("${med.nombre} ${med.dosis}", size = 16 + deltaTamaño, peso = FontWeight.Bold)
                        TextoSerif(med.descripcion, size = 13 + deltaTamaño)
                        TextoSerif("Guardado: ${med.fecha}", size = 11 + deltaTamaño, color = Amarillo.copy(alpha = 0.8f))
                    }
                }
            }
        }
    }
}
@Composable
fun PantallaAjustes(
    velocidad: Float,
    onVelocidadChange: (Float) -> Unit,
    multiplicadorTexto: Int,
    onTamañoChange: (Int) -> Unit,
    esEspanol: Boolean,
    onIdiomaChange: (Boolean) -> Unit,
    onProbarVoz: () -> Unit,
    onVerGuia: () -> Unit,
    correo: String?,
    onCerrarSesion: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
    ) {
        // 1. Velocidad de texto
        TarjetaVerde(Modifier.fillMaxWidth()) {
            Column {
                TextoSerif("Velocidad de texto: ${String.format("%.1fx", velocidad)}", size = 15 + multiplicadorTexto, peso = FontWeight.Bold)
                Slider(
                    value = velocidad,
                    onValueChange = onVelocidadChange,
                    valueRange = 0.5f..2.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = Amarillo,
                        activeTrackColor = Amarillo,
                        inactiveTrackColor = FondoClaro
                    )
                )
            }
        }

        // 2. Tamaño de texto
        TarjetaVerde(Modifier.fillMaxWidth()) {
            Column {
                TextoSerif("Tamaño de texto", size = 15 + multiplicadorTexto, peso = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Button(
                        onClick = { onTamañoChange(-2) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (multiplicadorTexto == -2) Amarillo else FondoClaro
                        )
                    ) {
                        Text("Pequeño", color = TextoVerde)
                    }
                    Button(
                        onClick = { onTamañoChange(0) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (multiplicadorTexto == 0) Amarillo else FondoClaro
                        )
                    ) {
                        Text("Normal", color = TextoVerde)
                    }
                    Button(
                        onClick = { onTamañoChange(3) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (multiplicadorTexto == 3) Amarillo else FondoClaro
                        )
                    ) {
                        Text("Grande", color = TextoVerde)
                    }
                }
            }
        }

        // 3. Idioma de lectura
        TarjetaVerde(Modifier.fillMaxWidth()) {
            Column {
                TextoSerif("Idioma de lectura", size = 15 + multiplicadorTexto, peso = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Button(
                        onClick = { onIdiomaChange(true) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (esEspanol) Amarillo else FondoClaro
                        )
                    ) {
                        Text("Español", color = TextoVerde)
                    }
                    Button(
                        onClick = { onIdiomaChange(false) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (!esEspanol) Amarillo else FondoClaro
                        )
                    ) {
                        Text("English", color = TextoVerde)
                    }
                }
            }
        }

        // Botón para probar la voz
        TarjetaVerde(
            modifier = Modifier.fillMaxWidth(),
            onClick = onProbarVoz
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextoSerif("🔊 Probar voz actual", size = 16 + multiplicadorTexto, peso = FontWeight.Bold)
            }
        }

        // Ver la guía de uso otra vez
        TarjetaVerde(
            modifier = Modifier.fillMaxWidth(),
            onClick = onVerGuia
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextoSerif(
                    if (esEspanol) "Ver guía de uso" else "View usage guide",
                    size = 16 + multiplicadorTexto, peso = FontWeight.Bold
                )
            }
        }

        // Cuenta
        TarjetaAmarilla(Modifier.fillMaxWidth()) {
            TextoSerif(
                (if (esEspanol) "Cuenta: " else "Account: ") + (correo ?: ""),
                TextoVerde, 14 + multiplicadorTexto, FontWeight.Bold
            )
        }
        TarjetaVerde(
            modifier = Modifier.fillMaxWidth(),
            onClick = onCerrarSesion
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextoSerif(
                    if (esEspanol) "Cerrar sesión" else "Sign out",
                    size = 16 + multiplicadorTexto, peso = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun PantallaResultado(
    nombre: String,
    dosis: String,
    descripcion: String,
    deltaTamaño: Int,
    onGuardar: () -> Unit,
    onRepetir: () -> Unit
) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        TarjetaVerde(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                TextoSerif(
                    nombre, Color.White, 26 + deltaTamaño, FontWeight.Bold,
                    align = TextAlign.Center
                )
                if (dosis.isNotBlank()) {
                    TextoSerif(
                        dosis, Color.White, 26 + deltaTamaño, FontWeight.Bold,
                        align = TextAlign.Center
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        TarjetaAmarilla(Modifier.fillMaxWidth()) {
            TextoSerif("Descripción:", TextoVerde, 14 + deltaTamaño, FontWeight.Bold)
            TextoSerif("“$descripcion”", TextoVerde, 14 + deltaTamaño)
        }
        Spacer(Modifier.height(12.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TarjetaVerde(Modifier.weight(1f), onClick = onGuardar) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextoSerif("Guardar", size = 14 + deltaTamaño)
                }
            }
            TarjetaVerde(Modifier.weight(1f), onClick = onRepetir) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextoSerif("Repetir", size = 14 + deltaTamaño)
                }
            }
        }
    }
}

@Composable
fun PantallaGuia(
    texto: String,
    paso: Int,
    total: Int,
    esEspanol: Boolean,
    deltaTamaño: Int,
    onSiguiente: () -> Unit,
    onOmitir: () -> Unit
) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        TarjetaAmarilla(Modifier.fillMaxWidth()) {
            TextoSerif(
                if (esEspanol) "Guía de uso $paso de $total" else "Usage guide $paso of $total",
                TextoVerde, 14 + deltaTamaño, FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            TextoSerif(texto, TextoVerde, 18 + deltaTamaño)
        }

        Spacer(Modifier.weight(1f))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TarjetaVerde(Modifier.weight(1f), onClick = onOmitir) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextoSerif(if (esEspanol) "Omitir" else "Skip", size = 16 + deltaTamaño)
                }
            }
            TarjetaVerde(Modifier.weight(1f), onClick = onSiguiente) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val etiqueta = if (paso < total) {
                        if (esEspanol) "Siguiente" else "Next"
                    } else {
                        if (esEspanol) "Terminar" else "Finish"
                    }
                    TextoSerif(etiqueta, size = 16 + deltaTamaño)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}