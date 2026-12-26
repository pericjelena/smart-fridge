package rs.co.smartfridge.ui.shopping;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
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

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import rs.co.smartfridge.R;
import rs.co.smartfridge.data.entity.Category;
import rs.co.smartfridge.data.entity.Fridge;
import rs.co.smartfridge.data.entity.ProductSearchDisplay;
import rs.co.smartfridge.data.entity.ShoppingItemDisplay;
import rs.co.smartfridge.service.ShoppingService;
import rs.co.smartfridge.util.FridgeVisualHelper;
import android.view.inputmethod.EditorInfo;

public class ShoppingListFragment extends Fragment {

    private ShoppingService shoppingService;
    private ShoppingAdapter adapter;
    private List<ShoppingItemDisplay> currentItems = new ArrayList<>();
    private List<Category> categoryList = new ArrayList<>();
    private List<Fridge> fridgeList = new ArrayList<>();

    private TextView tvEmpty;
    private Button btnMoveToFridge;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_shopping_list, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        shoppingService = new ShoppingService(requireContext());
        tvEmpty = view.findViewById(R.id.tvEmptyShopping);
        btnMoveToFridge = view.findViewById(R.id.btnMoveToFridge);
        Button btnSearchCatalog = view.findViewById(R.id.btnSearchCatalog);
        FloatingActionButton fabAdd = view.findViewById(R.id.fabAddShoppingItem);
        RecyclerView recyclerView = view.findViewById(R.id.recyclerShopping);

        int orientation = getResources().getConfiguration().orientation;
        int spanCount = (orientation == Configuration.ORIENTATION_LANDSCAPE) ? 2 : 1;
        recyclerView.setLayoutManager(new GridLayoutManager(requireContext(), spanCount));

        adapter = new ShoppingAdapter(new ShoppingAdapter.OnShoppingActionListener() {
            @Override
            public void onToggleBought(ShoppingItemDisplay item, boolean isBought) {
                shoppingService.toggleBought(item.id, isBought);
            }

            @Override
            public void onDeleteItem(ShoppingItemDisplay item) {
                confirmDeleteShoppingItem(item);
            }
        });
        recyclerView.setAdapter(adapter);

        shoppingService.getAllCategories().observe(getViewLifecycleOwner(), categories ->
                categoryList = categories != null ? categories : new ArrayList<>());

        shoppingService.getAllFridges().observe(getViewLifecycleOwner(), fridges ->
                fridgeList = fridges != null ? fridges : new ArrayList<>());

        shoppingService.getAllShoppingItemsDisplay().observe(getViewLifecycleOwner(), items -> {
            currentItems = items != null ? items : new ArrayList<>();
            adapter.setItems(currentItems);

            tvEmpty.setVisibility(currentItems.isEmpty() ? View.VISIBLE : View.GONE);

            int boughtCount = 0;
            for (ShoppingItemDisplay item : currentItems) {
                if (item.isBought) boughtCount++;
            }

            if (boughtCount > 0) {
                btnMoveToFridge.setVisibility(View.VISIBLE);
                btnMoveToFridge.setText("Prebaci kupljeno u frižider (" + boughtCount + ")");
            } else {
                btnMoveToFridge.setVisibility(View.GONE);
            }
        });

        btnSearchCatalog.setOnClickListener(v -> showCatalogSearchDialog());
        fabAdd.setOnClickListener(v -> showCatalogSearchDialog());
        btnMoveToFridge.setOnClickListener(v -> showMoveToFridgeDialog());
    }

    private void confirmDeleteShoppingItem(ShoppingItemDisplay item) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Obriši sa liste za kupovinu")
                .setMessage("Da li ste sigurni da želite da obrišete \""
                        + item.productName + "\" (" + formatQuantity(item.quantity) + " " + item.unit
                        + ") sa liste za kupovinu?")
                .setPositiveButton("Da, obriši", (dialog, which) ->
                        shoppingService.deleteShoppingItem(item.id, () -> {
                            if (!isAdded()) return;
                            Toast.makeText(requireContext(),
                                    "Obrisano sa liste: " + item.productName,
                                    Toast.LENGTH_SHORT).show();
                        }))
                .setNegativeButton("Otkaži", null)
                .show();
    }

    private void showCatalogSearchDialog() {
        LinearLayout root = new LinearLayout(requireContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(40, 24, 40, 16);

        EditText etSearch = new EditText(requireContext());
        etSearch.setSingleLine(true);
        etSearch.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        etSearch.setHint("Upiši naziv (npr. Mleko, Jabuke...)");
        root.addView(etSearch);

        ScrollView scrollView = new ScrollView(requireContext());
        boolean isLandscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        int listHeightPx = (int) (getResources().getDisplayMetrics().density * (isLandscape ? 140 : 280));
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, listHeightPx);
        scrollParams.topMargin = 16;
        scrollView.setLayoutParams(scrollParams);

        LinearLayout resultsContainer = new LinearLayout(requireContext());
        resultsContainer.setOrientation(LinearLayout.VERTICAL);
        scrollView.addView(resultsContainer);
        root.addView(scrollView);

        AlertDialog searchDialog = new AlertDialog.Builder(requireContext())
                .setTitle("Dodaj na To-Buy listu")
                .setView(root)
                .setNegativeButton("Zatvori", null)
                .create();

        Runnable refreshSearch = () -> {
            String query = etSearch.getText().toString().trim();
            shoppingService.searchCatalogWithValidFridgeStock(query, results -> {
                if (!isAdded()) return;
                resultsContainer.removeAllViews();

                for (ProductSearchDisplay p : results) {
                    LinearLayout row = new LinearLayout(requireContext());
                    row.setOrientation(LinearLayout.VERTICAL);
                    row.setPadding(16, 20, 16, 20);

                    TextView tvTitle = new TextView(requireContext());
                    tvTitle.setText(p.productName);
                    tvTitle.setTextSize(16f);
                    tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);

                    TextView tvSub = new TextView(requireContext());
                    String stockText = p.fridgeQuantity > 0
                            ? "U frižideru (važeće): " + formatQuantity(p.fridgeQuantity) + " " + p.defaultUnit
                            : "Nema u frižideru";
                    tvSub.setText(p.categoryName + " • " + stockText);
                    tvSub.setTextSize(13f);
                    tvSub.setTextColor(p.fridgeQuantity > 0 ? Color.parseColor("#388E3C") : Color.parseColor("#777777"));

                    row.addView(tvTitle);
                    row.addView(tvSub);

                    row.setOnClickListener(v -> {
                        searchDialog.dismiss();
                        showQuantityDialogForExisting(p);
                    });

                    resultsContainer.addView(row);

                    View divider = new View(requireContext());
                    divider.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
                    divider.setBackgroundColor(Color.parseColor("#E0E0E0"));
                    resultsContainer.addView(divider);
                }

                Button btnCreateNew = new Button(requireContext());
                String label = query.isEmpty()
                        ? "+ Kreiraj novi proizvod"
                        : "+ Kreiraj novi proizvod \"" + query + "\"";
                btnCreateNew.setText(label);
                btnCreateNew.setAllCaps(false);
                btnCreateNew.setOnClickListener(v -> {
                    searchDialog.dismiss();
                    showCreateNewProductDialog(query);
                });
                resultsContainer.addView(btnCreateNew);
            });
        };

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                refreshSearch.run();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        searchDialog.show();
        refreshSearch.run();
    }

    private void showQuantityDialogForExisting(ProductSearchDisplay product) {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setPadding(40, 24, 40, 12);

        EditText etQty = new EditText(requireContext());
        etQty.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        etQty.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etQty.setText("1");
        layout.addView(etQty);

        Spinner spinnerUnit = new Spinner(requireContext());
        ArrayAdapter<CharSequence> unitAdapter = ArrayAdapter.createFromResource(
                requireContext(), R.array.units_array, android.R.layout.simple_spinner_dropdown_item);
        spinnerUnit.setAdapter(unitAdapter);
        int defaultPos = unitAdapter.getPosition(product.defaultUnit);
        if (defaultPos >= 0) spinnerUnit.setSelection(defaultPos);
        layout.addView(spinnerUnit);

        new AlertDialog.Builder(requireContext())
                .setTitle("Količina za: " + product.productName)
                .setView(layout)
                .setPositiveButton("Dodaj na listu", (dialog, which) -> {
                    Double qty = parsePositiveQuantity(etQty.getText().toString());
                    if (qty == null) {
                        Toast.makeText(requireContext(), "Unesite ispravnu količinu veću od 0.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String unit = spinnerUnit.getSelectedItem().toString();
                    shoppingService.addExistingProductToShoppingList(product.productId, qty, unit, null);
                })
                .setNegativeButton("Otkaži", null)
                .show();
    }

    private void showCreateNewProductDialog(String prefilledName) {
        ScrollView scroll = new ScrollView(requireContext());
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 24, 40, 12);
        scroll.addView(layout);

        EditText etName = new EditText(requireContext());
        etName.setHint("Naziv novog proizvoda");
        etName.setText(prefilledName);
        layout.addView(etName);

        Spinner spinnerCategory = new Spinner(requireContext());
        List<String> catNames = new ArrayList<>();
        for (Category c : categoryList) catNames.add(c.name);
        spinnerCategory.setAdapter(new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, catNames));
        layout.addView(spinnerCategory);

        LinearLayout qtyRow = new LinearLayout(requireContext());
        qtyRow.setOrientation(LinearLayout.HORIZONTAL);

        EditText etQty = new EditText(requireContext());
        etQty.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        etQty.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etQty.setHint("Količina");
        etQty.setText("1");
        qtyRow.addView(etQty);

        Spinner spinnerUnit = new Spinner(requireContext());
        spinnerUnit.setAdapter(ArrayAdapter.createFromResource(
                requireContext(), R.array.units_array, android.R.layout.simple_spinner_dropdown_item));
        qtyRow.addView(spinnerUnit);
        layout.addView(qtyRow);

        new AlertDialog.Builder(requireContext())
                .setTitle("Novi proizvod za katalog i kupovinu")
                .setView(scroll)
                .setPositiveButton("Sačuvaj i dodaj", (dialog, which) -> {
                    String name = etName.getText().toString().trim().replaceAll("\\s+", " ");
                    if (name.isEmpty() || categoryList.isEmpty()) {
                        Toast.makeText(requireContext(), "Unesite naziv proizvoda.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Double qty = parsePositiveQuantity(etQty.getText().toString());
                    if (qty == null) {
                        Toast.makeText(requireContext(), "Unesite ispravnu količinu veću od 0.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String unit = spinnerUnit.getSelectedItem().toString();
                    int categoryId = categoryList.get(spinnerCategory.getSelectedItemPosition()).id;

                    shoppingService.createProductAndAddToShoppingList(name, categoryId, qty, unit, null);
                })
                .setNegativeButton("Otkaži", null)
                .show();
    }

    private void showMoveToFridgeDialog() {
        List<ShoppingItemDisplay> boughtItems = new ArrayList<>();
        for (ShoppingItemDisplay item : currentItems) {
            if (item.isBought) boughtItems.add(item);
        }
        if (boughtItems.isEmpty()) return;

        if (fridgeList.isEmpty()) {
            Toast.makeText(requireContext(), "Prvo dodajte bar jedan frižider.", Toast.LENGTH_SHORT).show();
            return;
        }

        long defaultExpiry = System.currentTimeMillis() + (7L * 24 * 60 * 60 * 1000);
        long[] selectedDates = new long[boughtItems.size()];
        SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy.", Locale.getDefault());

        ScrollView scroll = new ScrollView(requireContext());
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(40, 24, 40, 12);
        scroll.addView(container);

        TextView tvFridgeLabel = new TextView(requireContext());
        tvFridgeLabel.setText("Smesti u frižider:");
        container.addView(tvFridgeLabel);

        Spinner spinnerFridge = new Spinner(requireContext());
        List<String> fridgeNames = new ArrayList<>();
        for (Fridge f : fridgeList) fridgeNames.add(f.name);
        spinnerFridge.setAdapter(new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, fridgeNames));
        container.addView(spinnerFridge);

        TextView tvSlotLabel = new TextView(requireContext());
        tvSlotLabel.setText("Pozicija (polica / fioka / pregrada):");
        tvSlotLabel.setPadding(0, 12, 0, 2);
        container.addView(tvSlotLabel);

        Spinner spinnerSlot = new Spinner(requireContext());
        container.addView(spinnerSlot);

        final List<FridgeVisualHelper.SlotInfo>[] slotsHolder = new List[]{
                FridgeVisualHelper.getSlotsForFridge(fridgeList.get(0))
        };
        spinnerSlot.setAdapter(new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, slotsHolder[0]));

        spinnerFridge.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                slotsHolder[0] = FridgeVisualHelper.getSlotsForFridge(fridgeList.get(pos));
                spinnerSlot.setAdapter(new ArrayAdapter<>(
                        requireContext(), android.R.layout.simple_spinner_dropdown_item, slotsHolder[0]));
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        TextView tvHint = new TextView(requireContext());
        tvHint.setText("Postavi rok trajanja (podrazumevano +7 dana):");
        tvHint.setPadding(0, 20, 0, 10);
        container.addView(tvHint);

        for (int i = 0; i < boughtItems.size(); i++) {
            final int index = i;
            ShoppingItemDisplay item = boughtItems.get(i);
            selectedDates[i] = defaultExpiry;

            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, 6, 0, 6);

            TextView tvItem = new TextView(requireContext());
            tvItem.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvItem.setText(item.productName + " (" + formatQuantity(item.quantity) + " " + item.unit + ")");
            tvItem.setTextSize(14f);

            Button btnDate = new Button(requireContext());
            btnDate.setText(sdf.format(new Date(defaultExpiry)));
            btnDate.setOnClickListener(v -> {
                Calendar cal = Calendar.getInstance();
                cal.setTimeInMillis(selectedDates[index]);
                new DatePickerDialog(requireContext(), (dp, year, month, day) -> {
                    Calendar chosen = Calendar.getInstance();
                    chosen.set(year, month, day, 23, 59, 0);
                    selectedDates[index] = chosen.getTimeInMillis();
                    btnDate.setText(sdf.format(chosen.getTime()));
                }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
            });

            row.addView(tvItem);
            row.addView(btnDate);
            container.addView(row);
        }

        new AlertDialog.Builder(requireContext())
                .setTitle("Prebaci u frižider (" + boughtItems.size() + ")")
                .setView(scroll)
                .setPositiveButton("Potvrdi i prebaci", (dialog, which) -> {
                    int fPos = spinnerFridge.getSelectedItemPosition();
                    int sPos = spinnerSlot.getSelectedItemPosition();
                    if (fPos < 0 || sPos < 0 || slotsHolder[0].isEmpty()) return;

                    Fridge targetFridge = fridgeList.get(fPos);
                    FridgeVisualHelper.SlotInfo targetSlot = slotsHolder[0].get(sPos);

                    shoppingService.moveBoughtItemsToFridge(
                            boughtItems,
                            selectedDates,
                            targetFridge.id,
                            targetSlot.key,
                            targetSlot.label,
                            () -> {
                                if (!isAdded()) return;
                                Toast.makeText(requireContext(),
                                        "Prebačeno u " + targetFridge.name + " (" + targetSlot.label + ")!",
                                        Toast.LENGTH_SHORT).show();
                            }
                    );
                })
                .setNegativeButton("Otkaži", null)
                .show();
    }

    @Nullable
    private Double parsePositiveQuantity(String raw) {
        String cleaned = raw == null ? "" : raw.trim().replace(",", ".");
        if (cleaned.isEmpty()) return 1.0;
        try {
            double val = Double.parseDouble(cleaned);
            return val > 0 ? val : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String formatQuantity(double qty) {
        if (qty == (long) qty) return String.valueOf((long) qty);
        return String.format(Locale.getDefault(), "%.1f", qty);
    }
}