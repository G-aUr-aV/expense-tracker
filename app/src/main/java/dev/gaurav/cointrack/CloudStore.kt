package dev.gaurav.cointrack

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.core.content.edit
import java.security.KeyStore
import java.util.Base64
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object BackupKey {
    private const val ALIAS = "cointrack.automatic.backup"
    private const val STORE = "AndroidKeyStore"
    private fun store() = KeyStore.getInstance(STORE).apply { load(null) }
    private fun key() = store().getKey(ALIAS,null) as? SecretKey

    @Synchronized fun wrap(password: String): String {
        require(password.length in 10..128 && password.isNotBlank())
        val secret = key() ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,STORE).run {
            init(KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            generateKey()
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,secret)
        val bytes = password.toByteArray()
        return try { Base64.getEncoder().encodeToString(cipher.iv + cipher.doFinal(bytes)) }
        finally { bytes.fill(0) }
    }

    @Synchronized fun unwrap(value: String): CharArray {
        val raw = Base64.getDecoder().decode(value)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key() ?: throw java.security.InvalidKeyException(),GCMParameterSpec(128,raw,0,12))
        val bytes = cipher.doFinal(raw,12,raw.size-12)
        return try { bytes.decodeToString().toCharArray() } finally { bytes.fill(0) }
    }

    @Synchronized fun forget() = store().deleteEntry(ALIAS)
}

internal const val SYNC_JOB = 713
internal const val CHECK_JOB = 714
private val lock = Any()
internal data class CloudStatus(val plan: CloudPlan, val pending: Boolean, val last: Long, val backup: Long,
                               val error: String?, val folder: String?)

internal class CloudStore(private val context: Context) {
    val prefs = context.getSharedPreferences("cointrack.cloud",Context.MODE_PRIVATE)
    private val jobs get() = requireNotNull(context.getSystemService(JobScheduler::class.java))
    fun plan() = CloudPlan(prefs.getString("account","").orEmpty(),prefs.getString("space","").orEmpty(),
        prefs.getString("password",null),prefs.getBoolean("sheets",false))
    fun status() = CloudStatus(plan(),prefs.getBoolean("pending",false),prefs.getLong("last",0),
        prefs.getString("backupAt",null)?.toLongOrNull() ?: 0L, prefs.getString("error",null),prefs.getString("folder",null))
    val revision get() = prefs.getLong("revision",0)

    fun connect(account: String) = synchronized(lock) {
        require(account.isNotBlank() && (plan().owner.isEmpty() || plan().owner == account))
        prefs.edit {
            putString("account",account)
            if (!prefs.contains("space")) putString("space",UUID.randomUUID().toString())
            remove("error")
        }
        request(true)
    }

    fun configure(password: String?, sheets: Boolean) = synchronized(lock) {
        require(plan().owner.isNotBlank())
        prefs.edit {
            putString("password",password)
            putBoolean("sheets",sheets)
            remove("error")
            remove("last")
            if (password == null) remove("backupAt")
        }
        request(true)
    }

    fun disconnect() = synchronized(lock) {
        val space = plan().space
        prefs.edit { clear(); putString("space",space) }
        cancelJobs()
    }

    private fun cancelJobs() {
        jobs.cancel(SYNC_JOB)
        jobs.cancel(CHECK_JOB)
    }

    fun request(force: Boolean = false) = synchronized(lock) {
        if (!plan().enabled) {
            if (force) {
                cancelJobs()
                prefs.edit { remove("pending") }
            }
            return@synchronized
        }
        prefs.edit {
            putLong("revision",revision+1)
            putBoolean("pending",true)
            if (force) remove("error")
        }
        runCatching {
            fun builder(id: Int) = JobInfo.Builder(id,ComponentName(context,CloudJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true)
            if (jobs.getPendingJob(CHECK_JOB) == null) {
                check(jobs.schedule(builder(CHECK_JOB).setPeriodic(6*60*60*1000L).build()) == JobScheduler.RESULT_SUCCESS)
            }
            if (force || jobs.getPendingJob(SYNC_JOB) == null) {
                val job = builder(SYNC_JOB).setMinimumLatency(if (force) 0 else 1500)
                    .setBackoffCriteria(30000,JobInfo.BACKOFF_POLICY_EXPONENTIAL).build()
                check(jobs.schedule(job) == JobScheduler.RESULT_SUCCESS)
            }
        }.onFailure { prefs.edit { putString("error","Android couldn’t schedule sync. Try again.") } }
        Unit
    }

    fun checkpoints(active: CloudPlan) = object : Checkpoints {
        override fun read(key: String) = prefs.getString(key,null)
        override fun save(key: String, value: String) = synchronized(lock) {
            if (plan() == active) prefs.edit { putString(key,value) }
        }
    }

    fun finish(active: CloudPlan, start: Long, error: String?): Boolean = synchronized(lock) {
        if (active != plan()) return@synchronized false
        val newer = revision != start
        prefs.edit {
            putString("error",error)
            putBoolean("pending",error != null || newer)
            if (error == null) putLong("last",System.currentTimeMillis())
        }
        newer
    }
}
