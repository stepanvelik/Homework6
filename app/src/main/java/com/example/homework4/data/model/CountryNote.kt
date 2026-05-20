package com.example.homework4.data.model

data class CountryNote(
    val countryCode: String,
    val countryName: String,
    val region: String,
    val flagUrl: String,
    val status: TravelStatus,
    val note: String,
    val updatedAtMillis: Long
)

