package com.example.ubikua
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.view.View
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.load.model.LazyHeaders
import com.example.ubikua.model.LugarFavorito
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.tan

class FavoritosActivity : AppCompatActivity(), SensorEventListener {

    private lateinit var bottomNavigationView: BottomNavigationView
    private lateinit var auth: FirebaseAuth
    private lateinit var credentialManager: CredentialManager

    private lateinit var gridFavoritos: GridLayout
    private lateinit var tvEstado: TextView
    private lateinit var dbHelper: DatabaseHelper

    // Variables para el sensor de luz (Modo Oscuro)
    private lateinit var sensorManager: SensorManager
    private var sensorLuz: Sensor? = null
    private lateinit var imgFondoFavoritos: ImageView
    private lateinit var tvTituloFavoritos: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_favoritos)

        bottomNavigationView = findViewById(R.id.bottomNavigation)
        auth = FirebaseAuth.getInstance()
        credentialManager = CredentialManager.create(this)

        gridFavoritos = findViewById(R.id.gridFavoritos)
        tvEstado = findViewById(R.id.tvEstado)
        dbHelper = DatabaseHelper(this)

        imgFondoFavoritos = findViewById(R.id.imgFondoFavoritos)
        tvTituloFavoritos = findViewById(R.id.tvTituloFavoritos)

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        sensorLuz = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)

        menuNavegacion()
        consultarFavoritos()
    }

    override fun onResume() {
        super.onResume()
        bottomNavigationView.selectedItemId = R.id.nav_favoritos
        consultarFavoritos()
        sensorLuz?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_LIGHT) {
            val lux = event.values[0]

            if (lux < 20f) {
                // MODO OSCURO (poca luz detectada)
                imgFondoFavoritos.setImageDrawable(null)
                imgFondoFavoritos.setBackgroundColor(Color.parseColor("#121212"))
                tvTituloFavoritos.setTextColor(Color.WHITE)
                tvEstado.setTextColor(Color.LTGRAY)
            } else {
                // MODO CLARO / NORMAL (buena iluminación)
                imgFondoFavoritos.setBackgroundColor(Color.TRANSPARENT)
                imgFondoFavoritos.setImageResource(R.drawable.expopantalla) // Cambia por tu imagen de fondo original si tiene otro nombre
                tvTituloFavoritos.setTextColor(Color.BLACK)
                tvEstado.setTextColor(Color.DKGRAY)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No se requiere acción adicional
    }

    private fun menuNavegacion() {
        bottomNavigationView.selectedItemId = R.id.nav_favoritos

        bottomNavigationView.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_inicio -> {
                    startActivity(Intent(this, RutaActivity::class.java))
                    true
                }
                R.id.nav_favoritos -> true
                R.id.nav_salir -> {
                    cerrarSesionGoogle()
                    true
                }
                else -> false
            }
        }
    }

    private fun cerrarSesionGoogle() {
        auth.signOut()

        lifecycleScope.launch {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Toast.makeText(this@FavoritosActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
            val intent = Intent(this@FavoritosActivity, MainActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
        }
    }

    private fun mostrarLugaresFavoritos(favoritos: List<LugarFavorito>) {
        for (lugar in favoritos) {
            val vistaLugar = layoutInflater.inflate(
                R.layout.item_favorito,
                gridFavoritos,
                false
            )

            val imgMapa = vistaLugar.findViewById<ImageView>(R.id.imgFavoritoMapa)
            val tvNombre = vistaLugar.findViewById<TextView>(R.id.tvFavoritoNombre)
            val tvCategoria = vistaLugar.findViewById<TextView>(R.id.tvFavoritoCategoria)

            tvNombre.text = lugar.nombreLugar
            tvCategoria.text = lugar.categoria

            val lat = lugar.latitud.toDoubleOrNull() ?: 0.0
            val lon = lugar.longitud.toDoubleOrNull() ?: 0.0
            val glideUrl = GlideUrl(
                obtenerUrlTileOSM(lat, lon, zoom = 15),
                LazyHeaders.Builder()
                    .addHeader("User-Agent", "EP2_Limpio_Ubikua/1.0")
                    .build()
            )

            Glide.with(this)
                .load(glideUrl)
                .placeholder(R.drawable.expopantalla)
                .error(R.drawable.expopantalla)
                .centerCrop()
                .into(imgMapa)

            vistaLugar.setOnClickListener {
                val intent = Intent(this, DetalleActivity::class.java).apply {
                    putExtra("EXTRA_PLACE_ID", lugar.placeId)
                    putExtra("EXTRA_NOMBRE", lugar.nombreLugar)
                    putExtra("EXTRA_DIRECCION", lugar.direccion)
                    putExtra("EXTRA_LAT", lugar.latitud)
                    putExtra("EXTRA_LON", lugar.longitud)
                    putExtra("EXTRA_CATEGORIA", lugar.categoria)
                }
                startActivity(intent)
            }

            gridFavoritos.addView(vistaLugar)
        }
    }

    private fun consultarFavoritos() {
        val favoritos = dbHelper.obtenerLugaresFavoritos()

        gridFavoritos.removeAllViews()

        if (favoritos.isEmpty()) {
            tvEstado.text = "No tienes ningún lugar guardado en favoritos :("
            tvEstado.visibility = View.VISIBLE
        } else {
            tvEstado.visibility = View.GONE
            mostrarLugaresFavoritos(favoritos)
        }
    }

    private fun obtenerUrlTileOSM(lat: Double, lon: Double, zoom: Int): String {
        val n = 1 shl zoom
        val x = ((lon + 180.0) / 360.0 * n).toInt()
        val latRad = Math.toRadians(lat)
        val y = ((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n).toInt()
        return "https://tile.openstreetmap.org/$zoom/$x/$y.png"
    }
}