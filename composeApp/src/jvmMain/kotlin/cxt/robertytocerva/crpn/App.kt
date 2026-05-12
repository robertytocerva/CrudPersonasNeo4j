package cxt.robertytocerva.crpn

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App() {
    val neo4jService = remember { Neo4jService() }
    val scope = rememberCoroutineScope()

    MaterialTheme {
        var personas by remember { mutableStateOf(listOf<Persona>()) }
        var nombre by remember { mutableStateOf("") }
        var apellidos by remember { mutableStateOf("") }
        var fechaNacimiento by remember { mutableStateOf("") }
        var experiencia by remember { mutableStateOf("") }
        var relacionesSeleccionadas by remember { mutableStateOf(mapOf<String, String>()) }
        var editingPersona by remember { mutableStateOf<Persona?>(null) }
        var showDatePicker by remember { mutableStateOf(false) }
        var showRelacionesDialog by remember { mutableStateOf(false) }
        var isLoading by remember { mutableStateOf(false) }
        var errorMessage by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(Unit) {
            scope.launch {
                isLoading = true
                try {
                    personas = withContext(Dispatchers.IO) {
                        neo4jService.getAllPersonas()
                    }
                } catch (e: Exception) {
                    errorMessage = "Error al conectar con Neo4j: ${e.message}"
                }
                isLoading = false
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("CRUD de Personas", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = nombre,
                        onValueChange = { nombre = it },
                        label = { Text("Nombre") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = apellidos,
                        onValueChange = { apellidos = it },
                        label = { Text("Apellidos") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = fechaNacimiento,
                        onValueChange = { fechaNacimiento = it },
                        label = { Text("Fecha de Nacimiento (YYYY-MM-DD)") },
                        modifier = Modifier.fillMaxWidth(),
                        trailingIcon = {
                            IconButton(onClick = { showDatePicker = true }) {
                                Text("📅")
                            }
                        }
                    )

                    OutlinedTextField(
                        value = experiencia,
                        onValueChange = { experiencia = it },
                        label = { Text("Experiencia") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Relaciones: ${relacionesSeleccionadas.size} seleccionadas")
                        TextButton(onClick = { showRelacionesDialog = true }) {
                            Text(if (editingPersona != null) "Editar" else "Seleccionar")
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            if (nombre.isNotBlank()) {
                                val nuevaPersona = Persona(
                                    id = if (editingPersona != null) editingPersona!!.id else "",
                                    nombre = nombre,
                                    apellidos = apellidos,
                                    fechaNacimiento = fechaNacimiento,
                                    experiencia = experiencia,
                                    relaciones = relacionesSeleccionadas
                                )
                                scope.launch {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            neo4jService.savePersona(nuevaPersona)
                                        }
                                        personas = withContext(Dispatchers.IO) {
                                            neo4jService.getAllPersonas()
                                        }
                                        editingPersona = null
                                        nombre = ""
                                        apellidos = ""
                                        fechaNacimiento = ""
                                        experiencia = ""
                                        relacionesSeleccionadas = emptyMap()
                                    } catch (e: Exception) {
                                        errorMessage = "Error al guardar: ${e.message}"
                                    }
                                }
                            }
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(if (editingPersona == null) "Agregar" else "Actualizar")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                items(personas) { persona ->
                    val personasRelacionadas = personas.filter { it.id in persona.relaciones.keys }
                    ListItem(
                        headlineContent = { Text("${persona.nombre} ${persona.apellidos}") },
                        supportingContent = {
                            Column {
                                Text("Fecha: ${persona.fechaNacimiento} | Exp: ${persona.experiencia}")
                                if (personasRelacionadas.isNotEmpty()) {
                                    val relacionesTexto = persona.relaciones.entries.joinToString(", ") { (id, tipo) ->
                                        val p = personas.find { it.id == id }
                                        "${p?.nombre} ${p?.apellidos} ($tipo)"
                                    }
                                    Text("Relaciones: $relacionesTexto")
                                }
                            }
                        },
                        trailingContent = {
                            Row {
                                IconButton(onClick = {
                                    editingPersona = persona
                                    nombre = persona.nombre
                                    apellidos = persona.apellidos
                                    fechaNacimiento = persona.fechaNacimiento
                                    experiencia = persona.experiencia
                                    relacionesSeleccionadas = persona.relaciones
                                }) {
                                    Text("✏️")
                                }
                                IconButton(onClick = {
                                    scope.launch {
                                        try {
                                            withContext(Dispatchers.IO) {
                                                neo4jService.deletePersona(persona.id)
                                            }
                                            personas = personas.filter { it.id != persona.id }
                                        } catch (e: Exception) {
                                            errorMessage = "Error al eliminar: ${e.message}"
                                        }
                                    }
                                }) {
                                    Text("🗑️")
                                }
                            }
                        }
                    )
                    HorizontalDivider()
                }
            }
        }

        if (showDatePicker) {
            val datePickerState = rememberDatePickerState()
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val date = Instant.ofEpochMilli(millis)
                                .atZone(ZoneId.systemDefault())
                                .toLocalDate()
                            fechaNacimiento = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
                        }
                        showDatePicker = false
                    }) {
                        Text("OK")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDatePicker = false }) {
                        Text("Cancelar")
                    }
                }
            ) {
                DatePicker(state = datePickerState)
            }
        }

        if (showRelacionesDialog) {
            var busqueda by remember { mutableStateOf("") }
            val relacionesDisponibles = personas.filter {
                it.id != editingPersona?.id
            }.filter {
                it.nombre.contains(busqueda, ignoreCase = true) ||
                it.apellidos.contains(busqueda, ignoreCase = true)
            }
            val tiposRelacion = listOf("CONOCE", "AMIGO", "FAMILIA", "COMPANERO", "CLIENTE", "PROVEEDOR")

            AlertDialog(
                onDismissRequest = { showRelacionesDialog = false },
                title = { Text("Seleccionar Relaciones") },
                text = {
                    Column {
                        OutlinedTextField(
                            value = busqueda,
                            onValueChange = { busqueda = it },
                            label = { Text("Buscar") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyColumn(modifier = Modifier.height(250.dp)) {
                            items(relacionesDisponibles) { p ->
                                val estaSeleccionada = p.id in relacionesSeleccionadas.keys
                                val tipoActual = relacionesSeleccionadas[p.id] ?: "CONOCE"
                                var tipoSeleccionado by remember(p.id) { mutableStateOf(tipoActual) }

                                Card(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = estaSeleccionada,
                                                onCheckedChange = { checked ->
                                                    relacionesSeleccionadas = if (checked) {
                                                        relacionesSeleccionadas + (p.id to tipoSeleccionado)
                                                    } else {
                                                        relacionesSeleccionadas - p.id
                                                    }
                                                }
                                            )
                                            Text("${p.nombre} ${p.apellidos}")
                                        }
                                        if (estaSeleccionada) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(start = 48.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("Tipo: ", modifier = Modifier.width(50.dp))
                                                tiposRelacion.forEach { tipo ->
                                                    FilterChip(
                                                        selected = tipoSeleccionado == tipo,
                                                        onClick = {
                                                            tipoSeleccionado = tipo
                                                            relacionesSeleccionadas = relacionesSeleccionadas + (p.id to tipo)
                                                        },
                                                        label = { Text(tipo, style = MaterialTheme.typography.labelSmall) },
                                                        modifier = Modifier.padding(end = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showRelacionesDialog = false }) {
                        Text("Aceptar")
                    }
                }
            )
        }
    }
}