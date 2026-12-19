import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Compare the default bench layout at 1920x1080, GUI scale 2. Run with two stand directories. */
public class CompareHud {
    private static BufferedImage read(String directory, String scene) throws Exception {
        try (var files = Files.newDirectoryStream(Path.of(directory, "screenshots"), scene + "-*.png")) {
            var iterator = files.iterator();
            if (!iterator.hasNext()) throw new IllegalArgumentException("Missing " + scene);
            var file = iterator.next();
            if (iterator.hasNext()) throw new IllegalArgumentException("Ambiguous " + scene);
            var image = ImageIO.read(file.toFile());
            if (image.getWidth() != 1920 || image.getHeight() != 1080) {
                throw new IllegalArgumentException("Expected 1920x1080 for " + file);
            }
            return image;
        }
    }

    private static void compare(BufferedImage a, BufferedImage b, String name, int x, int y, int w, int h) {
        int changed = 0;
        int overFive = 0;
        for (int j = y; j < y + h; j++) {
            for (int i = x; i < x + w; i++) {
                int left = a.getRGB(i, j);
                int right = b.getRGB(i, j);
                if (left == right) continue;
                changed++;
                for (int shift = 0; shift < 24; shift += 8) {
                    if (Math.abs(((left >> shift) & 255) - ((right >> shift) & 255)) > 5) {
                        overFive++;
                        break;
                    }
                }
            }
        }
        System.out.printf("%s pixels=%d changed=%d rgbDeltaAbove5=%d%n", name, w * h, changed, overFive);
    }

    public static void main(String[] args) throws Exception {
        boolean weak = args.length == 3 && args[2].equals("--weak");
        boolean warm = args.length == 3 && args[2].equals("--warm");
        String[] scenes = warm ? new String[]{"chat", "warm1", "warm2", "warm3", "tagsChat", "repeat2", "repeat3", "tags", "tagsChat60"}
                : weak ? new String[]{"chat", "tagsChat", "repeat2", "repeat3", "tags", "tagsChat60"}
                : new String[]{"chat", "tagsChat", "tagsChat60", "tags", "tagsChat4"};
        for (String scene : scenes) {
            var a = read(args[0], scene);
            var b = read(args[1], scene);
            System.out.println(scene);
            if (!scene.equals("tags")) {
                compare(a, b, "inventory", 782, 22, 242, 104);
                compare(a, b, "binds", 595, 22, 170, 103);
                compare(a, b, "potions", 423, 23, 162, 122);
            }
            if (!scene.equals("chat") && !scene.startsWith("warm")) {
                compare(a, b, "mobNames", 680, 508, 541, 86);
                compare(a, b, "mobModels", 680, 600, 541, 66);
                compare(a, b, "itemNames", 10, 620, 560, 35);
            }
        }
    }
}
