package com.canopyio.directlogin

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import androidx.credentials.CreateCredentialResponse
import androidx.credentials.CreatePublicKeyCredentialRequest
import androidx.credentials.CreatePublicKeyCredentialResponse
import androidx.credentials.CredentialManager
import androidx.credentials.CredentialManagerCallback
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.GetPublicKeyCredentialOption
import androidx.credentials.PublicKeyCredential
import androidx.credentials.exceptions.CreateCredentialCancellationException
import androidx.credentials.exceptions.CreateCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred

/**
 * The system's authenticator, through AndroidX Credential Manager: one request serves a passkey
 * (one saved in a password manager, or one on a phone nearby) and a security key (over USB, NFC or
 * Bluetooth), and the options Canopy sends decide which the system offers. The API's options JSON
 * is handed over as it is (less `hints`), and the credential's JSON comes back as the system gives
 * it.
 *
 * The prompt needs an activity to open over, so a ceremony opens [PasskeyActivity], an invisible
 * activity in the app's task, as a sign-in opens the activity that holds its Custom Tab. On Android
 * 14 and later the platform's Credential Manager runs the prompt; below it, Google Play services
 * does, through `credentials-play-services-auth`.
 *
 * How the system's failures are reported, as the iOS SDK reports its system prompt's:
 * - the person closing the prompt ([GetCredentialCancellationException],
 *   [CreateCredentialCancellationException]) is [PasskeyRefusal.Reason.CANCELLED];
 * - no key on the device answering the options ([NoCredentialException]) is
 *   [PasskeyRefusal.Reason.NO_CREDENTIAL];
 * - a device below Android 9 (API level 28), where Credential Manager runs no passkey prompt, every
 *   other failure, the activity not opening, and an answer that is not a public key credential are
 *   [PasskeyRefusal.Reason.NOT_SUPPORTED].
 */
internal class SystemPasskeyAuthenticator(private val launch: () -> Unit) : PasskeyAuthenticator {
    constructor(context: Context) : this({ PasskeyActivity.start(context.applicationContext) })

    override suspend fun assert(requestJson: String): String =
        run(PasskeyCeremony(create = false, requestJson = requestJson))

    override suspend fun register(requestJson: String): String =
        run(PasskeyCeremony(create = true, requestJson = requestJson))

    private suspend fun run(ceremony: PasskeyCeremony): String {
        PasskeyPrompt.begin(ceremony)

        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                ceremony.refuse(PasskeyRefusal.Reason.NOT_SUPPORTED)
            } else {
                try {
                    launch()
                } catch (_: RuntimeException) {
                    ceremony.refuse(PasskeyRefusal.Reason.NOT_SUPPORTED)
                }
            }

            return ceremony.outcome.await()
        } catch (cancelled: CancellationException) {
            // The caller has gone: close the prompt rather than leave it over the app.
            ceremony.cancellation.cancel()
            ceremony.refuse(PasskeyRefusal.Reason.CANCELLED)

            throw cancelled
        } finally {
            PasskeyPrompt.end(ceremony)
        }
    }
}

/** One ceremony: what to ask the system, and its outcome, the credential's JSON or a refusal. */
internal class PasskeyCeremony(val create: Boolean, val requestJson: String) {
    val outcome = CompletableDeferred<String>()
    val cancellation = CancellationSignal()

    /** Whether the prompt was opened, so an activity created again does not open a second one. */
    val opened = AtomicBoolean(false)

    fun refuse(reason: PasskeyRefusal.Reason) {
        outcome.completeExceptionally(PasskeyRefusal(reason))
    }
}

/**
 * The one ceremony under way in the process. [PasskeyActivity] is created by the system, not by the
 * SDK, so it reaches the ceremony through here. A ceremony begun while another waits ends the other
 * as cancelled: only one prompt is in front of the person at a time.
 */
internal object PasskeyPrompt {
    private var pending: PasskeyCeremony? = null

    @Synchronized
    fun begin(ceremony: PasskeyCeremony) {
        pending?.let {
            it.cancellation.cancel()
            it.refuse(PasskeyRefusal.Reason.CANCELLED)
        }
        pending = ceremony
    }

    @Synchronized fun current(): PasskeyCeremony? = pending

    @Synchronized
    fun end(ceremony: PasskeyCeremony) {
        if (pending === ceremony) {
            pending = null
        }
    }
}

/**
 * The invisible activity the passkey prompt opens over. It asks Credential Manager when it is
 * created, hands the answer to the waiting ceremony, and finishes, so the app's own screen shows
 * again. Leaving it before the prompt answers refuses the ceremony as cancelled.
 */
internal class PasskeyActivity : Activity() {
    private var ceremony: PasskeyCeremony? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val current = PasskeyPrompt.current()

        if (current == null || current.outcome.isCompleted) {
            finish()

            return
        }

        ceremony = current
        current.outcome.invokeOnCompletion { MAIN.post { finish() } }

        if (!current.opened.compareAndSet(false, true)) {
            return
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            current.refuse(PasskeyRefusal.Reason.NOT_SUPPORTED)

            return
        }

        val manager = CredentialManager.create(this)

        try {
            if (current.create) {
                manager.createCredentialAsync(
                    this,
                    CreatePublicKeyCredentialRequest(current.requestJson),
                    current.cancellation,
                    MAIN_EXECUTOR,
                    created(current),
                )
            } else {
                manager.getCredentialAsync(
                    this,
                    GetCredentialRequest(listOf(GetPublicKeyCredentialOption(current.requestJson))),
                    current.cancellation,
                    MAIN_EXECUTOR,
                    got(current),
                )
            }
        } catch (_: RuntimeException) {
            current.refuse(PasskeyRefusal.Reason.NOT_SUPPORTED)
        }
    }

    override fun onDestroy() {
        val current = ceremony

        if (isFinishing && current != null && !current.outcome.isCompleted) {
            current.cancellation.cancel()
            current.refuse(PasskeyRefusal.Reason.CANCELLED)
        }

        super.onDestroy()
    }

    companion object {
        private val MAIN = Handler(Looper.getMainLooper())
        private val MAIN_EXECUTOR = Executor { command -> MAIN.post(command) }

        /** Open the activity, and with it the prompt, from any context. */
        fun start(context: Context) {
            context.startActivity(
                Intent(context, PasskeyActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }

        private fun got(ceremony: PasskeyCeremony) =
            object : CredentialManagerCallback<GetCredentialResponse, GetCredentialException> {
                override fun onResult(result: GetCredentialResponse) {
                    val credential = result.credential

                    if (credential is PublicKeyCredential) {
                        ceremony.outcome.complete(credential.authenticationResponseJson)
                    } else {
                        ceremony.refuse(PasskeyRefusal.Reason.NOT_SUPPORTED)
                    }
                }

                override fun onError(e: GetCredentialException) {
                    ceremony.refuse(
                        when (e) {
                            is GetCredentialCancellationException -> PasskeyRefusal.Reason.CANCELLED
                            is NoCredentialException -> PasskeyRefusal.Reason.NO_CREDENTIAL
                            else -> PasskeyRefusal.Reason.NOT_SUPPORTED
                        }
                    )
                }
            }

        private fun created(ceremony: PasskeyCeremony) =
            object :
                CredentialManagerCallback<CreateCredentialResponse, CreateCredentialException> {
                override fun onResult(result: CreateCredentialResponse) {
                    if (result is CreatePublicKeyCredentialResponse) {
                        ceremony.outcome.complete(result.registrationResponseJson)
                    } else {
                        ceremony.refuse(PasskeyRefusal.Reason.NOT_SUPPORTED)
                    }
                }

                override fun onError(e: CreateCredentialException) {
                    ceremony.refuse(
                        if (e is CreateCredentialCancellationException) {
                            PasskeyRefusal.Reason.CANCELLED
                        } else {
                            PasskeyRefusal.Reason.NOT_SUPPORTED
                        }
                    )
                }
            }
    }
}
