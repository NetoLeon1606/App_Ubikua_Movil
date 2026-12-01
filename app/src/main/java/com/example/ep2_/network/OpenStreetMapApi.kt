package com.example.ubikua.network

import com.example.ubikua.model.Lugar
import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Query

interface OpenStreetMapApi {

    @Headers("User-Agent: EP2_Limpio_Ubikua/1.0")
    @GET("search")
    fun buscarLugar(
        @Query("q") consulta: String,
        @Query("format") formato: String = "json",
        @Query("limit") limite: Int = 1,
        @Query("countrycodes") paises: String = "mx" // Limita las búsquedas preferentemente a México
    ): Call<List<Lugar>>
}