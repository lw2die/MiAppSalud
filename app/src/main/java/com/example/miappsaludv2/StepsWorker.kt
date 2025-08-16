package com.example.miappsaludv2

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.LocalDate
import java.time.ZoneId

class StepsWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    private val scriptUrl = "https://script.google.com/macros/s/AKfycbzv7SsMyu7IS2wz59qDMo5lhh1G-AjhtnBfbz6stTM6G7LX5GQ-ICWY7qydmWDvGI2M/exec"

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            if (!HealthConnectClient.isProviderAvailable(applicationContext)) {
                return@withContext Result.failure()
            }

            val hc = HealthConnectClient.getOrCreate(applicationContext)

            val needed = setOf(HealthPermission.getReadPermission(StepsRecord::class))
            val granted = hc.permissionController.getGrantedPermissions()
            if (!granted.containsAll(needed)) {
                return@withContext Result.retry()
            }

            val start: Instant = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()
            val end: Instant = Instant.now()

            val readResult = hc.readRecords(
                ReadRecordsRequest(
                    recordType = StepsRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start, end)
                )
            )
            val totalSteps = readResult.records.map { it.count }.sum()

            val client = OkHttpClient()
            val body = FormBody.Builder()
                .add("source", "android_hc")
                .add("start", start.toString())
                .add("end", end.toString())
                .add("steps", totalSteps.toString())
                .build()

            val request = Request.Builder()
                .url(scriptUrl)
                .post(body)
                .build()

            client.newCall(request).execute().use { resp ->
                return@withContext if (resp.isSuccessful) {
                    Result.success()
                } else {
                    Result.retry()
                }
            }
        } catch (t: Throwable) {
            return@withContext Result.retry()
        }
    }
}