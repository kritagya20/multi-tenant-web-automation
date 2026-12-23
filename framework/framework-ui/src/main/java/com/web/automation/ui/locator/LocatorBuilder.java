package com.web.automation.ui.locator;

import com.web.automation.ui.driver.DriverManager;
import com.web.automation.utils.logger.LoggerUtils;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

public class LocatorBuilder {

    /**
     * Builds XPath for standard attribute or text() matching.
     *
     * Special attribute values handled automatically:
     *   "text()"            →  //tag[text()='value']
     *   "normalize-space()" →  //tag[normalize-space()='value']
     *   anything else       →  //tag[@attr='value']
     *
     * partialMatch=true wraps value in contains():
     *   //tag[contains(@class,'active')]
     *   //tag[contains(text(),'Submit')]
     *
     * Examples:
     *   getDynamicXPath("button", "text()", "Submit", false)
     *     → //button[text()='Submit']
     *
     *   getDynamicXPath("li", "normalize-space()", "Settings", false)
     *     → //li[normalize-space()='Settings']
     *
     *   getDynamicXPath("div", "class", "nav-item active", true)
     *     → //div[contains(@class,'nav-item active')]
     *
     *   getDynamicXPath("input", "data-testid", "email-field", false)
     *     → //input[@data-testid='email-field']
     */
    public static By getDynamicXPath(String tag, String attribute, String value, boolean partial) {
        try {
            String escaped = escapeXPathValue(value);
            String condition = buildCondition(attribute, escaped, partial);
            return By.xpath(String.format("//%s[%s]", tag, condition));
        } catch (Exception e) {
            LoggerUtils.error("getDynamicXPath failed | tag=" + tag
                    + " attr=" + attribute + " value=" + value, e);
            return By.xpath("//*[self::nothing]");
        }
    }

    /**
     * Uses XPath template from Page file and replaces %s with dynamic value.
     *
     * Example:
     *   appendstringtoXpath(OrdersPage.ORDER_ROW, "ORD123")
     *   → //...//*[normalize-space()='ORD123']
     */
    public static By appendStringToXpath(WebElement element, String value) {
        try {
            // Extract XPath from WebElement (PageFactory proxy)
            String elementStr = element.toString();

            // Extract actual xpath
            String xpath = elementStr.substring(
                    elementStr.indexOf("-> xpath:") + 9,
                    elementStr.length() - 1
            ).trim();

            String escapedValue = escapeXPathValue(value);

            // Append condition (THIS is the key fix)
            String finalXpath = xpath + "//*[text()=" + escapedValue + "]";

            return By.xpath(finalXpath);

        } catch (Exception e) {
            LoggerUtils.error("appendstringtoXpath failed | element="
                    + element + " value=" + value, e);
            return By.xpath("//*[self::nothing]");
        }
    }
    /**
     * Builds XPath with an ancestor context.
     * Useful for finding a child element relative to a known parent.
     *
     * Example:
     *   getChildXPath("form", "id", "loginForm", false, "button", "text()", "Login", false)
     *     → //form[@id='loginForm']//button[text()='Login']
     */
    public static By getChildXPath(
            String parentTag, String parentAttr, String parentValue, boolean parentPartial,
            String childTag,  String childAttr,  String childValue,  boolean childPartial) {
        try {
            String parentCondition = buildCondition(parentAttr, escapeXPathValue(parentValue), parentPartial);
            String childCondition  = buildCondition(childAttr,  escapeXPathValue(childValue),  childPartial);
            return By.xpath(String.format(
                    "//%s[%s]//%s[%s]",
                    parentTag, parentCondition, childTag, childCondition));
        } catch (Exception e) {
            LoggerUtils.error("getChildXPath failed | parent=" + parentTag + " child=" + childTag, e);
            return By.xpath("//*[self::nothing]");
        }
    }

    /**
     * Builds XPath matching elements that contain a specific child element.
     * Useful for table rows or list items that contain a known label.
     *
     * Example:
     *   getParentContainingChild("tr", "td", "text()", "Order 1001", false)
     *     → //tr[.//td[text()='Order 1001']]
     */
    public static By getParentContainingChild(
            String parentTag,
            String childTag, String childAttr, String childValue, boolean childPartial) {
        try {
            String childCondition = buildCondition(childAttr, escapeXPathValue(childValue), childPartial);
            return By.xpath(String.format(
                    "//%s[.//%s[%s]]",
                    parentTag, childTag, childCondition));
        } catch (Exception e) {
            LoggerUtils.error("getParentContainingChild failed | parent=" + parentTag
                    + " child=" + childTag + " value=" + childValue, e);
            return By.xpath("//*[self::nothing]");
        }
    }

    /**
     * Builds XPath using sibling relationship.
     * Finds an element that immediately follows a known sibling.
     *
     * Example:
     *   getFollowingSibling("label", "text()", "Email", false, "input")
     *     → //label[text()='Email']/following-sibling::input
     */
    public static By getFollowingSibling(
            String anchorTag, String anchorAttr, String anchorValue, boolean anchorPartial,
            String siblingTag) {
        try {
            String anchorCondition = buildCondition(anchorAttr, escapeXPathValue(anchorValue), anchorPartial);
            return By.xpath(String.format(
                    "//%s[%s]/following-sibling::%s",
                    anchorTag, anchorCondition, siblingTag));
        } catch (Exception e) {
            LoggerUtils.error("getFollowingSibling failed | anchor=" + anchorTag
                    + " sibling=" + siblingTag, e);
            return By.xpath("//*[self::nothing]");
        }
    }


    /**
     * Builds XPath matching a specific index occurrence of an element.
     *
     * Example:
     *   getIndexedXPath("tr", "class", "table-row", true, 3)
     *     → (//tr[contains(@class,'table-row')])[3]
     *
     * Use case: selecting the Nth row in a table.
     */
    public static By getIndexedXPath(String tag, String attr, String value, boolean partial, int index) {
        try {
            String condition = buildCondition(attr, escapeXPathValue(value), partial);
            return By.xpath(String.format("(//%s[%s])[%d]", tag, condition, index));
        } catch (Exception e) {
            LoggerUtils.error("getIndexedXPath failed | tag=" + tag + " index=" + index, e);
            return By.xpath("//*[self::nothing]");
        }
    }

    public static WebElement getIndexedXPathWE(String tag, String attr, String value, boolean partial, int index) {

        WebDriver driver = DriverManager.getDriver();
        try {
            String condition = buildCondition(attr, escapeXPathValue(value), partial);
            return driver.findElement(By.xpath(String.format("(//%s[%s])[%d]", tag, condition, index)));
        } catch (Exception e) {
            LoggerUtils.error("getIndexedXPath failed | tag=" + tag + " index=" + index, e);
            return driver.findElement(By.xpath("//*[self::nothing]"));
        }
    }

    /**
     * Builds XPath for a nav menu item matching visible text exactly.
     * Uses normalize-space() to handle whitespace and padding in nav labels.
     *
     * Example:
     *   getNavItem("li", "Settings")
     *     → //li[normalize-space()='Settings']
     */
    public static By getNavItem(String tag, String labelText) {
        try {
            String escaped = escapeXPathValue(labelText);
            return By.xpath(String.format(
                    "//%s[normalize-space()=%s]", tag, escaped));
        } catch (Exception e) {
            LoggerUtils.error("getNavItem failed | tag=" + tag + " label=" + labelText, e);
            return By.xpath("//*[self::nothing]");
        }
    }

    /**
     * Builds XPath for a button by its visible text.
     *
     * Example:
     *   getButtonByText("Save")   →  //button[normalize-space()='Save']
     *   getButtonByText("Cancel") →  //button[normalize-space()='Cancel']
     */
    public static By getButtonByText(String buttonText) {
        return getNavItem("button", buttonText);
    }

    /**
     * Builds XPath for any element whose visible text exactly matches.
     * Searches all element types — use when tag is unknown.
     *
     * Example:
     *   getByVisibleText("Order 1001")
     *     → //*[normalize-space()='Order 1001']
     */
    public static By getByVisibleText(String text) {
        try {
            String escaped = escapeXPathValue(text);
            return By.xpath(String.format("//*[normalize-space()=%s]", escaped));
        } catch (Exception e) {
            LoggerUtils.error("getByVisibleText failed | text=" + text, e);
            return By.xpath("//*[self::nothing]");
        }
    }

    /**
     * Builds a single XPath condition string from attribute name, escaped value, and match type.
     * Handles three special cases:
     *   text()            →  function, no @ prefix
     *   normalize-space() →  function, no @ prefix
     *   anything else     →  attribute, uses @ prefix
     */
    private static String buildCondition(String attribute, String escapedValue, boolean partial) {
        boolean isFunction = attribute.equalsIgnoreCase("text()")
                || attribute.equalsIgnoreCase("normalize-space()")
                || attribute.endsWith("()");

        if (isFunction) {
            // text() and normalize-space() are functions — never prefixed with @
            if (partial) {
                return String.format("contains(%s,%s)", attribute, escapedValue);
            } else {
                return String.format("%s=%s", attribute, escapedValue);
            }
        } else {
            // Standard attribute — always prefixed with @
            if (partial) {
                return String.format("contains(@%s,%s)", attribute, escapedValue);
            } else {
                return String.format("@%s=%s", attribute, escapedValue);
            }
        }
    }

    /**
     * Escapes XPath string values to handle single quotes, double quotes, or both.
     *
     * Cases:
     *   No quotes       →  'value'
     *   Contains '      →  "value"
     *   Contains " only →  'value'
     *   Contains both   →  concat('part1', "'", 'part2')
     *
     * Example:
     *   escapeXPathValue("O'Brien")     →  "O'Brien"
     *   escapeXPathValue("say \"hi\"")  →  'say "hi"'
     *   escapeXPathValue("it's \"ok\"") →  concat('it', "'", 's "ok"')
     */
    public static String escapeXPathValue(String value) {
        if (value == null) return "''";
        if (!value.contains("'")) {
            return "'" + value + "'";
        } else if (!value.contains("\"")) {
            return "\"" + value + "\"";
        } else {
            // Contains both — use concat() to build the string
            StringBuilder sb = new StringBuilder("concat(");
            String[] parts = value.split("'", -1);
            for (int i = 0; i < parts.length; i++) {
                if (i > 0) sb.append(",\"'\",");
                sb.append("'").append(parts[i]).append("'");
            }
            sb.append(")");
            return sb.toString();
        }
    }
}