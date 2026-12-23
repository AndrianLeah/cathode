package io.github.andrianleah.cathode.core.engine;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.liskovsoft.googlecommon.common.helpers.RetrofitHelper;
import com.liskovsoft.googlecommon.common.locale.LocaleManager;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.youtubeapi.common.models.impl.mediagroup.SearchContinuationMediaGroup;
import com.liskovsoft.youtubeapi.common.models.impl.mediagroup.SearchSectionMediaGroup;
import com.liskovsoft.youtubeapi.next.v2.gen.WatchNextResultContinuation;
import com.liskovsoft.youtubeapi.search.SearchApiHelper;
import com.liskovsoft.youtubeapi.search.SearchTagStorage;
import com.liskovsoft.youtubeapi.search.v2.SearchApi;
import com.liskovsoft.youtubeapi.search.v2.SearchApi2;
import com.liskovsoft.youtubeapi.search.v2.gen.SearchResult;
import com.liskovsoft.youtubeapi.search.v2.gen.SearchResultHelperKt;
import com.liskovsoft.youtubeapi.search.v2.gen.SearchSection;
import com.liskovsoft.youtubeapi.search.v2.gen.SearchTags;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import retrofit2.Call;

/**
 * The engine's search, request by request. Its own service (SearchService2Wrapper) keeps every search it is asked for and
 * always sends the account along, and writes the words into Android's log when the service does not answer. What it is
 * made of is closed to other Kotlin modules, but not to Java.
 */
final class EngineSearchDoor implements SearchDoor {
    @Nullable
    @Override
    public List<MediaGroup> results(@NonNull String words, boolean asYou) {
        SearchApi api = RetrofitHelper.create(SearchApi.class);
        SearchResult found = ask(api.getSearchResult(SearchApiHelper.getSearchQuery(words)), asYou);
        if (found == null) return null;
        List<MediaGroup> groups = new ArrayList<>();
        List<SearchSection> sections = SearchResultHelperKt.getSections(found);
        if (sections != null) for (SearchSection section : sections) if (section != null) groups.add(new SearchSectionMediaGroup(section));
        return groups;
    }

    @Nullable
    @Override
    public MediaGroup more(@NonNull MediaGroup group, boolean asYou) {
        SearchApi api = RetrofitHelper.create(SearchApi.class);
        WatchNextResultContinuation page = ask(api.continueSearchResult(SearchApiHelper.getContinuationQuery(group.getNextPageKey())), asYou);
        return page != null ? new SearchContinuationMediaGroup(page) : null;
    }

    /** As the engine does: a search that the service refuses with the account is made once more without it. */
    @Nullable
    private static <T> T ask(Call<T> call, boolean asYou) {
        T answer = asYou ? RetrofitHelper.get(call) : null;
        return answer != null ? answer : RetrofitHelper.get(asYou ? call.clone() : call, false);
    }

    @Nullable
    @Override
    public List<String> suggestions(@NonNull String words) {
        SearchApi2 api = RetrofitHelper.create(SearchApi2.class);
        SearchTags tags = RetrofitHelper.get(api.getSearchTags(words, null, LocaleManager.instance().getCountry(), null), false);
        return tags != null ? tags.getSearchTags() : null;
    }

    @NonNull
    @Override
    public List<String> past() {
        return Collections.unmodifiableList(new ArrayList<>(SearchTagStorage.getTags()));
    }

    @Override
    public void keep(@NonNull String words) {
        SearchTagStorage.saveTag(words);
    }

    @Override
    public void forget(@NonNull String words) {
        SearchTagStorage.removeTag(words);
    }
}
