package ru.he3hauka.toolvisuals.client.cloud;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

final class VisualsHttp {
    static final String BASE = "https://toolrise.space/api/visuals-sync/v1";
    static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    record Reply(int status, String etag, String nonce, boolean nearbySupported, byte[] bytes) {
        JsonObject json() {
            return JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    static HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create(BASE + path)).timeout(Duration.ofSeconds(8));
    }

    static Reply send(HttpRequest request, int limit) throws IOException, InterruptedException {
        // The entire response, including the body, is covered by the deadline.
        var call = CLIENT.sendAsync(request, ignored -> new LimitedBody(limit));
        try {
            var response = call.get(9, TimeUnit.SECONDS);
            return new Reply(response.statusCode(), response.headers().firstValue("ETag").orElse(null),
                    response.headers().firstValue("DPoP-Nonce").orElse(null),
                    response.headers().firstValue("X-Visuals-Nearby").filter("1"::equals).isPresent(), response.body());
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException error) {
            call.cancel(true);
            throw new IOException("Visuals response unavailable", error);
        } catch (InterruptedException error) {
            call.cancel(true);
            throw error;
        }
    }

    private static final class LimitedBody implements HttpResponse.BodySubscriber<byte[]> {
        private final java.util.concurrent.CompletableFuture<byte[]> result = new java.util.concurrent.CompletableFuture<>();
        private final java.io.ByteArrayOutputStream data = new java.io.ByteArrayOutputStream();
        private final int limit;
        private java.util.concurrent.Flow.Subscription subscription;

        LimitedBody(int limit) { this.limit = limit; }
        @Override public java.util.concurrent.CompletionStage<byte[]> getBody() { return result; }
        @Override public void onSubscribe(java.util.concurrent.Flow.Subscription value) {
            subscription = value;
            value.request(1);
        }
        @Override public void onNext(java.util.List<java.nio.ByteBuffer> buffers) {
            for (var buffer : buffers) {
                if (buffer.remaining() > limit - data.size()) {
                    subscription.cancel();
                    result.completeExceptionally(new IOException("Visuals response too large"));
                    return;
                }
                byte[] chunk = new byte[buffer.remaining()];
                buffer.get(chunk);
                data.writeBytes(chunk);
            }
            subscription.request(1);
        }
        @Override public void onError(Throwable error) { result.completeExceptionally(error); }
        @Override public void onComplete() { result.complete(data.toByteArray()); }
    }
}
