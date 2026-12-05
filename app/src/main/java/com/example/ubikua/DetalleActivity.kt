package com.example.ubikua

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat


class DetalleActivity : AppCompatActivity() {

    companion object {
        private const val CANAL_ID = "canal_ubikua_favoritos"
        private const val NOTIFICATION_ID = 101
        private const val CODIGO_PERMISO_NOTI = 200
    }

    private lateinit var tvNombreDetalle: TextView
    private lateinit var tvDireccionDetalle: TextView
    private lateinit var tvCoordenadasDetalle: TextView
    private lateinit var tvCategoriaDetalle: TextView
    private lateinit var btnGuardarBD: Button
    private lateinit var btnEditarFavorito: Button
    private lateinit var btnFavorito: ImageButton

    private lateinit var dbHelper: DatabaseHelper
    private var lugarFavorito = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_detalle)

        dbHelper = DatabaseHelper(this)

        tvNombreDetalle = findViewById(R.id.tvNombreDetalle)
        tvDireccionDetalle = findViewById(R.id.tvDireccionDetalle)
        tvCoordenadasDetalle = findViewById(R.id.tvCoordenadasDetalle)
        tvCategoriaDetalle = findViewById(R.id.tvCategoriaDetalle)
        btnGuardarBD = findViewById(R.id.btnGuardarBD)
        btnEditarFavorito = findViewById(R.id.btnEditarFavorito)
        btnFavorito = findViewById(R.id.btnFavorito)

        mostrarInformacionLugar()
        crearCanalNoti()

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
    }

    private fun mostrarInformacionLugar() {
        val rawPlaceId = intent.getLongExtra("EXTRA_PLACE_ID", -1L)
        var nombre = intent.getStringExtra("EXTRA_NOMBRE") ?: "Lugar Desconocido"
        val direccion = intent.getStringExtra("EXTRA_DIRECCION") ?: "Sin Dirección"
        val lat = intent.getStringExtra("EXTRA_LAT") ?: "0.0"
        val lon = intent.getStringExtra("EXTRA_LON") ?: "0.0"
        val categoria = intent.getStringExtra("EXTRA_CATEGORIA") ?: "N/A"

        // Si el API no devuelve place_id, se genera un ID único basado en sus datos
        val placeId = if (rawPlaceId != -1L) {
            rawPlaceId
        } else {
            "$nombre$lat$lon".hashCode().toLong()
        }

        // Mostrar datos en pantalla
        tvNombreDetalle.text = nombre
        tvDireccionDetalle.text = direccion
        tvCoordenadasDetalle.text = "Lat: $lat, Lon: $lon"
        tvCategoriaDetalle.text = categoria

        // 1. Verificar en SQLite si el lugar ya estaba guardado previamente
        lugarFavorito = dbHelper.existeLugarFavorito(placeId)
        actualizarEstadoBoton()

        // 2. Acción de guardar o eliminar al presionar el botón
        val gestionarFavorito = {
            if (lugarFavorito) {
                val eliminado = dbHelper.eliminarLugarFavorito(placeId)
                if (eliminado) {
                    lugarFavorito = false
                    actualizarEstadoBoton()
                    Toast.makeText(this, "$nombre eliminado de favoritos", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "No se pudo eliminar de favoritos", Toast.LENGTH_SHORT).show()
                }
            } else {
                val guardado = dbHelper.guardarLugarFavorito(
                    placeId = placeId,
                    nombreLugar = nombre,
                    direccion = direccion,
                    latitud = lat,
                    longitud = lon,
                    categoria = categoria
                )
                if (guardado) {
                    lugarFavorito = true
                    actualizarEstadoBoton()
                    mostrarNotificacionFavorito(nombre)
                    Toast.makeText(this, "$nombre guardado en favoritos", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Error al guardar en favoritos", Toast.LENGTH_SHORT).show()
                }
            }
        }

        // 3. Acción de editar el nombre del favorito en SQLite (UPDATE)
        btnEditarFavorito.setOnClickListener {
            val inputNombre = EditText(this)
            inputNombre.setText(tvNombreDetalle.text.toString())

            AlertDialog.Builder(this)
                .setTitle("Editar lugar favorito")
                .setMessage("Ingresa el nuevo nombre o alias para este lugar:")
                .setView(inputNombre)
                .setPositiveButton("Guardar cambios") { _, _ ->
                    val nuevoNombre = inputNombre.text.toString().trim()
                    if (nuevoNombre.isNotEmpty()) {
                        val actualizado = dbHelper.actualizarNombreFavorito(placeId, nuevoNombre)
                        if (actualizado) {
                            nombre = nuevoNombre
                            tvNombreDetalle.text = nuevoNombre
                            Toast.makeText(this, "Favorito actualizado correctamente", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(this, "Error al actualizar el registro", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }

        btnFavorito.setOnClickListener { gestionarFavorito() }
        btnGuardarBD.setOnClickListener { gestionarFavorito() }
    }

    private fun actualizarEstadoBoton() {
        if (lugarFavorito) {
            btnFavorito.setImageResource(R.drawable.favorito)
            btnGuardarBD.text = "ELIMINAR DE FAVORITOS"
            btnEditarFavorito.visibility = View.VISIBLE
        } else {
            btnFavorito.setImageResource(R.drawable.no_favorite)
            btnGuardarBD.text = "GUARDAR EN FAVORITOS"
            btnEditarFavorito.visibility = View.GONE
        }
    }

    private fun crearCanalNoti() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(
                CANAL_ID,
                "Notificaciones UBIKUA",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Canal para notificar lugares guardados en favoritos"
            }

            val adminNotificaciones = getSystemService(NotificationManager::class.java)
            adminNotificaciones.createNotificationChannel(canal)
        }
    }

    private fun mostrarNotificacionFavorito(nombreLugar: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                CODIGO_PERMISO_NOTI
            )
            Toast.makeText(this, "Autoriza el permiso de notificaciones y vuelve a intentar", Toast.LENGTH_SHORT).show()
            return
        }

        val notificacion = NotificationCompat.Builder(this, CANAL_ID)
            .setSmallIcon(R.drawable.favorito)
            .setContentTitle("UBIKUA - Nuevo Favorito")
            .setContentText("Guardaste \"$nombreLugar\" en tus lugares favoritos")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat
            .from(this)
            .notify(NOTIFICATION_ID, notificacion)
    }
}