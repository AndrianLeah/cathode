package io.github.andrianleah.cathode

import android.content.Intent
import android.os.Bundle
import android.os.Parcel
import io.github.andrianleah.cathode.core.model.Channel
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
class ChannelIntentTest {
    private val context = RuntimeEnvironment.getApplication()

    /** As Android hands it on. */
    private fun Intent.sent(): Intent = Parcel.obtain().run {
        writeToParcel(this, 0)
        setDataPosition(0)
        Intent.CREATOR.createFromParcel(this)
    }

    @Test
    fun `a channel arrives as it was sent, to the pages that are under the player`() {
        for (channel in listOf(Channel("a", "Polar Notes", "1.2M subscribers", "https://example.com/a.jpg"), Channel("b", "", "", null))) {
            val intent = context.pageOf(channel).sent()

            assertEquals(channel, intent.channel)
            assertEquals(MainActivity::class.java.name, intent.component?.className)
            assertEquals(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP, intent.flags)
        }
    }

    @Test
    fun `an intent without one, or with half of one, asks for nothing`() {
        assertNull(Intent().channel)
        assertNull(Intent().putExtra("channel", "text").channel)
        assertNull(Intent().putExtra("channel", Bundle()).channel)
        assertNull(Intent().putExtra("channel", Bundle().apply { putString("id", " ") }).channel)
    }
}
