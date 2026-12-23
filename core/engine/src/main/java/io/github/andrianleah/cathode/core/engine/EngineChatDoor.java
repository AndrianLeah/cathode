package io.github.andrianleah.cathode.core.engine;

import androidx.annotation.NonNull;

import com.liskovsoft.googlecommon.common.helpers.RetrofitHelper;
import com.liskovsoft.mediaserviceinterfaces.data.ChatItem;
import com.liskovsoft.youtubeapi.chat.LiveChatApi;
import com.liskovsoft.youtubeapi.chat.LiveChatApiParams;
import com.liskovsoft.youtubeapi.chat.gen.LiveChatAction;
import com.liskovsoft.youtubeapi.chat.gen.LiveChatHelperKt;
import com.liskovsoft.youtubeapi.chat.gen.LiveChatResult;
import com.liskovsoft.youtubeapi.chat.impl.ChatItemImpl;
import com.liskovsoft.youtubeapi.next.v2.gen.ContinuationItem;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Response;

/**
 * The engine's live chat, request by request. Its own service (LiveChatServiceInt) goes on asking, without a pause, when
 * it is left while a request is on its way. What it is made of is closed to other Kotlin modules, but not to Java.
 */
final class EngineChatDoor implements ChatDoor {
    @NonNull
    @Override
    public ChatRequest request(@NonNull String key) {
        Call<LiveChatResult> call = RetrofitHelper.create(LiveChatApi.class).getLiveChat(LiveChatApiParams.INSTANCE.getLiveChatQuery(key));
        return new ChatRequest() {
            @NonNull
            @Override
            public ChatLot answer() throws IOException {
                Response<LiveChatResult> response = call.execute();
                LiveChatResult result = response.body();
                if (result == null) throw new IOException("The service answers " + response.code());
                return lot(result);
            }

            @Override
            public void cancel() {
                call.cancel();
            }
        };
    }

    private static ChatLot lot(LiveChatResult result) {
        List<ChatItem> items = new ArrayList<>();
        List<LiveChatAction> actions = LiveChatHelperKt.getActions(result);
        if (actions != null) for (LiveChatAction action : actions) if (action != null) items.add(new ChatItemImpl(action));
        ContinuationItem.LiveChatContinuationData next = LiveChatHelperKt.getContinuation(result);
        return new ChatLot(items, next != null ? next.getContinuation() : null, next != null ? next.getTimeoutMs() : null);
    }
}
