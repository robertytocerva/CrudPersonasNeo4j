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
        var id by remember { mutableStateOf("") }
        var nombre by remember { mutableStateOf("") }
        var apellidos by remember { mutableStateOf("") }
        var fechaNacimiento by remember { mutableStateOf("") }
        var experiencia by remember { mutableStateOf("") }
        var editingPersona by remember { mutableStateOf<Persona?>(null) }
        var showDatePicker by remember { mutableStateOf(false) }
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

            // Formulario
            Card(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = id,
                        onValueChange = { id = it },
                        label = { Text("ID") },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = editingPersona == null
                    )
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

                    // Selector de Fecha
                    OutlinedTextField(
                        value = fechaNacimiento,
                        onValueChange = { fechaNacimiento = it },
                        label = { Text("Fecha de Nacimiento (YYYY-MM-DD)") },
                        modifier = Modifier.fillMaxWidth(),
                        trailingIcon = {
                            IconButton(onClick = { showDatePicker = true }) {
                                Text("📅") // Usando emoji en lugar de Icon para evitar errores de referencia
                            }
                        }
                    )

                    OutlinedTextField(
                        value = experiencia,
                        onValueChange = { experiencia = it },
                        label = { Text("Experiencia") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            if (id.isNotBlank() && nombre.isNotBlank()) {
                                val nuevaPersona = Persona(id, nombre, apellidos, fechaNacimiento, experiencia)
                                scope.launch {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            neo4jService.savePersona(nuevaPersona)
                                        }
                                        personas = if (editingPersona == null) {
                                            personas + nuevaPersona
                                        } else {
                                            personas.map {
                                                if (it.id == editingPersona?.id) nuevaPersona else it
                                            }
                                        }
                                        editingPersona = null
                                        id = ""
                                        nombre = ""
                                        apellidos = ""
                                        fechaNacimiento = ""
                                        experiencia = ""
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

            // Lista de Personas
            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                items(personas) { persona ->
                    ListItem(
                        headlineContent = { Text("${persona.nombre} ${persona.apellidos}") },
                        supportingContent = { Text("ID: ${persona.id} | Fecha: ${persona.fechaNacimiento} | Exp: ${persona.experiencia}") },
                        trailingContent = {
                            Row {
                                IconButton(onClick = {
                                    editingPersona = persona
                                    id = persona.id
                                    nombre = persona.nombre
                                    apellidos = persona.apellidos
                                    fechaNacimiento = persona.fechaNacimiento
                                    experiencia = persona.experiencia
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

        // Diálogo simple para selector de fecha (Date Picker de Material3)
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
    }
}