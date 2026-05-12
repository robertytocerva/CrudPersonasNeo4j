package cxt.robertytocerva.crpn

import org.neo4j.driver.*

class Neo4jService {
    private val driver: Driver = GraphDatabase.driver(
        "bolt://localhost:7687",
        AuthTokens.basic("neo4j", "Robe#2004")
    )

    private fun getSession() = driver.session(org.neo4j.driver.SessionConfig.forDatabase("person"))

    fun getAllPersonas(): List<Persona> {
        getSession().use { session ->
            session.run("MERGE (root:Raiz {nombre: 'Personas'})")
            val result = session.run(
                "MATCH (root:Raiz)-[:TIENE]->(p:Persona) " +
                "RETURN p.id AS id, p.nombre AS nombre, p.apellidos AS apellidos, " +
                "p.fechaNacimiento AS fechaNacimiento, p.experiencia AS experiencia"
            )
            val personas = result.list { record ->
                Persona(
                    id = record["id"].asString(),
                    nombre = record["nombre"].asString(),
                    apellidos = record["apellidos"].asString(),
                    fechaNacimiento = record["fechaNacimiento"].asString(),
                    experiencia = record["experiencia"].asString()
                )
            }
            return personas.map { persona ->
                val relaciones = getRelaciones(persona.id)
                persona.copy(relaciones = relaciones)
            }
        }
    }

    private fun getRelaciones(personaId: String): Map<String, String> {
        getSession().use { session ->
            val result = session.run(
                "MATCH (p1:Persona {id: \$id})-[r]->(p2:Persona) " +
                "WHERE type(r) IN ['CONOCE', 'AMIGO', 'FAMILIA', 'COMPANERO', 'CLIENTE', 'PROVEEDOR'] " +
                "RETURN p2.id AS relacionadoId, type(r) AS tipoRelacion",
                Values.parameters("id", personaId)
            )
            return result.list { 
                it["relacionadoId"].asString() to it["tipoRelacion"].asString() 
            }.toMap()
        }
    }

    fun savePersona(persona: Persona): Persona {
        val id = if (persona.id.isBlank()) java.util.UUID.randomUUID().toString() else persona.id
        getSession().use { session ->
            session.run(
                "MATCH (root:Raiz) MERGE (root)-[:TIENE]->(p:Persona {id: \$id}) " +
                "SET p.nombre = \$nombre, p.apellidos = \$apellidos, " +
                "p.fechaNacimiento = \$fechaNacimiento, p.experiencia = \$experiencia",
                Values.parameters(
                    "id", id,
                    "nombre", persona.nombre,
                    "apellidos", persona.apellidos,
                    "fechaNacimiento", persona.fechaNacimiento,
                    "experiencia", persona.experiencia
                )
            )

            session.run(
                "MATCH (p1:Persona {id: \$id})-[r:CONOCE|AMIGO|FAMILIA|COMPANERO|CLIENTE|PROVEEDOR]->(rel) DELETE r",
                Values.parameters("id", id)
            )

            persona.relaciones.forEach { (relacionadoId, tipoRelacion) ->
                val tipo = if (tipoRelacion.isBlank()) "CONOCE" else tipoRelacion.uppercase().replace(" ", "_")
                session.run(
                    "MATCH (p1:Persona {id: \$id}), (p2:Persona {id: \$relacionadoId}) " +
                    "MERGE (p1)-[r:$tipo]->(p2)",
                    Values.parameters("id", id, "relacionadoId", relacionadoId)
                )
            }
        }
        
        val relacionesGuardadas = persona.relaciones
        return persona.copy(id = id, relaciones = relacionesGuardadas)
    }

    fun deletePersona(id: String) {
        getSession().use { session ->
            session.run(
                "MATCH (p:Persona {id: \$id}) DETACH DELETE p",
                Values.parameters("id", id)
            )
        }
    }

    fun close() {
        driver.close()
    }
}