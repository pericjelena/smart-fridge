package rs.co.smartfridge.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "shopping_list_items",
        foreignKeys = @ForeignKey(
                entity = Product.class,
                parentColumns = "id",
                childColumns = "product_id",
                onDelete = ForeignKey.CASCADE
        ),
        indices = {@Index("product_id")}
)
public class ShoppingListItem {
    @PrimaryKey(autoGenerate = true)
    public int id;

    @ColumnInfo(name = "product_id")
    public int productId;

    public double quantity;

    @NonNull
    public String unit;

    @ColumnInfo(name = "is_bought")
    public boolean isBought;

    @ColumnInfo(name = "added_date")
    public long addedDate;

    @ColumnInfo(name = "from_weekly_plan", defaultValue = "0")
    public boolean fromWeeklyPlan;

    public ShoppingListItem() {}

    @Ignore
    public ShoppingListItem(int productId, double quantity, @NonNull String unit, boolean isBought, long addedDate) {
        this(productId, quantity, unit, isBought, addedDate, false);
    }

    @Ignore
    public ShoppingListItem(int productId, double quantity, @NonNull String unit, boolean isBought, long addedDate, boolean fromWeeklyPlan) {
        this.productId = productId;
        this.quantity = quantity;
        this.unit = unit;
        this.isBought = isBought;
        this.addedDate = addedDate;
        this.fromWeeklyPlan = fromWeeklyPlan;
    }
}