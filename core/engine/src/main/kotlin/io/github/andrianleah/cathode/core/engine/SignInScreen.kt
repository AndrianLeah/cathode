package io.github.andrianleah.cathode.core.engine

import android.annotation.SuppressLint
import android.app.Activity
import android.view.View
import com.liskovsoft.smartyoutubetv2.common.app.views.SignInView
import io.github.andrianleah.cathode.core.model.SignInCode

/**
 * What the engine's sign-in takes for its screen. It is a view, though never shown, because the engine speaks to a screen
 * only while it finds its activity alive.
 */
@SuppressLint("ViewConstructor")
internal class SignInScreen(
    activity: Activity,
    private val onCode: (SignInCode) -> Unit,
    private val onFailure: () -> Unit,
    private val onDone: () -> Unit,
) : View(activity), SignInView {
    /** For an error, which the engine puts in place of the code. It holds secrets: it stops here. */
    override fun showCode(userCode: String?, signInUrl: String?) = onFailure()

    /**
     * The engine puts spaces in the code, where the service's page and the link have dashes; and the address is to be read
     * and typed, so it goes without its scheme.
     */
    override fun showCode(userCode: String, signInUrl: String, fullSignInUrl: String) =
        onCode(SignInCode(userCode.replace(' ', '-'), signInUrl.substringAfter("://"), fullSignInUrl))

    override fun close() = onDone()
}
