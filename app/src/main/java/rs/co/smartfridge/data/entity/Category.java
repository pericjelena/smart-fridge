package rs.co.smartfridge.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "categories", indices = {@Index(value = {"name"}, unique = true)})
public class Category {
    @PrimaryKey(autoGenerate = true)
    public int id;

    @NonNull
    public String name;

    public String iconName;

    public Category() {}

    @Ignore
    public Category(@NonNull String name, String iconName) {
        this.name = name;
        this.iconName = iconName;
    }
}