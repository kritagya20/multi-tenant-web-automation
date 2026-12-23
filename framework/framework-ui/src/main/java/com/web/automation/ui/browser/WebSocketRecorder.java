package com.web.automation.ui.browser;

import com.web.automation.ui.driver.DriverManager;
import org.openqa.selenium.JavascriptExecutor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Records the WebSockets a page opens and the messages on them, which neither the browser-call listener (XHR and fetch)
 * nor the page itself shows. For checks such as "nothing is contacted before the visitor presses Join" or "the secret
 * never leaves the device". Chrome and Edge only.
 *
 * <p>Install it before the page loads (an app overrides {@code BrowserSetup.prepareBrowser}). The page keeps working as
 * before: connections and messages are only noted on their way. A reload starts empty lists.</p>
 */
public final class WebSocketRecorder {

    private static final String INSTALL_SCRIPT =
            "(function () {" +
            "  if (window.__openedWebSockets) { return; }" +
            "  var opened = [], messages = [];" +
            "  Object.defineProperty(window, '__openedWebSockets', { value: opened });" +
            "  Object.defineProperty(window, '__webSocketMessages', { value: messages });" +
            "  var note = function (sent, data) {" +
            "    var isText = typeof data === 'string';" +
            "    messages.push({ sent: sent, binary: !isText, text: isText ? data : '' });" +
            "  };" +
            "  window.WebSocket = new Proxy(window.WebSocket, {" +
            "    construct: function (target, args, newTarget) {" +
            "      opened.push(String(args[0]));" +
            "      var socket = Reflect.construct(target, args, newTarget);" +
            "      socket.addEventListener('message', function (event) { note(false, event.data); });" +
            "      socket.send = function (data) { note(true, data); return target.prototype.send.call(socket, data); };" +
            "      return socket;" +
            "    }" +
            "  });" +
            "})();";

    private static final String READ_ADDRESSES = "return window.__openedWebSockets ? window.__openedWebSockets.slice() : null;";
    private static final String READ_MESSAGES = "return window.__webSocketMessages ? window.__webSocketMessages.slice() : null;";

    private WebSocketRecorder() {
    }

    /**
     * One message on a WebSocket.
     *
     * @param sent   true when the page sent it, false when it arrived
     * @param binary true when it was no text; its content is not kept
     * @param text   the message; it may hold tokens, so it stays out of the text form of this record and out of logs
     */
    public record Message(boolean sent, boolean binary, String text) {

        @Override
        public String toString() {
            return (sent ? "sent " : "received ") + (binary ? "binary message" : "text of " + text.length() + " characters");
        }
    }

    // Records in every page this tab loads from now on
    public static void install() {
        BrowserActions.runBeforeEveryPageLoad(INSTALL_SCRIPT);
    }

    // The addresses the current page has opened a WebSocket to since it loaded, in order; one entry per connection
    public static List<String> openedAddresses() {
        List<String> result = new ArrayList<>();
        for (Object address : read(READ_ADDRESSES)) {
            result.add(String.valueOf(address));
        }
        return result;
    }

    // Every message of the current page's WebSockets since it loaded, in order
    public static List<Message> messages() {
        List<Message> result = new ArrayList<>();
        for (Object entry : read(READ_MESSAGES)) {
            Map<?, ?> message = (Map<?, ?>) entry;
            result.add(new Message(Boolean.TRUE.equals(message.get("sent")), Boolean.TRUE.equals(message.get("binary")), String.valueOf(message.get("text"))));
        }
        return result;
    }

    private static List<?> read(String script) {
        Object entries = ((JavascriptExecutor) DriverManager.getDriver()).executeScript(script);
        if (entries == null) {
            throw new IllegalStateException("WebSockets are not being recorded on this page. Call install() before the page loads.");
        }
        return (List<?>) entries;
    }
}
