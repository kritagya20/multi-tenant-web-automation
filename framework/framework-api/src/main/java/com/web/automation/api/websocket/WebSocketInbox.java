package com.web.automation.api.websocket;

import com.web.automation.api.http.ApiConnectionException;

import java.net.http.WebSocket;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Collects what a server sends on one WebSocket, in order, for a test that reads it from its own thread: whole text
 * messages (a message split into frames is joined again), then the close code. A wait ends at once when the connection
 * closes, so a test never sits out its timeout for a message that cannot come.
 */
final class WebSocketInbox implements WebSocket.Listener {

    // One entry of the queue: a message, or the end of the connection (text is null)
    private record Entry(String text) {

        private static final Entry END = new Entry(null);
    }

    private final BlockingQueue<Entry> entries = new LinkedBlockingQueue<>();
    private final CompletableFuture<Integer> closeCode = new CompletableFuture<>();
    private final StringBuilder partial = new StringBuilder();

    @Override
    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
        partial.append(data);
        if (last) {
            entries.add(new Entry(partial.toString()));
            partial.setLength(0);
        }
        webSocket.request(1);
        return null;
    }

    @Override
    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
        closeCode.complete(statusCode);
        entries.add(Entry.END);
        return null;
    }

    @Override
    public void onError(WebSocket webSocket, Throwable error) {
        closeCode.completeExceptionally(error);
        entries.add(Entry.END);
    }

    // The next message; fails when the connection ends or the time is over first
    String awaitMessage(Duration timeout) {
        Entry entry;
        try {
            entry = entries.poll(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            throw interrupted(e);
        }
        if (entry == null) {
            throw new ApiConnectionException("No WebSocket message arrived within " + timeout.toMillis() + " ms", null);
        }
        if (entry == Entry.END) {
            entries.add(Entry.END); // the connection stays ended for the next caller
            throw new ApiConnectionException("The WebSocket ended (close code " + awaitCloseCode(timeout) + ") before the expected message", null);
        }
        return entry.text();
    }

    // The code the server closed with; fails when it stays open or the connection broke without a close
    int awaitCloseCode(Duration timeout) {
        try {
            return closeCode.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            throw new ApiConnectionException("The server did not close the WebSocket within " + timeout.toMillis() + " ms", e);
        } catch (ExecutionException e) {
            throw new ApiConnectionException("The WebSocket broke without a close code: " + e.getCause(), e.getCause());
        } catch (InterruptedException e) {
            throw interrupted(e);
        }
    }

    // True when a message arrived that nobody has read yet
    boolean hasUnreadMessage() {
        Entry next = entries.peek();
        return next != null && next != Entry.END;
    }

    private static ApiConnectionException interrupted(InterruptedException e) {
        Thread.currentThread().interrupt();
        return new ApiConnectionException("Interrupted while waiting for the WebSocket", e);
    }
}
