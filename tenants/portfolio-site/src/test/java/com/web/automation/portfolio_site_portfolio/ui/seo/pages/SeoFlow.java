package com.web.automation.portfolio_site_portfolio.ui.seo.pages;

import com.web.automation.data.provider.TestData;
import com.web.automation.ui.browser.BrowserFetch;
import com.web.automation.ui.quality.PageMetadata;
import com.web.automation.utils.Verify;
import com.web.automation.utils.logger.LoggerUtils;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the page tells search engines and link previews. It has no elements to touch, so there is no Page or Actions:
 * the document head is read through {@link PageMetadata} and the site's crawler files through {@link BrowserFetch}.
 */
public class SeoFlow {

    private static final Pattern SITEMAP_LOC = Pattern.compile("<loc>\\s*([^<\\s]+)\\s*</loc>");

    // The title a search result shows, and a description long enough to be used as the snippet
    public void verifyTitleAndDescription(TestData expected) {
        Verify.equals("Page title", expected.getString("title"), PageMetadata.title());
        String description = PageMetadata.meta("description");
        Verify.present("Meta description", description);
        Verify.isTrue("Meta description has at least " + expected.getInt("min_description_length") + " characters ("
                + description.length() + ")", description.length() >= expected.getInt("min_description_length"));
        LoggerUtils.info("Meta description is " + description.length() + " characters; search results show about 155");
    }

    // One address for the page everywhere: canonical link, share URL and the sitemap, which robots.txt points to
    public void verifyOneCanonicalAddress() {
        String canonical = PageMetadata.link("canonical");
        Verify.present("Canonical link", canonical);
        Verify.equals("og:url matches the canonical link", canonical, PageMetadata.meta("og:url"));

        BrowserFetch.Response robots = BrowserFetch.get("robots.txt");
        Verify.equals("robots.txt HTTP status", "200", String.valueOf(robots.status()));
        Verify.isTrue("robots.txt names the sitemap", robots.body().contains("Sitemap: " + canonical + "sitemap.xml"));

        BrowserFetch.Response sitemap = BrowserFetch.get("sitemap.xml");
        Verify.equals("sitemap.xml HTTP status", "200", String.valueOf(sitemap.status()));
        Matcher loc = SITEMAP_LOC.matcher(sitemap.body());
        Verify.isTrue("sitemap.xml lists a URL", loc.find());
        Verify.equals("Sitemap URL matches the canonical link", canonical, loc.group(1));
    }

    // Structured data parses and describes this page at its canonical address
    @SuppressWarnings("unchecked")
    public void verifyStructuredData(TestData expected) {
        List<PageMetadata.JsonLd> blocks = PageMetadata.jsonLd();
        Verify.isTrue("Page has structured data (" + blocks.size() + " block)", !blocks.isEmpty());
        for (PageMetadata.JsonLd block : blocks) {
            Verify.isTrue("Structured data is valid JSON" + (block.valid() ? "" : ": " + block.error()), block.valid());
            Verify.equals("Structured data vocabulary", "https://schema.org", String.valueOf(block.data().get("@context")));
        }
        String canonical = PageMetadata.link("canonical");
        List<Map<String, Object>> graph = (List<Map<String, Object>>) blocks.get(0).data().get("@graph");
        Verify.isTrue("Structured data has a @graph", graph != null);
        for (String type : expected.getArray("types")) {
            Map<String, Object> node = graph.stream().filter(n -> type.equals(n.get("@type"))).findFirst().orElse(null);
            Verify.isTrue("Structured data has a " + type, node != null);
            Verify.equals(type + " url matches the canonical link", canonical, String.valueOf(node.get("url")));
        }
    }

    // A shared link shows a title, a text and an image; the large-image card the page asks for needs the image
    public void verifySharePreview() {
        Verify.present("og:title", PageMetadata.meta("og:title"));
        Verify.present("og:description", PageMetadata.meta("og:description"));
        Verify.present("twitter:card", PageMetadata.meta("twitter:card"));
        String image = PageMetadata.meta("og:image");
        Verify.isTrue("og:image set (twitter:card is " + PageMetadata.meta("twitter:card") + ")", image != null && !image.isBlank());
        BrowserFetch.Response response = BrowserFetch.status(image);
        Verify.equals("og:image HTTP status", "200", String.valueOf(response.status()));
        Verify.isTrue("og:image is an image (" + response.contentType() + ")", response.contentType().startsWith("image/"));
    }

    // The tab and bookmark icon is declared by the page and served
    public void verifyFavicon() {
        String icon = PageMetadata.link("icon");
        Verify.isTrue("Page declares an icon (<link rel=\"icon\">)", icon != null);
        BrowserFetch.Response response = BrowserFetch.status(icon);
        Verify.equals("Icon HTTP status", "200", String.valueOf(response.status()));
        Verify.isTrue("Icon is an image (" + response.contentType() + ")", response.contentType().startsWith("image/"));
    }
}
