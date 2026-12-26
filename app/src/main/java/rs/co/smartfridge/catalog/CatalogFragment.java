package rs.co.smartfridge.catalog;

import android.app.AlertDialog;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.tabs.TabLayout;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import rs.co.smartfridge.R;
import rs.co.smartfridge.data.entity.CategoryWithCount;
import rs.co.smartfridge.data.entity.ProductCatalogDisplay;
import rs.co.smartfridge.service.CatalogService;
import rs.co.smartfridge.ui.catalog.CatalogProductAdapter;
import rs.co.smartfridge.util.CategoryIconHelper;
import rs.co.smartfridge.util.ImageHelper;

public class CatalogFragment extends Fragment {

    private static final String STATE_SELECTED_TAB = "selected_tab";

    private CatalogService catalogService;
    private RecyclerView recyclerView;
    private TextView tvEmpty;

    private CatalogProductAdapter productAdapter;
    private CatalogCategoryAdapter categoryAdapter;

    private List<ProductCatalogDisplay> productList = new ArrayList<>();
    private List<CategoryWithCount> categoryList = new ArrayList<>();
    private int currentTab = 0; // 0 = Products, 1 = Sections

    private String pendingImagePath = null;
    private ImageView pendingImagePreview = null;
    private Button pendingPickImgBtn = null;
    private Button pendingRemoveImgBtn = null;
    private boolean pickingImageForCategory = false;

    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && isAdded()) {
                    String saved = ImageHelper.saveImageToInternalStorage(requireContext(), uri);
                    if (saved != null) {
                        pendingImagePath = saved;
                        if (pendingImagePreview != null) {
                            if (pickingImageForCategory) {
                                CategoryIconHelper.loadCategoryIcon(pendingImagePreview, pendingImagePath);
                            } else {
                                ImageHelper.loadProductImage(pendingImagePreview, pendingImagePath);
                            }
                        }
                        if (pendingRemoveImgBtn != null) {
                            pendingRemoveImgBtn.setVisibility(View.VISIBLE);
                        }
                        if (pendingPickImgBtn != null) {
                            pendingPickImgBtn.setText(pickingImageForCategory
                                    ? "Promeni sliku iz galerije"
                                    : "Promeni sliku");
                        }
                    }
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_catalog, container, false);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_SELECTED_TAB, currentTab);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (savedInstanceState != null) {
            currentTab = savedInstanceState.getInt(STATE_SELECTED_TAB, 0);
        }

        catalogService = new CatalogService(requireContext());
        TabLayout tabLayout = view.findViewById(R.id.tabLayoutCatalog);
        tvEmpty = view.findViewById(R.id.tvEmptyCatalog);
        recyclerView = view.findViewById(R.id.recyclerCatalog);
        FloatingActionButton fabAdd = view.findViewById(R.id.fabAddCatalog);

        int orientation = getResources().getConfiguration().orientation;
        int spanCount = (orientation == Configuration.ORIENTATION_LANDSCAPE) ? 2 : 1;
        recyclerView.setLayoutManager(new GridLayoutManager(requireContext(), spanCount));

        productAdapter = new CatalogProductAdapter(new CatalogProductAdapter.OnProductActionListener() {
            @Override
            public void onEditProduct(ProductCatalogDisplay product) {
                showProductDialog(product);
            }

            @Override
            public void onDeleteProduct(ProductCatalogDisplay product) {
                confirmDeleteProduct(product);
            }
        });

        categoryAdapter = new CatalogCategoryAdapter(new CatalogCategoryAdapter.OnCategoryActionListener() {
            @Override
            public void onEditCategory(CategoryWithCount category) {
                showCategoryDialog(category);
            }

            @Override
            public void onDeleteCategory(CategoryWithCount category) {
                confirmDeleteCategory(category);
            }
        });

        catalogService.getAllProductsCatalogDisplay().observe(getViewLifecycleOwner(), products -> {
            productList = products != null ? products : new ArrayList<>();
            productAdapter.setItems(productList);
            if (currentTab == 0) updateEmptyState();
        });

        catalogService.getAllCategoriesWithCount().observe(getViewLifecycleOwner(), categories -> {
            categoryList = categories != null ? categories : new ArrayList<>();
            categoryAdapter.setItems(categoryList);

            Map<Integer, String> iconMap = new HashMap<>();
            for (CategoryWithCount c : categoryList) {
                iconMap.put(c.id, c.iconName);
            }
            productAdapter.setCategoryIcons(iconMap);

            if (currentTab == 1) updateEmptyState();
        });

        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                currentTab = tab.getPosition();
                applySelectedTab();
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });

        TabLayout.Tab initialTab = tabLayout.getTabAt(currentTab);
        if (initialTab != null) initialTab.select();
        applySelectedTab();

        fabAdd.setOnClickListener(v -> {
            if (currentTab == 0) {
                showProductDialog(null);
            } else {
                showCategoryDialog(null);
            }
        });
    }

    private void applySelectedTab() {
        if (currentTab == 0) {
            recyclerView.setAdapter(productAdapter);
        } else {
            recyclerView.setAdapter(categoryAdapter);
        }
        updateEmptyState();
    }

    private void updateEmptyState() {
        boolean isEmpty = (currentTab == 0) ? productList.isEmpty() : categoryList.isEmpty();
        tvEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
    }

    private String normalizeName(String raw) {
        if (raw == null) return "";
        return raw.trim().replaceAll("\\s+", " ");
    }

    private void showProductDialog(@Nullable ProductCatalogDisplay existing) {
        if (categoryList.isEmpty()) {
            Toast.makeText(requireContext(), "Prvo dodajte bar jednu sekciju hrane.", Toast.LENGTH_SHORT).show();
            return;
        }

        pickingImageForCategory = false;
        pendingImagePath = (existing != null && existing.imageUri != null && !existing.imageUri.isEmpty())
                ? existing.imageUri
                : null;
        boolean hasImage = pendingImagePath != null;

        ScrollView scroll = new ScrollView(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(40, 24, 40, 12);
        scroll.addView(root);

        ImageView ivPreview = new ImageView(requireContext());
        LinearLayout.LayoutParams imgParams = new LinearLayout.LayoutParams(240, 240);
        imgParams.gravity = Gravity.CENTER_HORIZONTAL;
        ivPreview.setLayoutParams(imgParams);
        ivPreview.setBackgroundColor(0xFFECEFF1);
        ImageHelper.loadProductImage(ivPreview, pendingImagePath);
        pendingImagePreview = ivPreview;
        root.addView(ivPreview);

        Button btnPickImg = new Button(requireContext());
        btnPickImg.setText(hasImage ? "Promeni sliku" : "Dodaj sliku iz galerije");
        btnPickImg.setAllCaps(false);
        btnPickImg.setOnClickListener(v -> galleryLauncher.launch("image/*"));
        pendingPickImgBtn = btnPickImg;
        root.addView(btnPickImg);

        Button btnRemoveImg = new Button(requireContext());
        btnRemoveImg.setText("Ukloni sliku");
        btnRemoveImg.setAllCaps(false);
        btnRemoveImg.setTextColor(0xFFC62828);
        btnRemoveImg.setVisibility(hasImage ? View.VISIBLE : View.GONE);
        btnRemoveImg.setOnClickListener(v -> {
            pendingImagePath = null;
            ImageHelper.loadProductImage(ivPreview, null);
            btnRemoveImg.setVisibility(View.GONE);
            btnPickImg.setText("Dodaj sliku iz galerije");
        });
        pendingRemoveImgBtn = btnRemoveImg;
        root.addView(btnRemoveImg);

        EditText etName = new EditText(requireContext());
        etName.setHint("Naziv proizvoda");
        if (existing != null) etName.setText(existing.name);
        root.addView(etName);

        TextView tvCatLabel = new TextView(requireContext());
        tvCatLabel.setText("Sekcija:");
        tvCatLabel.setPadding(0, 16, 0, 4);
        root.addView(tvCatLabel);

        Spinner spinnerCategory = new Spinner(requireContext());
        List<String> catNames = new ArrayList<>();
        int selectedCatPos = 0;
        for (int i = 0; i < categoryList.size(); i++) {
            catNames.add(categoryList.get(i).name);
            if (existing != null && categoryList.get(i).id == existing.categoryId) {
                selectedCatPos = i;
            }
        }
        spinnerCategory.setAdapter(new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, catNames));
        spinnerCategory.setSelection(selectedCatPos);
        root.addView(spinnerCategory);

        TextView tvUnitLabel = new TextView(requireContext());
        tvUnitLabel.setText("Podrazumevana jedinica mere:");
        tvUnitLabel.setPadding(0, 16, 0, 4);
        root.addView(tvUnitLabel);

        Spinner spinnerUnit = new Spinner(requireContext());
        ArrayAdapter<CharSequence> unitAdapter = ArrayAdapter.createFromResource(
                requireContext(), R.array.units_array, android.R.layout.simple_spinner_dropdown_item);
        spinnerUnit.setAdapter(unitAdapter);
        if (existing != null) {
            int pos = unitAdapter.getPosition(existing.defaultUnit);
            if (pos >= 0) spinnerUnit.setSelection(pos);
        }
        root.addView(spinnerUnit);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(existing == null ? "Novi proizvod u katalogu" : "Izmeni proizvod")
                .setView(scroll)
                .setPositiveButton("Sačuvaj", null)
                .setNegativeButton("Otkaži", null)
                .create();

        dialog.setOnDismissListener(d -> {
            pendingImagePreview = null;
            pendingPickImgBtn = null;
            pendingRemoveImgBtn = null;
        });

        dialog.show();

        Button btnSave = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        btnSave.setOnClickListener(v -> {
            String name = normalizeName(etName.getText().toString());
            if (name.isEmpty()) {
                etName.setError("Obavezno polje — unesite naziv proizvoda!");
                etName.requestFocus();
                Toast.makeText(requireContext(), "Unesite naziv proizvoda.", Toast.LENGTH_SHORT).show();
                return;
            }

            // Case-insensitive provera duplikata
            for (ProductCatalogDisplay p : productList) {
                if ((existing == null || p.id != existing.id)
                        && normalizeName(p.name).equalsIgnoreCase(name)) {
                    etName.setError("Proizvod \"" + p.name + "\" već postoji u katalogu!");
                    etName.requestFocus();
                    Toast.makeText(requireContext(),
                            "Proizvod \"" + p.name + "\" već postoji u katalogu!",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
            }

            int categoryId = categoryList.get(spinnerCategory.getSelectedItemPosition()).id;
            String unit = spinnerUnit.getSelectedItem().toString();
            String imgToSave = pendingImagePath;
            Integer existingId = existing != null ? existing.id : null;

            btnSave.setEnabled(false);
            catalogService.saveProduct(existingId, name, categoryId, unit, imgToSave, success -> {
                if (!isAdded()) return;
                btnSave.setEnabled(true);
                if (success) {
                    dialog.dismiss();
                } else {
                    etName.setError("Proizvod sa tim nazivom već postoji!");
                    etName.requestFocus();
                    Toast.makeText(requireContext(), "Proizvod sa tim nazivom već postoji!", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void confirmDeleteProduct(ProductCatalogDisplay product) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Brisanje iz kataloga")
                .setMessage("Da li zaista želite da obrišete \"" + product.name + "\" iz kataloga?\n(Ukloniće se i povezane stavke iz frižidera, To-Buy liste i recepata.)")
                .setPositiveButton("Obriši", (d, w) ->
                        catalogService.deleteProduct(product.id, success -> {
                            if (!isAdded()) return;
                            if (success) {
                                Toast.makeText(requireContext(), "Proizvod obrisan iz kataloga.", Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(requireContext(),
                                        "Proizvod se trenutno koristi — prvo ga uklonite iz frižidera.",
                                        Toast.LENGTH_LONG).show();
                            }
                        }))
                .setNegativeButton("Otkaži", null)
                .show();
    }

    private void showCategoryDialog(@Nullable CategoryWithCount existing) {
        pickingImageForCategory = true;

        boolean hasCustomGalleryFile = existing != null && CategoryIconHelper.isCustomFilePath(existing.iconName);
        pendingImagePath = hasCustomGalleryFile ? existing.iconName : null;

        List<CategoryIconHelper.IconOption> iconOptions = CategoryIconHelper.getAllPresetIcons();
        String initialKey = (existing != null && !hasCustomGalleryFile)
                ? CategoryIconHelper.normalizeIconKey(existing.iconName)
                : "ic_cat_other";

        int initialSpinnerPos = 0;
        for (int i = 0; i < iconOptions.size(); i++) {
            if (iconOptions.get(i).key.equals(initialKey)) {
                initialSpinnerPos = i;
                break;
            }
        }

        ScrollView scroll = new ScrollView(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(40, 24, 40, 12);
        scroll.addView(root);

        ImageView ivPreview = new ImageView(requireContext());
        LinearLayout.LayoutParams imgParams = new LinearLayout.LayoutParams(160, 160);
        imgParams.gravity = Gravity.CENTER_HORIZONTAL;
        ivPreview.setLayoutParams(imgParams);
        ivPreview.setPadding(16, 16, 16, 16);
        ivPreview.setBackgroundColor(0xFFECEFF1);
        CategoryIconHelper.loadCategoryIcon(ivPreview, existing != null ? existing.iconName : "ic_cat_other");
        pendingImagePreview = ivPreview;
        root.addView(ivPreview);

        EditText etName = new EditText(requireContext());
        etName.setHint("Naziv sekcije (npr. Pecivo, Slatkiši)");
        if (existing != null) etName.setText(existing.name);
        root.addView(etName);

        TextView tvIconLbl = new TextView(requireContext());
        tvIconLbl.setText("Izaberi pixel ikonicu:");
        tvIconLbl.setPadding(0, 16, 0, 4);
        root.addView(tvIconLbl);

        Spinner spinnerIcon = new Spinner(requireContext());
        spinnerIcon.setAdapter(new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, iconOptions));
        spinnerIcon.setSelection(initialSpinnerPos);
        root.addView(spinnerIcon);

        Button btnPickGallery = new Button(requireContext());
        btnPickGallery.setText(hasCustomGalleryFile ? "Promeni sliku iz galerije" : "Ili izaberi sliku iz galerije");
        btnPickGallery.setAllCaps(false);
        btnPickGallery.setOnClickListener(v -> galleryLauncher.launch("image/*"));
        pendingPickImgBtn = btnPickGallery;
        root.addView(btnPickGallery);

        Button btnRemoveGallery = new Button(requireContext());
        btnRemoveGallery.setText("Ukloni sliku iz galerije");
        btnRemoveGallery.setAllCaps(false);
        btnRemoveGallery.setTextColor(0xFFC62828);
        btnRemoveGallery.setVisibility(hasCustomGalleryFile ? View.VISIBLE : View.GONE);
        btnRemoveGallery.setOnClickListener(v -> {
            pendingImagePath = null;
            CategoryIconHelper.IconOption chosen = iconOptions.get(spinnerIcon.getSelectedItemPosition());
            ivPreview.setScaleType(ImageView.ScaleType.FIT_CENTER);
            ivPreview.setImageResource(chosen.resId);
            btnRemoveGallery.setVisibility(View.GONE);
            btnPickGallery.setText("Ili izaberi sliku iz galerije");
        });
        pendingRemoveImgBtn = btnRemoveGallery;
        root.addView(btnRemoveGallery);

        final boolean[] firstBind = {true};
        spinnerIcon.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (firstBind[0]) {
                    firstBind[0] = false;
                    return;
                }
                pendingImagePath = null;
                CategoryIconHelper.IconOption chosen = iconOptions.get(pos);
                ivPreview.setScaleType(ImageView.ScaleType.FIT_CENTER);
                ivPreview.setImageResource(chosen.resId);
                btnRemoveGallery.setVisibility(View.GONE);
                btnPickGallery.setText("Ili izaberi sliku iz galerije");
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(existing == null ? "Nova sekcija hrane" : "Izmeni sekciju")
                .setView(scroll)
                .setPositiveButton("Sačuvaj", null)
                .setNegativeButton("Otkaži", null)
                .create();

        dialog.setOnDismissListener(d -> {
            pendingImagePreview = null;
            pendingPickImgBtn = null;
            pendingRemoveImgBtn = null;
        });

        dialog.show();

        Button btnSave = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        btnSave.setOnClickListener(v -> {
            String name = normalizeName(etName.getText().toString());
            if (name.isEmpty()) {
                etName.setError("Obavezno polje — unesite naziv sekcije!");
                etName.requestFocus();
                Toast.makeText(requireContext(), "Unesite naziv sekcije.", Toast.LENGTH_SHORT).show();
                return;
            }

            // Case-insensitive provera duplikata sekcije
            for (CategoryWithCount c : categoryList) {
                if ((existing == null || c.id != existing.id)
                        && normalizeName(c.name).equalsIgnoreCase(name)) {
                    etName.setError("Sekcija \"" + c.name + "\" već postoji!");
                    etName.requestFocus();
                    Toast.makeText(requireContext(),
                            "Sekcija \"" + c.name + "\" već postoji!",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
            }

            String chosenIconName = (pendingImagePath != null)
                    ? pendingImagePath
                    : iconOptions.get(spinnerIcon.getSelectedItemPosition()).key;
            Integer existingId = existing != null ? existing.id : null;

            btnSave.setEnabled(false);
            catalogService.saveCategory(existingId, name, chosenIconName, success -> {
                if (!isAdded()) return;
                btnSave.setEnabled(true);
                if (success) {
                    dialog.dismiss();
                } else {
                    etName.setError("Sekcija sa tim nazivom već postoji!");
                    etName.requestFocus();
                    Toast.makeText(requireContext(), "Sekcija sa tim nazivom već postoji!", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void confirmDeleteCategory(CategoryWithCount category) {
        if (category.productCount > 0) {
            List<CategoryWithCount> otherCategories = new ArrayList<>();
            List<String> otherNames = new ArrayList<>();
            for (CategoryWithCount c : categoryList) {
                if (c.id != category.id) {
                    otherCategories.add(c);
                    otherNames.add(c.name);
                }
            }

            if (otherCategories.isEmpty()) {
                new AlertDialog.Builder(requireContext())
                        .setTitle("Jedina sekcija")
                        .setMessage("Sekcija \"" + category.name + "\" je jedina u aplikaciji i sadrži "
                                + category.productCount + " proizvoda. Dodajte prvo bar još jednu sekciju da biste mogli da premestite proizvode.")
                        .setPositiveButton("U redu", null)
                        .show();
                return;
            }

            LinearLayout container = new LinearLayout(requireContext());
            container.setOrientation(LinearLayout.VERTICAL);
            container.setPadding(48, 24, 48, 12);

            TextView tvInfo = new TextView(requireContext());
            tvInfo.setText("Sekcija \"" + category.name + "\" sadrži " + category.productCount
                    + " proizvoda. Izaberite u koju sekciju da ih premestimo pre brisanja:");
            tvInfo.setTextSize(15f);
            container.addView(tvInfo);

            Spinner spinnerTarget = new Spinner(requireContext());
            LinearLayout.LayoutParams spParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            spParams.topMargin = 20;
            spinnerTarget.setLayoutParams(spParams);
            spinnerTarget.setAdapter(new ArrayAdapter<>(
                    requireContext(), android.R.layout.simple_spinner_dropdown_item, otherNames));
            container.addView(spinnerTarget);

            new AlertDialog.Builder(requireContext())
                    .setTitle("Premesti proizvode i obriši")
                    .setView(container)
                    .setPositiveButton("Premesti i obriši", (d, w) -> {
                        int pos = spinnerTarget.getSelectedItemPosition();
                        if (pos < 0 || pos >= otherCategories.size()) return;
                        CategoryWithCount target = otherCategories.get(pos);

                        catalogService.reassignAndDeleteCategory(category.id, target.id, success -> {
                            if (!isAdded()) return;
                            if (success) {
                                Toast.makeText(requireContext(),
                                        "Proizvodi premešteni u \"" + target.name + "\", sekcija \""
                                                + category.name + "\" je obrisana.",
                                        Toast.LENGTH_LONG).show();
                            } else {
                                Toast.makeText(requireContext(),
                                        "Nije moguće obrisati sekciju.",
                                        Toast.LENGTH_SHORT).show();
                            }
                        });
                    })
                    .setNegativeButton("Otkaži", null)
                    .show();
            return;
        }

        new AlertDialog.Builder(requireContext())
                .setTitle("Obriši sekciju")
                .setMessage("Da li želite da obrišete praznu sekciju \"" + category.name + "\"?")
                .setPositiveButton("Obriši", (d, w) ->
                        catalogService.deleteCategory(category.id, success -> {
                            if (!isAdded()) return;
                            if (success) {
                                Toast.makeText(requireContext(), "Sekcija obrisana.", Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(requireContext(), "Nije moguće obrisati sekciju.", Toast.LENGTH_SHORT).show();
                            }
                        }))
                .setNegativeButton("Otkaži", null)
                .show();
    }
}