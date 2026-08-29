package com.example.weatherapp

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.firebase.auth.FirebaseAuth
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var dbHelper: WeatherDatabaseHelper
    private lateinit var prefs: SharedPreferences

    private lateinit var tvLocation: TextView
    private lateinit var tvTemperature: TextView
    private lateinit var tvCondition: TextView
    private lateinit var tvHumidity: TextView
    private lateinit var tvWindSpeed: TextView
    private lateinit var tvError: TextView
    private lateinit var progressBar: ProgressBar

    private lateinit var btnRefresh: Button
    private lateinit var btnSaveRecord: Button
    private lateinit var btnShare: Button
    private lateinit var btnViewSaved: Button
    private lateinit var btnLogout: Button
    private lateinit var btnUnitToggle: Button

    // Holds the most recently fetched weather, so Save/Share can use it
    private var lastWeather: WeatherResponse? = null

    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                getCurrentLocationAndFetchWeather()
            } else {
                showError("Location permission denied. Cannot fetch weather.")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        auth = FirebaseAuth.getInstance()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        dbHelper = WeatherDatabaseHelper(this)
        prefs = getSharedPreferences("weather_app_prefs", Context.MODE_PRIVATE)

        tvLocation = findViewById(R.id.tvLocation)
        tvTemperature = findViewById(R.id.tvTemperature)
        tvCondition = findViewById(R.id.tvCondition)
        tvHumidity = findViewById(R.id.tvHumidity)
        tvWindSpeed = findViewById(R.id.tvWindSpeed)
        tvError = findViewById(R.id.tvError)
        progressBar = findViewById(R.id.progressBar)

        btnRefresh = findViewById(R.id.btnRefresh)
        btnSaveRecord = findViewById(R.id.btnSaveRecord)
        btnShare = findViewById(R.id.btnShare)
        btnViewSaved = findViewById(R.id.btnViewSaved)
        btnLogout = findViewById(R.id.btnLogout)
        btnUnitToggle = findViewById(R.id.btnUnitToggle)

        btnLogout.setOnClickListener { logout() }
        btnRefresh.setOnClickListener { checkPermissionAndFetch() }

        btnSaveRecord.setOnClickListener {
            saveCurrentRecord()
        }

        btnShare.setOnClickListener {
            shareWeather()
        }

        btnViewSaved.setOnClickListener {
            startActivity(Intent(this, SavedRecordsActivity::class.java))
        }

        btnUnitToggle.setOnClickListener {
            toggleUnit()
        }

        // Set initial toggle button label based on saved preference
        btnUnitToggle.text = if (getSavedUnit() == "imperial") "°F" else "°C"

        checkPermissionAndFetch()
    }

    override fun onStart() {
        super.onStart()
        if (auth.currentUser == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }

    private fun logout() {
        auth.signOut()
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    // ---- Location logic ----

    private fun checkPermissionAndFetch() {
        val hasPermission = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            getCurrentLocationAndFetchWeather()
        } else {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    private fun getCurrentLocationAndFetchWeather() {
        if (!isInternetAvailable()) {
            showError("No internet connection. Please check your network and try again.")
            return
        }

        showLoading(true)
        hideError()

        if (ActivityCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            showError("Location permission not granted.")
            showLoading(false)
            return
        }

        fusedLocationClient.lastLocation.addOnSuccessListener { lastLoc ->
            if (lastLoc != null) {
                fetchWeather(lastLoc.latitude, lastLoc.longitude)
            } else {
                requestFreshLocationUpdate()
            }
        }.addOnFailureListener {
            requestFreshLocationUpdate()
        }
    }

    private fun requestFreshLocationUpdate() {
        if (ActivityCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            showLoading(false)
            showError("Location permission not granted.")
            return
        }

        val locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY, 2000L
        ).setMaxUpdates(1).build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation
                fusedLocationClient.removeLocationUpdates(this)
                if (loc != null) {
                    fetchWeather(loc.latitude, loc.longitude)
                } else {
                    showLoading(false)
                    showError("Unable to determine current location. Make sure location is enabled and try again.")
                }
            }
        }

        fusedLocationClient.requestLocationUpdates(
            locationRequest, callback, mainLooper
        )
    }

    // ---- Weather API ----

    private fun fetchWeather(lat: Double, lon: Double) {
        RetrofitClient.weatherApi.getCurrentWeather(
            lat = lat,
            lon = lon,
            apiKey = BuildConfig.OWM_API_KEY,
            units = getSavedUnit()
        ).enqueue(object : Callback<WeatherResponse> {
            override fun onResponse(call: Call<WeatherResponse>, response: Response<WeatherResponse>) {
                showLoading(false)
                if (response.isSuccessful && response.body() != null) {
                    val weather = response.body()!!
                    lastWeather = weather
                    displayWeather(weather)
                } else if (response.code() == 401) {
                    showError("API key not yet active. New OpenWeatherMap keys can take up to 2 hours to activate — please try again shortly.")
                } else {
                    showError("Failed to fetch weather (code ${response.code()}). Please try again.")
                }
            }

            override fun onFailure(call: Call<WeatherResponse>, t: Throwable) {
                showLoading(false)
                showError("Network error: ${t.message ?: "please check your connection and try again."}")
            }
        })
    }

    private fun displayWeather(weather: WeatherResponse) {
        val unitSymbol = if (getSavedUnit() == "imperial") "°F" else "°C"
        tvLocation.text = "Location: ${weather.name}"
        tvTemperature.text = "${weather.main.temp.toInt()}$unitSymbol"
        tvCondition.text = "Condition: ${weather.weather.firstOrNull()?.main ?: "--"}"
        tvHumidity.text = "Humidity: ${weather.main.humidity}%"
        tvWindSpeed.text = "Wind: ${weather.wind.speed} m/s"
    }

    // ---- SQLite save ----

    private fun saveCurrentRecord() {
        val weather = lastWeather
        if (weather == null) {
            Toast.makeText(this, "No weather data to save yet. Refresh first.", Toast.LENGTH_SHORT).show()
            return
        }

        val timestamp = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date())

        val record = WeatherRecord(
            locationName = weather.name,
            temperature = weather.main.temp,
            condition = weather.weather.firstOrNull()?.main ?: "Unknown",
            humidity = weather.main.humidity,
            windSpeed = weather.wind.speed,
            timestamp = timestamp
        )

        val id = dbHelper.insertRecord(record)
        if (id != -1L) {
            Toast.makeText(this, "Weather record saved", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Failed to save record", Toast.LENGTH_SHORT).show()
        }
    }

    // ---- Implicit share intent ----

    private fun shareWeather() {
        val weather = lastWeather
        if (weather == null) {
            Toast.makeText(this, "No weather data to share yet. Refresh first.", Toast.LENGTH_SHORT).show()
            return
        }

        val unitSymbol = if (getSavedUnit() == "imperial") "°F" else "°C"
        val shareText = "Weather in ${weather.name}: " +
                "${weather.main.temp.toInt()}$unitSymbol, " +
                "${weather.weather.firstOrNull()?.main ?: ""}, " +
                "Humidity: ${weather.main.humidity}%, " +
                "Wind: ${weather.wind.speed} m/s"

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Weather Update")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }

        startActivity(Intent.createChooser(shareIntent, "Share weather via"))
    }

    // ---- SharedPreferences: unit toggle ----

    private fun getSavedUnit(): String {
        return prefs.getString("temp_unit", "metric") ?: "metric"
    }

    private fun toggleUnit() {
        val current = getSavedUnit()
        val newUnit = if (current == "metric") "imperial" else "metric"
        prefs.edit().putString("temp_unit", newUnit).apply()
        btnUnitToggle.text = if (newUnit == "imperial") "°F" else "°C"
        Toast.makeText(
            this,
            "Unit switched to ${if (newUnit == "imperial") "Fahrenheit" else "Celsius"}",
            Toast.LENGTH_SHORT
        ).show()
        checkPermissionAndFetch() // re-fetch weather in new unit
    }

    // ---- Connectivity check ----

    private fun isInternetAvailable(): Boolean {
        val connectivityManager =
            getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities =
            connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    // ---- UI helpers ----

    private fun showLoading(loading: Boolean) {
        progressBar.visibility = if (loading) android.view.View.VISIBLE else android.view.View.GONE
    }

    private fun showError(message: String) {
        tvError.text = message
        tvError.visibility = android.view.View.VISIBLE
    }

    private fun hideError() {
        tvError.visibility = android.view.View.GONE
    }
}