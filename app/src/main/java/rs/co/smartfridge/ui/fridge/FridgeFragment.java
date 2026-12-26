package rs.co.smartfridge.ui.fridge;

import android.app.AlertDialog;
import android.content.res.Configuration;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import rs.co.smartfridge.R;
import rs.co.smartfridge.data.entity.Category;
import rs.co.smartfridge.data.entity.FridgeItemDisplay;
import rs.co.smartfridge.service.FridgeService;
import rs.co.smartfridge.util.CategoryIconHelper;

public class FridgeFragment extends Fragment {

    private static final String STATE_CATEGORY_ID = "state_category_id";
    private static final String STATE_SORT_MODE = "state_sort_mode";
    private static final String STATE_SEARCH_QUERY = "state_search_query";

    private static final int SORT_EXPIRY_ASC = 0;
    private static final int SORT_NAME_ASC = 1;
    private static final int SORT_EXPIRY_DESC = 2;
    private static final int SORT_CATEGORY = 3;

    private FridgeService fridgeService;
    private FridgeAdapter adapter;
    private ChipGroup chipGroup;
    private TextView tvEmptyFridge;
    private Button btnSort;

    private List<FridgeItemDisplay> allFridgeItems = new ArrayList<>();
    private int selectedCategoryId = -1; // -1 = Sve kategorije
    private int sortMode = SORT_EXPIRY_ASC;
    private String searchQuery = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_fridge, container, false);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_CATEGORY_ID, selectedCategoryId);
        outState.putInt(STATE_SORT_MODE, sortMode);
        outState.putString(STATE_SEARCH_QUERY, searchQuery);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (savedInstanceState != null) {
            selectedCategoryId = savedInstanceState.getInt(STATE_CATEGORY_ID, -1);
            sortMode = savedInstanceState.getInt(STATE_SORT_MODE, SORT_EXPIRY_ASC);
            searchQuery = savedInstanceState.getString(STATE_SEARCH_QUERY, "");
        }

        fridgeService = new FridgeService(requireContext());
        chipGroup = view.findViewById(R.id.chipGroupCategories);
        tvEmptyFridge = view.findViewById(R.id.tvEmptyFridge);
        btnSort = view.findViewById(R.id.btnSortFridge);
        EditText etSearch = view.findViewById(R.id.etSearchFridge);
        RecyclerView recyclerView = view.findViewById(R.id.recyclerFridge);

        int orientation = getResources().getConfiguration().orientation;
        int spanCount = (orientation == Configuration.ORIENTATION_LANDSCAPE) ? 2 : 1;
        recyclerView.setLayoutManager(new GridLayoutManager(requireContext(), spanCount));

        adapter = new FridgeAdapter(item -> {
            requireActivity().getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragment_container, ProductDetailFragment.newInstance(item.fridgeItemId))
                    .addToBackStack(null)
                    .commit();
        });
        recyclerView.setAdapter(adapter);

        etSearch.setText(searchQuery);
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s != null ? s.toString().trim() : "";
                applyFilterAndSort();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        updateSortButtonLabel();
        btnSort.setOnClickListener(v -> showSortDialog());

        loadCategoriesAndChips();
        fridgeService.getAllFridgeItemsDisplay().observe(getViewLifecycleOwner(), items -> {
            allFridgeItems = items != null ? items : new ArrayList<>();
            applyFilterAndSort();
        });

        FloatingActionButton fab = view.findViewById(R.id.fabAddFridgeItem);
        fab.setOnClickListener(v -> {
            requireActivity().getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragment_container, new AddFridgeItemFragment())
                    .addToBackStack(null)
                    .commit();
        });
    }

    private void loadCategoriesAndChips() {
        fridgeService.getAllCategories().observe(getViewLifecycleOwner(), categories -> {
            chipGroup.removeAllViews();

            Chip chipAll = new Chip(requireContext());
            chipAll.setText("Sve");
            chipAll.setCheckable(true);
            chipAll.setChecked(selectedCategoryId == -1);
            chipAll.setOnClickListener(v -> {
                selectedCategoryId = -1;
                applyFilterAndSort();
            });
            chipGroup.addView(chipAll);

            if (categories != null) {
                for (Category cat : categories) {
                    Chip chip = new Chip(requireContext());
                    chip.setText(cat.name);
                    CategoryIconHelper.applyCategoryIconToChip(requireContext(), chip, cat.iconName);
                    chip.setCheckable(true);
                    chip.setChecked(selectedCategoryId == cat.id);
                    chip.setOnClickListener(v -> {
                        selectedCategoryId = cat.id;
                        applyFilterAndSort();
                    });
                    chipGroup.addView(chip);
                }
            }
        });
    }

    private void showSortDialog() {
        String[] options = {
                "Po roku trajanja (najhitnije prvo)",
                "Abecedno (A–Z)",
                "Po roku trajanja (najsvežije prvo)",
                "Po sekciji (A–Z)"
        };

        new AlertDialog.Builder(requireContext())
                .setTitle("Sortiraj namirnice")
                .setSingleChoiceItems(options, sortMode, (dialog, which) -> {
                    sortMode = which;
                    updateSortButtonLabel();
                    applyFilterAndSort();
                    dialog.dismiss();
                })
                .setNegativeButton("Otkaži", null)
                .show();
    }

    private void updateSortButtonLabel() {
        switch (sortMode) {
            case SORT_NAME_ASC:
                btnSort.setText("A–Z");
                break;
            case SORT_EXPIRY_DESC:
                btnSort.setText("Najsvežije");
                break;
            case SORT_CATEGORY:
                btnSort.setText("Sekcija");
                break;
            default:
                btnSort.setText("Po roku");
                break;
        }
    }

    private void applyFilterAndSort() {
        List<FridgeItemDisplay> filtered = new ArrayList<>();
        String q = searchQuery.toLowerCase(Locale.ROOT);

        for (FridgeItemDisplay item : allFridgeItems) {
            boolean matchesCategory = (selectedCategoryId == -1) || (item.categoryId == selectedCategoryId);
            boolean matchesQuery = q.isEmpty()
                    || (item.productName != null && item.productName.toLowerCase(Locale.ROOT).contains(q))
                    || (item.categoryName != null && item.categoryName.toLowerCase(Locale.ROOT).contains(q));

            if (matchesCategory && matchesQuery) {
                filtered.add(item);
            }
        }

        Collections.sort(filtered, (a, b) -> {
            switch (sortMode) {
                case SORT_NAME_ASC:
                    return a.productName.compareToIgnoreCase(b.productName);
                case SORT_EXPIRY_DESC:
                    return Long.compare(b.expiryDate, a.expiryDate);
                case SORT_CATEGORY:
                    int cmp = a.categoryName.compareToIgnoreCase(b.categoryName);
                    return cmp != 0 ? cmp : Long.compare(a.expiryDate, b.expiryDate);
                default:
                    return Long.compare(a.expiryDate, b.expiryDate);
            }
        });

        adapter.setItems(filtered);
        tvEmptyFridge.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }
}