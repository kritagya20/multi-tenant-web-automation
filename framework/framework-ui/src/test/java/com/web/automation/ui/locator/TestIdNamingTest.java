package com.web.automation.ui.locator;

import org.testng.Assert;
import org.testng.annotations.Test;

public class TestIdNamingTest {

    @Test
    public void joinsPrefixNameAndTypeInCamelCase() {
        Assert.assertEquals(TestIdNaming.buildTestId("contact", "name", "input"), "contact__name_input");
        Assert.assertEquals(TestIdNaming.buildTestId("experience", "details-in card", "btn"), "experience__detailsInCard_btn");
        Assert.assertEquals(TestIdNaming.buildTestId("orders", "SKU", "cell"), "orders__sku_cell");
    }

    @Test
    public void keepsNameHierarchyAndDropsAnEmptyType() {
        Assert.assertEquals(TestIdNaming.buildTestId("form", "size__large", "radio"), "form__size__large_radio");
        Assert.assertEquals(TestIdNaming.buildTestId("orders", "total", ""), "orders__total");
        Assert.assertEquals(TestIdNaming.buildTestId("", "search", "input"), "search_input");
    }

    @Test
    public void nestsADialogUnderItsScreenWithOneModalSuffix() {
        Assert.assertEquals(TestIdNaming.buildModalPrefix("orders", "add-item"), "orders__addItemModal");
        Assert.assertEquals(TestIdNaming.buildModalPrefix("orders", "addItemModal"), "orders__addItemModal");
        Assert.assertEquals(TestIdNaming.buildModalPrefix("orders", ""), "orders");
    }
}
