package rs.co.smartfridge.ui.fridge;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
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
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.res.ResourcesCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import rs.co.smartfridge.R;
import rs.co.smartfridge.data.entity.Fridge;
import rs.co.smartfridge.service.FridgeService;
import rs.co.smartfridge.data.entity.FridgeItemDisplay;
import rs.co.smartfridge.util.FridgeVisualHelper;
import rs.co.smartfridge.util.SettingsHelper;

public class FridgesVisualFragment extends Fragment {

    private FridgeService fridgeService;
    private ChipGroup chipGroupFridges;
    private ImageView ivFridgeTypeIcon;
    private TextView tvFridgeTitle;
    private TextView tvFridgeStructure;
    private TextView tvFridgeDescription;
    private FrameLayout containerFridgeDrawing;
    private TextView tvLegendHeader;
    private LinearLayout containerLegend;

    private List<Fridge> allFridges = new ArrayList<>();
    private int selectedFridgeId = -1;
    private Fridge selectedFridge = null;

    private LiveData<List<FridgeItemDisplay>> currentItemsLiveData;
    private Observer<List<FridgeItemDisplay>> currentItemsObserver;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_fridges_visual, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        fridgeService = new FridgeService(requireContext());
        chipGroupFridges = view.findViewById(R.id.chipGroupFridges);
        ivFridgeTypeIcon = view.findViewById(R.id.ivFridgeTypeIcon);
        tvFridgeTitle = view.findViewById(R.id.tvFridgeTitle);
        tvFridgeStructure = view.findViewById(R.id.tvFridgeStructure);
        tvFridgeDescription = view.findViewById(R.id.tvFridgeDescription);
        containerFridgeDrawing = view.findViewById(R.id.containerFridgeDrawing);
        tvLegendHeader = view.findViewById(R.id.tvLegendHeader);
        containerLegend = view.findViewById(R.id.containerLegend);

        Button btnAddNewFridge = view.findViewById(R.id.btnAddNewFridge);
        Button btnEditFridge = view.findViewById(R.id.btnEditFridge);
        Button btnDeleteFridge = view.findViewById(R.id.btnDeleteFridge);
        Button btnAddItemToFridge = view.findViewById(R.id.btnAddItemToFridge);

        btnAddNewFridge.setOnClickListener(v -> showFridgeEditorDialog(null));
        btnEditFridge.setOnClickListener(v -> {
            if (selectedFridge != null) {
                showFridgeEditorDialog(selectedFridge);
            }
        });
        btnDeleteFridge.setOnClickListener(v -> {
            if (selectedFridge != null) {
                confirmDeleteFridge(selectedFridge);
            }
        });

        if (btnAddItemToFridge != null) {
            btnAddItemToFridge.setOnClickListener(v -> {
                if (selectedFridgeId == -1) return;
                requireActivity().getSupportFragmentManager()
                        .beginTransaction()
                        .replace(R.id.fragment_container, AddFridgeItemFragment.newInstance(selectedFridgeId))
                        .addToBackStack(null)
                        .commit();
            });
        }

        fridgeService.getAllFridges().observe(getViewLifecycleOwner(), fridges -> {
            allFridges = fridges != null ? fridges : new ArrayList<>();
            renderFridgeChips();
        });
    }

    private void renderFridgeChips() {
        chipGroupFridges.removeAllViews();

        if (allFridges.isEmpty()) {
            selectedFridge = null;
            selectedFridgeId = -1;
            tvFridgeTitle.setText("Nema dodatih frižidera");
            tvFridgeStructure.setText("");
            tvFridgeDescription.setText("Kliknite '+ Novi frižider' da dodate prvi uređaj.");
            containerFridgeDrawing.removeAllViews();
            containerLegend.removeAllViews();
            return;
        }

        Fridge found = null;
        for (Fridge f : allFridges) {
            if (f.id == selectedFridgeId) {
                found = f;
                break;
            }
        }
        if (found == null) {
            found = allFridges.get(0);
            selectedFridgeId = found.id;
        }
        selectedFridge = found;

        for (Fridge fridge : allFridges) {
            Chip chip = new Chip(requireContext());
            chip.setText(fridge.name);
            chip.setCheckable(true);
            chip.setChecked(fridge.id == selectedFridgeId);
            chip.setChipIconResource(FridgeVisualHelper.getTypeIconRes(fridge.type));
            chip.setChipIconVisible(true);
            chip.setChipIconTint(null);
            applyAppFont(chip, false);

            chip.setOnClickListener(v -> {
                selectedFridgeId = fridge.id;
                selectedFridge = fridge;
                bindSelectedFridge(fridge);
            });
            chipGroupFridges.addView(chip);
        }

        bindSelectedFridge(selectedFridge);
    }

    private void bindSelectedFridge(Fridge fridge) {
        if (ivFridgeTypeIcon != null) {
            ivFridgeTypeIcon.setImageResource(FridgeVisualHelper.getTypeIconRes(fridge.type));
        }
        tvFridgeTitle.setText(fridge.name);
        tvFridgeStructure.setText(FridgeVisualHelper.getStructureSummary(fridge));

        if (fridge.description != null && !fridge.description.trim().isEmpty()) {
            tvFridgeDescription.setVisibility(View.VISIBLE);
            tvFridgeDescription.setText(fridge.description.trim());
        } else {
            tvFridgeDescription.setVisibility(View.GONE);
        }

        if (currentItemsLiveData != null && currentItemsObserver != null) {
            currentItemsLiveData.removeObserver(currentItemsObserver);
        }

        currentItemsLiveData = fridgeService.getFridgeItemsDisplayByFridge(fridge.id);
        currentItemsObserver = items -> {
            List<FridgeItemDisplay> safeItems = items != null ? items : new ArrayList<>();
            drawFridgeScheme(fridge, safeItems);
            renderLegend(safeItems);
        };
        currentItemsLiveData.observe(getViewLifecycleOwner(), currentItemsObserver);
    }

    private void drawFridgeScheme(Fridge fridge, List<FridgeItemDisplay> items) {
        containerFridgeDrawing.removeAllViews();

        List<FridgeVisualHelper.SlotInfo> slots = FridgeVisualHelper.getSlotsForFridge(fridge);
        Map<String, List<FridgeItemDisplay>> itemsBySlot = new HashMap<>();
        for (FridgeVisualHelper.SlotInfo slot : slots) {
            itemsBySlot.put(slot.key, new ArrayList<>());
        }

        String fallbackKey = slots.isEmpty() ? "" : slots.get(0).key;
        for (FridgeItemDisplay item : items) {
            String key = (item.compartmentKey != null && itemsBySlot.containsKey(item.compartmentKey))
                    ? item.compartmentKey
                    : fallbackKey;
            List<FridgeItemDisplay> bucket = itemsBySlot.get(key);
            if (bucket != null) {
                bucket.add(item);
            }
        }

        LinearLayout outerFrame = new LinearLayout(requireContext());
        outerFrame.setOrientation(LinearLayout.VERTICAL);
        outerFrame.setBackgroundResource(R.drawable.bg_fridge_frame);
        outerFrame.setPadding(dp(12), dp(12), dp(12), dp(12));
        FrameLayout.LayoutParams frameParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        outerFrame.setLayoutParams(frameParams);

        if (Fridge.TYPE_CHEST_FREEZER.equals(fridge.type)) {
            buildChestFreezerView(outerFrame, slots, itemsBySlot);
        } else if (Fridge.TYPE_SIDE_BY_SIDE_FREEZER_LEFT.equals(fridge.type) || Fridge.TYPE_SIDE_BY_SIDE_FRIDGE_LEFT.equals(fridge.type)) {
            buildDoubleFridgeView(outerFrame, slots, itemsBySlot);
        } else if (Fridge.TYPE_COMBO_BOTTOM_FREEZER.equals(fridge.type)
                || Fridge.TYPE_COMBO_TOP_FREEZER.equals(fridge.type)) {
            buildCombinedFridgeView(outerFrame, slots, itemsBySlot);
        } else {
            // TYPE_SAMO_FRIZIDER ili TYPE_USPRAVNI_ZAMRZIVAC
            boolean showDrawerHandle = Fridge.TYPE_UPRIGHT_FREEZER.equals(fridge.type);
            for (FridgeVisualHelper.SlotInfo slot : slots) {
                outerFrame.addView(createCompartmentBox(slot, itemsBySlot.get(slot.key), showDrawerHandle));
            }
        }

        containerFridgeDrawing.addView(outerFrame);
    }

    private void buildChestFreezerView(LinearLayout parent,
                                       List<FridgeVisualHelper.SlotInfo> slots,
                                       Map<String, List<FridgeItemDisplay>> itemsBySlot) {
        LinearLayout lidBar = new LinearLayout(requireContext());
        lidBar.setOrientation(LinearLayout.HORIZONTAL);
        lidBar.setGravity(Gravity.CENTER);
        lidBar.setPadding(dp(8), dp(6), dp(8), dp(6));
        GradientDrawable lidBg = new GradientDrawable();
        lidBg.setColor(Color.parseColor("#CFD8DC"));
        lidBg.setCornerRadius(dp(6));
        lidBg.setStroke(dp(1), Color.parseColor("#78909C"));
        lidBar.setBackground(lidBg);

        ImageView ivLidHandle = new ImageView(requireContext());
        ivLidHandle.setImageResource(R.drawable.ic_handle_lid);
        ivLidHandle.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ivLidHandle.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(18)));
        lidBar.addView(ivLidHandle);

        LinearLayout.LayoutParams lidParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lidParams.bottomMargin = dp(8);
        parent.addView(lidBar, lidParams);

        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        for (int i = 0; i < slots.size(); i++) {
            FridgeVisualHelper.SlotInfo slot = slots.get(i);
            int maxBadges = (slots.size() <= 1) ? 6 : (slots.size() == 2 ? 3 : 2);
            View box = createCompartmentBox(slot, itemsBySlot.get(slot.key), false, maxBadges);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            lp.setMargins(i == 0 ? 0 : dp(3), 0, i == slots.size() - 1 ? 0 : dp(3), 0);
            box.setLayoutParams(lp);
            box.setMinimumHeight(dp(120));
            row.addView(box);
        }

        parent.addView(row);
    }

    private void buildCombinedFridgeView(LinearLayout parent,
                                         List<FridgeVisualHelper.SlotInfo> slots,
                                         Map<String, List<FridgeItemDisplay>> itemsBySlot) {
        List<FridgeVisualHelper.SlotInfo> topSlots = new ArrayList<>();
        List<FridgeVisualHelper.SlotInfo> bottomSlots = new ArrayList<>();
        for (FridgeVisualHelper.SlotInfo slot : slots) {
            if (slot.key.startsWith("G")) {
                topSlots.add(slot);
            } else {
                bottomSlots.add(slot);
            }
        }

        for (FridgeVisualHelper.SlotInfo slot : topSlots) {
            parent.addView(createCompartmentBox(slot, itemsBySlot.get(slot.key), slot.isFreezerZone));
        }

        View divider = new View(requireContext());
        divider.setBackgroundColor(Color.parseColor("#5D3A1A"));
        LinearLayout.LayoutParams divParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(5));
        divParams.topMargin = dp(6);
        divParams.bottomMargin = dp(6);
        parent.addView(divider, divParams);

        for (FridgeVisualHelper.SlotInfo slot : bottomSlots) {
            parent.addView(createCompartmentBox(slot, itemsBySlot.get(slot.key), slot.isFreezerZone));
        }
    }

    private void buildDoubleFridgeView(LinearLayout parent,
                                       List<FridgeVisualHelper.SlotInfo> slots,
                                       Map<String, List<FridgeItemDisplay>> itemsBySlot) {
        LinearLayout columns = new LinearLayout(requireContext());
        columns.setOrientation(LinearLayout.HORIZONTAL);
        columns.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout leftCol = new LinearLayout(requireContext());
        leftCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams leftParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        leftParams.rightMargin = dp(4);
        leftCol.setLayoutParams(leftParams);

        View centerDivider = new View(requireContext());
        centerDivider.setBackgroundColor(Color.parseColor("#5D3A1A"));
        LinearLayout.LayoutParams divParams = new LinearLayout.LayoutParams(
                dp(4), ViewGroup.LayoutParams.MATCH_PARENT);
        centerDivider.setLayoutParams(divParams);

        LinearLayout rightCol = new LinearLayout(requireContext());
        rightCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rightParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rightParams.leftMargin = dp(4);
        rightCol.setLayoutParams(rightParams);

        for (FridgeVisualHelper.SlotInfo slot : slots) {
            View box = createCompartmentBox(slot, itemsBySlot.get(slot.key), slot.isFreezerZone, 3);
            if (slot.key.startsWith("L")) {
                leftCol.addView(box);
            } else {
                rightCol.addView(box);
            }
        }

        columns.addView(leftCol);
        columns.addView(centerDivider);
        columns.addView(rightCol);
        parent.addView(columns);
    }

    private View createCompartmentBox(FridgeVisualHelper.SlotInfo slot,
                                      @Nullable List<FridgeItemDisplay> slotItems,
                                      boolean showDrawerHandle) {
        return createCompartmentBox(slot, slotItems, showDrawerHandle, 6);
    }

    private View createCompartmentBox(FridgeVisualHelper.SlotInfo slot,
                                      @Nullable List<FridgeItemDisplay> slotItems,
                                      boolean showDrawerHandle,
                                      int maxTotalBadges) {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(8), dp(6), dp(8), dp(8));

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(8));
        if (slot.isFreezerZone) {
            bg.setColor(Color.parseColor("#E3F2FD"));
            bg.setStroke(dp(1), Color.parseColor("#64B5F6"));
        } else {
            bg.setColor(Color.parseColor("#FFFDF7"));
            bg.setStroke(dp(1), Color.parseColor("#BCAAA4"));
        }
        box.setBackground(bg);

        LinearLayout.LayoutParams boxParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        boxParams.bottomMargin = dp(6);
        box.setLayoutParams(boxParams);

        if (showDrawerHandle) {
            ImageView ivHandle = new ImageView(requireContext());
            ivHandle.setImageResource(R.drawable.ic_handle_drawer);
            ivHandle.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(dp(36), dp(12));
            handleParams.gravity = Gravity.CENTER_HORIZONTAL;
            handleParams.bottomMargin = dp(4);
            box.addView(ivHandle, handleParams);
        }

        LinearLayout headerRow = new LinearLayout(requireContext());
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        if (slot.isFreezerZone) {
            ImageView ivSnow = new ImageView(requireContext());
            ivSnow.setImageResource(R.drawable.ic_snowflake);
            ivSnow.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams snowParams = new LinearLayout.LayoutParams(dp(16), dp(16));
            snowParams.rightMargin = dp(4);
            headerRow.addView(ivSnow, snowParams);
        }

        TextView tvLabel = new TextView(requireContext());
        tvLabel.setText(slot.label);
        tvLabel.setTextSize(12f);
        tvLabel.setTextColor(slot.isFreezerZone ? Color.parseColor("#0D47A1") : Color.parseColor("#5D4037"));
        applyAppFont(tvLabel, true);
        headerRow.addView(tvLabel);

        box.addView(headerRow);

        if (slotItems == null || slotItems.isEmpty()) {
            TextView tvEmpty = new TextView(requireContext());
            tvEmpty.setText("Prazno");
            tvEmpty.setTextSize(11f);
            tvEmpty.setTextColor(Color.parseColor("#9E9E9E"));
            tvEmpty.setPadding(0, dp(4), 0, 0);
            applyAppFont(tvEmpty, false);
            box.addView(tvEmpty);
        } else {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(6), 0, 0);

            int safeMax = Math.max(2, maxTotalBadges);
            int total = slotItems.size();
            boolean hasOverflow = total > safeMax;
            int visibleCount = hasOverflow ? (safeMax - 1) : total;

            for (int i = 0; i < visibleCount; i++) {
                FridgeItemDisplay item = slotItems.get(i);
                TextView badge = createNumberBadgeView(item.fridgeItemId, dp(32));
                LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(dp(32), dp(32));
                if (i < visibleCount - 1 || hasOverflow) {
                    badgeParams.rightMargin = dp(6);
                }
                badge.setLayoutParams(badgeParams);
                badge.setOnClickListener(v -> openProductDetail(item.fridgeItemId));
                row.addView(badge);
            }

            if (hasOverflow) {
                int hiddenCount = total - visibleCount;
                TextView overflowBadge = createOverflowBadgeView(hiddenCount, dp(32));
                overflowBadge.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(32)));
                overflowBadge.setOnClickListener(v -> showSlotItemsPopupDialog(slot, slotItems));
                row.addView(overflowBadge);
            }

            box.addView(row);
            box.setOnClickListener(v -> showSlotItemsPopupDialog(slot, slotItems));
        }

        return box;
    }

    private void renderLegend(List<FridgeItemDisplay> items) {
        containerLegend.removeAllViews();

        if (items.isEmpty()) {
            tvLegendHeader.setText("Legenda artikala u ovom frižideru (0):");
            TextView tvEmpty = new TextView(requireContext());
            tvEmpty.setText("Trenutno nema namirnica u ovom frižideru.");
            tvEmpty.setTextColor(Color.parseColor("#757575"));
            tvEmpty.setTextSize(13f);
            tvEmpty.setPadding(dp(4), dp(4), dp(4), dp(4));
            applyAppFont(tvEmpty, false);
            containerLegend.addView(tvEmpty);
            return;
        }

        tvLegendHeader.setText("Legenda artikala u ovom frižideru (" + items.size() + "):");
        SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy.", Locale.getDefault());

        for (FridgeItemDisplay item : items) {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(8), dp(10), dp(8));

            GradientDrawable rowBg = new GradientDrawable();
            rowBg.setColor(Color.parseColor("#FFF9EC"));
            rowBg.setCornerRadius(dp(10));
            rowBg.setStroke(dp(1), Color.parseColor("#D7CCC8"));
            row.setBackground(rowBg);

            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowParams.bottomMargin = dp(6);
            row.setLayoutParams(rowParams);

            TextView badge = createNumberBadgeView(item.fridgeItemId, dp(30));
            LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(dp(30), dp(30));
            badgeParams.rightMargin = dp(10);
            row.addView(badge, badgeParams);

            LinearLayout textCol = new LinearLayout(requireContext());
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvName = new TextView(requireContext());
            tvName.setText(item.productName + " (" + formatQuantity(item.quantity) + " " + item.unit + ")");
            tvName.setTextSize(14f);
            tvName.setTextColor(Color.parseColor("#3E2723"));
            applyAppFont(tvName, true);
            textCol.addView(tvName);

            String slotText = (item.compartmentLabel != null && !item.compartmentLabel.isEmpty())
                    ? item.compartmentLabel : "Polica";
            TextView tvMeta = new TextView(requireContext());
            tvMeta.setText(slotText + " • Rok: " + sdf.format(new Date(item.expiryDate)));
            tvMeta.setTextSize(12f);
            tvMeta.setTextColor(Color.parseColor("#6D4C41"));
            applyAppFont(tvMeta, false);
            textCol.addView(tvMeta);

            row.addView(textCol);
            row.setOnClickListener(v -> openProductDetail(item.fridgeItemId));
            containerLegend.addView(row);
        }
    }

    private TextView createNumberBadgeView(int number, int sizePx) {
        TextView tv = new TextView(requireContext());
        tv.setText(String.valueOf(number));
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(12f);
        tv.setGravity(Gravity.CENTER);
        tv.setWidth(sizePx);
        tv.setHeight(sizePx);
        tv.setBackground(FridgeVisualHelper.createNumberCircleDrawable(number));
        applyAppFont(tv, true);
        return tv;
    }

    private TextView createOverflowBadgeView(int hiddenCount, int sizePx) {
        TextView tv = new TextView(requireContext());
        tv.setText("+" + hiddenCount);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(12f);
        tv.setGravity(Gravity.CENTER);
        tv.setWidth(sizePx);
        tv.setHeight(sizePx);

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(Color.parseColor("#546E7A"));
        bg.setStroke(3, Color.WHITE);
        tv.setBackground(bg);

        applyAppFont(tv, true);
        return tv;
    }

    private void showSlotItemsPopupDialog(FridgeVisualHelper.SlotInfo slot, List<FridgeItemDisplay> slotItems) {
        ScrollView scrollView = new ScrollView(requireContext());
        LinearLayout listLayout = new LinearLayout(requireContext());
        listLayout.setOrientation(LinearLayout.VERTICAL);
        listLayout.setPadding(dp(16), dp(12), dp(16), dp(8));
        scrollView.addView(listLayout);

        SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy.", Locale.getDefault());

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(slot.label + " (" + slotItems.size() + ")")
                .setView(scrollView)
                .setPositiveButton("Zatvori", null)
                .create();

        for (FridgeItemDisplay item : slotItems) {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(8), dp(10), dp(8));

            GradientDrawable rowBg = new GradientDrawable();
            rowBg.setColor(Color.parseColor("#FFF9EC"));
            rowBg.setCornerRadius(dp(10));
            rowBg.setStroke(dp(1), Color.parseColor("#D7CCC8"));
            row.setBackground(rowBg);

            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowParams.bottomMargin = dp(6);
            row.setLayoutParams(rowParams);

            TextView badge = createNumberBadgeView(item.fridgeItemId, dp(30));
            LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(dp(30), dp(30));
            badgeParams.rightMargin = dp(10);
            row.addView(badge, badgeParams);

            LinearLayout textCol = new LinearLayout(requireContext());
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvName = new TextView(requireContext());
            tvName.setText(item.productName + " (" + formatQuantity(item.quantity) + " " + item.unit + ")");
            tvName.setTextSize(14f);
            tvName.setTextColor(Color.parseColor("#3E2723"));
            applyAppFont(tvName, true);
            textCol.addView(tvName);

            TextView tvMeta = new TextView(requireContext());
            tvMeta.setText("Rok: " + sdf.format(new Date(item.expiryDate)));
            tvMeta.setTextSize(12f);
            tvMeta.setTextColor(Color.parseColor("#6D4C41"));
            applyAppFont(tvMeta, false);
            textCol.addView(tvMeta);

            row.addView(textCol);
            row.setOnClickListener(v -> {
                dialog.dismiss();
                openProductDetail(item.fridgeItemId);
            });
            listLayout.addView(row);
        }

        dialog.show();
    }

    private void openProductDetail(int fridgeItemId) {
        requireActivity().getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container, ProductDetailFragment.newInstance(fridgeItemId))
                .addToBackStack(null)
                .commit();
    }

    private void showFridgeEditorDialog(@Nullable Fridge existing) {
        ScrollView scrollView = new ScrollView(requireContext());
        LinearLayout dialogLayout = new LinearLayout(requireContext());
        dialogLayout.setOrientation(LinearLayout.VERTICAL);
        dialogLayout.setPadding(dp(20), dp(14), dp(20), dp(8));
        scrollView.addView(dialogLayout);

        TextView tvNameLabel = new TextView(requireContext());
        tvNameLabel.setText("Naziv frižidera / zamrzivača:");
        applyAppFont(tvNameLabel, true);
        dialogLayout.addView(tvNameLabel);

        EditText etName = new EditText(requireContext());
        etName.setHint("npr. Kuhinjski frižider");
        if (existing != null) etName.setText(existing.name);
        dialogLayout.addView(etName);

        TextView tvTypeLabel = new TextView(requireContext());
        tvTypeLabel.setText("Tip uređaja:");
        tvTypeLabel.setPadding(0, dp(10), 0, 0);
        applyAppFont(tvTypeLabel, true);
        dialogLayout.addView(tvTypeLabel);

        String[] mainTypes = {
                "Frižider (jednodelni)",
                "Kombinovani",
                "Dupli",
                "Sandučar",
                "Uspravni zamrzivač"
        };
        Spinner spinnerType = new Spinner(requireContext());
        spinnerType.setAdapter(new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, mainTypes));
        dialogLayout.addView(spinnerType);

        TextView tvOrientLabel = new TextView(requireContext());
        tvOrientLabel.setText("Raspored delova:");
        tvOrientLabel.setPadding(0, dp(10), 0, 0);
        applyAppFont(tvOrientLabel, true);
        dialogLayout.addView(tvOrientLabel);

        Spinner spinnerOrientation = new Spinner(requireContext());
        dialogLayout.addView(spinnerOrientation);

        TextView tvPrimaryLabel = new TextView(requireContext());
        tvPrimaryLabel.setPadding(0, dp(10), 0, 0);
        applyAppFont(tvPrimaryLabel, true);
        dialogLayout.addView(tvPrimaryLabel);

        EditText etPrimary = new EditText(requireContext());
        etPrimary.setInputType(InputType.TYPE_CLASS_NUMBER);
        dialogLayout.addView(etPrimary);

        TextView tvSecondaryLabel = new TextView(requireContext());
        tvSecondaryLabel.setPadding(0, dp(10), 0, 0);
        applyAppFont(tvSecondaryLabel, true);
        dialogLayout.addView(tvSecondaryLabel);

        EditText etSecondary = new EditText(requireContext());
        etSecondary.setInputType(InputType.TYPE_CLASS_NUMBER);
        dialogLayout.addView(etSecondary);

        TextView tvDescLabel = new TextView(requireContext());
        tvDescLabel.setText("Opis / karakteristike (opciono):");
        tvDescLabel.setPadding(0, dp(10), 0, 0);
        applyAppFont(tvDescLabel, true);
        dialogLayout.addView(tvDescLabel);

        EditText etDescription = new EditText(requireContext());
        etDescription.setHint("npr. No-Frost, u podrumu...");
        if (existing != null && existing.description != null) {
            etDescription.setText(existing.description);
        }
        dialogLayout.addView(etDescription);

        int initialMainPos = 1;
        int initialOrientPos = 0;
        if (existing != null) {
            switch (existing.type) {
                case Fridge.TYPE_FRIDGE_ONLY:
                    initialMainPos = 0;
                    break;
                case Fridge.TYPE_COMBO_BOTTOM_FREEZER:
                    initialMainPos = 1;
                    initialOrientPos = 0;
                    break;
                case Fridge.TYPE_COMBO_TOP_FREEZER:
                    initialMainPos = 1;
                    initialOrientPos = 1;
                    break;
                case Fridge.TYPE_SIDE_BY_SIDE_FREEZER_LEFT:
                    initialMainPos = 2;
                    initialOrientPos = 0;
                    break;
                case Fridge.TYPE_SIDE_BY_SIDE_FRIDGE_LEFT:
                    initialMainPos = 2;
                    initialOrientPos = 1;
                    break;
                case Fridge.TYPE_CHEST_FREEZER:
                    initialMainPos = 3;
                    break;
                case Fridge.TYPE_UPRIGHT_FREEZER:
                    initialMainPos = 4;
                    break;
            }
        }

        final int targetInitialOrient = initialOrientPos;
        final boolean[] firstTypeBind = {true};

        Runnable updateCountFields = () -> {
            int mainPos = spinnerType.getSelectedItemPosition();
            int orientPos = spinnerOrientation.getSelectedItemPosition();
            String currentType = resolveFridgeType(mainPos, orientPos);
            int[] limits = getMaxCountsForType(currentType);

            etPrimary.setError(null);
            etSecondary.setError(null);

            switch (currentType) {
                case Fridge.TYPE_FRIDGE_ONLY:
                    tvPrimaryLabel.setText("Broj polica (1–" + limits[0] + "):");
                    tvSecondaryLabel.setVisibility(View.GONE);
                    etSecondary.setVisibility(View.GONE);
                    break;
                case Fridge.TYPE_CHEST_FREEZER:
                    tvPrimaryLabel.setText("Broj pregrada (1–" + limits[0] + "):");
                    tvSecondaryLabel.setVisibility(View.GONE);
                    etSecondary.setVisibility(View.GONE);
                    break;
                case Fridge.TYPE_UPRIGHT_FREEZER:
                    tvPrimaryLabel.setText("Broj fioka (1–" + limits[0] + "):");
                    tvSecondaryLabel.setVisibility(View.GONE);
                    etSecondary.setVisibility(View.GONE);
                    break;
                case Fridge.TYPE_COMBO_TOP_FREEZER:
                    tvPrimaryLabel.setText("Gore – Zamrzivač fioke (1–" + limits[0] + "):");
                    tvSecondaryLabel.setText("Dole – Frižider police (1–" + limits[1] + "):");
                    tvSecondaryLabel.setVisibility(View.VISIBLE);
                    etSecondary.setVisibility(View.VISIBLE);
                    break;
                case Fridge.TYPE_SIDE_BY_SIDE_FREEZER_LEFT:
                    tvPrimaryLabel.setText("Levo – Zamrzivač police (1–" + limits[0] + "):");
                    tvSecondaryLabel.setText("Desno – Frižider police (1–" + limits[1] + "):");
                    tvSecondaryLabel.setVisibility(View.VISIBLE);
                    etSecondary.setVisibility(View.VISIBLE);
                    break;
                case Fridge.TYPE_SIDE_BY_SIDE_FRIDGE_LEFT:
                    tvPrimaryLabel.setText("Levo – Frižider police (1–" + limits[0] + "):");
                    tvSecondaryLabel.setText("Desno – Zamrzivač police (1–" + limits[1] + "):");
                    tvSecondaryLabel.setVisibility(View.VISIBLE);
                    etSecondary.setVisibility(View.VISIBLE);
                    break;
                case Fridge.TYPE_COMBO_BOTTOM_FREEZER:
                default:
                    tvPrimaryLabel.setText("Gore – Frižider police (1–" + limits[0] + "):");
                    tvSecondaryLabel.setText("Dole – Zamrzivač fioke (1–" + limits[1] + "):");
                    tvSecondaryLabel.setVisibility(View.VISIBLE);
                    etSecondary.setVisibility(View.VISIBLE);
                    break;
            }
        };

        spinnerType.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (pos == 1) {
                    String[] opts = {"Gore frižider, dole zamrzivač", "Gore zamrzivač, dole frižider"};
                    spinnerOrientation.setAdapter(new ArrayAdapter<>(
                            requireContext(), android.R.layout.simple_spinner_dropdown_item, opts));
                    tvOrientLabel.setVisibility(View.VISIBLE);
                    spinnerOrientation.setVisibility(View.VISIBLE);
                    spinnerOrientation.setSelection(firstTypeBind[0] ? targetInitialOrient : 0);
                } else if (pos == 2) {
                    String[] opts = {"Levo zamrzivač, desno frižider", "Levo frižider, desno zamrzivač"};
                    spinnerOrientation.setAdapter(new ArrayAdapter<>(
                            requireContext(), android.R.layout.simple_spinner_dropdown_item, opts));
                    tvOrientLabel.setVisibility(View.VISIBLE);
                    spinnerOrientation.setVisibility(View.VISIBLE);
                    spinnerOrientation.setSelection(firstTypeBind[0] ? targetInitialOrient : 0);
                } else {
                    tvOrientLabel.setVisibility(View.GONE);
                    spinnerOrientation.setVisibility(View.GONE);
                }

                if (firstTypeBind[0] && existing != null) {
                    etPrimary.setText(String.valueOf(existing.primaryCount));
                    etSecondary.setText(String.valueOf(existing.secondaryCount > 0 ? existing.secondaryCount : 3));
                } else {
                    if (pos == 3) {
                        etPrimary.setText("3");
                    } else if (pos == 4) {
                        etPrimary.setText("6");
                    } else if (pos == 0) {
                        etPrimary.setText("5");
                    } else {
                        etPrimary.setText("4");
                        etSecondary.setText("3");
                    }
                }
                firstTypeBind[0] = false;
                updateCountFields.run();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        spinnerOrientation.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updateCountFields.run();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        spinnerType.setSelection(initialMainPos);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(existing == null ? "Novi frižider" : "Izmeni frižider")
                .setView(scrollView)
                .setNegativeButton("Otkaži", null)
                .setPositiveButton("Sačuvaj", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            if (name.isEmpty()) {
                etName.setError("Unesite naziv frižidera");
                return;
            }

            String finalType = resolveFridgeType(
                    spinnerType.getSelectedItemPosition(),
                    spinnerOrientation.getSelectedItemPosition()
            );

            int[] limits = getMaxCountsForType(finalType);
            Integer primary = parseStrictInt(etPrimary, 1, limits[0]);
            if (primary == null) {
                Toast.makeText(requireContext(), "Broj mora biti između 1 i " + limits[0], Toast.LENGTH_SHORT).show();
                return;
            }

            int secondary = 0;
            if (limits[1] > 0) {
                Integer sec = parseStrictInt(etSecondary, 1, limits[1]);
                if (sec == null) {
                    Toast.makeText(requireContext(), "Drugi broj mora biti između 1 i " + limits[1], Toast.LENGTH_SHORT).show();
                    return;
                }
                secondary = sec;
            }

            String description = etDescription.getText().toString().trim();
            final int finalPrimary = primary;
            final int finalSecondary = secondary;


            if (existing == null) {
                Fridge newFridge = new Fridge(name, finalType, finalPrimary, finalSecondary, description);
                fridgeService.addFridge(newFridge, newId -> {
                    if (!isAdded()) return;
                    selectedFridgeId = (int) newId;
                    Toast.makeText(requireContext(), "Frižider dodat!", Toast.LENGTH_SHORT).show();
                });
            } else {
                existing.name = name;
                existing.type = finalType;
                existing.primaryCount = finalPrimary;
                existing.secondaryCount = finalSecondary;
                existing.description = description;
                fridgeService.updateFridge(existing, () -> {
                    if (!isAdded()) return;
                    Toast.makeText(requireContext(), "Frižider izmenjen!", Toast.LENGTH_SHORT).show();
                });
            }

            dialog.dismiss();
        }));

        dialog.show();
    }

    private void confirmDeleteFridge(Fridge fridge) {
        if (allFridges.size() <= 1) {
            Toast.makeText(requireContext(),
                    "Ne možete obrisati poslednji frižider u aplikaciji.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(requireContext())
                .setTitle("Obriši frižider")
                .setMessage("Da li sigurno želite da obrišete \"" + fridge.name + "\"? "
                        + "Svi artikli koji se trenutno nalaze u njemu biće takođe obrisani.")
                .setPositiveButton("Obriši", (dialog, which) ->
                        fridgeService.deleteFridge(fridge.id, () -> {
                            if (!isAdded()) return;
                            selectedFridgeId = -1;
                            Toast.makeText(requireContext(),
                                    "Frižider je obrisan.",
                                    Toast.LENGTH_SHORT).show();
                        }))
                .setNegativeButton("Otkaži", null)
                .show();
    }

    private String resolveFridgeType(int mainPos, int orientPos) {
        switch (mainPos) {
            case 0:
                return Fridge.TYPE_FRIDGE_ONLY;
            case 1:
                return orientPos == 1 ? Fridge.TYPE_COMBO_TOP_FREEZER : Fridge.TYPE_COMBO_BOTTOM_FREEZER;
            case 2:
                return orientPos == 1 ? Fridge.TYPE_SIDE_BY_SIDE_FRIDGE_LEFT : Fridge.TYPE_SIDE_BY_SIDE_FREEZER_LEFT;
            case 3:
                return Fridge.TYPE_CHEST_FREEZER;
            case 4:
                return Fridge.TYPE_UPRIGHT_FREEZER;
            default:
                return Fridge.TYPE_COMBO_BOTTOM_FREEZER;
        }
    }

    private int[] getMaxCountsForType(String type) {
        if (Fridge.TYPE_FRIDGE_ONLY.equals(type)) return new int[]{10, 0};
        if (Fridge.TYPE_CHEST_FREEZER.equals(type)) return new int[]{6, 0};
        if (Fridge.TYPE_UPRIGHT_FREEZER.equals(type)) return new int[]{10, 0};
        if (Fridge.TYPE_COMBO_TOP_FREEZER.equals(type)) return new int[]{6, 8};
        if (Fridge.TYPE_SIDE_BY_SIDE_FREEZER_LEFT.equals(type) || Fridge.TYPE_SIDE_BY_SIDE_FRIDGE_LEFT.equals(type)) {
            return new int[]{8, 8};
        }
        return new int[]{8, 6};
    }

    private Integer parseStrictInt(EditText et, int min, int max) {
        String text = et.getText().toString().trim();
        try {
            int val = Integer.parseInt(text);
            if (val < min || val > max) {
                et.setError("Dozvoljeno: " + min + "–" + max);
                return null;
            }
            et.setError(null);
            return val;
        } catch (NumberFormatException e) {
            et.setError("Unesite broj (" + min + "–" + max + ")");
            return null;
        }
    }

    private void applyAppFont(TextView tv, boolean bold) {
        if (SettingsHelper.isPixelFontEnabled(requireContext())) {
            Typeface tf = ResourcesCompat.getFont(
                    requireContext(),
                    bold ? R.font.pixelify_sans_bold : R.font.pixelify_sans_regular
            );
            if (tf != null) {
                tv.setTypeface(tf);
                return;
            }
        }
        tv.setTypeface(null, bold ? Typeface.BOLD : Typeface.NORMAL);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private String formatQuantity(double qty) {
        if (qty == (long) qty) {
            return String.valueOf((long) qty);
        }
        return String.format(Locale.getDefault(), "%.1f", qty);
    }
}