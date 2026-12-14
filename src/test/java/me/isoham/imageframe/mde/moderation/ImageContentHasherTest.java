// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.moderation;

import com.sun.net.httpserver.HttpServer;
import me.isoham.imageframe.mde.config.Config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ImageContentHasherTest {

    private final Config config = mock(Config.class);
    private final AtomicReference<byte[]> served = new AtomicReference<>();
    private HttpServer server;
    private ImageContentHasher hasher;
    private String baseUrl;

    @BeforeEach
    void startServer() throws IOException {
        when(config.getContentHashSkipHosts()).thenReturn(List.of());
        when(config.getMaxImageDownloadBytes()).thenReturn(1024L);
        when(config.getImageDownloadTimeout()).thenReturn(Duration.ofSeconds(5));

        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/image.png", exchange -> {
            byte[] body = served.get();
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.createContext("/chunked.png", exchange -> {
            exchange.sendResponseHeaders(200, 0); // no Content-Length, so only the streaming limit applies
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(new byte[4096]);
            } catch (IOException ignored) {
                // the client hangs up once the limit is reached
            }
        });
        server.createContext("/slow.png", exchange -> {
            exchange.sendResponseHeaders(200, 0);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(1);
                out.flush();
                Thread.sleep(5_000);
            } catch (IOException | InterruptedException ignored) {
                // the client gives up first
            }
        });
        server.createContext("/missing.png", exchange -> {
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
        });
        server.start();

        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        hasher = new ImageContentHasher(config);
    }

    @AfterEach
    void stopServer() {
        hasher.shutdown();
        server.stop(0);
    }

    @Test
    void hashesTheDownloadedBytes() throws Exception {
        byte[] image = "innocent image".getBytes(StandardCharsets.UTF_8);
        served.set(image);

        ImageContentHasher.DownloadedImage result = download("/image.png");

        assertArrayEquals(image, result.bytes());
        assertEquals(ImageContentHasher.sha256(image), result.hash());
    }

    @Test
    void sameUrlWithReplacedContentGetsADifferentHash() throws Exception {
        served.set("innocent image".getBytes(StandardCharsets.UTF_8));
        String approved = download("/image.png").hash();

        served.set("replaced image".getBytes(StandardCharsets.UTF_8));
        String replaced = download("/image.png").hash();

        assertNotEquals(approved, replaced);
    }

    @Test
    void refusesImagesLargerThanTheLimitByContentLength() {
        served.set(new byte[2048]);

        assertFailsWith(IOException.class, "/image.png");
    }

    @Test
    void refusesImagesLargerThanTheLimitWhileStreaming() {
        assertFailsWith(IOException.class, "/chunked.png");
    }

    @Test
    void refusesErrorResponses() {
        assertFailsWith(IOException.class, "/missing.png");
    }

    @Test
    void givesUpOnSlowDownloads() {
        when(config.getImageDownloadTimeout()).thenReturn(Duration.ofSeconds(1));

        assertFailsWith(HttpTimeoutException.class, "/slow.png");
    }

    @Test
    void refusesNonHttpUrls() {
        var future = hasher.download("file:///etc/passwd");

        assertThrows(ExecutionException.class, () -> future.get(5, TimeUnit.SECONDS));
    }

    @Test
    void contentHashesEveryHostByDefault() {
        assertTrue(hasher.requiresContentHash("https://cdn.discordapp.com/attachments/1/2/a.png"));
        assertTrue(hasher.requiresContentHash("https://textures.minecraft.net/texture/abc"));
    }

    @Test
    void skipsConfiguredHostsAndTheirSubdomains() {
        when(config.getContentHashSkipHosts()).thenReturn(List.of("Example.com"));

        assertFalse(hasher.requiresContentHash("https://example.com/a.png"));
        assertFalse(hasher.requiresContentHash("https://img.EXAMPLE.com/a.png"));
        assertTrue(hasher.requiresContentHash("https://example.com.attacker.test/a.png"));
        assertTrue(hasher.requiresContentHash("https://notexample.com/a.png"));
    }

    @Test
    void contentHashesUrlsWithoutAReadableHost() {
        when(config.getContentHashSkipHosts()).thenReturn(List.of("example.com"));

        assertTrue(hasher.requiresContentHash("https://example.com/a b.png"));
        assertTrue(hasher.requiresContentHash("not a url"));
    }

    private ImageContentHasher.DownloadedImage download(String path) throws Exception {
        return hasher.download(baseUrl + path).get(10, TimeUnit.SECONDS);
    }

    private void assertFailsWith(Class<? extends Throwable> type, String path) {
        var error = assertThrows(ExecutionException.class,
                () -> hasher.download(baseUrl + path).get(10, TimeUnit.SECONDS));
        assertInstanceOf(type, ImageContentHasher.unwrap(error.getCause()));
    }
}
