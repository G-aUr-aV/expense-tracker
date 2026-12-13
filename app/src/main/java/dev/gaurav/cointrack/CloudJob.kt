package dev.gaurav.cointrack

import android.accounts.Account
import android.app.job.JobParameters
import android.app.job.JobService
import android.content.Context
import androidx.room.Room
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.GeneralSecurityException
import java.time.LocalDate
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

internal const val DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"
internal const val RECONNECT = "Reconnect Google to resume syncing."
internal fun authorization(context: Context, owner: String) =
    Identity.getAuthorizationClient(context).authorize(AuthorizationRequest.builder()
        .setAccount(Account(owner,"com.google")).setRequestedScopes(listOf(Scope(DRIVE_FILE)))
        .setOptOutIncludingGrantedScopes(true).build())

internal fun AuthorizationResult.token() =
    accessToken?.takeIf { it.isNotBlank() && DRIVE_FILE in grantedScopes && !hasResolution() }

private class ConsentRequired : Exception()
private val singleWriter = Mutex()

class CloudJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val running = mutableMapOf<Int, Job>()

    override fun onStartJob(params: JobParameters): Boolean {
        running[params.jobId] = scope.launch {
            val retry = withContext(Dispatchers.IO) {
                singleWriter.withLock { sync() }
            }
            running.remove(params.jobId)
            jobFinished(params,retry)
            // A save can arrive between the worker checkpoint and this main-thread callback.
            if (params.jobId == SYNC_JOB && !retry) {
                val store = CloudStore(applicationContext)
                val state = store.status()
                if (state.pending && state.error == null && state.plan.enabled) store.request(force=true)
            }
        }
        return true
    }

    private suspend fun sync(): Boolean {
        val store = CloudStore(applicationContext)
        val start = store.revision
        val plan = store.plan()
        if (!plan.enabled) return false
        val context = currentCoroutineContext()
        val error = try {
            val token = Tasks.await(authorization(applicationContext,plan.owner),45,TimeUnit.SECONDS).token()
                ?: throw ConsentRequired()
            val api = GoogleHttps(token) {
                context.ensureActive()
                if (store.plan() != plan) throw CancellationException()
            }
            val database = Room.databaseBuilder(applicationContext,Accounts::class.java,"cointrack.db").build()
            val book = try {
                database.runInTransaction(Callable { database.dao().snapshot() })
            } finally { database.close() }
            CloudSync(api,plan,store.checkpoints(plan),BackupKey::unwrap).run(book,LocalDate.now())
            null
        } catch (e: CancellationException) {
            context.ensureActive()
            return false
        } catch (_: ConsentRequired) { RECONNECT }
        catch (e: ExecutionException) {
            when ((e.cause as? com.google.android.gms.common.api.ApiException)?.statusCode) {
                7, 8, 14, 15, 17, 18 -> "Waiting for Google Play services. Will retry."
                else -> RECONNECT
            }
        } catch (e: GoogleFailure) {
            when (e.status) {
                401 -> RECONNECT
                403 -> "Check Drive access and storage. Sync will retry."
                429 -> "Google is busy. Sync will retry shortly."
                else -> "Google couldn’t finish syncing (${e.status}). Will retry."
            }
        } catch (_: GeneralSecurityException) {
            "Turn encrypted backup off and on to reset its device key."
        } catch (_: AmbiguousDriveFiles) {
            "Multiple Cointrack copies found in Drive. Move extra copies outside the managed folder and retry."
        } catch (_: SheetLayoutChanged) {
            "The Sheet layout changed. Restore its tabs or move the Sheet out of the Cointrack folder and retry."
        } catch (_: Exception) { "Sync interrupted. Changes are saved here and will retry." }
        context.ensureActive()
        val newer = store.finish(plan,start,error)
        return newer || (error != null && error != RECONNECT)
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running.remove(params.jobId)?.cancel()
        return true
    }
    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
