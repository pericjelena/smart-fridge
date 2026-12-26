package rs.co.smartfridge.data.database;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.sqlite.db.SupportSQLiteDatabase;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import rs.co.smartfridge.data.dao.FridgeDao;
import rs.co.smartfridge.data.entity.Category;
import rs.co.smartfridge.data.entity.ConsumptionHistory;
import rs.co.smartfridge.data.entity.Fridge;
import rs.co.smartfridge.data.entity.FridgeItem;
import rs.co.smartfridge.data.entity.Meal;
import rs.co.smartfridge.data.entity.MealIngredient;
import rs.co.smartfridge.data.entity.Product;
import rs.co.smartfridge.data.entity.ShoppingListItem;
import rs.co.smartfridge.data.entity.WeeklyPlan;
import androidx.room.migration.Migration;
@Database(
        entities = {
                Category.class, Product.class, Fridge.class, FridgeItem.class,
                ShoppingListItem.class, Meal.class, MealIngredient.class,
                WeeklyPlan.class, ConsumptionHistory.class
        },
        version = 3,
        exportSchema = false
)
public abstract class AppDatabase extends RoomDatabase {

    public abstract FridgeDao fridgeDao();

    private static volatile AppDatabase INSTANCE;
    private static final Object SEED_LOCK = new Object();
    public static final ExecutorService databaseWriteExecutor = Executors.newFixedThreadPool(4);
    private static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE shopping_list_items ADD COLUMN from_weekly_plan INTEGER NOT NULL DEFAULT 0");
        }
    };
    public static AppDatabase getDatabase(final Context context) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    AppDatabase.class,
                                    "smart_fridge_db"
                            )
                            .addMigrations(MIGRATION_2_3)
                            .fallbackToDestructiveMigration()
                            .addCallback(roomCallback)
                            .build();
                }
            }
        }
        return INSTANCE;
    }

    private static final RoomDatabase.Callback roomCallback = new RoomDatabase.Callback() {
        @Override
        public void onOpen(@NonNull SupportSQLiteDatabase db) {
            super.onOpen(db);
            databaseWriteExecutor.execute(() -> {
                synchronized (SEED_LOCK) {
                    if (INSTANCE == null) return;
                    FridgeDao dao = INSTANCE.fridgeDao();

                    if (!dao.getAllCategoriesSync().isEmpty() || !dao.getAllFridgesSync().isEmpty()) {
                        return;
                    }

                    long fKombinovani = dao.insertFridge(new Fridge(
                            "Kuhinjski kombinovani",
                            Fridge.TYPE_COMBO_BOTTOM_FREEZER,
                            4, 3,
                            "Glavni frižider u kuhinji – 4 police gore, 3 fioke zamrzivača dole"
                    ));
                    long fSanducar = dao.insertFridge(new Fridge(
                            "Sandučar u špajzu",
                            Fridge.TYPE_CHEST_FREEZER,
                            2, 0,
                            "Horizontalni zamrzivač sandučar sa 2 velike pregrade"
                    ));
                    long fUspravni = dao.insertFridge(new Fridge(
                            "Uspravni zamrzivač",
                            Fridge.TYPE_UPRIGHT_FREEZER,
                            5, 0,
                            "Uspravni zamrzivač u podrumu sa 5 providnih fioka"
                    ));
                    long fDupli = dao.insertFridge(new Fridge(
                            "Dupli Side-by-Side",
                            Fridge.TYPE_SIDE_BY_SIDE_FREEZER_LEFT,
                            4, 4,
                            "Dvokrilni: levo zamrzivač (4 police), desno frižider (4 police)"
                    ));

                    long catVoce = dao.insertCategory(new Category("Voće i povrće", "ic_fruit"));
                    long catMlecno = dao.insertCategory(new Category("Mlečni proizvodi", "ic_dairy"));
                    long catMeso = dao.insertCategory(new Category("Meso i riba", "ic_meat"));
                    long catPice = dao.insertCategory(new Category("Piće", "ic_drink"));
                    long catZamrzivac = dao.insertCategory(new Category("Zamrzivač", "ic_freezer"));
                    dao.insertCategory(new Category("Ostalo", "ic_other"));

                    long pMleko = dao.insertProduct(new Product("Mleko 2.8%", (int) catMlecno, "L", null));
                    long pJabuke = dao.insertProduct(new Product("Jabuke", (int) catVoce, "kg", null));
                    long pPiletina = dao.insertProduct(new Product("Pileći file", (int) catMeso, "g", null));
                    long pSok = dao.insertProduct(new Product("Sok od pomorandže", (int) catPice, "L", null));
                    long pGrasak = dao.insertProduct(new Product("Smrznuti grašak", (int) catZamrzivac, "g", null));
                    long pSladoled = dao.insertProduct(new Product("Sladoled vanila", (int) catZamrzivac, "kom", null));

                    long now = System.currentTimeMillis();
                    long oneDay = 24L * 60 * 60 * 1000;

                    dao.insertFridgeItem(new FridgeItem((int) pMleko, (int) fKombinovani, "G1", "Frižider – Polica 1", 1.0, "L", now + 2 * oneDay, now - oneDay, "Otvoreno"));
                    dao.insertFridgeItem(new FridgeItem((int) pSok, (int) fKombinovani, "G2", "Frižider – Polica 2", 1.0, "L", now + 15 * oneDay, now, null));
                    dao.insertFridgeItem(new FridgeItem((int) pJabuke, (int) fKombinovani, "G4", "Frižider – Polica 4", 1.5, "kg", now + 8 * oneDay, now, null));
                    dao.insertFridgeItem(new FridgeItem((int) pGrasak, (int) fKombinovani, "D2", "Zamrzivač – Fioka 2", 450, "g", now + 45 * oneDay, now, null));

                    dao.insertFridgeItem(new FridgeItem((int) pPiletina, (int) fSanducar, "P1", "Pregrada 1", 500, "g", now - oneDay, now - 4 * oneDay, "Proveriti rok"));
                    dao.insertFridgeItem(new FridgeItem((int) pSladoled, (int) fUspravni, "Z1", "Fioka 1", 2, "kom", now + 30 * oneDay, now, null));
                    dao.insertFridgeItem(new FridgeItem((int) pMleko, (int) fDupli, "R2", "Desno (Frižider) – Polica 2", 2.0, "L", now + 6 * oneDay, now, "Neotvoreno"));
                }
            });
        }
    };
}