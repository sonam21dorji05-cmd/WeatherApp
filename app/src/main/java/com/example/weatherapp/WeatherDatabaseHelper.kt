package com.example.weatherapp

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class WeatherRecord(
    val id: Long = 0,
    val locationName: String,
    val temperature: Double,
    val condition: String,
    val humidity: Int,
    val windSpeed: Double,
    val timestamp: String
)

class WeatherDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "weather_app.db"
        private const val DATABASE_VERSION = 1

        const val TABLE_NAME = "weather_records"
        const val COL_ID = "id"
        const val COL_LOCATION = "location_name"
        const val COL_TEMP = "temperature"
        const val COL_CONDITION = "condition_text"
        const val COL_HUMIDITY = "humidity"
        const val COL_WIND = "wind_speed"
        const val COL_TIMESTAMP = "timestamp"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTable = """
            CREATE TABLE $TABLE_NAME (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_LOCATION TEXT NOT NULL,
                $COL_TEMP REAL NOT NULL,
                $COL_CONDITION TEXT NOT NULL,
                $COL_HUMIDITY INTEGER NOT NULL,
                $COL_WIND REAL NOT NULL,
                $COL_TIMESTAMP TEXT NOT NULL
            )
        """.trimIndent()
        db.execSQL(createTable)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_NAME")
        onCreate(db)
    }

    fun insertRecord(record: WeatherRecord): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_LOCATION, record.locationName)
            put(COL_TEMP, record.temperature)
            put(COL_CONDITION, record.condition)
            put(COL_HUMIDITY, record.humidity)
            put(COL_WIND, record.windSpeed)
            put(COL_TIMESTAMP, record.timestamp)
        }
        val id = db.insert(TABLE_NAME, null, values)
        db.close()
        return id
    }

    fun getAllRecords(): List<WeatherRecord> {
        val records = mutableListOf<WeatherRecord>()
        val db = readableDatabase
        val cursor = db.query(
            TABLE_NAME, null, null, null, null, null,
            "$COL_ID DESC"
        )
        cursor.use {
            while (it.moveToNext()) {
                records.add(
                    WeatherRecord(
                        id = it.getLong(it.getColumnIndexOrThrow(COL_ID)),
                        locationName = it.getString(it.getColumnIndexOrThrow(COL_LOCATION)),
                        temperature = it.getDouble(it.getColumnIndexOrThrow(COL_TEMP)),
                        condition = it.getString(it.getColumnIndexOrThrow(COL_CONDITION)),
                        humidity = it.getInt(it.getColumnIndexOrThrow(COL_HUMIDITY)),
                        windSpeed = it.getDouble(it.getColumnIndexOrThrow(COL_WIND)),
                        timestamp = it.getString(it.getColumnIndexOrThrow(COL_TIMESTAMP))
                    )
                )
            }
        }
        db.close()
        return records
    }

    fun updateRecord(record: WeatherRecord): Int {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_LOCATION, record.locationName)
            put(COL_TEMP, record.temperature)
            put(COL_CONDITION, record.condition)
            put(COL_HUMIDITY, record.humidity)
            put(COL_WIND, record.windSpeed)
            put(COL_TIMESTAMP, record.timestamp)
        }
        val rows = db.update(TABLE_NAME, values, "$COL_ID = ?", arrayOf(record.id.toString()))
        db.close()
        return rows
    }

    fun deleteRecord(id: Long): Int {
        val db = writableDatabase
        val rows = db.delete(TABLE_NAME, "$COL_ID = ?", arrayOf(id.toString()))
        db.close()
        return rows
    }
}