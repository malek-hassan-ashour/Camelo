package com.camelo.browser.datausage

import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "daily_usage",
    primaryKeys = ["date", "transport"],
    indices = [Index(value = ["date"])],
)
data class DailyUsageEntity(
    val date: String, // ISO-8601 local date: yyyy-MM-dd
    val transport: String, // "WIFI" or "MOBILE"
    val browsingBytes: Long,
    val downloadBytes: Long,
)

@Entity(
    tableName = "site_usage",
    primaryKeys = ["date", "host"],
    indices = [Index(value = ["date"]), Index(value = ["host"])],
)
data class SiteUsageEntity(
    val date: String, // ISO-8601 local date: yyyy-MM-dd
    val host: String, // Normalized hostname; NEVER populated for Incognito tabs
    val bytes: Long,
)
