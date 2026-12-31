package net.syrupstudios.colorfularmorbar;

import net.syrupstudios.syruplibrary.api.client.SyrupArmorPiece;
import net.syrupstudios.syruplibrary.api.client.SyrupArmorSlot;
import net.syrupstudios.syruplibrary.api.client.SyrupClient;
import net.syrupstudios.syruplibrary.api.client.SyrupClientPlayer;
import net.syrupstudios.syruplibrary.api.client.SyrupGui;
import net.syrupstudios.syruplibrary.api.client.SyrupHudSprite;

import java.util.ArrayList;
import java.util.List;

public final class ArmorBarRenderer {
    private static final int GLINT_TEXTURE_SIZE = 128;
    private static final int GLINT_TEXTURE_SCALE = 4;
    private static final int GLINT_SCROLL_PERIOD = 64;
    private static final long TRANSITION_DURATION_NANOS = 220_000_000L;
    private static final long STALE_ARMOR_VALUE_TIMEOUT_NANOS = 1_000_000_000L;

    private ArmorBarRenderer() {
    }

    private record ArmorPoint(String texture, boolean enchanted, boolean[] alphaMask, Integer leatherColor, Integer trimColor,
                              boolean[] trimMask, boolean glowingTrim, SyrupArmorSlot slot) {
        private ArmorPoint visualKey() {
            return new ArmorPoint(texture, enchanted, alphaMask, leatherColor, trimColor, trimMask, glowingTrim, null);
        }
    }

    private record GlintSegment(boolean[] alphaMask, int x, int u, int width, int clipStart, int clipEnd) {
    }
    private static SyrupClientPlayer lastPlayer;
    private static List<ArmorPoint> previousPoints;
    private static List<ArmorPoint> currentPoints;
    private static int effectiveArmorTotal;
    private static int lastContributionTotal;
    private static long staleArmorValueStart;
    private static long transitionStart;

    public static boolean render(SyrupGui gui, int armorTop) {
        SyrupClientPlayer player = SyrupClient.player().orElse(null);
        List<SyrupArmorPiece> armor = player == null ? List.of() : player.armor();
        ArmorBarFeedback.update(player, armor);
        if (player == null) {
            lastPlayer = null;
            previousPoints = currentPoints = null;
            effectiveArmorTotal = lastContributionTotal = 0;
            staleArmorValueStart = 0L;
            return false;
        }

        List<ArmorBarLayout.Contribution<ArmorPoint>> contributions = new ArrayList<>();

        for (SyrupArmorPiece piece : armor) {
            if (piece.armorPoints() > 0) {
                ArmorPoint point = createArmorPoint(piece);
                contributions.add(new ArmorBarLayout.Contribution<>(point, piece.armorPoints(), point.visualKey()));
            }
        }

        int rawArmorTotal = Math.max(0, player.armorValue());
        int contributedPoints = contributions.stream().mapToInt(contribution -> contribution.points()).sum();
        long now = System.nanoTime();
        boolean playerChanged = player != lastPlayer || currentPoints == null;
        if (playerChanged) {
            effectiveArmorTotal = rawArmorTotal;
            lastContributionTotal = contributedPoints;
            staleArmorValueStart = 0L;
        } else {
            int contributionDelta = contributedPoints - lastContributionTotal;
            if (staleArmorValueStart != 0L) {
                effectiveArmorTotal = Math.max(0, effectiveArmorTotal + contributionDelta);
                if (rawArmorTotal <= effectiveArmorTotal
                        || now - staleArmorValueStart >= STALE_ARMOR_VALUE_TIMEOUT_NANOS) {
                    effectiveArmorTotal = rawArmorTotal;
                    staleArmorValueStart = 0L;
                }
            } else if (contributionDelta < 0) {
                int expectedArmorTotal = Math.max(0, effectiveArmorTotal + contributionDelta);
                if (rawArmorTotal > expectedArmorTotal) {
                    // Equipment updates can arrive before the armor attribute total.
                    effectiveArmorTotal = expectedArmorTotal;
                    staleArmorValueStart = now;
                } else {
                    effectiveArmorTotal = rawArmorTotal;
                }
            } else {
                effectiveArmorTotal = rawArmorTotal;
            }
            lastContributionTotal = contributedPoints;
        }
        List<ArmorPoint> points = ArmorBarLayout.build(
                effectiveArmorTotal, contributions,
                new ArmorPoint(ArmorBarRegistry.FALLBACK_TEXTURE, false,
                        ArmorBarRegistry.getAlphaMask(ArmorBarRegistry.FALLBACK_TEXTURE),
                        null, null, null, false, null),
                ColorfulArmorBarConfig.GROUP_MATCHING_ARMOR.get());
        List<ArmorPoint> renderPoints;
        if (playerChanged || !ColorfulArmorBarConfig.ARMOR_ICON_ANIMATION.get()) {
            lastPlayer = player;
            previousPoints = currentPoints = points;
            transitionStart = 0L;
            renderPoints = points;
        } else if (points.equals(currentPoints)) {
            renderPoints = currentPoints;
        } else {
            previousPoints = currentPoints;
            currentPoints = points;
            transitionStart = now;
            renderPoints = currentPoints;
        }
        float transition = transitionStart == 0L ? 1.0F
                : Math.min(1.0F, (float) (now - transitionStart) / TRANSITION_DURATION_NANOS);
        boolean animating = transition < 1.0F && previousPoints != currentPoints;
        if (!animating && player.armorValue() <= 0) {
            return false;
        }
        List<GlintSegment> glintSegments = new ArrayList<>();

        int left = gui.guiWidth() / 2 - 91;
        int[] movingFrom = new int[10];
        java.util.Arrays.fill(movingFrom, -1);
        boolean[] movingSources = new boolean[10];
        boolean[] movingDestinations = new boolean[10];
        if (animating) {
            boolean[] matchedOldCells = new boolean[10];
            for (int cell = 0; cell < 10; cell++) {
                if (sameCell(previousPoints, cell, renderPoints, cell)) {
                    matchedOldCells[cell] = true;
                }
            }
            for (int cell = 0; cell < 10; cell++) {
                if (sameCell(previousPoints, cell, renderPoints, cell)) continue;
                for (int oldCell = 0; oldCell < 10; oldCell++) {
                    if (!matchedOldCells[oldCell] && oldCell != cell
                            && sameCell(previousPoints, oldCell, renderPoints, cell)) {
                        movingFrom[cell] = oldCell;
                        movingDestinations[cell] = true;
                        movingSources[oldCell] = true;
                        matchedOldCells[oldCell] = true;
                        break;
                    }
                }
            }
        }

        for (int j = 0; j < 10; j++) {
            gui.blitSprite(SyrupHudSprite.ARMOR_EMPTY, left + j * 8, armorTop);
        }
        for (int j = 0; j < 10; j++) {
            int x = left + j * 8;

            ArmorPoint oldLeft = previousPoints.get(j * 2);
            ArmorPoint oldRight = previousPoints.get(j * 2 + 1);
            ArmorPoint newLeft = renderPoints.get(j * 2);
            ArmorPoint newRight = renderPoints.get(j * 2 + 1);
            if (movingSources[j]) oldLeft = oldRight = null;
            if (movingDestinations[j]) newLeft = newRight = null;
            if (!animating || (oldLeft == null ? newLeft == null : oldLeft.equals(newLeft))
                    && (oldRight == null ? newRight == null : oldRight.equals(newRight))) {
                drawIconContents(gui, x, armorTop, newLeft, newRight, glintSegments, -1, -1);
                continue;
            }

            int reveal = Math.round(9.0F * transition);
            if (reveal < 9) {
                gui.enableScissor(x + reveal, armorTop, x + 9, armorTop + 9);
                try {
                    drawIconContents(gui, x, armorTop, oldLeft, oldRight, glintSegments, x + reveal, x + 9);
                } finally {
                    gui.disableScissor();
                }
            }
            if (reveal > 0) {
                gui.enableScissor(x, armorTop, x + reveal, armorTop + 9);
                try {
                    drawIconContents(gui, x, armorTop, newLeft, newRight, glintSegments, x, x + reveal);
                } finally {
                    gui.disableScissor();
                }
            }
        }
        for (int j = 0; j < 10; j++) {
            if (movingFrom[j] >= 0) {
                int x = left + j * 8;
                int sourceX = left + movingFrom[j] * 8;
                int movingX = Math.round(sourceX + (x - sourceX) * transition);
                drawIconContents(gui, movingX, armorTop,
                        renderPoints.get(j * 2), renderPoints.get(j * 2 + 1), glintSegments, -1, -1);
            }
        }

        renderGlint(gui, glintSegments, armorTop);
        return true;
    }

    private static void drawIconContents(SyrupGui gui, int x, int y, ArmorPoint leftPoint, ArmorPoint rightPoint,
                                         List<GlintSegment> glintSegments, int clipStart, int clipEnd) {
        if (leftPoint != null && leftPoint.equals(rightPoint)) {
            blitPoint(gui, leftPoint, x, y, 0, 9, glintSegments, clipStart, clipEnd);
        } else if (leftPoint != null && rightPoint == null) {
            blitPoint(gui, leftPoint, x, y, 9, 9, glintSegments, clipStart, clipEnd);
        } else {
            boolean split = leftPoint != null && rightPoint != null
                    && (ColorfulArmorBarConfig.SPLIT_MATCHING_ARMOR.get()
                    || !leftPoint.visualKey().equals(rightPoint.visualKey()));
            if (leftPoint != null) {
                // Without the line, the left half also covers the middle column.
                blitPoint(gui, leftPoint, x, y, 0, split ? 4 : 5, glintSegments, clipStart, clipEnd);
            }
            if (split) {
                for (int row = 0; row < 9; row++) {
                    if (leftPoint.alphaMask()[row * 18 + 4] || rightPoint.alphaMask()[row * 18 + 4]) {
                        gui.fill(x + 4, y + row, x + 5, y + row + 1, 0xFF000000);
                    }
                }
            }
            if (rightPoint != null) {
                blitPoint(gui, rightPoint, x + 5, y, 5, 4, glintSegments, clipStart, clipEnd);
            }
        }
    }

    private static boolean sameCell(List<ArmorPoint> first, int firstCell, List<ArmorPoint> second, int secondCell) {
        ArmorPoint firstLeft = first.get(firstCell * 2);
        ArmorPoint secondLeft = second.get(secondCell * 2);
        ArmorPoint firstRight = first.get(firstCell * 2 + 1);
        ArmorPoint secondRight = second.get(secondCell * 2 + 1);
        return (firstLeft != null || firstRight != null)
                && java.util.Objects.equals(firstLeft, secondLeft)
                && java.util.Objects.equals(firstRight, secondRight);
    }

    private static ArmorPoint createArmorPoint(SyrupArmorPiece piece) {
        var textureResult = ArmorBarRegistry.getTexture(piece);
        String texture = textureResult.texture();
        boolean[] alphaMask = ArmorBarRegistry.getAlphaMask(texture);
        Integer leatherColor = piece.dyeColor();
        if (textureResult.fallback() && leatherColor == null) {
            leatherColor = ArmorBarRegistry.getItemColor(piece.itemId());
        }
        var trim = piece.trim();
        Integer trimColor = trim == null ? null : trim.color();
        boolean[] trimMask = trim == null ? null : ArmorBarRegistry.getTrimAlphaMask(trim.patternAssetId());
        String trimMaterial = trim == null ? "" : ArmorBarRegistry.ResourceId.parse(trim.materialId()).path();
        boolean glowingTrim = trimMaterial.equals("amethyst") || trimMaterial.equals("diamond") || trimMaterial.equals("emerald");
        return new ArmorPoint(texture, piece.glint(), alphaMask, leatherColor, trimColor, trimMask, glowingTrim, piece.slot());
    }

    private static void blitPoint(SyrupGui gui, ArmorPoint point, int x, int y, int u, int width,
                                  List<GlintSegment> glintSegments, int clipStart, int clipEnd) {
        int tint = point.leatherColor() == null ? 0xFFFFFFFF : 0xFF000000 | point.leatherColor();
        gui.blit(point.texture(), x, y, u, 0, width, 9, 18, 9, tint);
        if (point.trimColor() != null) {
            renderTrimIcon(gui, x, y, u, width, point.trimColor(), point.trimMask(), point.alphaMask(),
                    point.glowingTrim() && ColorfulArmorBarConfig.TRIM_GLOW.get());
        }
        ArmorBarFeedback.render(gui, point.slot(), point.alphaMask(), x, y, u, width);
        if (point.enchanted()) {
            int start = clipStart < 0 ? 0 : Math.max(0, clipStart - x);
            int end = clipEnd < 0 ? width : Math.min(width, clipEnd - x);
            if (start < end) {
                glintSegments.add(new GlintSegment(point.alphaMask(), x, u, width, start, end));
            }
        }
    }

    private static void renderTrimIcon(SyrupGui gui, int x, int y, int u, int width, int trimColor,
                                       boolean[] trimMask, boolean[] alphaMask, boolean glowing) {
        int sourceX = u >= 9 ? 0 : u;
        int argb = 0xFF000000 | trimColor;
        int glowAlpha = 0x20 + Math.round((float) (Math.sin(System.currentTimeMillis() / 500.0) + 1.0) * 16.0F);
        for (int row = 0; row < 9; row++) {
            for (int column = 0; column < width; column++) {
                int iconX = sourceX + column;
                if (trimMask[row * 9 + iconX] && alphaMask[row * 18 + u + column]) {
                    gui.fill(x + column, y + row, x + column + 1, y + row + 1, argb);
                    if (glowing) {
                        gui.fill(x + column, y + row, x + column + 1, y + row + 1, glowAlpha << 24 | 0xFFFFFF);
                    }
                }
            }
        }
    }

    private static void renderGlint(SyrupGui gui, List<GlintSegment> segments, int y) {
        if (segments.isEmpty()) {
            return;
        }

        float opacity = (float) SyrupClient.glintStrength();
        if (opacity <= 0.0F) {
            return;
        }
        int glintTint = Math.round((float) Math.sqrt(opacity) * 255.0F);
        int glintColor = 0xFF000000 | glintTint << 16 | glintTint << 8 | glintTint;

        double glintSpeed = SyrupClient.glintSpeed();
        int phase = (int) ((System.currentTimeMillis() / 40.0 * glintSpeed) % GLINT_SCROLL_PERIOD);
        for (GlintSegment segment : segments) {
            for (int row = 0; row < 9; row++) {
                int column = 0;
                while (column < segment.width()) {
                    while (column < segment.width() && !isOpaque(segment, column, row)) {
                        column++;
                    }
                    int start = column;
                    while (column < segment.width() && isOpaque(segment, column, row)) {
                        column++;
                    }
                    if (start < column) {
                        int glintU = Math.floorMod(
                                (segment.x() + start) * GLINT_TEXTURE_SCALE + phase,
                                GLINT_SCROLL_PERIOD);
                        int glintV = Math.floorMod(
                                (y + row) * GLINT_TEXTURE_SCALE + phase / 2,
                                GLINT_SCROLL_PERIOD);
                        int width = column - start;
                        gui.blitGlint(segment.x() + start, y + row, glintU, glintV, width, 1,
                                width * GLINT_TEXTURE_SCALE, GLINT_TEXTURE_SCALE,
                                GLINT_TEXTURE_SIZE, GLINT_TEXTURE_SIZE, glintColor);
                    }
                }
            }
        }
    }

    private static boolean isOpaque(GlintSegment segment, int column, int row) {
        return column >= segment.clipStart() && column < segment.clipEnd()
                && segment.alphaMask()[row * 18 + segment.u() + column];
    }
}
