// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.moderation;

import me.isoham.imageframe.mde.config.Config;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;

/**
 * Downloads images and hashes their bytes, so moderation decisions follow the image content
 * rather than the URL. A URL can serve different bytes over time, so a decision stored
 * against the URL could be reused for an image no moderator has seen.
 * <p>
 * Downloads never run on the calling thread. The returned futures complete on the HTTP
 * client's own threads, so callers must switch back to the main thread before touching
 * the Bukkit API.
 */
public class ImageContentHasher {
    // ImageFrame sends these same headers, so we receive the same response it will.
    private static final String USER_AGENT = "Mozilla/5.0";

    private final Config config;
    private final HttpClient client;

    public ImageContentHasher(Config config) {
        this.config = config;
        this.client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public record DownloadedImage(String hash, byte[] bytes) {
    }

    /**
     * Whether decisions for this URL must be made by content hash. Only hosts listed in
     * {@code moderation.content-hash.skip-hosts} (or their subdomains) are moderated by URL.
     * URLs whose host can't be determined are always content hashed.
     */
    public boolean requiresContentHash(String url) {
        String host;
        try {
            host = URI.create(url).getHost();
        } catch (IllegalArgumentException e) {
            return true;
        }

        if (host == null) {
            return true;
        }

        host = host.toLowerCase(Locale.ROOT);
        for (String skipped : config.getContentHashSkipHosts()) {
            String entry = skipped.trim().toLowerCase(Locale.ROOT);
            if (!entry.isEmpty() && (host.equals(entry) || host.endsWith("." + entry))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Downloads the image at {@code url} and hashes its bytes. Fails if the server doesn't
     * answer with a 2xx status, if the body is larger than the configured limit, or if the
     * whole download takes longer than the configured timeout.
     */
    public CompletableFuture<DownloadedImage> download(String url) {
        long maxBytes = config.getMaxImageDownloadBytes();
        Duration timeout = config.getImageDownloadTimeout();

        HttpRequest request;
        try {
            request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(timeout)
                    .header("User-Agent", USER_AGENT)
                    .header("Cache-Control", "no-cache, no-store, must-revalidate")
                    .header("Pragma", "no-cache")
                    .GET()
                    .build();
        } catch (IllegalArgumentException e) {
            return CompletableFuture.failedFuture(new IOException("Invalid image URL", e));
        }

        CompletableFuture<HttpResponse<byte[]>> response = client.sendAsync(request, limitedBody(maxBytes));

        // HttpRequest.timeout only covers waiting for the response headers. Cancelling the
        // future after the deadline also aborts a body that is being sent too slowly.
        CompletableFuture.delayedExecutor(timeout.toMillis(), TimeUnit.MILLISECONDS)
                .execute(() -> response.cancel(true));

        return response.handle((res, error) -> {
            if (error != null) {
                Throwable cause = unwrap(error);
                if (cause instanceof CancellationException) {
                    cause = new HttpTimeoutException("Image download took longer than " + timeout.toSeconds() + "s");
                }
                throw new CompletionException(cause);
            }

            byte[] bytes = res.body();
            return new DownloadedImage(sha256(bytes), bytes);
        });
    }

    public void shutdown() {
        client.shutdownNow();
    }

    public static String sha256(byte[] input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    public static Throwable unwrap(Throwable error) {
        while (error instanceof CompletionException && error.getCause() != null) {
            error = error.getCause();
        }
        return error;
    }

    private static HttpResponse.BodyHandler<byte[]> limitedBody(long maxBytes) {
        return info -> {
            if (info.statusCode() / 100 != 2) {
                return new LimitedBodySubscriber(maxBytes,
                        new IOException("Image server responded with HTTP " + info.statusCode()));
            }

            long declaredLength = info.headers().firstValueAsLong("Content-Length").orElse(-1);
            if (declaredLength > maxBytes) {
                return new LimitedBodySubscriber(maxBytes, tooLarge(maxBytes));
            }

            return new LimitedBodySubscriber(maxBytes, null);
        };
    }

    private static IOException tooLarge(long maxBytes) {
        return new IOException("Image is larger than " + maxBytes + " bytes");
    }

    /**
     * Collects the response body, but stops reading and fails as soon as it grows past
     * {@code maxBytes}, so a huge or endless response can't exhaust memory.
     */
    private static final class LimitedBodySubscriber implements HttpResponse.BodySubscriber<byte[]> {
        private final long maxBytes;
        private final IOException failure;
        private final CompletableFuture<byte[]> result = new CompletableFuture<>();
        private final ByteArrayOutputStream body = new ByteArrayOutputStream();
        private Flow.Subscription subscription;

        LimitedBodySubscriber(long maxBytes, IOException failure) {
            this.maxBytes = maxBytes;
            this.failure = failure;
        }

        @Override
        public CompletionStage<byte[]> getBody() {
            return result;
        }

        @Override
        public void onSubscribe(Flow.Subscription subscription) {
            this.subscription = subscription;
            if (failure != null) {
                subscription.cancel();
                result.completeExceptionally(failure);
                return;
            }
            subscription.request(Long.MAX_VALUE);
        }

        @Override
        public void onNext(List<ByteBuffer> items) {
            if (result.isDone()) {
                return;
            }

            for (ByteBuffer item : items) {
                if (body.size() + (long) item.remaining() > maxBytes) {
                    subscription.cancel();
                    result.completeExceptionally(tooLarge(maxBytes));
                    return;
                }

                byte[] chunk = new byte[item.remaining()];
                item.get(chunk);
                body.write(chunk, 0, chunk.length);
            }
        }

        @Override
        public void onError(Throwable throwable) {
            result.completeExceptionally(throwable);
        }

        @Override
        public void onComplete() {
            result.complete(body.toByteArray());
        }
    }
}
