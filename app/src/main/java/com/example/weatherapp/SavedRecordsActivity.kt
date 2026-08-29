package com.example.weatherapp

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class SavedRecordsActivity : AppCompatActivity() {

    private lateinit var dbHelper: WeatherDatabaseHelper
    private lateinit var adapter: WeatherRecordAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var tvEmptyState: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_saved_records)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        dbHelper = WeatherDatabaseHelper(this)

        recyclerView = findViewById(R.id.recyclerViewRecords)
        tvEmptyState = findViewById(R.id.tvEmptyState)
        recyclerView.layoutManager = LinearLayoutManager(this)

        adapter = WeatherRecordAdapter(
            mutableListOf(),
            onUpdateClick = { record -> showUpdateDialog(record) },
            onDeleteClick = { record -> confirmDelete(record) }
        )
        recyclerView.adapter = adapter

        loadRecords()
    }

    private fun loadRecords() {
        val records = dbHelper.getAllRecords()
        adapter.updateData(records)
        tvEmptyState.visibility = if (records.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
        recyclerView.visibility = if (records.isEmpty()) android.view.View.GONE else android.view.View.VISIBLE
    }

    private fun showUpdateDialog(record: WeatherRecord) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_update_record, null)
        val etLocation = dialogView.findViewById<EditText>(R.id.etDialogLocation)
        val etTemp = dialogView.findViewById<EditText>(R.id.etDialogTemp)
        val etCondition = dialogView.findViewById<EditText>(R.id.etDialogCondition)
        val etHumidity = dialogView.findViewById<EditText>(R.id.etDialogHumidity)
        val etWind = dialogView.findViewById<EditText>(R.id.etDialogWind)

        etLocation.setText(record.locationName)
        etTemp.setText(record.temperature.toString())
        etCondition.setText(record.condition)
        etHumidity.setText(record.humidity.toString())
        etWind.setText(record.windSpeed.toString())

        AlertDialog.Builder(this)
            .setTitle("Update Record")
            .setView(dialogView)
            .setPositiveButton("Save") { _, _ ->
                val location = etLocation.text.toString().trim()
                val temp = etTemp.text.toString().toDoubleOrNull()
                val condition = etCondition.text.toString().trim()
                val humidity = etHumidity.text.toString().toIntOrNull()
                val wind = etWind.text.toString().toDoubleOrNull()

                if (location.isEmpty() || temp == null || condition.isEmpty() || humidity == null || wind == null) {
                    Toast.makeText(this, "Please fill all fields with valid values", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val updated = record.copy(
                    locationName = location,
                    temperature = temp,
                    condition = condition,
                    humidity = humidity,
                    windSpeed = wind
                )
                dbHelper.updateRecord(updated)
                Toast.makeText(this, "Record updated", Toast.LENGTH_SHORT).show()
                loadRecords()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun confirmDelete(record: WeatherRecord) {
        AlertDialog.Builder(this)
            .setTitle("Delete Record")
            .setMessage("Delete the saved record for ${record.locationName}?")
            .setPositiveButton("Delete") { _, _ ->
                dbHelper.deleteRecord(record.id)
                Toast.makeText(this, "Record deleted", Toast.LENGTH_SHORT).show()
                loadRecords()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}