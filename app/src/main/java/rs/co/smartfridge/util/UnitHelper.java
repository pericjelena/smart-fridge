package rs.co.smartfridge.util;

import java.util.Locale;

public class UnitHelper {

    public static double convert(double qty, String fromUnit, String toUnit) {
        if (fromUnit == null || toUnit == null) return 0;
        if (fromUnit.equalsIgnoreCase(toUnit)) return qty;

        String from = fromUnit.toLowerCase(Locale.ROOT);
        String to = toUnit.toLowerCase(Locale.ROOT);

        if (from.equals("kg") && to.equals("g")) return qty * 1000.0;
        if (from.equals("g") && to.equals("kg")) return qty / 1000.0;
        if (from.equals("l") && to.equals("ml")) return qty * 1000.0;
        if (from.equals("ml") && to.equals("l")) return qty / 1000.0;

        return 0;
    }

    public static String formatQuantity(double qty) {
        if (Math.abs(qty - Math.round(qty)) < 0.001) {
            return String.valueOf(Math.round(qty));
        }
        return String.format(Locale.US, "%.2f", qty)
                .replaceAll("0+$", "")
                .replaceAll("\\.$", "");
    }
}