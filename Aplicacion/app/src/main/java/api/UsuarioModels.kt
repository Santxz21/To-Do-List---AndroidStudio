package api

// Datos que envías al servidor para crear el usuario

data class NuevoUsuarioRequest(
    val name: String,
    val email: String,
    val password: String
)

data class ApiResponse(
    val status: String?,
    val mensaje: String?
)
