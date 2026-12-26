package rs.co.smartfridge;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.work.Data;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import com.google.android.material.navigation.NavigationView;

import java.util.ArrayList;
import java.util.List;

import rs.co.smartfridge.catalog.CatalogFragment;
import rs.co.smartfridge.data.entity.FridgeItemDisplay;
import rs.co.smartfridge.data.entity.ShoppingItemDisplay;
import rs.co.smartfridge.service.FridgeService;
import rs.co.smartfridge.service.ShoppingService;
import rs.co.smartfridge.ui.fridge.FridgeFragment;
import rs.co.smartfridge.ui.fridge.FridgesVisualFragment;
import rs.co.smartfridge.ui.meals.MealsFragment;
import rs.co.smartfridge.ui.planner.WeeklyPlanFragment;
import rs.co.smartfridge.ui.settings.SettingsFragment;
import rs.co.smartfridge.ui.shopping.ShoppingListFragment;
import rs.co.smartfridge.ui.stats.StatsFragment;
import rs.co.smartfridge.util.SettingsHelper;
import rs.co.smartfridge.worker.ExpiryCheckWorker;

public class MainActivity extends AppCompatActivity implements NavigationView.OnNavigationItemSelectedListener {

    private static final String STATE_CURRENT_NAV_ID = "state_current_nav_id";
    private static final String STATE_NAV_HISTORY = "state_nav_history";

    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private Toolbar toolbar;

    private TextView tvNavHeaderStatus;
    private TextView tvNavHeaderShopping;
    private List<FridgeItemDisplay> latestFridgeItems = new ArrayList<>();

    private FridgeService fridgeService;
    private ShoppingService shoppingService;

    private int currentNavId = R.id.nav_fridge;
    private ArrayList<Integer> navHistory = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        if (SettingsHelper.isPixelFontEnabled(this)) {
            setTheme(R.style.Theme_SmartFridge);
        } else {
            setTheme(R.style.Theme_SmartFridge_Standard);
        }
        SettingsHelper.applyThemeMode(this);
        if (SettingsHelper.isPixelFontEnabled(this)) {
            setTheme(R.style.Theme_SmartFridge);
        } else {
            setTheme(R.style.Theme_SmartFridge_Standard);
        }
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        drawerLayout = findViewById(R.id.drawer_layout);
        navigationView = findViewById(R.id.nav_view);
        navigationView.setItemIconTintList(null);
        if (SettingsHelper.isPixelFontEnabled(this)) {
            navigationView.setItemTextAppearance(R.style.TextAppearance_SmartFridge_NavItem);
        } else {
            navigationView.setItemTextAppearance(R.style.TextAppearance_SmartFridge_NavItem_Standard);
        }
        navigationView.setNavigationItemSelectedListener(this);

        View headerView = navigationView.getHeaderView(0);
        if (headerView != null) {
            tvNavHeaderStatus = headerView.findViewById(R.id.tvNavHeaderStatus);
            tvNavHeaderShopping = headerView.findViewById(R.id.tvNavHeaderShopping);
        }

        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(
                this, drawerLayout, toolbar,
                R.string.app_name, R.string.app_name);
        drawerLayout.addDrawerListener(toggle);
        toggle.syncState();

        if (savedInstanceState == null) {
            currentNavId = R.id.nav_fridge;
            navHistory.clear();
            navigateToMenuId(R.id.nav_fridge, false);
        } else {
            currentNavId = savedInstanceState.getInt(STATE_CURRENT_NAV_ID, R.id.nav_fridge);
            ArrayList<Integer> savedHist = savedInstanceState.getIntegerArrayList(STATE_NAV_HISTORY);
            if (savedHist != null) {
                navHistory = savedHist;
            }
            if (getSupportActionBar() != null) {
                getSupportActionBar().setTitle(getTitleForMenuId(currentNavId));
            }
            navigationView.setCheckedItem(currentNavId);
        }

        fridgeService = new FridgeService(this);
        shoppingService = new ShoppingService(this);

        setupBackNavigation();
        observeDrawerBadges();
        requestNotificationPermissionIfNeeded();
        SettingsHelper.applyWorkSchedule(this, false);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_CURRENT_NAV_ID, currentNavId);
        outState.putIntegerArrayList(STATE_NAV_HISTORY, navHistory);
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                    return;
                }

                if (getSupportFragmentManager().getBackStackEntryCount() > 0) {
                    getSupportFragmentManager().popBackStack();
                    return;
                }

                if (!navHistory.isEmpty()) {
                    int previousNavId = navHistory.remove(navHistory.size() - 1);
                    navigateToMenuId(previousNavId, false);
                    return;
                }

                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
            }
        });
    }

    private void observeDrawerBadges() {
        fridgeService.getAllFridgeItemsDisplay().observe(this, items -> {
            latestFridgeItems = items != null ? items : new ArrayList<>();
            refreshDrawerHeaderStatus();
        });

        shoppingService.getAllShoppingItemsDisplay().observe(this, items -> {
            int unboughtCount = 0;
            if (items != null) {
                for (ShoppingItemDisplay s : items) {
                    if (!s.isBought) unboughtCount++;
                }
            }

            if (tvNavHeaderShopping != null) {
                tvNavHeaderShopping.setText("Za kupovinu: " + unboughtCount + " stavki");
            }

            MenuItem shoppingMenuItem = navigationView.getMenu().findItem(R.id.nav_shopping);
            if (shoppingMenuItem != null) {
                String title = unboughtCount > 0
                        ? "Lista za kupovinu (" + unboughtCount + ")"
                        : "Lista za kupovinu";
                shoppingMenuItem.setTitle(title);
            }
        });
    }

    public void refreshDrawerHeaderStatus() {
        if (tvNavHeaderStatus == null || fridgeService == null) return;

        FridgeService.FridgeSummary summary = fridgeService.calculateFridgeSummary(
                latestFridgeItems,
                SettingsHelper.getWarningDays(this)
        );

        StringBuilder sb = new StringBuilder();
        sb.append("Ukupno: ").append(summary.total);
        if (summary.expiredCount > 0) {
            sb.append(" • ").append(summary.expiredCount).append(" isteklo");
        }
        if (summary.soonCount > 0) {
            sb.append(" • ").append(summary.soonCount).append(" uskoro");
        }
        if (summary.expiredCount == 0 && summary.soonCount == 0 && summary.total > 0) {
            sb.append(" • Sve sveže");
        }

        tvNavHeaderStatus.setText(sb.toString());
    }

    @Override
    public boolean onNavigationItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();

        if (id == R.id.nav_check_expiry) {
            Data input = new Data.Builder()
                    .putBoolean(ExpiryCheckWorker.KEY_MANUAL_TEST, true)
                    .build();
            OneTimeWorkRequest instantCheck = new OneTimeWorkRequest.Builder(ExpiryCheckWorker.class)
                    .setInputData(input)
                    .build();
            WorkManager.getInstance(this).enqueue(instantCheck);
            Toast.makeText(this, "Proveravam rokove u bazi...", Toast.LENGTH_SHORT).show();
            drawerLayout.closeDrawer(GravityCompat.START);
            return false;
        }

        navigateToMenuId(id, true);
        drawerLayout.closeDrawer(GravityCompat.START);
        return true;
    }

    private void navigateToMenuId(int menuId, boolean pushCurrentToHistory) {
        if (pushCurrentToHistory && menuId != currentNavId) {
            if (navHistory.isEmpty() || navHistory.get(navHistory.size() - 1) != currentNavId) {
                navHistory.add(currentNavId);
                if (navHistory.size() > 20) {
                    navHistory.remove(0);
                }
            }
        }

        Fragment target = createFragmentForMenuId(menuId);
        if (target == null) return;

        currentNavId = menuId;
        navigationView.setCheckedItem(menuId);
        openFragment(target, getTitleForMenuId(menuId));
    }

    private Fragment createFragmentForMenuId(int menuId) {
        if (menuId == R.id.nav_fridge) return new FridgeFragment();
        if (menuId == R.id.nav_fridges_map) return new FridgesVisualFragment();
        if (menuId == R.id.nav_shopping) return new ShoppingListFragment();
        if (menuId == R.id.nav_meals) return new MealsFragment();
        if (menuId == R.id.nav_planner) return new WeeklyPlanFragment();
        if (menuId == R.id.nav_catalog) return new CatalogFragment();
        if (menuId == R.id.nav_stats) return new StatsFragment();
        if (menuId == R.id.nav_settings) return new SettingsFragment();
        return null;
    }

    private String getTitleForMenuId(int menuId) {
        if (menuId == R.id.nav_fridge) return "Svi artikli";
        if (menuId == R.id.nav_fridges_map) return "Moji frižideri";
        if (menuId == R.id.nav_shopping) return "Lista za kupovinu";
        if (menuId == R.id.nav_meals) return "Moji obroci";
        if (menuId == R.id.nav_planner) return "Nedeljni planer";
        if (menuId == R.id.nav_catalog) return "Katalog i kategorije";
        if (menuId == R.id.nav_stats) return "Statistika potrošnje";
        if (menuId == R.id.nav_settings) return "Podešavanja";
        return "Smart Fridge";
    }

    public void openFragment(Fragment fragment, String title) {
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(title);
        }
        getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit();
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                        this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        101
                );
            }
        }
    }
}