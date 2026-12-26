package rs.co.smartfridge.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "consumption_history",
        foreignKeys = @ForeignKey(entity = Product.class, parentColumns = "id", childColumns = "product_id", onDelete = ForeignKey.SET_NULL),
        indices = {@Index("product_id")}
)
public class ConsumptionHistory {
    @PrimaryKey(autoGenerate = true)
    public int id;

    @ColumnInfo(name = "product_id")
    public Integer productId;

    public double quantity;

    @NonNull
    public String unit;

    @NonNull
    public String status;

    @ColumnInfo(name = "action_date")
    public long actionDate;

    public ConsumptionHistory() {}

    @Ignore
    public ConsumptionHistory(Integer productId, double quantity, @NonNull String unit, @NonNull String status, long actionDate) {
        this.productId = productId;
        this.quantity = quantity;
        this.unit = unit;
        this.status = status;
        this.actionDate = actionDate;
    }
}