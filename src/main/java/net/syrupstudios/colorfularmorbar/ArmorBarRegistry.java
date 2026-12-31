package net.syrupstudios.colorfularmorbar;

import net.syrupstudios.syruplibrary.api.client.SyrupArmorPiece;
import net.syrupstudios.syruplibrary.api.client.SyrupResources;

import javax.imageio.ImageIO;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Looks up armor textures and caches their colors and masks. */
public final class ArmorBarRegistry {
    public static final String FALLBACK_TEXTURE = "minecraft:textures/armoricon/iron.png";
    private static final String CUSTOM_TRIM_TEXTURE = "colorful_armor_bar:textures/armoricon/trim.png";
    private static final String VANILLA_TRIM_TEXTURE = "minecraft:textures/trims/items/chestplate_trim.png";
    private static final Map<String, TextureResult> TEXTURE_CACHE = new HashMap<>();
    private static final Map<String, boolean[]> ALPHA_MASK_CACHE = new HashMap<>();
    private static final Map<String, boolean[]> TRIM_ALPHA_MASK_CACHE = new HashMap<>();
    private static final Map<String, Optional<Integer>> ITEM_COLOR_CACHE = new HashMap<>();

    private static final int ICON_WIDTH = 18;
    private static final int ICON_HEIGHT = 9;
    private static final int TRIM_ICON_SIZE = 9;
    private static final boolean[] FULL_ALPHA_MASK = createFullAlphaMask();
    private static final boolean[] EMPTY_TRIM_ALPHA_MASK = new boolean[TRIM_ICON_SIZE * TRIM_ICON_SIZE];

    private ArmorBarRegistry() {
    }

    public record TextureResult(String texture, boolean fallback) {
    }

    record ResourceId(String namespace, String path) {
        static ResourceId parse(String id) {
            int separator = id.indexOf(':');
            return separator < 0
                    ? new ResourceId("minecraft", id)
                    : new ResourceId(id.substring(0, separator), id.substring(separator + 1));
        }

        String file(String directory, String extension) {
            return namespace + ":" + directory + path + extension;
        }
    }

    public static TextureResult getTexture(SyrupArmorPiece piece) {
        String cacheKey = piece.assetId() + "|" + piece.itemId();
        TextureResult cached = TEXTURE_CACHE.get(cacheKey);
        if (cached != null) {
            return cached;
        }

        ResourceId asset = piece.assetId() == null ? null : ResourceId.parse(piece.assetId());
        String texture = asset == null ? null : findTexture(asset);
        if (texture == null) {
            ResourceId item = ResourceId.parse(piece.itemId());
            ResourceId strippedItem = new ResourceId(item.namespace(), stripEquipmentSuffix(item.path()));
            if (!strippedItem.equals(asset)) {
                texture = findTexture(strippedItem);
            }
        }

        TextureResult resolved = new TextureResult(texture == null ? FALLBACK_TEXTURE : texture, texture == null);
        TEXTURE_CACHE.put(cacheKey, resolved);
        return resolved;
    }

    private static String findTexture(ResourceId id) {
        String texture = id.file("textures/armoricon/", ".png");
        return SyrupResources.exists(texture) ? texture : null;
    }

    public static Integer getItemColor(String itemId) {
        Optional<Integer> cached = ITEM_COLOR_CACHE.get(itemId);
        if (cached != null) {
            return cached.orElse(null);
        }
        ResourceId item = ResourceId.parse(itemId);
        Integer color = null;
        try {
            var modelTextures = modelTextures(item);
            if (!modelTextures.isEmpty()) {
                color = modeTextureLayers(modelTextures);
            }
        } catch (IOException | RuntimeException ignored) { }
        if (color == null) {
            try {
                color = modeTextureLayers(List.of(item.file("textures/item/", ".png")));
            } catch (IOException | RuntimeException ignored) { }
        }
        ITEM_COLOR_CACHE.put(itemId, Optional.ofNullable(color));
        return color;
    }

    private static List<String> modelTextures(ResourceId item) throws IOException {
        List<String> result = modernModelTextures(item);
        if (result.isEmpty()) {
            result = modelTextures(readJson(item.file("models/item/", ".json")));
        }
        return result;
    }

    private static List<String> modernModelTextures(ResourceId itemId) throws IOException {
        JsonObject item = readJson(itemId.file("items/", ".json"));
        JsonObject modelNode = item != null && item.has("model") && item.get("model").isJsonObject()
                ? item.getAsJsonObject("model") : null;
        String modelId = modelNode != null && modelNode.has("model")
                ? modelNode.get("model").getAsString() : null;
        if (modelId == null) return List.of();
        try {
            return modelTextures(readJson(ResourceId.parse(modelId).file("models/", ".json")));
        } catch (RuntimeException ignored) {
            return List.of();
        }
    }

    private static List<String> modelTextures(JsonObject model) {
        if (model == null || !model.has("textures") || !model.get("textures").isJsonObject()) return List.of();
        JsonObject textures = model.getAsJsonObject("textures");
        List<String> result = new ArrayList<>();
        for (int layer = 0; layer < 3; layer++) {
            if (textures.has("layer" + layer) && textures.get("layer" + layer).isJsonPrimitive()) {
                ResourceId texture = ResourceId.parse(textures.get("layer" + layer).getAsString());
                if (texture.namespace().matches("[a-z0-9_.-]*") && texture.path().matches("[a-z0-9/._-]*")) {
                    result.add(texture.file("textures/", ".png"));
                }
            }
        }
        return result;
    }

    private static JsonObject readJson(String location) throws IOException {
        var resource = SyrupResources.open(location);
        if (resource.isEmpty()) return null;
        try (InputStream stream = resource.get()) {
            JsonElement json = JsonParser.parseReader(new java.io.InputStreamReader(stream, StandardCharsets.UTF_8));
            return json.isJsonObject() ? json.getAsJsonObject() : null;
        }
    }

    private static Integer modeTextureLayers(List<String> textures) throws IOException {
        Map<Integer, Long> colorWeights = new HashMap<>();
        int peak = 0;
        for (String texture : textures) {
            var resource = SyrupResources.open(texture);
            if (resource.isEmpty()) continue;
            try (InputStream stream = resource.get()) {
                BufferedImage image = ImageIO.read(stream);
                if (image == null) continue;
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        int pixel = image.getRGB(x, y);
                        int weight = pixel >>> 24;
                        if (weight > 0) {
                            colorWeights.merge(pixel & 0x00FFFFFF, (long) weight, Long::sum);
                            peak = Math.max(peak, Math.max(Math.max((pixel >>> 16 & 255) * weight / 255,
                                    (pixel >>> 8 & 255) * weight / 255), (pixel & 255) * weight / 255));
                        }
                    }
                }
            }
        }
        int mode = -1;
        long modeWeight = 0;
        for (var entry : colorWeights.entrySet()) {
            if (entry.getValue() > modeWeight || (entry.getValue() == modeWeight && entry.getKey() < mode)) {
                mode = entry.getKey();
                modeWeight = entry.getValue();
            }
        }
        if (mode < 0) return null;
        int modePeak = Math.max(mode >>> 16 & 255, Math.max(mode >>> 8 & 255, mode & 255));
        if (modePeak > 0) {
            peak = Math.max(peak, modePeak);
            int red = Math.min(255, (mode >>> 16 & 255) * peak / modePeak);
            int green = Math.min(255, (mode >>> 8 & 255) * peak / modePeak);
            int blue = Math.min(255, (mode & 255) * peak / modePeak);
            mode = red << 16 | green << 8 | blue;
        }
        return mode;
    }

    static String stripEquipmentSuffix(String path) {
        for (String suffix : new String[]{"_helmet", "_chestplate", "_leggings", "_boots"}) {
            if (path.endsWith(suffix)) {
                return path.substring(0, path.length() - suffix.length());
            }
        }
        return path;
    }

    public static boolean[] getAlphaMask(String texture) {
        boolean[] cached = ALPHA_MASK_CACHE.get(texture);
        if (cached != null) {
            return cached;
        }

        boolean[] mask = loadAlphaMask(texture, ICON_WIDTH, ICON_HEIGHT, FULL_ALPHA_MASK);
        ALPHA_MASK_CACHE.put(texture, mask);
        return mask;
    }

    public static boolean[] getTrimAlphaMask(String patternId) {
        String patternTexture = ResourceId.parse(patternId).file("textures/armoricon/trims/", ".png");
        boolean[] cached = TRIM_ALPHA_MASK_CACHE.get(patternTexture);
        if (cached != null) {
            return cached;
        }

        var texture = SyrupResources.exists(patternTexture)
                ? patternTexture
                : SyrupResources.exists(CUSTOM_TRIM_TEXTURE)
                        ? CUSTOM_TRIM_TEXTURE
                        : VANILLA_TRIM_TEXTURE;
        // Patterns with the same fallback texture share one mask, so their armor points compare as equal.
        boolean[] mask = TRIM_ALPHA_MASK_CACHE.computeIfAbsent(texture, key -> loadAlphaMask(
                key, TRIM_ICON_SIZE, TRIM_ICON_SIZE, EMPTY_TRIM_ALPHA_MASK));
        TRIM_ALPHA_MASK_CACHE.put(patternTexture, mask);
        return mask;
    }

    private static boolean[] loadAlphaMask(String texture, int targetWidth,
                                           int targetHeight, boolean[] fallback) {
        try {
            var resource = SyrupResources.open(texture);
            if (resource.isEmpty()) {
                return fallback;
            }

            try (InputStream stream = resource.get()) {
                BufferedImage image = ImageIO.read(stream);
                if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0) {
                    return fallback;
                }

                boolean[] mask = new boolean[targetWidth * targetHeight];
                for (int y = 0; y < targetHeight; y++) {
                    int fromY = y * image.getHeight() / targetHeight;
                    int toY = Math.max(fromY + 1, (y + 1) * image.getHeight() / targetHeight);
                    for (int x = 0; x < targetWidth; x++) {
                        int fromX = x * image.getWidth() / targetWidth;
                        int toX = Math.max(fromX + 1, (x + 1) * image.getWidth() / targetWidth);
                        mask[y * targetWidth + x] = hasVisiblePixel(image, fromX, toX, fromY, toY);
                    }
                }
                return mask;
            }
        } catch (IOException exception) {
            ColorfulArmorBar.LOGGER.warn("Could not read armor-bar mask texture {}", texture, exception);
            return fallback;
        }
    }

    private static boolean hasVisiblePixel(BufferedImage image, int fromX, int toX, int fromY, int toY) {
        int maxX = Math.min(toX, image.getWidth());
        int maxY = Math.min(toY, image.getHeight());
        for (int y = fromY; y < maxY; y++) {
            for (int x = fromX; x < maxX; x++) {
                if ((image.getRGB(x, y) >>> 24) != 0) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean[] createFullAlphaMask() {
        boolean[] mask = new boolean[ICON_WIDTH * ICON_HEIGHT];
        Arrays.fill(mask, true);
        return mask;
    }

    public static void clearCache() {
        TEXTURE_CACHE.clear();
        ALPHA_MASK_CACHE.clear();
        TRIM_ALPHA_MASK_CACHE.clear();
        ITEM_COLOR_CACHE.clear();
    }
}
