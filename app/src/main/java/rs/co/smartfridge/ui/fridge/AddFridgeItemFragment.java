package rs.co.smartfridge.ui.fridge;

import android.app.DatePickerDialog;
import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Filter;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

import rs.co.smartfridge.R;
import rs.co.smartfridge.data.entity.Category;
import rs.co.smartfridge.data.entity.Fridge;
import rs.co.smartfridge.data.entity.Product;
import rs.co.smartfridge.service.FridgeService;
import rs.co.smartfridge.util.FridgeVisualHelper;
import rs.co.smartfridge.util.ImageHelper;

public class AddFridgeItemFragment extends Fragment {

    private static final String ARG_PRESELECTED_FRIDGE_ID = "preselected_fridge_id";

    private long selectedExpiryDate = System.currentTimeMillis() + (7L * 24 * 60 * 60 * 1000);
    private List<Category> categoryList = new ArrayList<>();
    private List<Fridge> fridgeList = new ArrayList<>();
    private List<Product> allProducts = new ArrayList<>();
    private List<FridgeVisualHelper.SlotInfo> currentSlotList = new ArrayList<>();

    private String selectedImagePath = null;
    private boolean imageRemovedByUser = false;
    private ImageView ivSelectedImage;
    private Button btnPickImage;
    private Button btnRemoveImage;
    private Spinner spinnerCompartment;
    private ProductSuggestionAdapter suggestionAdapter;

    public static AddFridgeItemFragment newInstance(int preselectedFridgeId) {
        AddFridgeItemFragment fragment = new AddFridgeItemFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_PRESELECTED_FRIDGE_ID, preselectedFridgeId);
        fragment.setArguments(args);
        return fragment;
    }

    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && isAdded()) {
                    String saved = ImageHelper.saveImageToInternalStorage(requireContext(), uri);
                    if (saved != null) {
                        selectedImagePath = saved;
                        imageRemovedByUser = false;
                        if (ivSelectedImage != null) {
                            ImageHelper.loadProductImage(ivSelectedImage, selectedImagePath);
                        }
                        updateImageControls(true);
                    }
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_add_fridge_item, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        AutoCompleteTextView etName = view.findViewById(R.id.etProductName);
        EditText etQuantity = view.findViewById(R.id.etQuantity);
        EditText etNotes = view.findViewById(R.id.etNotes);
        Spinner spinnerCategory = view.findViewById(R.id.spinnerCategory);
        Spinner spinnerFridge = view.findViewById(R.id.spinnerFridge);
        spinnerCompartment = view.findViewById(R.id.spinnerCompartment);
        Spinner spinnerUnit = view.findViewById(R.id.spinnerUnit);
        Button btnPickDate = view.findViewById(R.id.btnPickDate);
        btnPickImage = view.findViewById(R.id.btnPickImage);
        btnRemoveImage = view.findViewById(R.id.btnRemoveImage);
        Button btnSave = view.findViewById(R.id.btnSaveItem);
        ivSelectedImage = view.findViewById(R.id.ivSelectedImage);

        updateImageControls(selectedImagePath != null);

        if (btnRemoveImage != null) {
            btnRemoveImage.setOnClickListener(v -> {
                selectedImagePath = null;
                imageRemovedByUser = true;
                ivSelectedImage.setImageResource(android.R.drawable.ic_menu_gallery);
                updateImageControls(false);
            });
        }

        FridgeService fridgeService = new FridgeService(requireContext());

        suggestionAdapter = new ProductSuggestionAdapter(requireContext());
        etName.setAdapter(suggestionAdapter);

        fridgeService.getAllProducts().observe(getViewLifecycleOwner(), products -> {
            allProducts = products != null ? products : new ArrayList<>();
            suggestionAdapter.setProducts(allProducts);
        });

        etName.setOnItemClickListener((parent, v, position, id) -> {
            Product chosen = suggestionAdapter.getItem(position);
            if (chosen == null) return;

            for (int i = 0; i < categoryList.size(); i++) {
                if (categoryList.get(i).id == chosen.categoryId) {
                    spinnerCategory.setSelection(i);
                    break;
                }
            }

            for (int i = 0; i < spinnerUnit.getCount(); i++) {
                if (String.valueOf(spinnerUnit.getItemAtPosition(i)).equalsIgnoreCase(chosen.defaultUnit)) {
                    spinnerUnit.setSelection(i);
                    break;
                }
            }

            if (selectedImagePath == null) {
                imageRemovedByUser = false;
                if (chosen.imageUri != null && !chosen.imageUri.isEmpty()) {
                    ImageHelper.loadProductImage(ivSelectedImage, chosen.imageUri);
                    updateImageControls(true);
                } else {
                    ivSelectedImage.setImageResource(android.R.drawable.ic_menu_gallery);
                    updateImageControls(false);
                }
            }
        });

        fridgeService.getAllCategories().observe(getViewLifecycleOwner(), categories -> {
            categoryList = categories != null ? categories : new ArrayList<>();
            List<String> names = new ArrayList<>();
            for (Category c : categoryList) names.add(c.name);
            spinnerCategory.setAdapter(new ArrayAdapter<>(
                    requireContext(), android.R.layout.simple_spinner_dropdown_item, names));
            suggestionAdapter.setCategories(categoryList);
        });

        int preselectedFridgeId = getArguments() != null
                ? getArguments().getInt(ARG_PRESELECTED_FRIDGE_ID, -1)
                : -1;

        fridgeService.getAllFridges().observe(getViewLifecycleOwner(), fridges -> {
            fridgeList = fridges != null ? fridges : new ArrayList<>();
            List<String> fridgeNames = new ArrayList<>();
            int selectedIndex = 0;
            for (int i = 0; i < fridgeList.size(); i++) {
                Fridge f = fridgeList.get(i);
                fridgeNames.add(f.name + " (" + FridgeVisualHelper.getTypeDisplayName(f.type) + ")");
                if (f.id == preselectedFridgeId) {
                    selectedIndex = i;
                }
            }
            spinnerFridge.setAdapter(new ArrayAdapter<>(
                    requireContext(), android.R.layout.simple_spinner_dropdown_item, fridgeNames));
            if (!fridgeList.isEmpty()) {
                spinnerFridge.setSelection(selectedIndex);
                updateCompartmentSpinner(fridgeList.get(selectedIndex));
            }
        });

        spinnerFridge.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int position, long id) {
                if (position >= 0 && position < fridgeList.size()) {
                    updateCompartmentSpinner(fridgeList.get(position));
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        btnPickDate.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            new DatePickerDialog(requireContext(), (dp, year, month, day) -> {
                Calendar chosen = Calendar.getInstance();
                chosen.set(year, month, day, 23, 59, 0);
                selectedExpiryDate = chosen.getTimeInMillis();
                String formatted = new SimpleDateFormat("dd.MM.yyyy.", Locale.getDefault()).format(chosen.getTime());
                btnPickDate.setText("Rok trajanja: " + formatted);
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });

        btnPickImage.setOnClickListener(v -> galleryLauncher.launch("image/*"));

        btnSave.setOnClickListener(v -> {
            String name = etName.getText().toString().trim().replaceAll("\\s+", " ");
            String qtyStr = etQuantity.getText().toString().trim().replace(",", ".");

            if (name.isEmpty()) {
                etName.setError("Unesite naziv proizvoda!");
                etName.requestFocus();
                Toast.makeText(requireContext(), "Unesite naziv proizvoda!", Toast.LENGTH_SHORT).show();
                return;
            }

            if (qtyStr.isEmpty()) {
                etQuantity.setError("Unesite količinu!");
                etQuantity.requestFocus();
                Toast.makeText(requireContext(), "Unesite količinu!", Toast.LENGTH_SHORT).show();
                return;
            }

            if (categoryList.isEmpty() || fridgeList.isEmpty() || currentSlotList.isEmpty()) {
                Toast.makeText(requireContext(), "Izaberite sekciju i frižider!", Toast.LENGTH_SHORT).show();
                return;
            }

            double quantity;
            try {
                quantity = Double.parseDouble(qtyStr);
                if (quantity <= 0) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                etQuantity.setError("Unesite broj veći od 0!");
                etQuantity.requestFocus();
                Toast.makeText(requireContext(), "Unesite ispravnu količinu!", Toast.LENGTH_SHORT).show();
                return;
            }

            String unit = spinnerUnit.getSelectedItem().toString();
            int categoryId = categoryList.get(spinnerCategory.getSelectedItemPosition()).id;
            Fridge chosenFridge = fridgeList.get(spinnerFridge.getSelectedItemPosition());
            FridgeVisualHelper.SlotInfo chosenSlot = currentSlotList.get(spinnerCompartment.getSelectedItemPosition());
            String notes = etNotes.getText().toString().trim();
            List<Product> productsSnapshot = new ArrayList<>(allProducts);
            String imgToSave = selectedImagePath;
            boolean shouldClearImage = imageRemovedByUser;

            fridgeService.addFridgeItem(
                    name,
                    categoryId,
                    unit,
                    imgToSave,
                    shouldClearImage,
                    chosenFridge.id,
                    chosenSlot.key,
                    chosenSlot.label,
                    quantity,
                    selectedExpiryDate,
                    notes,
                    productsSnapshot,
                    () -> {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(),
                                "Sačuvano u: " + chosenFridge.name + " (" + chosenSlot.label + ")",
                                Toast.LENGTH_SHORT).show();
                        requireActivity().getSupportFragmentManager().popBackStack();
                    }
            );
        });
    }

    private void updateImageControls(boolean hasImage) {
        if (btnRemoveImage != null) {
            btnRemoveImage.setVisibility(hasImage ? View.VISIBLE : View.GONE);
        }
        if (btnPickImage != null) {
            btnPickImage.setText(hasImage ? "Promeni sliku" : "Dodaj sliku");
        }
    }

    private void updateCompartmentSpinner(Fridge fridge) {
        currentSlotList = FridgeVisualHelper.getSlotsForFridge(fridge);
        spinnerCompartment.setAdapter(new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, currentSlotList));
    }

    private static class ProductSuggestionAdapter extends ArrayAdapter<Product> {

        private final List<Product> fullList = new ArrayList<>();
        private final List<Product> filteredList = new ArrayList<>();
        private List<Category> categories = new ArrayList<>();

        ProductSuggestionAdapter(@NonNull Context context) {
            super(context, android.R.layout.simple_dropdown_item_1line);
        }

        void setProducts(List<Product> products) {
            fullList.clear();
            if (products != null) fullList.addAll(products);
            notifyDataSetChanged();
        }

        void setCategories(List<Category> cats) {
            this.categories = cats != null ? cats : new ArrayList<>();
            notifyDataSetChanged();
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
            View v = convertView;
            if (v == null) {
                v = LayoutInflater.from(getContext())
                        .inflate(android.R.layout.simple_list_item_2, parent, false);
            }
            Product p = getItem(position);
            TextView tv1 = v.findViewById(android.R.id.text1);
            TextView tv2 = v.findViewById(android.R.id.text2);
            if (p != null) {
                tv1.setText(p.name);
                tv2.setText(getCategoryName(p.categoryId) + " • " + p.defaultUnit);
            }
            return v;
        }

        private String getCategoryName(int categoryId) {
            for (Category c : categories) {
                if (c.id == categoryId) return c.name;
            }
            return "Katalog";
        }

        @NonNull
        @Override
        public Filter getFilter() {
            return new Filter() {
                @Override
                protected FilterResults performFiltering(CharSequence constraint) {
                    List<Product> matches = new ArrayList<>();
                    if (constraint != null && constraint.length() > 0) {
                        String q = constraint.toString().trim().toLowerCase(Locale.ROOT);
                        for (Product p : fullList) {
                            if (p.name.toLowerCase(Locale.ROOT).contains(q)) {
                                matches.add(p);
                            }
                        }
                    }
                    FilterResults results = new FilterResults();
                    results.values = matches;
                    results.count = matches.size();
                    return results;
                }

                @SuppressWarnings("unchecked")
                @Override
                protected void publishResults(CharSequence constraint, FilterResults results) {
                    filteredList.clear();
                    if (results != null && results.values != null) {
                        filteredList.addAll((List<Product>) results.values);
                    }
                    if (filteredList.size() > 0) {
                        notifyDataSetChanged();
                    } else {
                        notifyDataSetInvalidated();
                    }
                }

                @Override
                public CharSequence convertResultToString(Object resultValue) {
                    return ((Product) resultValue).name;
                }
            };
        }
    }
}