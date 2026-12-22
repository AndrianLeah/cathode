package io.github.andrianleah.cathode.core.testing

import io.github.andrianleah.cathode.core.model.Account
import io.github.andrianleah.cathode.core.model.SignInCode

/** The accounts of the approved drawings, and their code to sign in with. */
object AccountSamples {
    val maya = Account("maya", "Maya", "maya@example.com", pictureUrl = null)
    val livingRoom = Account("living-room", "Living room", "livingroom@example.com", pictureUrl = null)
    val code = SignInCode("KVQ-TMB-RWX", "service.example/activate", "https://service.example/activate?code=KVQ-TMB-RWX")
}
