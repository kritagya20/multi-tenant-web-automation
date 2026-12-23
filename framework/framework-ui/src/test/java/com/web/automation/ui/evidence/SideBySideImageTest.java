package com.web.automation.ui.evidence;

import org.testng.Assert;
import org.testng.annotations.Test;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;

public class SideBySideImageTest {

    @Test
    public void picturesStandNextToEachOtherInOrder() {
        Map<String, BufferedImage> pictures = new LinkedHashMap<>();
        pictures.put("creator", filled(100, 60, Color.RED));
        pictures.put("joiner", filled(80, 90, Color.BLUE));

        BufferedImage image = SideBySideImage.of(pictures);

        Assert.assertEquals(image.getWidth(), 100 + SideBySideImage.GAP + 80);
        Assert.assertEquals(image.getHeight(), 90 + SideBySideImage.TITLE_HEIGHT);
        Assert.assertEquals(image.getRGB(50, SideBySideImage.TITLE_HEIGHT + 30), Color.RED.getRGB());
        Assert.assertEquals(image.getRGB(100 + SideBySideImage.GAP + 40, SideBySideImage.TITLE_HEIGHT + 30), Color.BLUE.getRGB());
    }

    private static BufferedImage filled(int width, int height, Color colour) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                image.setRGB(x, y, colour.getRGB());
            }
        }
        return image;
    }
}
