package api

// Debe coincidir EXACTAMENTE con el body de POST /users del Swagger:
// { "name": "string", "email": "user@example.com", "password": "stringst", "photoUrl": "string" }
data class NuevoUsuarioRequest(
    val name: String,
    val email: String,
    val password: String,
    val photoUrl: String? = "http://localhost"   // si el servidor lo marca como obligatorio, pásale "" o una URL
)

data class ApiResponse(
    val mensaje: String? = null,
    val message: String? = null
)