package com.web.automation.droplink_web.helpers;

import com.web.automation.ui.driver.DriverManager;
import com.web.automation.utils.logger.LoggerUtils;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;

import java.util.List;
import java.util.Map;

/**
 * Files that exist only inside the page, for what a real file and a WebDriver cannot do: a drop on the page, and names
 * a disk would refuse. The page gets the same events as from a person.
 */
public final class PageFiles {

    private static final String MAKE_FILES =
            "var names = arguments[0], bytes = arguments[1], transfer = new DataTransfer();" +
            "names.forEach(function (name) { transfer.items.add(new File([new Uint8Array(bytes)], name)); });";

    private static final String MAKE_TEXT =
            "var transfer = new DataTransfer(); transfer.setData('text/plain', arguments[0]);";

    // Holds the transfer over the page, reads whether the overlay shows once drawn, then lets go
    private static final String DRAG_AND_DROP =
            "var done = arguments[arguments.length - 1];" +
            "var send = function (type) {" +
            "  var event = new DragEvent(type, { bubbles: true, cancelable: true, dataTransfer: transfer });" +
            "  document.body.dispatchEvent(event);" +
            "  return event.defaultPrevented;" +
            "};" +
            "var overCancelled = send('dragover');" +
            "requestAnimationFrame(function () { requestAnimationFrame(function () {" +
            "  var hint = document.querySelector('[data-testid=\"file__drop_overlay\"]') !== null;" +
            "  var dropCancelled = send('drop');" +
            "  done({ hint: hint, cancelled: overCancelled && dropCancelled });" +
            "}); });";

    private static final String CHOOSE =
            "var input = arguments[2]; input.files = transfer.files;" +
            "input.dispatchEvent(new Event('change', { bubbles: true }));";

    private PageFiles() {
    }

    /**
     * What the page did with something dragged over it.
     *
     * @param hintShown     the page offered to take it
     * @param staysOnPage   the page stopped the browser from opening the dropped thing instead of the page
     */
    public record Drop(boolean hintShown, boolean staysOnPage) {
    }

    public static Drop drop(List<String> names, int bytes) {
        LoggerUtils.info("Dropping on the page: " + names);
        return result(js().executeAsyncScript(MAKE_FILES + DRAG_AND_DROP, names, bytes));
    }

    public static Drop dropText(String text) {
        LoggerUtils.info("Dropping text on the page: " + text);
        return result(js().executeAsyncScript(MAKE_TEXT + DRAG_AND_DROP, text));
    }

    // Puts one file with this name in a file input
    public static void choose(WebElement fileInput, String name, int bytes) {
        LoggerUtils.info("Choosing a file named " + name);
        js().executeScript(MAKE_FILES + CHOOSE, List.of(name), bytes, fileInput);
    }

    private static Drop result(Object value) {
        Map<?, ?> result = (Map<?, ?>) value;
        return new Drop(Boolean.TRUE.equals(result.get("hint")), Boolean.TRUE.equals(result.get("cancelled")));
    }

    private static JavascriptExecutor js() {
        return (JavascriptExecutor) DriverManager.getDriver();
    }
}
