package net.syrupstudios.colorfularmorbar;

import net.syrupstudios.syruplibrary.api.client.SyrupArmorPiece;
import net.syrupstudios.syruplibrary.api.client.SyrupArmorSlot;
import net.syrupstudios.syruplibrary.api.client.SyrupClientPlayer;
import net.syrupstudios.syruplibrary.api.client.SyrupGui;

import java.util.List;

public final class ArmorBarFeedback {
    private static final long PULSE_DURATION_NANOS = 350_000_000L;
    private static final SyrupArmorSlot[] ARMOR_SLOTS = {
            SyrupArmorSlot.FEET, SyrupArmorSlot.LEGS, SyrupArmorSlot.CHEST, SyrupArmorSlot.HEAD
    };
    private static final String[] LAST_ITEMS = new String[ARMOR_SLOTS.length];
    private static final int[] LAST_DAMAGE = new int[ARMOR_SLOTS.length];
    private static final long[] PULSE_STARTS = new long[ARMOR_SLOTS.length];
    private static final int[] PULSE_COLORS = new int[ARMOR_SLOTS.length];

    private static SyrupClientPlayer lastPlayer;

    private ArmorBarFeedback() {
    }

    public static void update(SyrupClientPlayer player, List<SyrupArmorPiece> armor) {
        if (player != lastPlayer) {
            lastPlayer = player;
            for (int i = 0; i < ARMOR_SLOTS.length; i++) {
                LAST_ITEMS[i] = null;
                PULSE_STARTS[i] = 0L;
            }
        }
        if (player == null) {
            return;
        }

        long now = System.nanoTime();
        int pieceIndex = 0;
        for (int i = 0; i < ARMOR_SLOTS.length; i++) {
            if (pieceIndex == armor.size() || armor.get(pieceIndex).slot() != ARMOR_SLOTS[i]) {
                LAST_ITEMS[i] = null;
                PULSE_STARTS[i] = 0L;
                continue;
            }

            SyrupArmorPiece piece = armor.get(pieceIndex++);
            String item = piece.itemId();
            int damage = piece.damage();
            if (item.equals(LAST_ITEMS[i])) {
                if (damage > LAST_DAMAGE[i] && ColorfulArmorBarConfig.DAMAGE_PULSE.get()) {
                    PULSE_COLORS[i] = 0xFFFF4A4A;
                    PULSE_STARTS[i] = now;
                } else if (damage < LAST_DAMAGE[i] && ColorfulArmorBarConfig.REPAIR_PULSE.get()) {
                    PULSE_COLORS[i] = 0xFF48E8FF;
                    PULSE_STARTS[i] = now;
                } else if (damage != LAST_DAMAGE[i]) {
                    PULSE_STARTS[i] = 0L;
                }
            }
            LAST_ITEMS[i] = item;
            LAST_DAMAGE[i] = damage;
        }
    }

    public static void render(SyrupGui gui, SyrupArmorSlot slot, boolean[] alphaMask, int x, int y, int u, int width) {
        long now = System.nanoTime();
        int index = -1;
        for (int i = 0; i < ARMOR_SLOTS.length; i++) {
            if (ARMOR_SLOTS[i] == slot) {
                index = i;
            }
        }
        if (index < 0) {
            return;
        }
        if ((PULSE_COLORS[index] == 0xFFFF4A4A && !ColorfulArmorBarConfig.DAMAGE_PULSE.get())
                || (PULSE_COLORS[index] == 0xFF48E8FF && !ColorfulArmorBarConfig.REPAIR_PULSE.get())) {
            PULSE_STARTS[index] = 0L;
            return;
        }
        long elapsed = now - PULSE_STARTS[index];
        if (PULSE_STARTS[index] == 0L || elapsed < 0L || elapsed >= PULSE_DURATION_NANOS) {
            return;
        }
        float strength = 1.0F - (float) elapsed / PULSE_DURATION_NANOS;
        int color = PULSE_COLORS[index];
        if (strength > 0.0F) {
            int alpha = Math.round(144.0F * strength);
            int argb = (alpha << 24) | (color & 0x00FFFFFF);
            for (int row = 0; row < 9; row++) {
                for (int column = 0; column < width; column++) {
                    if (alphaMask[row * 18 + u + column]) {
                        gui.fill(x + column, y + row, x + column + 1, y + row + 1, argb);
                    }
                }
            }
        }
    }
}
