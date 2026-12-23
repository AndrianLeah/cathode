package io.github.andrianleah.cathode.core.testing

import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.CardRow
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.Channels
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

/** Channels whose pages are as the test says; whether one is subscribed to is the same for all. */
class FakeChannels(subscribed: Boolean? = null, var page: (Channel) -> Flow<List<CardRow<Card>>> = { flowOf(emptyList()) }) : Channels {
    val subscribed = MutableStateFlow(subscribed)

    override fun rows(channel: Channel): Flow<List<CardRow<Card>>> = page(channel)
    override fun subscribed(channel: Channel): Flow<Boolean?> = subscribed
    override fun setSubscribed(channel: Channel, subscribed: Boolean) {
        this.subscribed.value = subscribed
    }
}
