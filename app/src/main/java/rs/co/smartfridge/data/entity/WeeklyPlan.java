package rs.co.smartfridge.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "weekly_plan",
        foreignKeys = @ForeignKey(entity = Meal.class, parentColumns = "id", childColumns = "meal_id", onDelete = ForeignKey.CASCADE),
        indices = {@Index("meal_id")}
)
public class WeeklyPlan {
    @PrimaryKey(autoGenerate = true)
    public int id;

    @ColumnInfo(name = "meal_id")
    public int mealId;

    @ColumnInfo(name = "plan_date")
    public long planDate;

    @NonNull
    @ColumnInfo(name = "meal_type")
    public String mealType;

    public WeeklyPlan() {}

    @Ignore
    public WeeklyPlan(int mealId, long planDate, @NonNull String mealType) {
        this.mealId = mealId;
        this.planDate = planDate;
        this.mealType = mealType;
    }
}