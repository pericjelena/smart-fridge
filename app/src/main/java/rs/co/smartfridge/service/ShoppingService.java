package rs.co.smartfridge.service;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import java.util.ArrayList;
import java.util.List;

import rs.co.smartfridge.data.dao.FridgeDao;
import rs.co.smartfridge.data.database.AppDatabase;
import rs.co.smartfridge.data.entity.Category;
import rs.co.smartfridge.data.entity.Fridge;
import rs.co.smartfridge.data.entity.FridgeItem;
import rs.co.smartfridge.data.entity.Product;
import rs.co.smartfridge.data.entity.ProductSearchDisplay;
import rs.co.smartfridge.data.entity.ShoppingItemDisplay;
import rs.co.smartfridge.data.entity.ShoppingListItem;
import rs.co.smartfridge.util.UnitHelper;
import rs.co.smartfridge.util.WeeklyPlanSyncHelper;


public class ShoppingService {

    public interface OnSearchResultsListener {
        void onResults(List<ProductSearchDisplay> results);
    }

    private final FridgeDao dao;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public ShoppingService(Context context) {
        this.dao = AppDatabase.getDatabase(context.getApplicationContext()).fridgeDao();
    }


    public LiveData<List<ShoppingItemDisplay>> getAllShoppingItemsDisplay() {
        return dao.getAllShoppingItemsDisplay();
    }

    public LiveData<List<Category>> getAllCategories() {
        return dao.getAllCategories();
    }

    public LiveData<List<Fridge>> getAllFridges() {
        return dao.getAllFridges();
    }


    public void searchCatalogWithValidFridgeStock(String query, OnSearchResultsListener listener) {
        long todayStart = WeeklyPlanSyncHelper.getTodayStartMillis();
        AppDatabase.databaseWriteExecutor.execute(() -> {
            List<ProductSearchDisplay> results =
                    dao.searchCatalogWithValidFridgeStockSync(query, todayStart);
            List<ProductSearchDisplay> safeResults =
                    results != null ? results : new ArrayList<>();
            if (listener != null) {
                mainHandler.post(() -> listener.onResults(safeResults));
            }
        });
    }


    public void toggleBought(int shoppingItemId, boolean isBought) {
        AppDatabase.databaseWriteExecutor.execute(() ->
                dao.updateShoppingItemBought(shoppingItemId, isBought));
    }

    public void deleteShoppingItem(int shoppingItemId, @Nullable Runnable onComplete) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            dao.deleteShoppingItemById(shoppingItemId);
            postOnMain(onComplete);
        });
    }

    public void addExistingProductToShoppingList(int productId,
                                                 double quantity,
                                                 String unit,
                                                 @Nullable Runnable onComplete) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            insertOrMergeManualShoppingItemSync(productId, quantity, unit);
            postOnMain(onComplete);
        });
    }

    public void createProductAndAddToShoppingList(String productName,
                                                  int categoryId,
                                                  double quantity,
                                                  String unit,
                                                  @Nullable Runnable onComplete) {
        String normalized = productName.trim().replaceAll("\\s+", " ");
        AppDatabase.databaseWriteExecutor.execute(() -> {
            Product existing = dao.getProductByNameSync(normalized);
            int productId;
            if (existing != null) {
                productId = existing.id;
            } else {
                productId = (int) dao.insertProduct(
                        new Product(normalized, categoryId, unit, null));
            }
            insertOrMergeManualShoppingItemSync(productId, quantity, unit);
            postOnMain(onComplete);
        });
    }


    public void moveBoughtItemsToFridge(List<ShoppingItemDisplay> boughtItems,
                                        long[] expiryDates,
                                        int targetFridgeId,
                                        String targetSlotKey,
                                        String targetSlotLabel,
                                        @Nullable Runnable onComplete) {
        if (boughtItems == null || boughtItems.isEmpty()) return;

        long now = System.currentTimeMillis();
        long todayStart = WeeklyPlanSyncHelper.getTodayStartMillis();

        AppDatabase.databaseWriteExecutor.execute(() -> {
            for (int i = 0; i < boughtItems.size(); i++) {
                ShoppingItemDisplay item = boughtItems.get(i);

                List<FridgeItem> existingInSlot = dao.getValidFridgeItemsInSlotSync(
                        item.productId, targetFridgeId, targetSlotKey, todayStart);

                FridgeItem match = null;
                double convertedQty = 0;
                if (existingInSlot != null) {
                    for (FridgeItem candidate : existingInSlot) {
                        double conv = UnitHelper.convert(item.quantity, item.unit, candidate.unit);
                        if (conv > 0) {
                            match = candidate;
                            convertedQty = conv;
                            break;
                        }
                    }
                }

                if (match != null) {
                    match.quantity += convertedQty;
                    if (expiryDates[i] < match.expiryDate) {
                        match.expiryDate = expiryDates[i];
                    }
                    dao.updateFridgeItem(match);
                } else {
                    dao.insertFridgeItem(new FridgeItem(
                            item.productId,
                            targetFridgeId,
                            targetSlotKey,
                            targetSlotLabel,
                            item.quantity,
                            item.unit,
                            expiryDates[i],
                            now,
                            "Kupljeno sa To-Buy liste"
                    ));
                }

                dao.deleteShoppingItemById(item.id);
            }

            WeeklyPlanSyncHelper.syncWeeklyPlanToShoppingList(dao);
            postOnMain(onComplete);
        });
    }

    public void syncWeeklyPlan() {
        AppDatabase.databaseWriteExecutor.execute(() ->
                WeeklyPlanSyncHelper.syncWeeklyPlanToShoppingList(dao));
    }


    private void insertOrMergeManualShoppingItemSync(int productId, double qty, String unit) {
        List<ShoppingListItem> unbought = dao.getUnboughtShoppingItemsSync();
        if (unbought != null) {
            for (ShoppingListItem s : unbought) {
                if (s.productId == productId && !s.fromWeeklyPlan) {
                    double conv = UnitHelper.convert(qty, unit, s.unit);
                    if (conv > 0) {
                        dao.updateShoppingItemQuantity(s.id, s.quantity + conv);
                        return;
                    }
                }
            }
        }
        dao.insertShoppingItem(new ShoppingListItem(
                productId, qty, unit, false, System.currentTimeMillis(), false
        ));
    }

    private void postOnMain(@Nullable Runnable action) {
        if (action != null) {
            mainHandler.post(action);
        }
    }
}