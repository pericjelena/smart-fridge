package rs.co.smartfridge.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "fridge_items",
        foreignKeys = {
                @ForeignKey(
                        entity = Product.class,
                        parentColumns = "id",
                        childColumns = "product_id",
                        onDelete = ForeignKey.CASCADE
                ),
                @ForeignKey(
                        entity = Fridge.class,
                        parentColumns = "id",
                        childColumns = "fridge_id",
                        onDelete = ForeignKey.CASCADE
                )
        },
        indices = {@Index("product_id"), @Index("fridge_id")}
)
public class FridgeItem {

    @PrimaryKey(autoGenerate = true)
    public int id;

    @ColumnInfo(name = "product_id")
    public int productId;

    @ColumnInfo(name = "fridge_id")
    public int fridgeId;

    @NonNull
    @ColumnInfo(name = "compartment_key")
    public String compartmentKey = "G1";

    @NonNull
    @ColumnInfo(name = "compartment_label")
    public String compartmentLabel = "Frižider – Polica 1";

    public double quantity;

    @NonNull
    public String unit;

    @ColumnInfo(name = "expiry_date")
    public long expiryDate;

    @ColumnInfo(name = "added_date")
    public long addedDate;

    public String notes;

    public FridgeItem() {}

    @Ignore
    public FridgeItem(int productId, double quantity, @NonNull String unit, long expiryDate, long addedDate, String notes) {
        this(productId, 1, "G1", "Frižider – Polica 1", quantity, unit, expiryDate, addedDate, notes);
    }

    @Ignore
    public FridgeItem(int productId, int fridgeId, @NonNull String compartmentKey, @NonNull String compartmentLabel,
                      double quantity, @NonNull String unit, long expiryDate, long addedDate, String notes) {
        this.productId = productId;
        this.fridgeId = fridgeId;
        this.compartmentKey = compartmentKey;
        this.compartmentLabel = compartmentLabel;
        this.quantity = quantity;
        this.unit = unit;
        this.expiryDate = expiryDate;
        this.addedDate = addedDate;
        this.notes = notes;
    }
}