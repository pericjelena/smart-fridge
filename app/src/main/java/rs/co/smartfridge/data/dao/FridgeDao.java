package rs.co.smartfridge.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

import rs.co.smartfridge.data.entity.Category;
import rs.co.smartfridge.data.entity.CategoryWithCount;
import rs.co.smartfridge.data.entity.ConsumptionHistory;
import rs.co.smartfridge.data.entity.Fridge;
import rs.co.smartfridge.data.entity.FridgeItem;
import rs.co.smartfridge.data.entity.FridgeItemDisplay;
import rs.co.smartfridge.data.entity.Meal;
import rs.co.smartfridge.data.entity.MealIngredient;
import rs.co.smartfridge.data.entity.MealIngredientDisplay;
import rs.co.smartfridge.data.entity.Product;
import rs.co.smartfridge.data.entity.ProductCatalogDisplay;
import rs.co.smartfridge.data.entity.ProductSearchDisplay;
import rs.co.smartfridge.data.entity.ShoppingItemDisplay;
import rs.co.smartfridge.data.entity.ShoppingListItem;
import rs.co.smartfridge.data.entity.WastedProductStat;
import rs.co.smartfridge.data.entity.WeeklyPlan;
import rs.co.smartfridge.data.entity.WeeklyPlanDisplay;

@Dao
public interface FridgeDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertCategory(Category category);

    @Query("SELECT * FROM categories ORDER BY id ASC")
    LiveData<List<Category>> getAllCategories();

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertProduct(Product product);

    @Query("SELECT * FROM products WHERE name LIKE '%' || :query || '%' ORDER BY name ASC")
    LiveData<List<Product>> searchProducts(String query);

    @Query("SELECT * FROM products WHERE name = :name LIMIT 1")
    Product getProductByNameSync(String name);

    @Insert
    long insertFridgeItem(FridgeItem item);

    @Update
    void updateFridgeItem(FridgeItem item);

    @Delete
    void deleteFridgeItem(FridgeItem item);

    @Query("SELECT f.id AS fridgeItemId, f.product_id AS productId, f.fridge_id AS fridgeId, " +
            "COALESCE(fr.name, 'Frižider') AS fridgeName, f.compartment_key AS compartmentKey, " +
            "f.compartment_label AS compartmentLabel, p.name AS productName, " +
            "c.name AS categoryName, c.id AS categoryId, f.quantity, f.unit, f.expiry_date AS expiryDate, p.image_uri AS imageUri " +
            "FROM fridge_items f " +
            "INNER JOIN products p ON f.product_id = p.id " +
            "INNER JOIN categories c ON p.category_id = c.id " +
            "LEFT JOIN fridges fr ON f.fridge_id = fr.id " +
            "ORDER BY f.expiry_date ASC")
    LiveData<List<FridgeItemDisplay>> getAllFridgeItemsDisplay();

    @Query("SELECT f.id AS fridgeItemId, f.product_id AS productId, f.fridge_id AS fridgeId, " +
            "COALESCE(fr.name, 'Frižider') AS fridgeName, f.compartment_key AS compartmentKey, " +
            "f.compartment_label AS compartmentLabel, p.name AS productName, " +
            "c.name AS categoryName, c.id AS categoryId, f.quantity, f.unit, f.expiry_date AS expiryDate, p.image_uri AS imageUri " +
            "FROM fridge_items f " +
            "INNER JOIN products p ON f.product_id = p.id " +
            "INNER JOIN categories c ON p.category_id = c.id " +
            "LEFT JOIN fridges fr ON f.fridge_id = fr.id " +
            "WHERE c.id = :categoryId " +
            "ORDER BY f.expiry_date ASC")
    LiveData<List<FridgeItemDisplay>> getFridgeItemsByCategory(int categoryId);

    @Insert
    long insertShoppingItem(ShoppingListItem item);

    @Insert
    void insertHistory(ConsumptionHistory history);

    @Query("SELECT * FROM fridge_items WHERE id = :id LIMIT 1")
    LiveData<FridgeItem> getFridgeItemById(int id);

    @Query("SELECT f.id AS fridgeItemId, f.product_id AS productId, f.fridge_id AS fridgeId, " +
            "COALESCE(fr.name, 'Frižider') AS fridgeName, f.compartment_key AS compartmentKey, " +
            "f.compartment_label AS compartmentLabel, p.name AS productName, " +
            "c.name AS categoryName, c.id AS categoryId, f.quantity, f.unit, f.expiry_date AS expiryDate, p.image_uri AS imageUri " +
            "FROM fridge_items f " +
            "INNER JOIN products p ON f.product_id = p.id " +
            "INNER JOIN categories c ON p.category_id = c.id " +
            "LEFT JOIN fridges fr ON f.fridge_id = fr.id " +
            "WHERE f.id = :fridgeItemId LIMIT 1")
    LiveData<FridgeItemDisplay> getFridgeItemDisplayById(int fridgeItemId);

    @Query("UPDATE fridge_items SET quantity = :newQuantity WHERE id = :id")
    void updateFridgeItemQuantity(int id, double newQuantity);

    @Query("DELETE FROM fridge_items WHERE id = :id")
    void deleteFridgeItemById(int id);

    @Query("SELECT s.id, s.product_id AS productId, p.name AS productName, c.name AS categoryName, " +
            "s.quantity, s.unit, s.is_bought AS isBought, s.from_weekly_plan AS fromWeeklyPlan " +
            "FROM shopping_list_items s " +
            "INNER JOIN products p ON s.product_id = p.id " +
            "INNER JOIN categories c ON p.category_id = c.id " +
            "ORDER BY s.is_bought ASC, s.added_date DESC")
    LiveData<List<ShoppingItemDisplay>> getAllShoppingItemsDisplay();

    @Query("UPDATE shopping_list_items SET is_bought = :isBought WHERE id = :id")
    void updateShoppingItemBought(int id, boolean isBought);

    @Query("DELETE FROM shopping_list_items WHERE id = :id")
    void deleteShoppingItemById(int id);

    @Query("SELECT p.id AS productId, p.name AS productName, c.name AS categoryName, p.default_unit AS defaultUnit, " +
            "COALESCE((SELECT SUM(f.quantity) FROM fridge_items f WHERE f.product_id = p.id), 0) AS fridgeQuantity " +
            "FROM products p " +
            "INNER JOIN categories c ON p.category_id = c.id " +
            "WHERE p.name LIKE '%' || :query || '%' " +
            "ORDER BY p.name ASC")
    List<ProductSearchDisplay> searchCatalogWithFridgeStockSync(String query);

    @Query("SELECT COUNT(*) FROM consumption_history WHERE status = 'CONSUMED'")
    LiveData<Integer> getConsumedCount();

    @Query("SELECT COUNT(*) FROM consumption_history WHERE status = 'WASTED'")
    LiveData<Integer> getWastedCount();

    @Query("SELECT p.name AS productName, COUNT(ch.id) AS wastedCount " +
            "FROM consumption_history ch " +
            "INNER JOIN products p ON ch.product_id = p.id " +
            "WHERE ch.status = 'WASTED' " +
            "GROUP BY ch.product_id " +
            "ORDER BY wastedCount DESC " +
            "LIMIT 3")
    LiveData<List<WastedProductStat>> getTopWastedProducts();

    @Query("UPDATE products SET image_uri = :imageUri WHERE id = :productId")
    void updateProductImage(int productId, String imageUri);

    @Query("SELECT f.id AS fridgeItemId, f.product_id AS productId, f.fridge_id AS fridgeId, " +
            "COALESCE(fr.name, 'Frižider') AS fridgeName, f.compartment_key AS compartmentKey, " +
            "f.compartment_label AS compartmentLabel, p.name AS productName, " +
            "c.name AS categoryName, c.id AS categoryId, f.quantity, f.unit, f.expiry_date AS expiryDate, p.image_uri AS imageUri " +
            "FROM fridge_items f " +
            "INNER JOIN products p ON f.product_id = p.id " +
            "INNER JOIN categories c ON p.category_id = c.id " +
            "LEFT JOIN fridges fr ON f.fridge_id = fr.id " +
            "WHERE f.expiry_date <= :thresholdTimestamp " +
            "ORDER BY f.expiry_date ASC")
    List<FridgeItemDisplay> getItemsExpiringBeforeSync(long thresholdTimestamp);

    @Insert
    long insertMeal(Meal meal);

    @Query("DELETE FROM meals WHERE id = :mealId")
    void deleteMealById(int mealId);

    @Query("SELECT * FROM meals ORDER BY name ASC")
    LiveData<List<Meal>> getAllMeals();

    @Query("SELECT * FROM meals ORDER BY name ASC")
    List<Meal> getAllMealsSync();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertMealIngredient(MealIngredient ingredient);

    @Query("SELECT mi.meal_id AS mealId, mi.product_id AS productId, p.name AS productName, " +
            "p.default_unit AS defaultUnit, mi.required_quantity AS requiredQuantity, mi.unit AS unit " +
            "FROM meal_ingredients mi " +
            "INNER JOIN products p ON mi.product_id = p.id " +
            "ORDER BY p.name ASC")
    LiveData<List<MealIngredientDisplay>> getAllMealIngredientsDisplay();

    @Query("SELECT mi.meal_id AS mealId, mi.product_id AS productId, p.name AS productName, " +
            "p.default_unit AS defaultUnit, mi.required_quantity AS requiredQuantity, mi.unit AS unit " +
            "FROM meal_ingredients mi " +
            "INNER JOIN products p ON mi.product_id = p.id " +
            "WHERE mi.meal_id = :mealId")
    List<MealIngredientDisplay> getIngredientsForMealSync(int mealId);

    @Query("SELECT * FROM fridge_items")
    LiveData<List<FridgeItem>> getAllFridgeItems();

    @Query("SELECT * FROM fridge_items")
    List<FridgeItem> getAllFridgeItemsSync();

    @Query("SELECT * FROM products ORDER BY name ASC")
    LiveData<List<Product>> getAllProducts();

    @Query("SELECT * FROM categories ORDER BY id ASC")
    List<Category> getAllCategoriesSync();

    @Insert
    long insertWeeklyPlan(WeeklyPlan plan);

    @Query("DELETE FROM weekly_plan WHERE plan_date = :planDate AND meal_type = :mealType")
    void deleteWeeklyPlanSlot(long planDate, String mealType);

    @Query("SELECT wp.id AS planId, wp.meal_id AS mealId, m.name AS mealName, " +
            "wp.plan_date AS planDate, wp.meal_type AS mealType " +
            "FROM weekly_plan wp " +
            "INNER JOIN meals m ON wp.meal_id = m.id " +
            "WHERE wp.plan_date >= :startDate AND wp.plan_date <= :endDate")
    LiveData<List<WeeklyPlanDisplay>> getWeeklyPlanBetween(long startDate, long endDate);

    @Query("SELECT wp.id AS planId, wp.meal_id AS mealId, m.name AS mealName, " +
            "wp.plan_date AS planDate, wp.meal_type AS mealType " +
            "FROM weekly_plan wp " +
            "INNER JOIN meals m ON wp.meal_id = m.id " +
            "WHERE wp.plan_date >= :startDate AND wp.plan_date <= :endDate")
    List<WeeklyPlanDisplay> getWeeklyPlanBetweenSync(long startDate, long endDate);

    @Query("SELECT * FROM shopping_list_items WHERE is_bought = 0")
    List<ShoppingListItem> getUnboughtShoppingItemsSync();

    @Query("UPDATE shopping_list_items SET quantity = :newQuantity WHERE id = :id")
    void updateShoppingItemQuantity(int id, double newQuantity);

    @Query("SELECT p.id, p.name, p.category_id AS categoryId, c.name AS categoryName, " +
            "p.default_unit AS defaultUnit, p.image_uri AS imageUri " +
            "FROM products p " +
            "INNER JOIN categories c ON p.category_id = c.id " +
            "ORDER BY p.name ASC")
    LiveData<List<ProductCatalogDisplay>> getAllProductsCatalogDisplay();

    @Query("UPDATE products SET name = :name, category_id = :categoryId, default_unit = :defaultUnit, image_uri = :imageUri WHERE id = :id")
    void updateProduct(int id, String name, int categoryId, String defaultUnit, String imageUri);

    @Query("DELETE FROM products WHERE id = :id")
    void deleteProductById(int id);

    @Query("SELECT c.id, c.name, c.iconName, COUNT(p.id) AS productCount " +
            "FROM categories c " +
            "LEFT JOIN products p ON p.category_id = c.id " +
            "GROUP BY c.id " +
            "ORDER BY c.id ASC")
    LiveData<List<CategoryWithCount>> getAllCategoriesWithCount();

    @Query("UPDATE categories SET name = :name, iconName = :iconName WHERE id = :id")
    void updateCategory(int id, String name, String iconName);

    @Query("DELETE FROM categories WHERE id = :id")
    void deleteCategoryById(int id);

    // --- NOVI UPITI ZA VIŠE FRIŽIDERA ---
    @Insert
    long insertFridge(Fridge fridge);

    @Update
    void updateFridge(Fridge fridge);

    @Query("DELETE FROM fridges WHERE id = :fridgeId")
    void deleteFridgeById(int fridgeId);

    @Query("SELECT * FROM fridges ORDER BY id ASC")
    LiveData<List<Fridge>> getAllFridges();

    @Query("SELECT * FROM fridges ORDER BY id ASC")
    List<Fridge> getAllFridgesSync();

    @Query("SELECT * FROM fridges WHERE id = :fridgeId LIMIT 1")
    LiveData<Fridge> getFridgeById(int fridgeId);

    @Query("SELECT f.id AS fridgeItemId, f.product_id AS productId, f.fridge_id AS fridgeId, " +
            "COALESCE(fr.name, 'Frižider') AS fridgeName, f.compartment_key AS compartmentKey, " +
            "f.compartment_label AS compartmentLabel, p.name AS productName, " +
            "c.name AS categoryName, c.id AS categoryId, f.quantity, f.unit, f.expiry_date AS expiryDate, p.image_uri AS imageUri " +
            "FROM fridge_items f " +
            "INNER JOIN products p ON f.product_id = p.id " +
            "INNER JOIN categories c ON p.category_id = c.id " +
            "LEFT JOIN fridges fr ON f.fridge_id = fr.id " +
            "WHERE f.fridge_id = :fridgeId " +
            "ORDER BY f.id ASC")
    LiveData<List<FridgeItemDisplay>> getFridgeItemsDisplayByFridge(int fridgeId);

    @Query("UPDATE fridge_items SET fridge_id = :fridgeId, compartment_key = :compartmentKey, compartment_label = :compartmentLabel WHERE id = :itemId")
    void updateFridgeItemLocation(int itemId, int fridgeId, String compartmentKey, String compartmentLabel);
    @Query("UPDATE products SET category_id = :newCategoryId WHERE category_id = :oldCategoryId")
    void reassignProductsToCategory(int oldCategoryId, int newCategoryId);
    @Query("UPDATE meals SET name = :name, description = :description WHERE id = :mealId")
    void updateMeal(int mealId, String name, String description);

    @Query("DELETE FROM meal_ingredients WHERE meal_id = :mealId")
    void deleteIngredientsForMeal(int mealId);
    // --- Upiti za važeći rok, spajanje artikala i sinhronizaciju planera ---
    @Query("SELECT * FROM fridge_items WHERE expiry_date >= :minExpiry")
    List<FridgeItem> getValidFridgeItemsSync(long minExpiry);

    @Query("SELECT * FROM fridge_items " +
            "WHERE product_id = :productId AND fridge_id = :fridgeId " +
            "AND compartment_key = :compartmentKey AND expiry_date >= :minExpiry " +
            "ORDER BY expiry_date ASC")
    List<FridgeItem> getValidFridgeItemsInSlotSync(int productId, int fridgeId, String compartmentKey, long minExpiry);

    @Query("SELECT p.id AS productId, p.name AS productName, c.name AS categoryName, p.default_unit AS defaultUnit, " +
            "COALESCE((SELECT SUM(f.quantity) FROM fridge_items f WHERE f.product_id = p.id AND f.expiry_date >= :minExpiry), 0) AS fridgeQuantity " +
            "FROM products p " +
            "INNER JOIN categories c ON p.category_id = c.id " +
            "WHERE p.name LIKE '%' || :query || '%' " +
            "ORDER BY p.name ASC")
    List<ProductSearchDisplay> searchCatalogWithValidFridgeStockSync(String query, long minExpiry);

    @Query("SELECT wp.id AS planId, wp.meal_id AS mealId, m.name AS mealName, " +
            "wp.plan_date AS planDate, wp.meal_type AS mealType " +
            "FROM weekly_plan wp " +
            "INNER JOIN meals m ON wp.meal_id = m.id " +
            "WHERE wp.plan_date >= :fromDate")
    List<WeeklyPlanDisplay> getWeeklyPlansFromDateSync(long fromDate);

    @Query("SELECT * FROM shopping_list_items")
    List<ShoppingListItem> getAllShoppingItemsSync();

    @Query("UPDATE shopping_list_items SET quantity = :newQuantity, unit = :newUnit WHERE id = :id")
    void updateShoppingItemQuantityAndUnit(int id, double newQuantity, String newUnit);
}