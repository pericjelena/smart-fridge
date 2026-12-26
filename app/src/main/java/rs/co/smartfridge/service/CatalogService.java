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
import rs.co.smartfridge.data.entity.CategoryWithCount;
import rs.co.smartfridge.data.entity.Product;
import rs.co.smartfridge.data.entity.ProductCatalogDisplay;


public class CatalogService {

    public interface OnResultListener {
        void onResult(boolean success);
    }

    private final FridgeDao dao;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public CatalogService(Context context) {
        this.dao = AppDatabase.getDatabase(context.getApplicationContext()).fridgeDao();
    }


    public LiveData<List<ProductCatalogDisplay>> getAllProductsCatalogDisplay() {
        return dao.getAllProductsCatalogDisplay();
    }

    public LiveData<List<CategoryWithCount>> getAllCategoriesWithCount() {
        return dao.getAllCategoriesWithCount();
    }


    public void saveProduct(@Nullable Integer existingProductId,
                            String name,
                            int categoryId,
                            String defaultUnit,
                            @Nullable String imageUri,
                            @Nullable OnResultListener listener) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            boolean success = true;
            try {
                if (existingProductId == null) {
                    long insertedId = dao.insertProduct(
                            new Product(name, categoryId, defaultUnit, imageUri));
                    if (insertedId == -1) {
                        success = false;
                    }
                } else {
                    dao.updateProduct(existingProductId, name, categoryId, defaultUnit, imageUri);
                }
            } catch (Exception e) {
                success = false;
            }
            postResult(listener, success);
        });
    }

    public void deleteProduct(int productId, @Nullable OnResultListener listener) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            boolean success = true;
            try {
                dao.deleteProductById(productId);
            } catch (Exception e) {
                success = false;
            }
            postResult(listener, success);
        });
    }


    public void saveCategory(@Nullable Integer existingCategoryId,
                             String name,
                             String iconName,
                             @Nullable OnResultListener listener) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            boolean success = true;
            try {
                if (existingCategoryId == null) {
                    long id = dao.insertCategory(new Category(name, iconName));
                    if (id == -1) {
                        success = false;
                    }
                } else {
                    dao.updateCategory(existingCategoryId, name, iconName);
                }
            } catch (Exception e) {
                success = false;
            }
            postResult(listener, success);
        });
    }

    public void reassignAndDeleteCategory(int oldCategoryId,
                                          int targetCategoryId,
                                          @Nullable OnResultListener listener) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            boolean success = true;
            try {
                dao.reassignProductsToCategory(oldCategoryId, targetCategoryId);
                dao.deleteCategoryById(oldCategoryId);
            } catch (Exception e) {
                success = false;
            }
            postResult(listener, success);
        });
    }

    public void deleteCategory(int categoryId, @Nullable OnResultListener listener) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            boolean success = true;
            try {
                dao.deleteCategoryById(categoryId);
            } catch (Exception e) {
                success = false;
            }
            postResult(listener, success);
        });
    }

    private void postResult(@Nullable OnResultListener listener, boolean success) {
        if (listener != null) {
            mainHandler.post(() -> listener.onResult(success));
        }
    }
}