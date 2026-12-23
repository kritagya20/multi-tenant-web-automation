package com.web.automation.droplink_web.models;

/**
 * A link on the page.
 *
 * @param testId its test id
 * @param target "_blank" when it opens in a new tab
 * @param rel    what the new tab may know about this page
 */
public record PageLink(String testId, String href, String target, String rel) {
}
