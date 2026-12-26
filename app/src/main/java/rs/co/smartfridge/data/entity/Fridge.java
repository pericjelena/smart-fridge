package rs.co.smartfridge.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "fridges")
public class Fridge {

    public static final String TYPE_FRIDGE_ONLY = "FRIDGE_ONLY";
    public static final String TYPE_CHEST_FREEZER = "CHEST_FREEZER";
    public static final String TYPE_UPRIGHT_FREEZER = "UPRIGHT_FREEZER";
    public static final String TYPE_COMBO_BOTTOM_FREEZER = "COMBO_BOTTOM_FREEZER"; // Top fridge, bottom freezer
    public static final String TYPE_COMBO_TOP_FREEZER = "COMBO_TOP_FREEZER"; // Top freezer, bottom fridge
    public static final String TYPE_SIDE_BY_SIDE_FREEZER_LEFT = "SIDE_BY_SIDE_FREEZER_LEFT"; // Left freezer, right fridge
    public static final String TYPE_SIDE_BY_SIDE_FRIDGE_LEFT = "SIDE_BY_SIDE_FRIDGE_LEFT"; // Left fridge, right freezer

    @PrimaryKey(autoGenerate = true)
    public int id;

    @NonNull
    public String name;

    @NonNull
    public String type;

    // Fridge only: shelves | Chest freezer: compartments
    // | Upright freezer: drawers | Combo: top section | Side-by-side: left section
    @ColumnInfo(name = "primary_count")
    public int primaryCount;

    // Combo: bottom section | Side-by-side: right section | others: 0
    @ColumnInfo(name = "secondary_count")
    public int secondaryCount;

    public String description;

    public Fridge() {}

    @Ignore
    public Fridge(@NonNull String name, @NonNull String type, int primaryCount, int secondaryCount, String description) {
        this.name = name;
        this.type = type;
        this.primaryCount = primaryCount;
        this.secondaryCount = secondaryCount;
        this.description = description;
    }
}