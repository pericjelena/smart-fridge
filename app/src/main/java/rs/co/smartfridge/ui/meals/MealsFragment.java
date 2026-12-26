package rs.co.smartfridge.ui.meals;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Filter;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import rs.co.smartfridge.R;
import rs.co.smartfridge.data.entity.Category;
import rs.co.smartfridge.data.entity.FridgeItem;
import rs.co.smartfridge.data.entity.Meal;
import rs.co.smartfridge.data.entity.MealIngredientDisplay;
import rs.co.smartfridge.data.entity.Product;
import rs.co.smartfridge.service.MealPlanService;
import rs.co.smartfridge.util.UnitHelper;

public class MealsFragment extends Fragment {

    private static final String STATE_SEARCH_QUERY = "meal_search_query";

    private MealPlanService mealPlanService;
    private MealsAdapter adapter;
    private LinearLayout layoutEmptyMeals;
    private TextView tvEmptyMealSearch;

    private List<Meal> latestMeals = new ArrayList<>();
    private List<MealIngredientDisplay> latestIngredients = new ArrayList<>();
    private List<FridgeItem> latestFridgeItems = new ArrayList<>();
    private List<Product> allProducts = new ArrayList<>();
    private List<Category> allCategories = new ArrayList<>();
    private String currentSearchQuery = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_meals, container, false);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_SEARCH_QUERY, currentSearchQuery);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (savedInstanceState != null) {
            currentSearchQuery = savedInstanceState.getString(STATE_SEARCH_QUERY, "");
        }

        mealPlanService = new MealPlanService(requireContext());
        layoutEmptyMeals = view.findViewById(R.id.layoutEmptyMeals);
        tvEmptyMealSearch = view.findViewById(R.id.tvEmptyMealSearch);
        EditText etSearchMeals = view.findViewById(R.id.etSearchMeals);
        ImageButton btnClearSearch = view.findViewById(R.id.btnClearMealSearch);
        Button btnSeed = view.findViewById(R.id.btnSeedSampleMeals);
        FloatingActionButton fabAddMeal = view.findViewById(R.id.fabAddMeal);
        RecyclerView recyclerView = view.findViewById(R.id.recyclerMeals);

        if (!currentSearchQuery.isEmpty()) {
            etSearchMeals.setText(currentSearchQuery);
            etSearchMeals.setSelection(currentSearchQuery.length());
            btnClearSearch.setVisibility(View.VISIBLE);
        }

        etSearchMeals.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                currentSearchQuery = s != null ? s.toString().trim() : "";
                btnClearSearch.setVisibility(currentSearchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                rebuildUiList();
            }
        });

        btnClearSearch.setOnClickListener(v -> etSearchMeals.setText(""));

        int orientation = getResources().getConfiguration().orientation;
        int spanCount = (orientation == Configuration.ORIENTATION_LANDSCAPE) ? 2 : 1;
        recyclerView.setLayoutManager(new GridLayoutManager(requireContext(), spanCount));

        adapter = new MealsAdapter(new MealsAdapter.OnMealActionListener() {
            @Override
            public void onViewMeal(MealsAdapter.MealUiModel model) {
                showMealDetailsDialog(model);
            }

            @Override
            public void onAddMissingToBuy(MealsAdapter.MealUiModel model) {
                addMissingIngredientsToShoppingList(model.missingIngredients);
            }

            @Override
            public void onEditMeal(Meal meal) {
                showMealDialog(meal);
            }

            @Override
            public void onDeleteMeal(Meal meal) {
                new AlertDialog.Builder(requireContext())
                        .setTitle("Obriši obrok")
                        .setMessage("Da li želite da obrišete \"" + meal.name + "\"?")
                        .setPositiveButton("Obriši", (d, w) ->
                                mealPlanService.deleteMeal(meal.id, () -> {
                                    if (!isAdded()) return;
                                    Toast.makeText(requireContext(), "Obrok obrisan.", Toast.LENGTH_SHORT).show();
                                }))
                        .setNegativeButton("Otkaži", null)
                        .show();
            }
        });
        recyclerView.setAdapter(adapter);

        mealPlanService.getAllMeals().observe(getViewLifecycleOwner(), meals -> {
            latestMeals = meals != null ? meals : new ArrayList<>();
            rebuildUiList();
        });

        mealPlanService.getAllMealIngredientsDisplay().observe(getViewLifecycleOwner(), ingredients -> {
            latestIngredients = ingredients != null ? ingredients : new ArrayList<>();
            rebuildUiList();
        });

        mealPlanService.getAllFridgeItems().observe(getViewLifecycleOwner(), fridgeItems -> {
            latestFridgeItems = fridgeItems != null ? fridgeItems : new ArrayList<>();
            rebuildUiList();
        });

        mealPlanService.getAllProducts().observe(getViewLifecycleOwner(), products ->
                allProducts = products != null ? products : new ArrayList<>());

        mealPlanService.getAllCategories().observe(getViewLifecycleOwner(), categories ->
                allCategories = categories != null ? categories : new ArrayList<>());

        fabAddMeal.setOnClickListener(v -> showMealDialog(null));
        btnSeed.setOnClickListener(v -> seedSampleMeals());
    }

    private void rebuildUiList() {
        long todayStart = mealPlanService.getTodayStartMillis();
        String queryLower = currentSearchQuery.toLowerCase(Locale.ROOT);
        List<MealsAdapter.MealUiModel> models = new ArrayList<>();

        for (Meal meal : latestMeals) {
            List<MealIngredientDisplay> mealIngs = new ArrayList<>();
            for (MealIngredientDisplay ing : latestIngredients) {
                if (ing.mealId == meal.id) mealIngs.add(ing);
            }

            if (!queryLower.isEmpty()) {
                boolean matches = meal.name.toLowerCase(Locale.ROOT).contains(queryLower)
                        || (meal.description != null && meal.description.toLowerCase(Locale.ROOT).contains(queryLower));
                if (!matches) {
                    for (MealIngredientDisplay ing : mealIngs) {
                        if (ing.productName != null && ing.productName.toLowerCase(Locale.ROOT).contains(queryLower)) {
                            matches = true;
                            break;
                        }
                    }
                }
                if (!matches) continue;
            }

            StringBuilder summary = new StringBuilder("Sastojci: ");
            List<MealsAdapter.MissingIngredient> missingList = new ArrayList<>();

            if (mealIngs.isEmpty()) {
                summary.append("Nisu dodati");
            } else {
                for (int i = 0; i < mealIngs.size(); i++) {
                    MealIngredientDisplay ing = mealIngs.get(i);
                    if (i > 0) summary.append(", ");
                    summary.append(ing.productName)
                            .append(" (")
                            .append(UnitHelper.formatQuantity(ing.requiredQuantity))
                            .append(" ")
                            .append(ing.unit)
                            .append(")");

                    double availableInRequiredUnit = 0;
                    for (FridgeItem f : latestFridgeItems) {
                        if (f.expiryDate < todayStart) continue;
                        if (f.productId == ing.productId) {
                            double conv = UnitHelper.convert(f.quantity, f.unit, ing.unit);
                            if (conv > 0) {
                                availableInRequiredUnit += conv;
                            }
                        }
                    }

                    double deficit = ing.requiredQuantity - availableInRequiredUnit;
                    if (deficit > 0.001) {
                        missingList.add(new MealsAdapter.MissingIngredient(
                                ing.productId, ing.productName, deficit, ing.unit));
                    }
                }
            }

            models.add(new MealsAdapter.MealUiModel(meal, summary.toString(), mealIngs.size(), missingList));
        }

        if (latestMeals.isEmpty()) {
            layoutEmptyMeals.setVisibility(View.VISIBLE);
            tvEmptyMealSearch.setVisibility(View.GONE);
        } else if (models.isEmpty()) {
            layoutEmptyMeals.setVisibility(View.GONE);
            tvEmptyMealSearch.setVisibility(View.VISIBLE);
        } else {
            layoutEmptyMeals.setVisibility(View.GONE);
            tvEmptyMealSearch.setVisibility(View.GONE);
        }

        adapter.setItems(models);
    }

    private void addMissingIngredientsToShoppingList(List<MealsAdapter.MissingIngredient> missing) {
        if (missing == null || missing.isEmpty()) return;

        List<MealPlanService.MissingIngredientInput> inputs = new ArrayList<>();
        for (MealsAdapter.MissingIngredient m : missing) {
            inputs.add(new MealPlanService.MissingIngredientInput(
                    m.productId, m.missingQuantity, m.unit));
        }

        mealPlanService.addMissingIngredientsToShoppingList(inputs, (addedCount, mergedCount) -> {
            if (!isAdded()) return;
            final String msg;
            if (addedCount > 0 && mergedCount > 0) {
                msg = "To-Buy lista ažurirana (dodato: " + addedCount + ", spojeno: " + mergedCount + ")";
            } else if (mergedCount > 0) {
                msg = "Količine spojene na To-Buy listi (" + mergedCount + " sastojaka)!";
            } else {
                msg = "Dodato na To-Buy listu: " + addedCount + " sastojaka!";
            }
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
        });
    }

    private String normalizeName(String raw) {
        if (raw == null) return "";
        return raw.trim().replaceAll("\\s+", " ");
    }

    private List<String> getRelatedUnits(String defaultUnit) {
        if (defaultUnit == null || defaultUnit.trim().isEmpty()) {
            return new ArrayList<>(Arrays.asList(getResources().getStringArray(R.array.units_array)));
        }
        String u = defaultUnit.trim().toLowerCase(Locale.ROOT);
        if (u.equals("g") || u.equals("kg")) {
            return Arrays.asList("g", "kg");
        }
        if (u.equals("ml") || u.equals("l")) {
            return Arrays.asList("ml", "L");
        }
        return Arrays.asList(defaultUnit);
    }

    @Nullable
    private Product findProductByNameIgnoreCase(String name) {
        String normalized = normalizeName(name);
        if (normalized.isEmpty()) return null;
        for (Product p : allProducts) {
            if (normalizeName(p.name).equalsIgnoreCase(normalized)) {
                return p;
            }
        }
        return null;
    }

    private void showMealDialog(@Nullable Meal existingMeal) {
        if (allCategories.isEmpty()) {
            Toast.makeText(requireContext(), "Prvo dodajte bar jednu sekciju hrane u Katalogu.", Toast.LENGTH_SHORT).show();
            return;
        }

        boolean isEdit = existingMeal != null;
        List<String> allUnitsList = Arrays.asList(getResources().getStringArray(R.array.units_array));

        ScrollView scroll = new ScrollView(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(40, 24, 40, 12);
        scroll.addView(root);

        EditText etMealName = new EditText(requireContext());
        etMealName.setHint("Naziv obroka (npr. Palačinke)");
        if (isEdit) etMealName.setText(existingMeal.name);
        root.addView(etMealName);

        EditText etDesc = new EditText(requireContext());
        etDesc.setHint("Opis / priprema (obavezno)");
        if (isEdit && existingMeal.description != null) etDesc.setText(existingMeal.description);
        root.addView(etDesc);

        TextView tvSection = new TextView(requireContext());
        tvSection.setText("Dodaj sastojak (iz kataloga ili novi):");
        tvSection.setPadding(0, 24, 0, 6);
        tvSection.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(tvSection);

        AutoCompleteTextView etIngredientSearch = new AutoCompleteTextView(requireContext());
        etIngredientSearch.setHint("Pretraži ili upiši novi sastojak...");
        etIngredientSearch.setThreshold(1);
        ProductSuggestionAdapter suggestionAdapter = new ProductSuggestionAdapter(requireContext(), allProducts, allCategories);
        etIngredientSearch.setAdapter(suggestionAdapter);
        root.addView(etIngredientSearch);

        TextView tvUnitHint = new TextView(requireContext());
        tvUnitHint.setTextSize(12f);
        tvUnitHint.setTextColor(Color.parseColor("#666666"));
        tvUnitHint.setPadding(0, 4, 0, 8);
        tvUnitHint.setVisibility(View.GONE);
        root.addView(tvUnitHint);

        LinearLayout layoutNewCategory = new LinearLayout(requireContext());
        layoutNewCategory.setOrientation(LinearLayout.VERTICAL);
        layoutNewCategory.setVisibility(View.GONE);

        TextView tvCatLbl = new TextView(requireContext());
        tvCatLbl.setText("Sekcija za novi proizvod u katalogu:");
        tvCatLbl.setTextSize(13f);
        tvCatLbl.setPadding(0, 4, 0, 2);
        layoutNewCategory.addView(tvCatLbl);

        Spinner spinnerNewCategory = new Spinner(requireContext());
        List<String> catNames = new ArrayList<>();
        for (Category c : allCategories) catNames.add(c.name);
        spinnerNewCategory.setAdapter(new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, catNames));
        layoutNewCategory.addView(spinnerNewCategory);
        root.addView(layoutNewCategory);

        LinearLayout qtyRow = new LinearLayout(requireContext());
        qtyRow.setOrientation(LinearLayout.HORIZONTAL);
        qtyRow.setGravity(Gravity.CENTER_VERTICAL);

        EditText etQty = new EditText(requireContext());
        etQty.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        etQty.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etQty.setHint("Količina (npr. 500)");
        qtyRow.addView(etQty);

        Spinner spinnerUnit = new Spinner(requireContext());
        qtyRow.addView(spinnerUnit);
        root.addView(qtyRow);

        final Product[] matchedProduct = {null};
        final Integer[] lastMatchedId = {null};

        Runnable applyAllUnits = () -> {
            if (lastMatchedId[0] != null || spinnerUnit.getAdapter() == null) {
                spinnerUnit.setAdapter(new ArrayAdapter<>(
                        requireContext(), android.R.layout.simple_spinner_dropdown_item, allUnitsList));
                lastMatchedId[0] = null;
            }
        };

        Runnable applyMatchedProductUi = () -> {
            Product p = matchedProduct[0];
            if (p != null) {
                layoutNewCategory.setVisibility(View.GONE);
                List<String> related = getRelatedUnits(p.defaultUnit);
                if (lastMatchedId[0] == null || lastMatchedId[0] != p.id) {
                    spinnerUnit.setAdapter(new ArrayAdapter<>(
                            requireContext(), android.R.layout.simple_spinner_dropdown_item, related));
                    for (int i = 0; i < related.size(); i++) {
                        if (related.get(i).equalsIgnoreCase(p.defaultUnit)) {
                            spinnerUnit.setSelection(i);
                            break;
                        }
                    }
                    lastMatchedId[0] = p.id;
                }
                tvUnitHint.setVisibility(View.VISIBLE);
                tvUnitHint.setTextColor(Color.parseColor("#2E7D32"));
                if (related.size() > 1) {
                    tvUnitHint.setText("Iz kataloga • dozvoljene srodne jedinice: " + String.join(" / ", related));
                } else {
                    tvUnitHint.setText("Iz kataloga • jedinica mere: " + p.defaultUnit);
                }
            } else {
                applyAllUnits.run();
                String typed = normalizeName(etIngredientSearch.getText().toString());
                if (typed.isEmpty()) {
                    layoutNewCategory.setVisibility(View.GONE);
                    tvUnitHint.setVisibility(View.GONE);
                } else {
                    layoutNewCategory.setVisibility(View.VISIBLE);
                    tvUnitHint.setVisibility(View.VISIBLE);
                    tvUnitHint.setTextColor(Color.parseColor("#1565C0"));
                    tvUnitHint.setText("Novi proizvod — biće automatski dodat u katalog");
                }
            }
        };

        applyAllUnits.run();

        etIngredientSearch.setOnItemClickListener((parent, v, position, id) -> {
            Product chosen = suggestionAdapter.getItem(position);
            matchedProduct[0] = chosen;
            applyMatchedProductUi.run();
        });

        etIngredientSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                matchedProduct[0] = findProductByNameIgnoreCase(s.toString());
                applyMatchedProductUi.run();
            }
        });

        Button btnAddIngredient = new Button(requireContext());
        btnAddIngredient.setText("+ Dodaj sastojak u recept");
        btnAddIngredient.setAllCaps(false);
        root.addView(btnAddIngredient);

        TextView tvListHeader = new TextView(requireContext());
        tvListHeader.setText("Dodati sastojci:");
        tvListHeader.setTypeface(null, android.graphics.Typeface.BOLD);
        tvListHeader.setPadding(0, 16, 0, 6);
        root.addView(tvListHeader);

        LinearLayout ingredientsContainer = new LinearLayout(requireContext());
        ingredientsContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(ingredientsContainer);

        List<MealPlanService.DraftIngredient> draftList = new ArrayList<>();
        if (isEdit) {
            for (MealIngredientDisplay ing : latestIngredients) {
                if (ing.mealId == existingMeal.id) {
                    draftList.add(new MealPlanService.DraftIngredient(
                            ing.productId, ing.productName, allCategories.get(0).id, ing.requiredQuantity, ing.unit));
                }
            }
        }

        Runnable[] renderDraftListRef = new Runnable[1];
        renderDraftListRef[0] = () -> {
            ingredientsContainer.removeAllViews();
            if (draftList.isEmpty()) {
                TextView tvNone = new TextView(requireContext());
                tvNone.setText("(još nema dodatih sastojaka)");
                tvNone.setTextColor(Color.parseColor("#777777"));
                ingredientsContainer.addView(tvNone);
                return;
            }
            for (int i = 0; i < draftList.size(); i++) {
                final int index = i;
                MealPlanService.DraftIngredient d = draftList.get(i);

                LinearLayout row = new LinearLayout(requireContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, 4, 0, 4);

                TextView tvItem = new TextView(requireContext());
                tvItem.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                String tag = (d.productId == -1) ? " [nov]" : "";
                tvItem.setText("• " + d.productName + tag + " — "
                        + UnitHelper.formatQuantity(d.quantity) + " " + d.unit);
                tvItem.setTextSize(14f);
                row.addView(tvItem);

                TextView btnRemoveIng = new TextView(requireContext());
                btnRemoveIng.setText("✕");
                btnRemoveIng.setTextColor(Color.parseColor("#C62828"));
                btnRemoveIng.setTextSize(16f);
                btnRemoveIng.setPadding(24, 6, 12, 6);
                btnRemoveIng.setOnClickListener(v -> {
                    draftList.remove(index);
                    renderDraftListRef[0].run();
                });
                row.addView(btnRemoveIng);

                ingredientsContainer.addView(row);
            }
        };
        renderDraftListRef[0].run();

        btnAddIngredient.setOnClickListener(v -> {
            String ingName = normalizeName(etIngredientSearch.getText().toString());
            if (ingName.isEmpty()) {
                etIngredientSearch.setError("Unesite ili izaberite sastojak!");
                etIngredientSearch.requestFocus();
                return;
            }

            String qtyStr = etQty.getText().toString().trim().replace(",", ".");
            double qty;
            try {
                qty = Double.parseDouble(qtyStr);
                if (qty <= 0) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                etQty.setError("Unesite količinu veću od 0!");
                etQty.requestFocus();
                return;
            }

            Product existingProd = findProductByNameIgnoreCase(ingName);
            int prodId = (existingProd != null) ? existingProd.id : -1;
            String finalProdName = (existingProd != null) ? existingProd.name : ingName;
            int catId = allCategories.get(spinnerNewCategory.getSelectedItemPosition()).id;
            String unit = String.valueOf(spinnerUnit.getSelectedItem());

            for (int i = 0; i < draftList.size(); i++) {
                MealPlanService.DraftIngredient d = draftList.get(i);
                boolean sameId = prodId != -1 && d.productId == prodId;
                boolean sameName = normalizeName(d.productName).equalsIgnoreCase(finalProdName);
                if (sameId || sameName) {
                    draftList.remove(i);
                    break;
                }
            }

            draftList.add(new MealPlanService.DraftIngredient(prodId, finalProdName, catId, qty, unit));
            renderDraftListRef[0].run();

            etIngredientSearch.setText("");
            etQty.setText("");
            matchedProduct[0] = null;
            applyMatchedProductUi.run();
        });

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(isEdit ? "Izmeni obrok" : "Kreiraj novi obrok")
                .setView(scroll)
                .setPositiveButton(isEdit ? "Sačuvaj izmene" : "Sačuvaj obrok", null)
                .setNegativeButton("Otkaži", null)
                .create();

        dialog.show();

        Button btnSave = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        btnSave.setOnClickListener(v -> {
            String mealName = normalizeName(etMealName.getText().toString());
            String desc = etDesc.getText().toString().trim();

            if (mealName.isEmpty()) {
                etMealName.setError("Obavezno polje — unesite naziv obroka!");
                etMealName.requestFocus();
                Toast.makeText(requireContext(), "Unesite naziv obroka!", Toast.LENGTH_SHORT).show();
                return;
            }

            if (desc.isEmpty()) {
                etDesc.setError("Obavezno polje — unesite opis / pripremu!");
                etDesc.requestFocus();
                Toast.makeText(requireContext(), "Unesite opis obroka!", Toast.LENGTH_SHORT).show();
                return;
            }

            for (Meal m : latestMeals) {
                if ((!isEdit || m.id != existingMeal.id)
                        && normalizeName(m.name).equalsIgnoreCase(mealName)) {
                    etMealName.setError("Obrok \"" + m.name + "\" već postoji!");
                    etMealName.requestFocus();
                    Toast.makeText(requireContext(), "Obrok \"" + m.name + "\" već postoji!", Toast.LENGTH_SHORT).show();
                    return;
                }
            }

            if (draftList.isEmpty()) {
                Toast.makeText(requireContext(), "Dodajte bar jedan sastojak klikom na + Dodaj sastojak.", Toast.LENGTH_SHORT).show();
                return;
            }

            Integer existingMealId = isEdit ? existingMeal.id : null;
            btnSave.setEnabled(false);

            mealPlanService.saveMeal(existingMealId, mealName, desc, draftList, allProducts, () -> {
                if (!isAdded()) return;
                btnSave.setEnabled(true);
                dialog.dismiss();
                Toast.makeText(requireContext(),
                        isEdit ? "Obrok \"" + mealName + "\" ažuriran!"
                                : "Obrok \"" + mealName + "\" sačuvan!",
                        Toast.LENGTH_SHORT).show();
            });
        });
    }

    private void showMealDetailsDialog(MealsAdapter.MealUiModel model) {
        StringBuilder content = new StringBuilder();

        if (model.meal.description != null && !model.meal.description.trim().isEmpty()) {
            content.append("Priprema / opis:\n")
                    .append(model.meal.description.trim())
                    .append("\n\n");
        } else {
            content.append("Priprema / opis:\nNema unetog opisa recepta.\n\n");
        }

        content.append(model.ingredientsSummary);

        if (!model.missingIngredients.isEmpty()) {
            content.append("\n\nNedostaje u frižideru (važeće):\n");
            for (MealsAdapter.MissingIngredient m : model.missingIngredients) {
                content.append("• ").append(m.productName)
                        .append(" (").append(UnitHelper.formatQuantity(m.missingQuantity))
                        .append(" ").append(m.unit).append(")\n");
            }
        } else if (model.totalIngredients > 0) {
            content.append("\n\n✓ Imaš sve potrebne sastojke u frižideru.");
        }

        new AlertDialog.Builder(requireContext())
                .setTitle(model.meal.name)
                .setMessage(content.toString().trim())
                .setPositiveButton("Zatvori", null)
                .setNeutralButton("Izmeni", (d, w) -> showMealDialog(model.meal))
                .show();
    }

    private void seedSampleMeals() {
        if (allCategories.isEmpty()) {
            Toast.makeText(requireContext(), "Prvo dodajte bar jednu sekciju hrane u Katalogu.", Toast.LENGTH_SHORT).show();
            return;
        }
        int defaultCatId = allCategories.get(0).id;

        mealPlanService.seedSampleMeals(defaultCatId, () -> {
            if (!isAdded()) return;
            Toast.makeText(requireContext(), "Ubačena 2 primera obroka!", Toast.LENGTH_SHORT).show();
        });
    }

    private static class ProductSuggestionAdapter extends ArrayAdapter<Product> {
        private final List<Product> originalList;
        private final List<Product> filteredList = new ArrayList<>();
        private final List<Category> categories;

        ProductSuggestionAdapter(@NonNull Context context, List<Product> products, List<Category> categories) {
            super(context, android.R.layout.simple_dropdown_item_1line);
            this.originalList = products != null ? new ArrayList<>(products) : new ArrayList<>();
            this.filteredList.addAll(this.originalList);
            this.categories = categories != null ? categories : new ArrayList<>();
        }

        @Override
        public int getCount() {
            return filteredList.size();
        }

        @Nullable
        @Override
        public Product getItem(int position) {
            return filteredList.get(position);
        }

        @NonNull
        @Override
        public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
            View v = super.getView(position, convertView, parent);
            TextView tv = (TextView) v;
            Product p = getItem(position);
            if (p != null) {
                String catName = "";
                for (Category c : categories) {
                    if (c.id == p.categoryId) {
                        catName = c.name;
                        break;
                    }
                }
                String label = catName.isEmpty()
                        ? p.name + " (" + p.defaultUnit + ")"
                        : p.name + " — " + catName + " (" + p.defaultUnit + ")";
                tv.setText(label);
            }
            return v;
        }

        @NonNull
        @Override
        public Filter getFilter() {
            return new Filter() {
                @Override
                protected FilterResults performFiltering(CharSequence constraint) {
                    FilterResults results = new FilterResults();
                    List<Product> matches = new ArrayList<>();
                    if (constraint == null || constraint.toString().trim().isEmpty()) {
                        matches.addAll(originalList);
                    } else {
                        String q = constraint.toString().trim().toLowerCase(Locale.ROOT);
                        for (Product p : originalList) {
                            if (p.name != null && p.name.toLowerCase(Locale.ROOT).contains(q)) {
                                matches.add(p);
                            }
                        }
                    }
                    results.values = matches;
                    results.count = matches.size();
                    return results;
                }

                @Override
                @SuppressWarnings("unchecked")
                protected void publishResults(CharSequence constraint, FilterResults results) {
                    filteredList.clear();
                    if (results != null && results.values != null) {
                        filteredList.addAll((List<Product>) results.values);
                    }
                    notifyDataSetChanged();
                }

                @Override
                public CharSequence convertResultToString(Object resultValue) {
                    if (resultValue instanceof Product) {
                        return ((Product) resultValue).name;
                    }
                    return super.convertResultToString(resultValue);
                }
            };
        }
    }
}