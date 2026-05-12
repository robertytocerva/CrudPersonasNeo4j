package cxt.robertytocerva.crpn

data class Persona(
    val id: String = "",
    val nombre: String = "",
    val apellidos: String = "",
    val fechaNacimiento: String = "",
    val experiencia: String = "",
    val relaciones: Map<String, String> = emptyMap()
)

data class Relacion(
    val desdeId: String = "",
    val hastaId: String = "",
    val tipo: String = "CONOCE"
)
