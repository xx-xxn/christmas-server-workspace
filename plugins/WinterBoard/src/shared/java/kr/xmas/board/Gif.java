package kr.xmas.board;

import java.awt.AlphaComposite;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.w3c.dom.Node;

final class Gif {
    static final int MAX_BYTES = 2 * 1024 * 1024;
    record Frame(BufferedImage image, int endMs) {}
    record Animation(int width, int height, List<Frame> frames, int duration) {}

    static Animation decode(byte[] bytes) throws IOException {
        if (bytes.length > MAX_BYTES || bytes.length < 13 ||
                !(new String(bytes, 0, 6, java.nio.charset.StandardCharsets.US_ASCII).matches("GIF8[79]a")))
            throw new IOException("GIF 파일이 필요합니다.");
        var reader = ImageIO.getImageReadersByFormatName("gif").next();
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            reader.setInput(input);
            int w = (bytes[6] & 255) | ((bytes[7] & 255) << 8);
            int h = (bytes[8] & 255) | ((bytes[9] & 255) << 8);
            if (w < 1 || h < 1 || w > 512 || h > 512) throw new IOException("GIF는 512×512 이하로 만들어 주세요.");
            var frames = new ArrayList<Frame>();
            var canvas = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            int duration = 0;
            int count = reader.getNumImages(true);
            if (count < 1 || count > 120 || (long) count * w * h > 4_194_304)
                throw new IOException("GIF 프레임 수 또는 총 픽셀 수가 너무 큽니다.");
            for (int i = 0; i < count; i++) {
                Node root = reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");
                Node descriptor = child(root, "ImageDescriptor");
                Node control = child(root, "GraphicControlExtension");
                int x = number(descriptor, "imageLeftPosition"), y = number(descriptor, "imageTopPosition");
                int fw = reader.getWidth(i), fh = reader.getHeight(i);
                if (fw < 1 || fh < 1 || x + fw > w || y + fh > h) throw new IOException("GIF 프레임 크기가 올바르지 않습니다.");
                String disposal = attr(control, "disposalMethod");
                BufferedImage previous = disposal.equals("restoreToPrevious") ? copy(canvas) : null;
                var graphics = canvas.createGraphics();
                graphics.drawImage(reader.read(i), x, y, null);
                duration += Math.max(50, number(control, "delayTime") * 10);
                frames.add(new Frame(copy(canvas), duration));
                if (disposal.equals("restoreToBackgroundColor")) {
                    graphics.setComposite(AlphaComposite.Clear);
                    graphics.fillRect(x, y, fw, fh);
                }
                graphics.dispose();
                if (previous != null) canvas = previous;
            }
            return new Animation(w, h, List.copyOf(frames), duration);
        } finally {
            reader.dispose();
        }
    }

    private static BufferedImage copy(BufferedImage image) {
        return new BufferedImage(image.getColorModel(), image.copyData(null), false, null);
    }
    private static Node child(Node root, String name) {
        for (Node node = root.getFirstChild(); node != null; node = node.getNextSibling())
            if (node.getNodeName().equals(name)) return node;
        return null;
    }
    private static String attr(Node node, String key) {
        if (node == null || node.getAttributes().getNamedItem(key) == null) return "";
        return node.getAttributes().getNamedItem(key).getNodeValue();
    }
    private static int number(Node node, String key) {
        String value = attr(node, key);
        return value.isEmpty() ? 0 : Integer.parseInt(value);
    }
}
