package rs.co.smartfridge.ui.fridge;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import rs.co.smartfridge.R;
import rs.co.smartfridge.data.entity.Fridge;
import rs.co.smartfridge.data.entity.FridgeItem;
import rs.co.smartfridge.data.entity.FridgeItemDisplay;
import rs.co.smartfridge.service.FridgeService;
import rs.co.smartfridge.util.FridgeVisualHelper;
import rs.co.smartfridge.util.ImageHelper;
import rs.co.smartfridge.util.SettingsHelper;

public class ProductDetailFragment extends Fragment {

    private static final String ARG_FRIDGE_ITEM_ID = "fridge_item_id";

    private int fridgeItemId;
    private FridgeService fridgeService;
    private FridgeItem currentItem;
    private FridgeItemDisplay currentDisplay;
    private List<Fridge> allFridges = new ArrayList<>();

    public static ProductDetailFragment newInstance(int fridgeItemId) {
        ProductDetailFragment fragment = new ProductDetailFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_FRIDGE_ITEM_ID, fridgeItemId);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            fridgeItemId = getArguments().getInt(ARG_FRIDGE_ITEM_ID, -1);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_product_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        fridgeService = new FridgeService(requireContext());

        View cardImage = view.findViewById(R.id.cardDetailImage);
        ImageView ivImage = view.findViewById(R.id.ivDetailImage);
        TextView tvStatusBadge = view.findViewById(R.id.tvDetailStatusBadge);
        TextView tvNumberBadge = view.findViewById(R.id.tvDetailNumberBadge);
        TextView tvName = view.findViewById(R.id.tvDetailName);
        TextView tvCategory = view.findViewById(R.id.tvDetailCategory);
        TextView tvLocation = view.findViewById(R.id.tvDetailLocation);
        TextView tvExpiryDate = view.findViewById(R.id.tvDetailExpiryDate);
        TextView tvAddedDate = view.findViewById(R.id.tvDetailAddedDate);
        TextView tvNotes = view.findViewById(R.id.tvDetailNotes);
        TextView tvQuantity = view.findViewById(R.id.tvDetailQuantity);

        Button btnChangeLocation = view.findViewById(R.id.btnChangeLocation);
        Button btnDecrease = view.findViewById(R.id.btnDecreaseQty);
        Button btnIncrease = view.findViewById(R.id.btnIncreaseQty);
        Button btnAddToBuy = view.findViewById(R.id.btnDetailAddToBuy);
        Button btnRemove = view.findViewById(R.id.btnDetailRemove);

        SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy.", Locale.getDefault());

        fridgeService.getAllFridges().observe(getViewLifecycleOwner(), fridges ->
                allFridges = fridges != null ? fridges : new ArrayList<>());

        fridgeService.getFridgeItemDisplayById(fridgeItemId).observe(getViewLifecycleOwner(), display -> {
            if (display == null) return;
            currentDisplay = display;

            if (display.imageUri != null && !display.imageUri.isEmpty()) {
                if (cardImage != null) cardImage.setVisibility(View.VISIBLE);
                ImageHelper.loadProductImage(ivImage, display.imageUri);
            } else if (cardImage != null) {
                cardImage.setVisibility(View.GONE);
            }

            tvNumberBadge.setText(String.valueOf(display.fridgeItemId));
            tvNumberBadge.setBackground(FridgeVisualHelper.createNumberCircleDrawable(display.fridgeItemId));

            tvName.setText(display.productName);
            tvCategory.setText("Sekcija: " + display.categoryName);

            String fridgeName = (display.fridgeName != null && !display.fridgeName.isEmpty())
                    ? display.fridgeName : "Frižider";
            String slotLabel = (display.compartmentLabel != null && !display.compartmentLabel.isEmpty())
                    ? display.compartmentLabel : "Polica";
            tvLocation.setText("Lokacija: " + fridgeName + " • " + slotLabel);

            tvQuantity.setText(formatQuantity(display.quantity) + " " + display.unit);
            tvExpiryDate.setText("Rok trajanja: " + sdf.format(new Date(display.expiryDate)));

            long diffMs = display.expiryDate - System.currentTimeMillis();
            long daysLeft = TimeUnit.MILLISECONDS.toDays(diffMs);
            int warningDays = SettingsHelper.getWarningDays(requireContext());

            if (diffMs < 0) {
                applyStatusBadgeStyle(tvStatusBadge, "Rok je istekao", "#FFEBEE", "#EF9A9A", "#C62828");
            } else if (daysLeft < warningDays) {
                applyStatusBadgeStyle(tvStatusBadge, "Ističe uskoro (za " + (daysLeft + 1) + " dana)", "#FFF3E0", "#FFCC80", "#EF6C00");
            } else {
                applyStatusBadgeStyle(tvStatusBadge, "Sveže (još " + daysLeft + " dana)", "#E8F5E9", "#A5D6A7", "#2E7D32");
            }
        });

        fridgeService.getFridgeItemById(fridgeItemId).observe(getViewLifecycleOwner(), item -> {
            if (item == null) return;
            currentItem = item;
            tvAddedDate.setText("Dodato u frižider: " + sdf.format(new Date(item.addedDate)));
            String noteText = (item.notes == null || item.notes.isEmpty()) ? "Nema napomene" : item.notes;
            tvNotes.setText("Napomena: " + noteText);
        });

        btnChangeLocation.setOnClickListener(v -> showChangeLocationDialog());

        btnDecrease.setOnClickListener(v -> {
            if (currentItem == null) return;
            double step = getStepForUnit(currentItem.unit);
            double newQty = currentItem.quantity - step;
            if (newQty <= 0) {
                showRemoveDialog();
            } else {
                fridgeService.updateItemQuantity(currentItem.id, newQty);
            }
        });

        btnIncrease.setOnClickListener(v -> {
            if (currentItem == null) return;
            double step = getStepForUnit(currentItem.unit);
            double newQty = currentItem.quantity + step;
            fridgeService.updateItemQuantity(currentItem.id, newQty);
        });

        btnAddToBuy.setOnClickListener(v -> showAddToBuyDialog());

        btnRemove.setOnClickListener(v -> showRemoveDialog());
    }

    private void applyStatusBadgeStyle(TextView badge, String text, String bgHex, String strokeHex, String textHex) {
        badge.setText(text);
        badge.setTextColor(Color.parseColor(textHex));
        float density = getResources().getDisplayMetrics().density;

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(16f * density);
        bg.setColor(Color.parseColor(bgHex));
        bg.setStroke(Math.round(1.2f * density), Color.parseColor(strokeHex));
        badge.setBackground(bg);
    }

    private void showAddToBuyDialog() {
        if (currentItem == null || currentDisplay == null) return;

        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(48, 24, 48, 12);

        TextView tvLabel = new TextView(requireContext());
        tvLabel.setText("Količina za kupovinu (" + currentDisplay.productName + "):");
        tvLabel.setTextSize(15f);
        container.addView(tvLabel);

        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, 16, 0, 8);

        EditText etQuantity = new EditText(requireContext());
        etQuantity.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etQuantity.setText(formatQuantity(currentItem.quantity));
        etQuantity.setSelectAllOnFocus(true);
        LinearLayout.LayoutParams etParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        etQuantity.setLayoutParams(etParams);
        row.addView(etQuantity);

        TextView tvUnit = new TextView(requireContext());
        tvUnit.setText(currentItem.unit);
        tvUnit.setTextSize(16f);
        tvUnit.setPadding(24, 0, 8, 0);
        row.addView(tvUnit);

        container.addView(row);

        new AlertDialog.Builder(requireContext())
                .setTitle("Dodaj na listu za kupovinu")
                .setView(container)
                .setPositiveButton("Dodaj", (dialog, which) -> {
                    String raw = etQuantity.getText().toString().trim().replace(",", ".");
                    double qty;
                    try {
                        qty = Double.parseDouble(raw);
                    } catch (NumberFormatException e) {
                        qty = 0;
                    }
                    if (qty <= 0) {
                        Toast.makeText(requireContext(), "Unesite ispravnu količinu veću od 0.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    fridgeService.addOrMergeToShoppingList(
                            currentItem.productId,
                            qty,
                            currentItem.unit,
                            (merged, totalQty, finalUnit) -> {
                                if (!isAdded()) return;
                                String msg = merged
                                        ? "Spojeno na listi za kupovinu (ukupno: " + formatQuantity(totalQty) + " " + finalUnit + ")"
                                        : "Dodato na listu za kupovinu (" + formatQuantity(totalQty) + " " + finalUnit + ")";
                                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                            }
                    );
                })
                .setNegativeButton("Otkaži", null)
                .show();
    }

    private void showChangeLocationDialog() {
        if (currentItem == null || allFridges.isEmpty()) return;

        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(48, 24, 48, 12);

        TextView tvF = new TextView(requireContext());
        tvF.setText("Frižider / Zamrzivač:");
        container.addView(tvF);

        Spinner spinnerFridge = new Spinner(requireContext());
        List<String> fridgeNames = new ArrayList<>();
        int initialFridgePos = 0;
        for (int i = 0; i < allFridges.size(); i++) {
            Fridge f = allFridges.get(i);
            fridgeNames.add(f.name + " (" + FridgeVisualHelper.getTypeDisplayName(f.type) + ")");
            if (f.id == currentItem.fridgeId) {
                initialFridgePos = i;
            }
        }
        spinnerFridge.setAdapter(new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, fridgeNames));
        container.addView(spinnerFridge);

        TextView tvS = new TextView(requireContext());
        tvS.setText("Nova pozicija (polica / fioka / pregrada):");
        tvS.setPadding(0, 20, 0, 4);
        container.addView(tvS);

        Spinner spinnerSlot = new Spinner(requireContext());
        container.addView(spinnerSlot);

        final List<FridgeVisualHelper.SlotInfo>[] slotHolder = new List[]{new ArrayList<>()};
        final boolean[] firstBind = {true};

        spinnerFridge.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                Fridge chosen = allFridges.get(pos);
                List<FridgeVisualHelper.SlotInfo> slots = FridgeVisualHelper.getSlotsForFridge(chosen);
                slotHolder[0] = slots;
                spinnerSlot.setAdapter(new ArrayAdapter<>(
                        requireContext(), android.R.layout.simple_spinner_dropdown_item, slots));

                if (firstBind[0] && currentItem.compartmentKey != null) {
                    for (int i = 0; i < slots.size(); i++) {
                        if (slots.get(i).key.equals(currentItem.compartmentKey)) {
                            spinnerSlot.setSelection(i);
                            break;
                        }
                    }
                }
                firstBind[0] = false;
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        spinnerFridge.setSelection(initialFridgePos);

        new AlertDialog.Builder(requireContext())
                .setTitle("Premesti artikal #" + currentItem.id)
                .setView(container)
                .setPositiveButton("Sačuvaj lokaciju", (dialog, which) -> {
                    int fPos = spinnerFridge.getSelectedItemPosition();
                    int sPos = spinnerSlot.getSelectedItemPosition();
                    if (fPos < 0 || sPos < 0 || slotHolder[0].isEmpty()) return;

                    Fridge targetFridge = allFridges.get(fPos);
                    FridgeVisualHelper.SlotInfo targetSlot = slotHolder[0].get(sPos);

                    fridgeService.updateItemLocation(
                            currentItem.id,
                            targetFridge.id,
                            targetSlot.key,
                            targetSlot.label,
                            () -> {
                                if (!isAdded()) return;
                                Toast.makeText(
                                        requireContext(),
                                        "Premešteno u: " + targetFridge.name + " • " + targetSlot.label,
                                        Toast.LENGTH_SHORT).show();
                            }
                    );
                })
                .setNegativeButton("Otkaži", null)
                .show();
    }

    private void showRemoveDialog() {
        if (currentItem == null || currentDisplay == null) return;

        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(48, 24, 48, 12);

        TextView tvQuestion = new TextView(requireContext());
        tvQuestion.setText("Šta se desilo sa namirnicom?");
        tvQuestion.setTextSize(15f);
        container.addView(tvQuestion);

        RadioGroup radioGroup = new RadioGroup(requireContext());
        radioGroup.setPadding(0, 16, 0, 16);

        RadioButton rbConsumed = new RadioButton(requireContext());
        rbConsumed.setId(View.generateViewId());
        rbConsumed.setText("Potrošeno");
        rbConsumed.setChecked(true);
        radioGroup.addView(rbConsumed);

        RadioButton rbWasted = new RadioButton(requireContext());
        rbWasted.setId(View.generateViewId());
        rbWasted.setText("Bačeno / Istekao rok");
        radioGroup.addView(rbWasted);

        RadioButton rbMistake = new RadioButton(requireContext());
        rbMistake.setId(View.generateViewId());
        rbMistake.setText("Obriši (uneto greškom)");
        radioGroup.addView(rbMistake);

        container.addView(radioGroup);

        CheckBox cbAddToBuy = new CheckBox(requireContext());
        cbAddToBuy.setText("Dodaj ovaj proizvod na To-Buy listu");
        container.addView(cbAddToBuy);

        new AlertDialog.Builder(requireContext())
                .setTitle("Uklanjanje: " + currentDisplay.productName)
                .setView(container)
                .setPositiveButton("Nastavi", (dialog, which) -> {
                    int selectedId = radioGroup.getCheckedRadioButtonId();
                    boolean addToBuy = cbAddToBuy.isChecked();

                    String status;
                    String reasonText;
                    if (selectedId == rbConsumed.getId()) {
                        status = "CONSUMED";
                        reasonText = "Potrošeno";
                    } else if (selectedId == rbWasted.getId()) {
                        status = "WASTED";
                        reasonText = "Bačeno / Istekao rok";
                    } else {
                        status = null;
                        reasonText = "Obriši (uneto greškom)";
                    }

                    showDeleteConfirmationDialog(status, reasonText, addToBuy);
                })
                .setNegativeButton("Otkaži", null)
                .show();
    }

    private void showDeleteConfirmationDialog(@Nullable String historyStatus, String reasonText, boolean addToBuy) {
        if (currentItem == null || currentDisplay == null) return;

        String message = "Da li ste sigurni da želite da obrišete artikal \""
                + currentDisplay.productName + "\" iz frižidera?\n\nRazlog: " + reasonText;
        if (addToBuy) {
            message += "\nBiće dodat na To-Buy listu.";
        }

        new AlertDialog.Builder(requireContext())
                .setTitle("Potvrda brisanja")
                .setMessage(message)
                .setPositiveButton("Da, obriši", (dialog, which) -> {
                    fridgeService.removeFridgeItem(
                            currentItem.id,
                            currentItem.productId,
                            currentItem.quantity,
                            currentItem.unit,
                            historyStatus,
                            addToBuy,
                            () -> {
                                if (!isAdded()) return;
                                Toast.makeText(requireContext(), "Namirnica uklonjena iz frižidera.", Toast.LENGTH_SHORT).show();
                                requireActivity().getSupportFragmentManager().popBackStack();
                            }
                    );
                })
                .setNegativeButton("Otkaži", null)
                .show();
    }

    private double getStepForUnit(String unit) {
        if ("g".equalsIgnoreCase(unit) || "ml".equalsIgnoreCase(unit)) return 50.0;
        if ("kg".equalsIgnoreCase(unit) || "L".equalsIgnoreCase(unit)) return 0.5;
        return 1.0;
    }

    private String formatQuantity(double qty) {
        if (qty == (long) qty) {
            return String.valueOf((long) qty);
        }
        return String.format(Locale.getDefault(), "%.1f", qty);
    }
}