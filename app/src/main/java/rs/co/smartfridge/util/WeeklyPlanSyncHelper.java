package rs.co.smartfridge.util;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import rs.co.smartfridge.data.dao.FridgeDao;
import rs.co.smartfridge.data.entity.FridgeItem;
import rs.co.smartfridge.data.entity.MealIngredientDisplay;
import rs.co.smartfridge.data.entity.ShoppingListItem;
import rs.co.smartfridge.data.entity.WeeklyPlanDisplay;

public class WeeklyPlanSyncHelper {

    public static class NeededItem {
        public final int productId;
        public final String productName;
        public final String unit;
        public double requiredQty;

        public NeededItem(int productId, String productName, String unit, double requiredQty) {
            this.productId = productId;
            this.productName = productName;
            this.unit = unit;
            this.requiredQty = requiredQty;
        }
    }

    public static class CheckResult {
        public final boolean hasPlans;
        public final List<NeededItem> missingItems;
        public final boolean hasBoughtWaitingForFridge;

        public CheckResult(boolean hasPlans, List<NeededItem> missingItems, boolean hasBoughtWaitingForFridge) {
            this.hasPlans = hasPlans;
            this.missingItems = missingItems;
            this.hasBoughtWaitingForFridge = hasBoughtWaitingForFridge;
        }
    }

    public static long getTodayStartMillis() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    public static void syncWeeklyPlanToShoppingList(FridgeDao dao) {
        long todayStart = getTodayStartMillis();
        long now = System.currentTimeMillis();

        List<WeeklyPlanDisplay> plans = dao.getWeeklyPlansFromDateSync(todayStart);
        List<ShoppingListItem> allShopping = dao.getAllShoppingItemsSync();
        if (allShopping == null) allShopping = new ArrayList<>();

        Map<Integer, NeededItem> totalNeeded = sumIngredientsForPlans(dao, plans);

        List<FridgeItem> validFridgeItems = dao.getValidFridgeItemsSync(todayStart);
        if (validFridgeItems == null) validFridgeItems = new ArrayList<>();

        Map<Integer, List<ShoppingListItem>> autoUnboughtByProduct = new HashMap<>();
        for (ShoppingListItem s : allShopping) {
            if (s.fromWeeklyPlan && !s.isBought) {
                List<ShoppingListItem> list = autoUnboughtByProduct.get(s.productId);
                if (list == null) {
                    list = new ArrayList<>();
                    autoUnboughtByProduct.put(s.productId, list);
                }
                list.add(s);
            }
        }

        for (NeededItem need : totalNeeded.values()) {
            double availableInFridge = getAvailableInFridge(validFridgeItems, need.productId, need.unit);
            double boughtOnToBuy = getBoughtOnShoppingList(allShopping, need.productId, need.unit);

            double deficit = need.requiredQty - availableInFridge - boughtOnToBuy;
            List<ShoppingListItem> existingAuto = autoUnboughtByProduct.remove(need.productId);

            if (deficit > 0.001) {
                if (existingAuto != null && !existingAuto.isEmpty()) {
                    ShoppingListItem primary = existingAuto.get(0);
                    dao.updateShoppingItemQuantityAndUnit(primary.id, deficit, need.unit);
                    for (int i = 1; i < existingAuto.size(); i++) {
                        dao.deleteShoppingItemById(existingAuto.get(i).id);
                    }
                } else {
                    dao.insertShoppingItem(new ShoppingListItem(
                            need.productId, deficit, need.unit, false, now, true
                    ));
                }
            } else {
                if (existingAuto != null) {
                    for (ShoppingListItem item : existingAuto) {
                        dao.deleteShoppingItemById(item.id);
                    }
                }
            }
        }

        for (List<ShoppingListItem> obsoleteList : autoUnboughtByProduct.values()) {
            for (ShoppingListItem obsolete : obsoleteList) {
                dao.deleteShoppingItemById(obsolete.id);
            }
        }
    }


    public static CheckResult checkWeekRange(FridgeDao dao, long weekStartMillis, long weekEndMillis) {
        long todayStart = getTodayStartMillis();
        if (weekEndMillis < todayStart) {
            return new CheckResult(false, new ArrayList<>(), false);
        }

        long effectiveStart = Math.max(weekStartMillis, todayStart);
        List<WeeklyPlanDisplay> weekPlans = dao.getWeeklyPlanBetweenSync(effectiveStart, weekEndMillis);
        if (weekPlans == null || weekPlans.isEmpty()) {
            return new CheckResult(false, new ArrayList<>(), false);
        }

        Map<Integer, NeededItem> totalNeeded = sumIngredientsForPlans(dao, weekPlans);
        List<FridgeItem> validFridgeItems = dao.getValidFridgeItemsSync(todayStart);
        if (validFridgeItems == null) validFridgeItems = new ArrayList<>();

        List<ShoppingListItem> allShopping = dao.getAllShoppingItemsSync();
        if (allShopping == null) allShopping = new ArrayList<>();

        List<NeededItem> missingItems = new ArrayList<>();
        boolean hasBoughtWaiting = false;

        for (NeededItem need : totalNeeded.values()) {
            double availableInFridge = getAvailableInFridge(validFridgeItems, need.productId, need.unit);
            double boughtOnToBuy = getBoughtOnShoppingList(allShopping, need.productId, need.unit);
            if (boughtOnToBuy > 0.001) {
                hasBoughtWaiting = true;
            }
            double deficit = need.requiredQty - availableInFridge - boughtOnToBuy;
            if (deficit > 0.001) {
                missingItems.add(new NeededItem(need.productId, need.productName, need.unit, deficit));
            }
        }

        return new CheckResult(true, missingItems, hasBoughtWaiting);
    }

    private static Map<Integer, NeededItem> sumIngredientsForPlans(FridgeDao dao, List<WeeklyPlanDisplay> plans) {
        Map<Integer, NeededItem> totalNeeded = new HashMap<>();
        if (plans == null) return totalNeeded;

        for (WeeklyPlanDisplay plan : plans) {
            List<MealIngredientDisplay> ings = dao.getIngredientsForMealSync(plan.mealId);
            if (ings == null) continue;
            for (MealIngredientDisplay ing : ings) {
                String targetUnit = ing.defaultUnit != null ? ing.defaultUnit : ing.unit;
                double convertedQty = UnitHelper.convert(ing.requiredQuantity, ing.unit, targetUnit);
                if (convertedQty <= 0) {
                    targetUnit = ing.unit;
                    convertedQty = ing.requiredQuantity;
                }

                NeededItem existing = totalNeeded.get(ing.productId);
                if (existing == null) {
                    totalNeeded.put(ing.productId, new NeededItem(ing.productId, ing.productName, targetUnit, convertedQty));
                } else {
                    double added = UnitHelper.convert(convertedQty, targetUnit, existing.unit);
                    if (added > 0) {
                        existing.requiredQty += added;
                    }
                }
            }
        }
        return totalNeeded;
    }

    private static double getAvailableInFridge(List<FridgeItem> validFridgeItems, int productId, String targetUnit) {
        double available = 0;
        for (FridgeItem f : validFridgeItems) {
            if (f.productId == productId) {
                double conv = UnitHelper.convert(f.quantity, f.unit, targetUnit);
                if (conv > 0) available += conv;
            }
        }
        return available;
    }

    private static double getBoughtOnShoppingList(List<ShoppingListItem> allShopping, int productId, String targetUnit) {
        double bought = 0;
        for (ShoppingListItem s : allShopping) {
            if (s.productId == productId && s.isBought) {
                double conv = UnitHelper.convert(s.quantity, s.unit, targetUnit);
                if (conv > 0) bought += conv;
            }
        }
        return bought;
    }
}