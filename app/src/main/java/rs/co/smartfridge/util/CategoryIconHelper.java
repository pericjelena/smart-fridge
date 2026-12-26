package rs.co.smartfridge.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.widget.ImageView;

import com.google.android.material.chip.Chip;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import rs.co.smartfridge.R;

public class CategoryIconHelper {

    public static class IconOption {
        public final String key;
        public final String label;
        public final int resId;

        public IconOption(String key, String label, int resId) {
            this.key = key;
            this.label = label;
            this.resId = resId;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public static List<IconOption> getAllPresetIcons() {
        List<IconOption> list = new ArrayList<>();
        list.add(new IconOption("ic_cat_other", "Ostalo", R.drawable.ic_cat_other));
        list.add(new IconOption("ic_cat_fruit", "Voće i povrće", R.drawable.ic_cat_fruit));
        list.add(new IconOption("ic_cat_dairy", "Mlečni proizvodi", R.drawable.ic_cat_dairy));
        list.add(new IconOption("ic_cat_meat", "Meso i riba", R.drawable.ic_cat_meat));
        list.add(new IconOption("ic_cat_drink", "Piće", R.drawable.ic_cat_drink));
        list.add(new IconOption("ic_cat_freezer", "Zamrzivač", R.drawable.ic_cat_freezer));
        list.add(new IconOption("ic_cat_bakery", "Pecivo i hleb", R.drawable.ic_cat_bakery));
        list.add(new IconOption("ic_cat_sweets", "Slatkiši", R.drawable.ic_cat_sweets));
        return list;
    }

    public static String normalizeIconKey(String iconName) {
        if (iconName == null || iconName.isEmpty()) return "ic_cat_other";
        switch (iconName) {
            case "ic_fruit":
            case "ic_cat_fruit":
                return "ic_cat_fruit";
            case "ic_dairy":
            case "ic_cat_dairy":
                return "ic_cat_dairy";
            case "ic_meat":
            case "ic_cat_meat":
                return "ic_cat_meat";
            case "ic_drink":
            case "ic_cat_drink":
                return "ic_cat_drink";
            case "ic_freezer":
            case "ic_cat_freezer":
                return "ic_cat_freezer";
            case "ic_cat_bakery":
                return "ic_cat_bakery";
            case "ic_cat_sweets":
                return "ic_cat_sweets";
            default:
                return "ic_cat_other";
        }
    }

    public static int getCategoryIconRes(String iconName) {
        String key = normalizeIconKey(iconName);
        switch (key) {
            case "ic_cat_fruit":
                return R.drawable.ic_cat_fruit;
            case "ic_cat_dairy":
                return R.drawable.ic_cat_dairy;
            case "ic_cat_meat":
                return R.drawable.ic_cat_meat;
            case "ic_cat_drink":
                return R.drawable.ic_cat_drink;
            case "ic_cat_freezer":
                return R.drawable.ic_cat_freezer;
            case "ic_cat_bakery":
                return R.drawable.ic_cat_bakery;
            case "ic_cat_sweets":
                return R.drawable.ic_cat_sweets;
            default:
                return R.drawable.ic_cat_other;
        }
    }

    public static boolean isCustomFilePath(String iconName) {
        if (iconName == null || iconName.isEmpty()) return false;
        return new File(iconName).exists();
    }

    public static void loadCategoryIcon(ImageView imageView, String iconName) {
        if (isCustomFilePath(iconName)) {
            ImageHelper.loadProductImage(imageView, iconName);
        } else {
            imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            imageView.setImageResource(getCategoryIconRes(iconName));
        }
    }

    public static void applyCategoryIconToChip(Context context, Chip chip, String iconName) {
        float density = context.getResources().getDisplayMetrics().density;
        chip.setChipIconSize(22f * density);
        chip.setChipStartPadding(10f * density);
        chip.setIconStartPadding(2f * density);
        chip.setIconEndPadding(4f * density);

        if (isCustomFilePath(iconName)) {
            int targetPx = Math.round(24f * density);
            Bitmap roundBmp = createCircularChipBitmap(iconName, Math.max(48, targetPx));
            if (roundBmp != null) {
                chip.setChipIcon(new BitmapDrawable(context.getResources(), roundBmp));
                chip.setChipIconVisible(true);
                chip.setChipIconTint(null);
                return;
            }
        }
        chip.setChipIconResource(getCategoryIconRes(iconName));
        chip.setChipIconVisible(true);
        chip.setChipIconTint(null);
    }

    private static Bitmap createCircularChipBitmap(String filePath, int sizePx) {
        BitmapFactory.Options boundsOpts = new BitmapFactory.Options();
        boundsOpts.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(filePath, boundsOpts);

        int inSampleSize = 1;
        while ((boundsOpts.outWidth / inSampleSize) > sizePx * 2
                && (boundsOpts.outHeight / inSampleSize) > sizePx * 2) {
            inSampleSize *= 2;
        }

        BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
        decodeOpts.inSampleSize = inSampleSize;
        Bitmap src = BitmapFactory.decodeFile(filePath, decodeOpts);
        if (src == null) return null;

        int side = Math.min(src.getWidth(), src.getHeight());
        int xOffset = (src.getWidth() - side) / 2;
        int yOffset = (src.getHeight() - side) / 2;

        Bitmap square = Bitmap.createBitmap(src, xOffset, yOffset, side, side);
        Bitmap scaled = Bitmap.createScaledBitmap(square, sizePx, sizePx, true);

        Bitmap output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Rect rect = new Rect(0, 0, sizePx, sizePx);

        canvas.drawARGB(0, 0, 0, 0);
        float radius = sizePx / 2f;
        canvas.drawCircle(radius, radius, radius, paint);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        canvas.drawBitmap(scaled, rect, rect, paint);

        if (square != src) square.recycle();
        if (scaled != square) scaled.recycle();
        src.recycle();

        return output;
    }
}