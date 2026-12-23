package com.web.automation.ui.quality;

import org.testng.Assert;
import org.testng.annotations.Test;

public class PageMetadataTest {

    @Test
    public void parsesAValidJsonLdBlock() {
        PageMetadata.JsonLd block = PageMetadata.parseJsonLd("{\"@context\": \"https://schema.org\", \"@type\": \"WebSite\"}");
        Assert.assertTrue(block.valid());
        Assert.assertEquals(block.data().get("@type"), "WebSite");
    }

    @Test
    public void reportsABrokenBlockInsteadOfThrowing() {
        PageMetadata.JsonLd block = PageMetadata.parseJsonLd("{\"@context\": \"https://schema.org\",}");
        Assert.assertFalse(block.valid());
        Assert.assertNull(block.data());
        Assert.assertNotNull(block.error());
    }
}
