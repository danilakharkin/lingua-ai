package com.lingua.ai.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.lingua.ai.data.local.db.LinguaDao
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException
import java.util.zip.ZipInputStream

@HiltWorker
class ModelDownloadWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted params: WorkerParameters,
    private val linguaDao: LinguaDao
) : CoroutineWorker(appContext, params) {

    companion object {
        private const val TAG = "ModelDownloadWorker"
        const val KEY_MODEL_ID = "model_id"
        const val KEY_DOWNLOAD_URL = "download_url"
        const val KEY_DISPLAY_NAME = "display_name"
        const val KEY_PROGRESS = "progress"
        private const val CHANNEL_ID = "lingua_model_downloads"
        private const val NOTIFICATION_ID = 4102
        private const val MAX_RETRIES_PER_FILE = 3
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val modelId = inputData.getString(KEY_MODEL_ID) ?: return@withContext Result.failure()
        val rawUrls = inputData.getString(KEY_DOWNLOAD_URL) ?: return@withContext Result.failure()
        val displayName = inputData.getString(KEY_DISPLAY_NAME) ?: modelId

        val urls = rawUrls.split(";").map { it.trim() }.filter { it.isNotEmpty() }
        if (urls.isEmpty()) return@withContext Result.failure()

        runCatching { setForeground(createForegroundInfo(displayName, 1)) }
        linguaDao.updateModelDownloadState(modelId, false, 1, "")

        val targetDir = File(appContext.filesDir, "models/$modelId").apply { mkdirs() }

        return@withContext try {
            urls.forEachIndexed { index, singleUrl ->
                val isZip = singleUrl.substringBefore('?').endsWith(".zip", ignoreCase = true)
                val fileName = singleUrl.substringAfterLast('/').substringBefore('?').ifBlank { "$modelId.bin" }
                val destFile = File(targetDir, fileName)

                // Если файл уже полностью скачан в прошлой попытке — пропускаем его
                if (!isZip && destFile.exists() && destFile.length() > 1024L) {
                    val skippedProgress = (((index + 1f) / urls.size) * 95f).toInt().coerceIn(1, 95)
                    linguaDao.updateModelDownloadState(modelId, false, skippedProgress, "")
                    setProgress(workDataOf(KEY_PROGRESS to skippedProgress))
                    return@forEachIndexed
                }

                val partFile = File(targetDir, "$fileName.part")
                downloadWithResume(
                    urlString = singleUrl,
                    partFile = partFile,
                    fileIndex = index,
                    totalFiles = urls.size,
                    modelId = modelId,
                    displayName = displayName
                )

                if (isZip) {
                    unzipSafely(partFile, targetDir)
                    partFile.delete()
                } else {
                    if (destFile.exists()) destFile.delete()
                    if (!partFile.renameTo(destFile)) {
                        partFile.copyTo(destFile, overwrite = true)
                        partFile.delete()
                    }
                }
            }

            linguaDao.updateModelDownloadState(
                modelId = modelId,
                isDownloaded = true,
                progress = 100,
                localPath = targetDir.absolutePath
            )
            setProgress(workDataOf(KEY_PROGRESS to 100))
            Result.success(workDataOf(KEY_MODEL_ID to modelId))
        } catch (t: Throwable) {
            Log.e(TAG, "Download failed for $modelId", t)
            linguaDao.updateModelDownloadState(modelId, false, 0, "")
            Result.failure(workDataOf("error" to (t.message ?: "Download failed")))
        }
    }

    private suspend fun downloadWithResume(
        urlString: String,
        partFile: File,
        fileIndex: Int,
        totalFiles: Int,
        modelId: String,
        displayName: String
    ) {
        var attempt = 0
        var activeUrl = urlString
        while (true) {
            try {
                val existingBytes = if (partFile.exists()) partFile.length() else 0L
                val connection = openConnectionWithRedirects(activeUrl, existingBytes)
                val responseCode = connection.responseCode

                if (responseCode == 416) {
                    connection.disconnect()
                    return
                }
                if (responseCode !in 200..299) {
                    connection.disconnect()
                    throw IllegalStateException("HTTP $responseCode для $urlString")
                }

                val isResuming = responseCode == HttpURLConnection.HTTP_PARTIAL && existingBytes > 0L
                val contentLength = connection.contentLengthLong
                val totalBytes = if (contentLength > 0L) {
                    if (isResuming) existingBytes + contentLength else contentLength
                } else {
                    1L
                }

                if (!isResuming && partFile.exists()) {
                    partFile.delete()
                }

                var downloadedBytes = if (isResuming) existingBytes else 0L
                var lastReportedProgress = -1

                connection.inputStream.use { input ->
                    FileOutputStream(partFile, isResuming).use { output ->
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            if (isStopped) throw InterruptedException("Cancelled")
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read

                            val fileFraction = if (totalBytes > 1L) {
                                (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
                            } else 0.5f

                            val overall = (((fileIndex + fileFraction) / totalFiles) * 95f)
                                .toInt()
                                .coerceIn(1, 95)

                            if (overall != lastReportedProgress) {
                                lastReportedProgress = overall
                                linguaDao.updateModelDownloadState(modelId, false, overall, "")
                                setProgress(workDataOf(KEY_PROGRESS to overall))
                                runCatching { setForeground(createForegroundInfo(displayName, overall)) }
                            }
                        }
                    }
                }
                connection.disconnect()
                return
            } catch (uhe: UnknownHostException) {
                attempt++
                if (activeUrl.contains("huggingface.co")) {
                    activeUrl = activeUrl.replace("https://huggingface.co/", "https://hf-mirror.com/")
                    Log.w(TAG, "DNS failed for huggingface.co, switching to mirror: $activeUrl")
                }
                if (attempt > MAX_RETRIES_PER_FILE || isStopped) {
                    throw uhe
                }
                delay(2000L * attempt)
            } catch (ioe: IOException) {
                attempt++
                if (attempt > MAX_RETRIES_PER_FILE || isStopped) {
                    throw ioe
                }
                Log.w(TAG, "Network glitch on $activeUrl, retrying ($attempt/$MAX_RETRIES_PER_FILE)", ioe)
                delay(1500L * attempt)
            }
        }
    }

    private fun openConnectionWithRedirects(startUrl: String, rangeStart: Long): HttpURLConnection {
        var currentUrl = startUrl
        repeat(8) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 30_000
                readTimeout = 120_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "LinguaAI-Android/1.0")
                if (rangeStart > 0L) {
                    setRequestProperty("Range", "bytes=$rangeStart-")
                }
            }
            conn.connect()
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 || code == 308
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Empty redirect location for $currentUrl")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        throw IOException("Too many redirects for $startUrl")
    }

    private fun unzipSafely(zipFile: File, targetDir: File) {
        val canonicalRoot = targetDir.canonicalPath + File.separator
        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val outFile = File(targetDir, entry.name)
                if (!outFile.canonicalPath.startsWith(canonicalRoot)) {
                    throw SecurityException("Invalid ZIP entry path: ${entry.name}")
                }
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { fos ->
                        zis.copyTo(fos, bufferSize = 8192)
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    private fun createForegroundInfo(title: String, progress: Int): ForegroundInfo {
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Загрузка ML-моделей",
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("LINGUA AI: $title")
            .setContentText("Загрузка и распаковка: $progress%")
            .setProgress(100, progress, false)
            .setOngoing(true)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }
}