package com.emilioeh.cudo.helper

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Something that answers a prompt on the phone. Cudo's helper features talk only to this, so the
 * model behind it can be swapped without touching them.
 */
interface HelperEngine {
    /** The model's whole answer to [prompt], looking at [images] (JPEG bytes) when there are any. */
    suspend fun ask(prompt: String, images: List<ByteArray> = emptyList()): String

    /**
     * One conversation of several turns; the images go with the first. Each turn is written from
     * the answers so far, so a later question can use what the model said. Returns each answer.
     */
    suspend fun chat(images: List<ByteArray>, turns: List<(List<String>) -> String>): List<String> {
        val answers = ArrayList<String>()
        turns.forEachIndexed { k, t -> answers += ask(t(answers), if (k == 0) images else emptyList()) }
        return answers
    }

    fun close() {}
}

/** The model Cudo downloads: Gemma 4 E2B, an open model from Google, in its phone GPU build. */
object HelperModel {
    const val NAME = "Gemma 4 E2B"
    const val FILE = "gemma-4-E2B-it-gpu.litertlm"
    const val URL = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/$FILE"
    const val BYTES = 2_386_877_044L

    fun dir(context: Context): File = File(context.getExternalFilesDir(null) ?: context.filesDir, "helper")
    fun file(context: Context) = File(dir(context), FILE)
    fun part(context: Context) = File(dir(context), "$FILE.part")
}

/** Where the helper stands on this phone. */
sealed interface HelperState {
    /** Not on the phone yet. */
    data object Missing : HelperState

    /** Downloading: [done] of [total] bytes. [waiting] says why it is held up, like waiting for Wi-Fi. */
    data class Downloading(val done: Long, val total: Long, val waiting: String? = null) : HelperState {
        val fraction get() = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
    }

    /** On the phone and ready. */
    data object Ready : HelperState

    /** The last download didn't finish. */
    data class Failed(val why: String) : HelperState
}

/** The app's one helper: its download, its state and the engine that answers. */
object Helper {
    var state by mutableStateOf<HelperState>(HelperState.Missing)
        private set

    /** Tests and pictures answer with their own engine and need no download. */
    @Volatile
    var engineOverride: HelperEngine? = null
        set(v) {
            field = v
            if (v != null) state = HelperState.Ready
        }

    private var engine: HelperEngine? = null
    private val lock = Mutex()

    private const val PREFS = "cudo_helper"
    private const val K_DOWNLOAD = "download_id"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Reads where the download stands; call it now and then while something shows the helper. */
    /** Holds the helper in one state, for pictures of the bottom bar. */
    internal var hold: HelperState? = null
        set(v) {
            field = v
            if (v != null) state = v
        }

    fun refresh(context: Context) {
        hold?.let { state = it; return }
        if (engineOverride != null) {
            state = HelperState.Ready
            return
        }
        val file = HelperModel.file(context)
        if (file.isFile && file.length() == HelperModel.BYTES) {
            state = HelperState.Ready
            return
        }
        val id = prefs(context).getLong(K_DOWNLOAD, -1L)
        if (id < 0) {
            if (state !is HelperState.Failed) state = HelperState.Missing
            return
        }
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return
        dm.query(DownloadManager.Query().setFilterById(id))?.use { c ->
            if (!c.moveToFirst()) {
                forget(context)
                state = HelperState.Missing
                return
            }
            val status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)).takeIf { it > 0 } ?: HelperModel.BYTES
            val reason = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
            state = when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> finish(context)
                DownloadManager.STATUS_FAILED -> {
                    forget(context)
                    HelperModel.part(context).delete()
                    HelperState.Failed("The download stopped. Try again when you have a good connection.")
                }
                DownloadManager.STATUS_PAUSED -> HelperState.Downloading(
                    done, total,
                    when (reason) {
                        DownloadManager.PAUSED_QUEUED_FOR_WIFI -> "Waiting for Wi-Fi"
                        DownloadManager.PAUSED_WAITING_FOR_NETWORK -> "Waiting for a connection"
                        else -> "Paused"
                    },
                )
                else -> HelperState.Downloading(done, total)
            }
        }
    }

    private fun finish(context: Context): HelperState {
        forget(context)
        val part = HelperModel.part(context)
        val file = HelperModel.file(context)
        if (part.isFile && part.length() == HelperModel.BYTES && (file.delete() || !file.exists()) && part.renameTo(file)) return HelperState.Ready
        part.delete()
        return HelperState.Failed("The download didn't come through whole. Try again.")
    }

    private fun forget(context: Context) = prefs(context).edit().remove(K_DOWNLOAD).apply()

    /** Starts the download, over Wi-Fi only when [wifiOnly]. The phone shows its progress too. */
    fun download(context: Context, wifiOnly: Boolean) {
        if (state is HelperState.Downloading || state == HelperState.Ready) return
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return
        HelperModel.dir(context).mkdirs()
        HelperModel.part(context).delete()
        val req = DownloadManager.Request(Uri.parse(HelperModel.URL))
            .setTitle("Cudo helper")
            .setDescription("${HelperModel.NAME}, about 2.4 GB")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .setDestinationUri(Uri.fromFile(HelperModel.part(context)))
            .setAllowedOverRoaming(false)
            .setAllowedOverMetered(!wifiOnly)
        if (wifiOnly) req.setAllowedNetworkTypes(DownloadManager.Request.NETWORK_WIFI)
        val id = dm.enqueue(req)
        prefs(context).edit().putLong(K_DOWNLOAD, id).apply()
        state = HelperState.Downloading(0, HelperModel.BYTES)
    }

    /** Stops a download under way and throws away what came in. */
    fun stop(context: Context) {
        val id = prefs(context).getLong(K_DOWNLOAD, -1L)
        if (id >= 0) (context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager)?.remove(id)
        forget(context)
        HelperModel.part(context).delete()
        state = HelperState.Missing
    }

    /** Takes the helper off the phone. */
    suspend fun remove(context: Context) {
        lock.withLock {
            engine?.close()
            engine = null
        }
        stop(context)
        HelperModel.file(context).delete()
        state = HelperState.Missing
    }

    /** The space the helper takes on the phone now, in bytes. */
    fun size(context: Context): Long = HelperModel.file(context).takeIf { it.isFile }?.length() ?: 0L

    /** The model's answer. Loads the model the first time, which takes a few seconds. */
    /** True once the model is loaded and answers quickly. */
    val warm get() = engine != null || engineOverride != null

    /** The last thing that went wrong when the helper ran, in a few words, for Settings. */
    var lastProblem by mutableStateOf<String?>(null)
        private set

    fun noteProblem(context: Context, e: Throwable?, what: String) {
        val why = (e?.let { (it.message ?: it::class.java.simpleName).lineSequence().first().take(90) } ?: what)
        lastProblem = "$what: $why"
        prefs(context).edit().putString("last_problem", lastProblem).apply()
    }

    fun loadProblem(context: Context) {
        if (lastProblem == null) lastProblem = prefs(context).getString("last_problem", null)
    }

    /** How many helper jobs are running now, model answers and photo work alike; the sparkle jumps while it is above 0. */
    var working by mutableIntStateOf(0)
        private set

    /** Runs [block] as helper work, so the sparkle jumps until it ends, done or failed. */
    suspend fun <T> busy(block: suspend () -> T): T {
        working++
        try {
            return block()
        } finally {
            working--
        }
    }

    suspend fun chat(context: Context, images: List<ByteArray>, turns: List<String>): List<String> = talk(context, images, turns.map { t -> { _: List<String> -> t } })

    /** A conversation whose later questions are written from the earlier answers. */
    suspend fun talk(context: Context, images: List<ByteArray>, turns: List<(List<String>) -> String>): List<String> = busy {
        engineOverride?.let { return@busy it.chat(images, turns) }
        val e = lock.withLock {
            engine ?: withContext(Dispatchers.IO) { GemmaEngine.open(context.applicationContext, HelperModel.file(context)) }.also { engine = it }
        }
        withContext(Dispatchers.Default) { e.chat(images, turns) }
    }

    suspend fun ask(context: Context, prompt: String, images: List<ByteArray> = emptyList()): String = busy {
        engineOverride?.let { return@busy it.ask(prompt, images) }
        val e = lock.withLock {
            engine ?: withContext(Dispatchers.IO) { GemmaEngine.open(context.applicationContext, HelperModel.file(context)) }.also { engine = it }
        }
        withContext(Dispatchers.Default) { e.ask(prompt, images) }
    }
}
