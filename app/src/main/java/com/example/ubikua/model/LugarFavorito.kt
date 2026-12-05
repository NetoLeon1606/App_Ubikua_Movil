package com.example.ubikua.model

data class LugarFavorito(
    val placeId: Long,
    val nombreLugar: String,
    val direccion: String,
    val latitud: String,
    val longitud: String,
    val categoria: String
)