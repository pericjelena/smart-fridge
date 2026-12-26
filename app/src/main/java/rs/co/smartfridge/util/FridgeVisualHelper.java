package rs.co.smartfridge.util;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;

import java.util.ArrayList;
import java.util.List;

import rs.co.smartfridge.R;
import rs.co.smartfridge.data.entity.Fridge;

public class FridgeVisualHelper {

    public static class SlotInfo {
        public final String key;
        public final String label;
        public final boolean isFreezerZone;

        public SlotInfo(String key, String label, boolean isFreezerZone) {
            this.key = key;
            this.label = label;
            this.isFreezerZone = isFreezerZone;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final int[] PALETTE = {
            Color.parseColor("#D32F2F"), // 1 - red
            Color.parseColor("#1976D2"), // 2 - blue
            Color.parseColor("#388E3C"), // 3 - green
            Color.parseColor("#7B1FA2"), // 4 - purple
            Color.parseColor("#E65100"), // 5 - orange
            Color.parseColor("#00838F"), // 6 - turqoice
            Color.parseColor("#C2185B"), // 7 - pink
            Color.parseColor("#5D4037"), // 8 - brown
            Color.parseColor("#303F9F"), // 9 - indigo
            Color.parseColor("#689F38"), // 10 - olive green
            Color.parseColor("#00695C"), // 11 - dark teal
            Color.parseColor("#AD1457"), // 12 - burgundy
            Color.parseColor("#455A64"), // 13 - blue gray
            Color.parseColor("#BF360C"), // 14 - brick red
            Color.parseColor("#283593"), // 15 - royal blue
            Color.parseColor("#558B2F")  // 16 - forest green
    };

    public static int getColorForItemNumber(int itemNumber) {
        if (itemNumber >= 1 && itemNumber <= PALETTE.length) {
            return PALETTE[itemNumber - 1];
        }
        float hue = (Math.abs(itemNumber) * 137.508f) % 360f;
        return Color.HSVToColor(new float[]{hue, 0.78f, 0.68f});
    }

    public static GradientDrawable createNumberCircleDrawable(int itemNumber) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(getColorForItemNumber(itemNumber));
        drawable.setStroke(3, Color.WHITE);
        return drawable;
    }

    public static int getTypeIconRes(String type) {
        if (Fridge.TYPE_FRIDGE_ONLY.equals(type)) {
            return R.drawable.ic_type_fridge;
        }
        if (Fridge.TYPE_CHEST_FREEZER.equals(type)) return R.drawable.ic_type_chest;
        if (Fridge.TYPE_UPRIGHT_FREEZER.equals(type)) return R.drawable.ic_type_upright;
        if (Fridge.TYPE_SIDE_BY_SIDE_FREEZER_LEFT.equals(type) || Fridge.TYPE_SIDE_BY_SIDE_FRIDGE_LEFT.equals(type)) {
            return R.drawable.ic_type_double;
        }
        return R.drawable.ic_type_combo;
    }

    public static String getTypeDisplayName(String type) {
        if (Fridge.TYPE_FRIDGE_ONLY.equals(type)) return "Frižider (jednodelni)";
        if (Fridge.TYPE_CHEST_FREEZER.equals(type)) return "Sandučar";
        if (Fridge.TYPE_UPRIGHT_FREEZER.equals(type)) return "Uspravni zamrzivač";
        if (Fridge.TYPE_SIDE_BY_SIDE_FREEZER_LEFT.equals(type) || Fridge.TYPE_SIDE_BY_SIDE_FRIDGE_LEFT.equals(type)) return "Dupli";
        return "Kombinovani";
    }

    public static String getStructureSummary(Fridge fridge) {
        if (fridge == null) return "";
        switch (fridge.type) {
            case Fridge.TYPE_FRIDGE_ONLY:
                return "Frižider • " + fridge.primaryCount + " polica";
            case Fridge.TYPE_CHEST_FREEZER:
                return "Sandučar • " + fridge.primaryCount + " pregrade";
            case Fridge.TYPE_UPRIGHT_FREEZER:
                return "Uspravni zamrzivač • " + fridge.primaryCount + " fioka";
            case Fridge.TYPE_SIDE_BY_SIDE_FREEZER_LEFT:
                return "Dupli • Levo zamrzivač (" + fridge.primaryCount + ") | Desno frižider (" + fridge.secondaryCount + ")";
            case Fridge.TYPE_SIDE_BY_SIDE_FRIDGE_LEFT:
                return "Dupli • Levo frižider (" + fridge.primaryCount + ") | Desno zamrzivač (" + fridge.secondaryCount + ")";
            case Fridge.TYPE_COMBO_TOP_FREEZER:
                return "Kombinovani • Gore zamrzivač (" + fridge.primaryCount + ") | Dole frižider (" + fridge.secondaryCount + ")";
            case Fridge.TYPE_COMBO_BOTTOM_FREEZER:
            default:
                return "Kombinovani • Gore frižider (" + fridge.primaryCount + ") | Dole zamrzivač (" + fridge.secondaryCount + ")";
        }
    }

    public static List<SlotInfo> getSlotsForFridge(Fridge fridge) {
        List<SlotInfo> slots = new ArrayList<>();
        if (fridge == null) return slots;

        int pCount = Math.max(1, fridge.primaryCount);
        int sCount = Math.max(0, fridge.secondaryCount);

        switch (fridge.type) {
            case Fridge.TYPE_FRIDGE_ONLY:
                for (int i = 1; i <= pCount; i++) {
                    slots.add(new SlotInfo("F" + i, "Polica " + i, false));
                }
                break;

            case Fridge.TYPE_CHEST_FREEZER:
                for (int i = 1; i <= pCount; i++) {
                    slots.add(new SlotInfo("P" + i, "Pregrada " + i, true));
                }
                break;

            case Fridge.TYPE_UPRIGHT_FREEZER:
                for (int i = 1; i <= pCount; i++) {
                    slots.add(new SlotInfo("Z" + i, "Fioka " + i, true));
                }
                break;

            case Fridge.TYPE_SIDE_BY_SIDE_FREEZER_LEFT:
                for (int i = 1; i <= pCount; i++) {
                    slots.add(new SlotInfo("L" + i, "Levo (Zamrzivač) – Polica " + i, true));
                }
                for (int i = 1; i <= Math.max(1, sCount); i++) {
                    slots.add(new SlotInfo("R" + i, "Desno (Frižider) – Polica " + i, false));
                }
                break;

            case Fridge.TYPE_SIDE_BY_SIDE_FRIDGE_LEFT:
                for (int i = 1; i <= pCount; i++) {
                    slots.add(new SlotInfo("L" + i, "Levo (Frižider) – Polica " + i, false));
                }
                for (int i = 1; i <= Math.max(1, sCount); i++) {
                    slots.add(new SlotInfo("R" + i, "Desno (Zamrzivač) – Polica " + i, true));
                }
                break;

            case Fridge.TYPE_COMBO_TOP_FREEZER:
                for (int i = 1; i <= pCount; i++) {
                    slots.add(new SlotInfo("G" + i, "Gore (Zamrzivač) – Fioka " + i, true));
                }
                for (int i = 1; i <= Math.max(1, sCount); i++) {
                    slots.add(new SlotInfo("D" + i, "Dole (Frižider) – Polica " + i, false));
                }
                break;

            case Fridge.TYPE_COMBO_BOTTOM_FREEZER:
            default:
                for (int i = 1; i <= pCount; i++) {
                    slots.add(new SlotInfo("G" + i, "Gore (Frižider) – Polica " + i, false));
                }
                for (int i = 1; i <= Math.max(1, sCount); i++) {
                    slots.add(new SlotInfo("D" + i, "Dole (Zamrzivač) – Fioka " + i, true));
                }
                break;
        }
        return slots;
    }
}