package toni.missingmodschecker.ui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.Random;

/** Soft round light. Dark gradients show steps, so each pixel is rounded up or down at random, which hides them. */
final class Glow {
    private final Color color;
    private final double strength;
    private BufferedImage image;

    Glow(Color color, double strength) {
        this.color = color;
        this.strength = strength;
    }

    void paint(Graphics2D graphics, double x, double y, double radius) {
        AffineTransform t = graphics.getTransform();
        int size = (int) Math.round(radius * 2 * t.getScaleX());
        if (image == null || image.getWidth() != size) image = render(size);
        // In real pixels, because scaling would bring the steps back.
        Graphics2D g = (Graphics2D) graphics.create();
        g.setTransform(new AffineTransform());
        g.drawImage(image, (int) Math.round(x * t.getScaleX() + t.getTranslateX()) - size / 2, (int) Math.round(y * t.getScaleY() + t.getTranslateY()) - size / 2, null);
        g.dispose();
    }

    private BufferedImage render(int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Random random = new Random(1);
        int[] line = new int[size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double far = Math.min(1, Math.hypot(x + .5 - size / 2.0, y + .5 - size / 2.0) / (size / 2.0));
                double light = far >= 1 ? 0 : Math.pow(Math.cos(far * Math.PI / 2), 2.4) * strength;
                double noise = light == 0 ? .5 : random.nextDouble();
                line[x] = channel(Theme.PAPER.getRed(), color.getRed(), light, noise) << 16
                    | channel(Theme.PAPER.getGreen(), color.getGreen(), light, noise) << 8
                    | channel(Theme.PAPER.getBlue(), color.getBlue(), light, noise);
            }
            image.setRGB(0, y, size, 1, line, 0, size);
        }
        return image;
    }

    private static int channel(int from, int to, double light, double noise) {
        return (int) Math.floor(from + (to - from) * light + noise);
    }
}
