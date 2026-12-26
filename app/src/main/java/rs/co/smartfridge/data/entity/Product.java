package rs.co.smartfridge.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "products",
        foreignKeys = @ForeignKey(
                entity = Category.class,
                parentColumns = "id",
                childColumns = "category_id",
                onDelete = ForeignKey.RESTRICT
        ),
        indices = {@Index("category_id"), @Index(value = {"name"}, unique = true)}
)
public class Product {
    @PrimaryKey(autoGenerate = true)
    public int id;

    @NonNull
    public String name;

    @ColumnInfo(name = "category_id")
    public int categoryId;

    @NonNull
    @ColumnInfo(name = "default_unit")
    public String defaultUnit;

    @ColumnInfo(name = "image_uri")
    public String imageUri;

    public Product() {}

    @Ignore
    public Product(@NonNull String name, int categoryId, @NonNull String defaultUnit, String imageUri) {
        this.name = name;
        this.categoryId = categoryId;
        this.defaultUnit = defaultUnit;
        this.imageUri = imageUri;
    }
}