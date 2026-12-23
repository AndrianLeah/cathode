package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.andrianleah.cathode.core.designsystem.token.Size

/** Somebody's picture over a video, to press: white around it with the focus, past its own room. [label] says what OK does. */
@Composable
fun AvatarButton(
    name: String,
    pictureUrl: String?,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val remote = rememberRemote()
    val around = remote.fill(null)
    Avatar(
        name, pictureUrl, Size.avatarRow,
        modifier
            .semantics { contentDescription = label }
            .button(remote, enabled, onClick)
            .drawBehind { drawCircle(around.value, Size.avatarRowFocused.toPx() / 2) },
    )
}
