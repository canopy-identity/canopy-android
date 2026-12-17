package com.canopyio

import com.canopyio.directlogin.DirectState
import com.canopyio.generated.IdentityLoginResponse
import com.canopyio.session.IssuedTokens
import com.canopyio.session.StoredRefreshToken
import com.canopyio.session.StoredSession
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A value an app may log prints its secrets redacted: recovery codes, an authenticator app's key
 * and address, and every token. Names and shapes stay as they are.
 */
class SecretsInLogsTest {
    private fun assertRedacted(value: Any) {
        val text = value.toString()

        assertFalse(text, text.contains("secret"))
        assertTrue(text, text.contains("<redacted>"))
    }

    @Test
    fun publicTypesPrintTheirSecretsRedacted() {
        val identity =
            DirectIdentity.fromJson(
                JSONObject(
                    """{"id":"person-1","email":"ada@example.test","first_name":"Ada","last_name":"Lovelace"}"""
                )
            )
        val totp =
            MfaEnrollmentTotp.fromJson(
                JSONObject(
                    """{"otpauth_uri":"otpauth://totp/x?secret=secret-key","manual_entry_key":"secret-key"}"""
                )
            )

        assertRedacted(totp)
        assertRedacted(
            TotpEnrollmentStart.fromJson(
                JSONObject(
                    """{"enrollment_token":"secret-1","otpauth_uri":"otpauth://totp/x?secret=secret-2","manual_entry_key":"secret-2"}"""
                )
            )
        )
        assertRedacted(SignInStep.SignedIn(identity, null, listOf("secret-code"), null))
        assertRedacted(SignInStep.MfaRequired("secret-1", listOf("totp"), "2027-01-01", identity))
        assertRedacted(SignInStep.MfaEnrollmentRequired("secret-1", listOf("totp"), totp, identity))
        assertRedacted(
            SignInStep.ProfileCompletionRequired(
                "secret-1",
                emptyList(),
                "2027-01-01",
                identity,
                listOf("secret-code"),
            )
        )
        assertTrue(SignInStep.SignedIn(identity, null, null, null).toString().contains("Ada"))
    }

    @Test
    fun internalTypesHoldingTokensPrintThemRedacted() {
        assertRedacted(StoredSession("secret-a", "secret-r", "secret-i", 0))
        assertRedacted(IssuedTokens("secret-a", "secret-r", null, 900.0))
        assertRedacted(StoredRefreshToken("secret-r"))
        assertRedacted(
            DirectState.Pending(DirectState.Pending.Kind.SIGN_IN, null, null, 0, "secret-v")
        )
        assertRedacted(
            IdentityLoginResponse.fromJson(
                JSONObject(
                    """{"requires_mfa_challenge":false,"expires_in":900,"access_token":"secret-a","refresh_token":"secret-r","identity":{"id":"person-1","email":"ada@example.test","first_name":"Ada","last_name":"Lovelace"}}"""
                )
            )
        )
    }
}
