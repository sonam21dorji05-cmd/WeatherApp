package com.example.weatherapp

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class WeatherRecordAdapter(
    private var records: MutableList<WeatherRecord>,
    private val onUpdateClick: (WeatherRecord) -> Unit,
    private val onDeleteClick: (WeatherRecord) -> Unit
) : RecyclerView.Adapter<WeatherRecordAdapter.RecordViewHolder>() {

    inner class RecordViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvLocation: TextView = view.findViewById(R.id.tvItemLocation)
        val tvDetails: TextView = view.findViewById(R.id.tvItemDetails)
        val tvTimestamp: TextView = view.findViewById(R.id.tvItemTimestamp)
        val btnUpdate: android.widget.Button = view.findViewById(R.id.btnItemUpdate)
        val btnDelete: android.widget.Button = view.findViewById(R.id.btnItemDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecordViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_weather_record, parent, false)
        return RecordViewHolder(view)
    }

    override fun onBindViewHolder(holder: RecordViewHolder, position: Int) {
        val record = records[position]
        holder.tvLocation.text = record.locationName
        holder.tvDetails.text =
            "${record.temperature}°C, ${record.condition}, Humidity: ${record.humidity}%, Wind: ${record.windSpeed} m/s"
        holder.tvTimestamp.text = record.timestamp

        holder.btnUpdate.setOnClickListener { onUpdateClick(record) }
        holder.btnDelete.setOnClickListener { onDeleteClick(record) }
    }

    override fun getItemCount(): Int = records.size

    fun updateData(newRecords: List<WeatherRecord>) {
        records = newRecords.toMutableList()
        notifyDataSetChanged()
    }
}