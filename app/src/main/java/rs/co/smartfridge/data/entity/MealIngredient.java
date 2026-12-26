package rs.co.smartfridge.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;

@Entity(
        tableName = "meal_ingredients",
        primaryKeys = {"meal_id", "product_id"},
        foreignKeys = {
                @ForeignKey(entity = Meal.class, parentColumns = "id", childColumns = "meal_id", onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = Product.class, parentColumns = "id", childColumns = "product_id", onDelete = ForeignKey.CASCADE)
        },
        indices = {@Index("product_id")}
)
public class MealIngredient {
    @ColumnInfo(name = "meal_id")
    public int mealId;

    @ColumnInfo(name = "product_id")
    public int productId;

    @ColumnInfo(name = "required_quantity")
    public double requiredQuantity;

    @NonNull
    public String unit;

    public MealIngredient() {}

    @Ignore
    public MealIngredient(int mealId, int productId, double requiredQuantity, @NonNull String unit) {
        this.mealId = mealId;
        this.productId = productId;
        this.requiredQuantity = requiredQuantity;
        this.unit = unit;
    }
}
