package rs.co.smartfridge.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "meals")
public class Meal {
    @PrimaryKey(autoGenerate = true)
    public int id;

    @NonNull
    public String name;

    public String description;

    @ColumnInfo(name = "image_uri")
    public String imageUri;

    public Meal() {}

    @Ignore
    public Meal(@NonNull String name, String description, String imageUri) {
        this.name = name;
        this.description = description;
        this.imageUri = imageUri;
    }
}
