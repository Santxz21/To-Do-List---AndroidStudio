package com.example.todolist

import retrofit2.Call
import retrofit2.http.GET

interface ApiService {

    @GET("posts")
    fun obtenerPosts(): Call<List<Post>>

}