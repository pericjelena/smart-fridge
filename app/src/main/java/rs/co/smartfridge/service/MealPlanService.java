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
import rs.co.smartfridge.data.entity.FridgeItem;
import rs.co.smartfridge.data.entity.Meal;
import rs.co.smartfridge.data.entity.MealIngredient;
import rs.co.smartfridge.data.entity.MealIngredientDisplay;
import rs.co.smartfridge.data.entity.Product;
import rs.co.smartfridge.data.entity.ShoppingListItem;
import rs.co.smartfridge.data.entity.WeeklyPlan;
import rs.co.smartfridge.data.entity.WeeklyPlanDisplay;
import rs.co.smartfridge.util.UnitHelper;
import rs.co.smartfridge.util.WeeklyPlanSyncHelper;


public class MealPlanService {

    public static class DraftIngredient {
        public final int productId; // -1 ako je nov proizvod koji tek treba upisati u katalog
        public final String productName;
        public final int newProductCategoryId;
        public final double quantity;
        public final String unit;

        public DraftIngredient(int productId,
                               String productName,
                               int newProductCategoryId,
                               double quantity,
                               String unit) {
            this.productId = productId;
            this.productName = productName;
            this.newProductCategoryId = newProductCategoryId;
            this.quantity = quantity;
            this.unit = unit;
        }
    }

    public static class MissingIngredientInput {
        public final int productId;
        public final double missingQuantity;
        public final String unit;

        public MissingIngredientInput(int productId, double missingQuantity, String unit) {
            this.productId = productId;
            this.missingQuantity = missingQuantity;
            this.unit = unit;
        }
    }

    public interface OnAddMissingResultListener {
        void onComplete(int addedCount, int mergedCount);
    }

    public interface OnMealsLoadedListener {
        void onLoaded(List<Meal> meals);
    }

    public interface OnWeekCheckListener {
        void onResult(WeeklyPlanSyncHelper.CheckResult result);
    }

    private final FridgeDao dao;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public MealPlanService(Context context) {
        this.dao = AppDatabase.getDatabase(context.getApplicationContext()).fridgeDao();
    }


    public LiveData<List<Meal>> getAllMeals() {
        return dao.getAllMeals();
    }

    public LiveData<List<MealIngredientDisplay>> getAllMealIngredientsDisplay() {
        return dao.getAllMealIngredientsDisplay();
    }

    public LiveData<List<FridgeItem>> getAllFridgeItems() {
        return dao.getAllFridgeItems();
    }

    public LiveData<List<Product>> getAllProducts() {
        return dao.getAllProducts();
    }

    public LiveData<List<Category>> getAllCategories() {
        return dao.getAllCategories();
    }

    public LiveData<List<WeeklyPlanDisplay>> getWeeklyPlanBetween(long startMillis, long endMillis) {
        return dao.getWeeklyPlanBetween(startMillis, endMillis);
    }


    public long getTodayStartMillis() {
        return WeeklyPlanSyncHelper.getTodayStartMillis();
    }

    public boolean isPastDay(long dateMillis) {
        return dateMillis < WeeklyPlanSyncHelper.getTodayStartMillis();
    }


    public void saveMeal(@Nullable Integer existingMealId,
                         String mealName,
                         String description,
                         List<DraftIngredient> draftIngredients,
                         List<Product> productsSnapshot,
                         @Nullable Runnable onComplete) {
        List<DraftIngredient> safeDraft = draftIngredients != null
                ? new ArrayList<>(draftIngredients) : new ArrayList<>();
        List<Product> safeProducts = productsSnapshot != null
                ? new ArrayList<>(productsSnapshot) : new ArrayList<>();

        AppDatabase.databaseWriteExecutor.execute(() -> {
            int mealId;
            if (existingMealId != null) {
                mealId = existingMealId;
                dao.updateMeal(mealId, mealName, description);
                dao.deleteIngredientsForMeal(mealId);
            } else {
                mealId = (int) dao.insertMeal(new Meal(mealName, description, null));
            }

            for (DraftIngredient d : safeDraft) {
                int productId = d.productId;
                if (productId == -1) {
                    Product found = null;
                    for (Product p : safeProducts) {
                        if (normalizeName(p.name).equalsIgnoreCase(d.productName)) {
                            found = p;
                            break;
                        }
                    }
                    if (found == null) {
                        found = dao.getProductByNameSync(d.productName);
                    }
                    if (found != null) {
                        productId = found.id;
                    } else {
                        productId = (int) dao.insertProduct(
                                new Product(d.productName, d.newProductCategoryId, d.unit, null));
                    }
                }
                if (productId > 0) {
                    dao.insertMealIngredient(
                            new MealIngredient(mealId, productId, d.quantity, d.unit));
                }
            }

            WeeklyPlanSyncHelper.syncWeeklyPlanToShoppingList(dao);
            postOnMain(onComplete);
        });
    }

    public void deleteMeal(int mealId, @Nullable Runnable onComplete) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            dao.deleteMealById(mealId);
            WeeklyPlanSyncHelper.syncWeeklyPlanToShoppingList(dao);
            postOnMain(onComplete);
        });
    }


    public void addMissingIngredientsToShoppingList(List<MissingIngredientInput> missing,
                                                    @Nullable OnAddMissingResultListener listener) {
        if (missing == null || missing.isEmpty()) return;
        List<MissingIngredientInput> snapshot = new ArrayList<>(missing);
        long now = System.currentTimeMillis();

        AppDatabase.databaseWriteExecutor.execute(() -> {
            List<ShoppingListItem> unbought = dao.getUnboughtShoppingItemsSync();
            if (unbought == null) unbought = new ArrayList<>();

            int addedCount = 0;
            int mergedCount = 0;

            for (MissingIngredientInput item : snapshot) {
                ShoppingListItem exactMatch = null;
                ShoppingListItem compatibleMatch = null;

                for (ShoppingListItem existing : unbought) {
                    if (existing.productId != item.productId
                            || existing.fromWeeklyPlan
                            || existing.unit == null) {
                        continue;
                    }
                    if (existing.unit.equalsIgnoreCase(item.unit)) {
                        exactMatch = existing;
                        break;
                    }
                    if (compatibleMatch == null
                            && UnitHelper.convert(item.missingQuantity, item.unit, existing.unit) > 0) {
                        compatibleMatch = existing;
                    }
                }

                ShoppingListItem target = (exactMatch != null) ? exactMatch : compatibleMatch;
                if (target != null) {
                    double toAdd = UnitHelper.convert(item.missingQuantity, item.unit, target.unit);
                    double newTotal = target.quantity + toAdd;
                    dao.updateShoppingItemQuantity(target.id, newTotal);
                    target.quantity = newTotal;
                    mergedCount++;
                } else {
                    ShoppingListItem inserted = new ShoppingListItem(
                            item.productId, item.missingQuantity, item.unit, false, now, false);
                    long newId = dao.insertShoppingItem(inserted);
                    inserted.id = (int) newId;
                    unbought.add(inserted);
                    addedCount++;
                }
            }

            final int finalAdded = addedCount;
            final int finalMerged = mergedCount;
            if (listener != null) {
                mainHandler.post(() -> listener.onComplete(finalAdded, finalMerged));
            }
        });
    }

    public void seedSampleMeals(int defaultCategoryId, @Nullable Runnable onComplete) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            int mlekoId = findOrCreateProductSync("Mleko 2.8%", defaultCategoryId, "L");
            int jajaId = findOrCreateProductSync("Jaja", defaultCategoryId, "kom");
            int brasnoId = findOrCreateProductSync("Brašno", defaultCategoryId, "g");
            int piletinaId = findOrCreateProductSync("Pileći file", defaultCategoryId, "g");
            int jabukeId = findOrCreateProductSync("Jabuke", defaultCategoryId, "g");

            int meal1Id = (int) dao.insertMeal(new Meal(
                    "Palačinke",
                    "Umutiti jaja, mleko i brašno pa ispeći tanke palačinke na zagrejanom tiganju.",
                    null));
            dao.insertMealIngredient(new MealIngredient(meal1Id, mlekoId, 500, "ml"));
            dao.insertMealIngredient(new MealIngredient(meal1Id, jajaId, 2, "kom"));
            dao.insertMealIngredient(new MealIngredient(meal1Id, brasnoId, 250, "g"));

            int meal2Id = (int) dao.insertMeal(new Meal(
                    "Piletina sa jabukama",
                    "Ispeći pileći file na tiganju i poslužiti sa blago karamelizovanim jabukama.",
                    null));
            dao.insertMealIngredient(new MealIngredient(meal2Id, piletinaId, 500, "g"));
            dao.insertMealIngredient(new MealIngredient(meal2Id, jabukeId, 300, "g"));

            postOnMain(onComplete);
        });
    }


    public void getAllMealsForPicker(@Nullable OnMealsLoadedListener listener) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            List<Meal> meals = dao.getAllMealsSync();
            List<Meal> safeMeals = meals != null ? meals : new ArrayList<>();
            if (listener != null) {
                mainHandler.post(() -> listener.onLoaded(safeMeals));
            }
        });
    }


    public void setWeeklyPlanSlot(long planDate,
                                  String mealTypeKey,
                                  @Nullable Integer mealId,
                                  @Nullable Runnable onComplete) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            dao.deleteWeeklyPlanSlot(planDate, mealTypeKey);
            if (mealId != null) {
                dao.insertWeeklyPlan(new WeeklyPlan(mealId, planDate, mealTypeKey));
            }
            WeeklyPlanSyncHelper.syncWeeklyPlanToShoppingList(dao);
            postOnMain(onComplete);
        });
    }

    public void checkWeeklyPlan(long weekStartMillis,
                                long weekEndMillis,
                                @Nullable OnWeekCheckListener listener) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            WeeklyPlanSyncHelper.syncWeeklyPlanToShoppingList(dao);
            WeeklyPlanSyncHelper.CheckResult result =
                    WeeklyPlanSyncHelper.checkWeekRange(dao, weekStartMillis, weekEndMillis);
            if (listener != null) {
                mainHandler.post(() -> listener.onResult(result));
            }
        });
    }


    private int findOrCreateProductSync(String name, int categoryId, String defaultUnit) {
        Product existing = dao.getProductByNameSync(name);
        if (existing != null) return existing.id;
        return (int) dao.insertProduct(new Product(name, categoryId, defaultUnit, null));
    }

    private String normalizeName(String raw) {
        if (raw == null) return "";
        return raw.trim().replaceAll("\\s+", " ");
    }

    private void postOnMain(@Nullable Runnable action) {
        if (action != null) {
            mainHandler.post(action);
        }
    }
}