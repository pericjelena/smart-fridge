package rs.co.smartfridge.service;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import java.util.List;

import rs.co.smartfridge.data.dao.FridgeDao;
import rs.co.smartfridge.data.database.AppDatabase;
import rs.co.smartfridge.data.entity.Category;
import rs.co.smartfridge.data.entity.ConsumptionHistory;
import rs.co.smartfridge.data.entity.Fridge;
import rs.co.smartfridge.data.entity.FridgeItem;
import rs.co.smartfridge.data.entity.FridgeItemDisplay;
import rs.co.smartfridge.data.entity.Product;
import rs.co.smartfridge.data.entity.ShoppingListItem;
import rs.co.smartfridge.data.entity.WastedProductStat;
import rs.co.smartfridge.util.UnitHelper;
import rs.co.smartfridge.util.WeeklyPlanSyncHelper;
import java.util.Objects;
import rs.co.smartfridge.util.FridgeVisualHelper;


public class FridgeService {

    public interface OnIdResultListener {
        void onResult(long id);
    }
    public interface OnShoppingAddResultListener {
        void onResult(boolean merged, double totalQuantity, String unit);
    }
    public static class FridgeSummary {
        public final int total;
        public final int expiredCount;
        public final int soonCount;

        public FridgeSummary(int total, int expiredCount, int soonCount) {
            this.total = total;
            this.expiredCount = expiredCount;
            this.soonCount = soonCount;
        }
    }

    private final FridgeDao dao;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public FridgeService(Context context) {
        this.dao = AppDatabase.getDatabase(context.getApplicationContext()).fridgeDao();
    }


    public LiveData<List<FridgeItemDisplay>> getAllFridgeItemsDisplay() {
        return dao.getAllFridgeItemsDisplay();
    }

    public LiveData<List<FridgeItemDisplay>> getFridgeItemsByCategory(int categoryId) {
        return dao.getFridgeItemsByCategory(categoryId);
    }

    public LiveData<List<FridgeItemDisplay>> getFridgeItemsDisplayByFridge(int fridgeId) {
        return dao.getFridgeItemsDisplayByFridge(fridgeId);
    }

    public LiveData<FridgeItem> getFridgeItemById(int id) {
        return dao.getFridgeItemById(id);
    }

    public LiveData<FridgeItemDisplay> getFridgeItemDisplayById(int fridgeItemId) {
        return dao.getFridgeItemDisplayById(fridgeItemId);
    }

    public LiveData<List<Fridge>> getAllFridges() {
        return dao.getAllFridges();
    }

    public LiveData<Fridge> getFridgeById(int fridgeId) {
        return dao.getFridgeById(fridgeId);
    }

    public LiveData<List<Category>> getAllCategories() {
        return dao.getAllCategories();
    }

    public LiveData<List<Product>> getAllProducts() {
        return dao.getAllProducts();
    }


    public LiveData<Integer> getConsumedCount() {
        return dao.getConsumedCount();
    }

    public LiveData<Integer> getWastedCount() {
        return dao.getWastedCount();
    }

    public LiveData<List<WastedProductStat>> getTopWastedProducts() {
        return dao.getTopWastedProducts();
    }


    public FridgeSummary calculateFridgeSummary(@Nullable List<FridgeItemDisplay> items, int warningDays) {
        if (items == null || items.isEmpty()) {
            return new FridgeSummary(0, 0, 0);
        }
        int total = items.size();
        int expired = 0;
        int soon = 0;

        long now = System.currentTimeMillis();
        long warningThreshold = now + (warningDays * 24L * 60 * 60 * 1000);

        for (FridgeItemDisplay item : items) {
            if (item.expiryDate < now) {
                expired++;
            } else if (item.expiryDate <= warningThreshold) {
                soon++;
            }
        }
        return new FridgeSummary(total, expired, soon);
    }

    public List<FridgeItemDisplay> getItemsExpiringBeforeSync(long thresholdTimestamp) {
        return dao.getItemsExpiringBeforeSync(thresholdTimestamp);
    }


    public void addFridge(Fridge fridge, @Nullable OnIdResultListener listener) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            long newId = dao.insertFridge(fridge);
            if (listener != null) {
                mainHandler.post(() -> listener.onResult(newId));
            }
        });
    }

    public void updateFridge(Fridge fridge, @Nullable Runnable onComplete) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            dao.updateFridge(fridge);
            remapItemsAfterFridgeEditSync(fridge);
            postOnMain(onComplete);
        });
    }

    private void remapItemsAfterFridgeEditSync(Fridge fridge) {
        List<FridgeVisualHelper.SlotInfo> validSlots = FridgeVisualHelper.getSlotsForFridge(fridge);
        if (validSlots == null || validSlots.isEmpty()) return;

        List<FridgeItem> allItems = dao.getAllFridgeItemsSync();
        if (allItems == null) return;

        FridgeVisualHelper.SlotInfo fallbackSlot = validSlots.get(0);
        for (FridgeItem item : allItems) {
            if (!Objects.equals(item.fridgeId, fridge.id)) continue;

            FridgeVisualHelper.SlotInfo matched = null;
            for (FridgeVisualHelper.SlotInfo slot : validSlots) {
                if (slot.key.equals(item.compartmentKey)) {
                    matched = slot;
                    break;
                }
            }

            if (matched == null) {
                dao.updateFridgeItemLocation(item.id, fridge.id, fallbackSlot.key, fallbackSlot.label);
            } else if (!Objects.equals(item.compartmentLabel, matched.label)) {
                dao.updateFridgeItemLocation(item.id, fridge.id, matched.key, matched.label);
            }
        }
    }

    public void deleteFridge(int fridgeId, @Nullable Runnable onComplete) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            dao.deleteFridgeById(fridgeId);
            WeeklyPlanSyncHelper.syncWeeklyPlanToShoppingList(dao);
            postOnMain(onComplete);
        });
    }


    public void addFridgeItem(String productName,
                              int categoryId,
                              String unit,
                              @Nullable String imagePath,
                              boolean clearImage,
                              int fridgeId,
                              String compartmentKey,
                              String compartmentLabel,
                              double quantity,
                              long expiryDate,
                              String notes,
                              @Nullable List<Product> productsSnapshot,
                              @Nullable Runnable onComplete) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            int productId = resolveOrCreateProductSync(
                    productName, categoryId, unit, imagePath, clearImage, productsSnapshot);
            addOrMergeItemInSlotSync(
                    productId, fridgeId, compartmentKey, compartmentLabel,
                    quantity, unit, expiryDate, notes, false
            );
            WeeklyPlanSyncHelper.syncWeeklyPlanToShoppingList(dao);
            postOnMain(onComplete);
        });
    }

    public void updateItemQuantity(int itemId, double newQuantity) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            dao.updateFridgeItemQuantity(itemId, newQuantity);
            WeeklyPlanSyncHelper.syncWeeklyPlanToShoppingList(dao);
        });
    }

    public void updateItemLocation(int itemId,
                                   int fridgeId,
                                   String compartmentKey,
                                   String compartmentLabel,
                                   @Nullable Runnable onComplete) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            dao.updateFridgeItemLocation(itemId, fridgeId, compartmentKey, compartmentLabel);
            postOnMain(onComplete);
        });
    }

    public void updateFridgeItem(FridgeItem item, @Nullable Runnable onComplete) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            dao.updateFridgeItem(item);
            WeeklyPlanSyncHelper.syncWeeklyPlanToShoppingList(dao);
            postOnMain(onComplete);
        });
    }


    public void removeFridgeItem(int itemId,
                                 int productId,
                                 double quantity,
                                 String unit,
                                 @Nullable String historyStatus,
                                 boolean addToShoppingList,
                                 @Nullable Runnable onComplete) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            long now = System.currentTimeMillis();

            if (historyStatus != null && !historyStatus.isEmpty()) {
                dao.insertHistory(new ConsumptionHistory(productId, quantity, unit, historyStatus, now));
            }

            if (addToShoppingList && quantity > 0) {
                addOrMergeManualShoppingItemSync(productId, quantity, unit, now);
            }

            dao.deleteFridgeItemById(itemId);
            WeeklyPlanSyncHelper.syncWeeklyPlanToShoppingList(dao);
            postOnMain(onComplete);
        });
    }
    public void addOrMergeToShoppingList(int productId,
                                         double quantityToAdd,
                                         String unit,
                                         @Nullable OnShoppingAddResultListener listener) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            long now = System.currentTimeMillis();
            List<ShoppingListItem> unbought = dao.getUnboughtShoppingItemsSync();
            ShoppingListItem existingMatch = null;
            double convertedToAdd = quantityToAdd;

            if (unbought != null) {
                for (ShoppingListItem item : unbought) {
                    if (item.productId == productId && !item.fromWeeklyPlan) {
                        double converted = UnitHelper.convert(quantityToAdd, unit, item.unit);
                        if (converted > 0) {
                            existingMatch = item;
                            convertedToAdd = converted;
                            break;
                        }
                    }
                }
            }

            final boolean merged;
            final double finalQty;
            final String finalUnit;

            if (existingMatch != null) {
                merged = true;
                finalQty = existingMatch.quantity + convertedToAdd;
                finalUnit = existingMatch.unit;
                dao.updateShoppingItemQuantity(existingMatch.id, finalQty);
            } else {
                merged = false;
                finalQty = quantityToAdd;
                finalUnit = unit;
                dao.insertShoppingItem(new ShoppingListItem(productId, quantityToAdd, unit, false, now, false));
            }

            if (listener != null) {
                mainHandler.post(() -> listener.onResult(merged, finalQty, finalUnit));
            }
        });
    }

    void addOrMergeItemInSlotSync(int productId,
                                  int fridgeId,
                                  String compartmentKey,
                                  String compartmentLabel,
                                  double quantity,
                                  String unit,
                                  long expiryDate,
                                  String notes,
                                  boolean mergeCompatibleInSlot) {
        long now = System.currentTimeMillis();

        if (mergeCompatibleInSlot) {
            long todayStart = WeeklyPlanSyncHelper.getTodayStartMillis();
            List<FridgeItem> existingInSlot = dao.getValidFridgeItemsInSlotSync(
                    productId, fridgeId, compartmentKey, todayStart);

            if (existingInSlot != null) {
                for (FridgeItem existing : existingInSlot) {
                    double converted = UnitHelper.convert(quantity, unit, existing.unit);
                    if (converted > 0) {
                        existing.quantity = existing.quantity + converted;
                        if (expiryDate < existing.expiryDate) {
                            existing.expiryDate = expiryDate;
                        }
                        dao.updateFridgeItem(existing);
                        return;
                    }
                }
            }
        }

        dao.insertFridgeItem(new FridgeItem(
                productId,
                fridgeId,
                compartmentKey,
                compartmentLabel,
                quantity,
                unit,
                expiryDate,
                now,
                notes
        ));
    }

    private int resolveOrCreateProductSync(String name,
                                           int categoryId,
                                           String defaultUnit,
                                           @Nullable String imagePath,
                                           boolean clearImage,
                                           @Nullable List<Product> productsSnapshot) {
        String normalized = name.trim().replaceAll("\\s+", " ");
        Product existing = null;
        if (productsSnapshot != null) {
            for (Product p : productsSnapshot) {
                if (p.name != null && p.name.trim().replaceAll("\\s+", " ").equalsIgnoreCase(normalized)) {
                    existing = p;
                    break;
                }
            }
        }
        if (existing == null) {
            existing = dao.getProductByNameSync(normalized);
        }

        if (existing != null) {
            if (imagePath != null && !imagePath.isEmpty()) {
                dao.updateProductImage(existing.id, imagePath);
            } else if (clearImage) {
                dao.updateProductImage(existing.id, null);
            }
            return existing.id;
        }
        return (int) dao.insertProduct(new Product(normalized, categoryId, defaultUnit, imagePath));
    }

    private void addOrMergeManualShoppingItemSync(int productId, double quantity, String unit, long now) {
        List<ShoppingListItem> unbought = dao.getUnboughtShoppingItemsSync();
        if (unbought != null) {
            for (ShoppingListItem item : unbought) {
                if (item.productId == productId && !item.fromWeeklyPlan) {
                    double converted = UnitHelper.convert(quantity, unit, item.unit);
                    if (converted > 0) {
                        dao.updateShoppingItemQuantity(item.id, item.quantity + converted);
                        return;
                    }
                }
            }
        }
        dao.insertShoppingItem(new ShoppingListItem(productId, quantity, unit, false, now, false));
    }

    private void postOnMain(@Nullable Runnable action) {
        if (action != null) {
            mainHandler.post(action);
        }
    }
}