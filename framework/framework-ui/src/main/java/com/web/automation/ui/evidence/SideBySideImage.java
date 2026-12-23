package com.web.automation.ui.evidence;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Map;

/** One picture of several browsers next to each other, each under its name, because a failed test reports one picture. */
final class SideBySideImage {

    static final int TITLE_HEIGHT = 48;
    static final int GAP = 16;

    private SideBySideImage() {
    }

    // The pictures by browser name, drawn from left to right in the order of the map
    static BufferedImage of(Map<String, BufferedImage> pictures) {
        int width = pictures.values().stream().mapToInt(BufferedImage::getWidth).sum() + GAP * (pictures.size() - 1);
        int height = pictures.values().stream().mapToInt(BufferedImage::getHeight).max().orElseThrow() + TITLE_HEIGHT;
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = result.createGraphics();
        try {
            graphics.setColor(Color.DARK_GRAY);
            graphics.fillRect(0, 0, width, height);
            graphics.setColor(Color.WHITE);
            graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 28));
            int left = 0;
            for (Map.Entry<String, BufferedImage> picture : pictures.entrySet()) {
                graphics.drawString(picture.getKey(), left + GAP, TITLE_HEIGHT - GAP);
                graphics.drawImage(picture.getValue(), left, TITLE_HEIGHT, null);
                left += picture.getValue().getWidth() + GAP;
            }
        } finally {
            graphics.dispose();
        }
        return result;
    }
}
