package io.github.andrianleah.cathode.core.engine;

import com.liskovsoft.googlecommon.common.helpers.RetrofitOkHttpHelper;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * The engine's requests as they would leave the TV: none does. A search is answered here with nothing, any other fails;
 * or a test says itself what becomes of some.
 */
final class EngineWire {
    private static List<Interceptor> own;

    final List<Request> sent = new CopyOnWriteArrayList<>();
    volatile boolean refusesAccount;
    private volatile String asked;
    private volatile Interceptor answers;

    EngineWire() throws ReflectiveOperationException {
        OkHttpClient client = RetrofitOkHttpHelper.getClient();
        // The engine has one client for as long as the tests run: the wire of the test before would answer first.
        if (own == null) own = client.interceptors();
        List<Interceptor> all = new ArrayList<>(own);
        all.add(chain -> {
            sent.add(chain.request());
            if (asked != null && chain.request().url().toString().contains(asked)) return answers.intercept(chain);
            boolean refused = refusesAccount && chain.request().header("Authorization") != null;
            int code = refused ? 401 : chain.request().url().toString().contains("search") ? 200 : 503;
            return answer(chain, code, "{}");
        });
        Field interceptors = OkHttpClient.class.getDeclaredField("interceptors");
        interceptors.setAccessible(true);
        interceptors.set(client, all);
    }

    /** Of the requests whose address has [part] in it, this becomes. */
    void answer(String part, Interceptor how) {
        answers = how;
        asked = part;
    }

    static Response answer(Interceptor.Chain chain, int code, String json) {
        return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("")
                .body(ResponseBody.create(MediaType.parse("application/json"), json)).build();
    }

    /** What the engine sends along with each request of who is signed in. */
    Map<String, String> account() {
        return RetrofitOkHttpHelper.getAuthHeaders();
    }
}
