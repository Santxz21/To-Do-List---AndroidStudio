package api

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface ApiService {
    @POST("users")
    suspend fun registrarUsuario(
        @Body usuario: NuevoUsuarioRequest
    ): Response<ApiResponse>
}


