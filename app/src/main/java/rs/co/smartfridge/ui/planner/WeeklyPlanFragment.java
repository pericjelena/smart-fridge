package rs.co.smartfridge.ui.planner;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;

import com.google.android.material.chip.ChipGroup;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import rs.co.smartfridge.R;
import rs.co.smartfridge.data.entity.Meal;
import rs.co.smartfridge.data.entity.WeeklyPlanDisplay;
import rs.co.smartfridge.service.MealPlanService;
import rs.co.smartfridge.util.UnitHelper;
import rs.co.smartfridge.util.WeeklyPlanSyncHelper;

public class WeeklyPlanFragment extends Fragment {

    private static final String STATE_WEEK_OFFSET = "week_offset";
    private static final String STATE_DAY_INDEX = "day_index";

    private static final String[] DAY_NAMES = {
            "Ponedeljak", "Utorak", "Sreda", "Četvrtak", "Petak", "Subota", "Nedelja"
    };
    private static final int[] CHIP_IDS = {
            R.id.chipMon, R.id.chipTue, R.id.chipWed, R.id.chipThu, R.id.chipFri, R.id.chipSat, R.id.chipSun
    };

    private MealPlanService mealPlanService;
    private int weekOffset = 0;
    private int selectedDayIndex = 0;

    private TextView tvWeekHeader, tvSelectedDay, tvBreakfast, tvLunch, tvDinner;
    private Button btnBreakfast, btnLunch, btnDinner;

    private LiveData<List<WeeklyPlanDisplay>> currentWeekLiveData;
    private List<WeeklyPlanDisplay> currentWeekPlans = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_weekly_plan, container, false);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_WEEK_OFFSET, weekOffset);
        outState.putInt(STATE_DAY_INDEX, selectedDayIndex);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (savedInstanceState != null) {
            weekOffset = savedInstanceState.getInt(STATE_WEEK_OFFSET, 0);
            selectedDayIndex = savedInstanceState.getInt(STATE_DAY_INDEX, getTodayDayIndex());
        } else {
            weekOffset = 0;
            selectedDayIndex = getTodayDayIndex();
        }

        mealPlanService = new MealPlanService(requireContext());

        tvWeekHeader = view.findViewById(R.id.tvWeekHeader);
        tvSelectedDay = view.findViewById(R.id.tvSelectedDay);
        tvBreakfast = view.findViewById(R.id.tvBreakfastMeal);
        tvLunch = view.findViewById(R.id.tvLunchMeal);
        tvDinner = view.findViewById(R.id.tvDinnerMeal);

        btnBreakfast = view.findViewById(R.id.btnPickBreakfast);
        btnLunch = view.findViewById(R.id.btnPickLunch);
        btnDinner = view.findViewById(R.id.btnPickDinner);
        Button btnPrevWeek = view.findViewById(R.id.btnPrevWeek);
        Button btnNextWeek = view.findViewById(R.id.btnNextWeek);
        Button btnCheckWeek = view.findViewById(R.id.btnCheckWeeklyIngredients);
        ChipGroup chipGroupDays = view.findViewById(R.id.chipGroupDays);

        chipGroupDays.check(CHIP_IDS[selectedDayIndex]);
        chipGroupDays.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int checkedId = checkedIds.get(0);
            for (int i = 0; i < CHIP_IDS.length; i++) {
                if (CHIP_IDS[i] == checkedId) {
                    selectedDayIndex = i;
                    updateDaySlotsUi();
                    break;
                }
            }
        });

        btnPrevWeek.setOnClickListener(v -> {
            weekOffset--;
            observeCurrentWeek();
        });

        btnNextWeek.setOnClickListener(v -> {
            weekOffset++;
            observeCurrentWeek();
        });

        btnBreakfast.setOnClickListener(v -> showPickMealDialog("DORUCAK", "Doručak"));
        btnLunch.setOnClickListener(v -> showPickMealDialog("RUCAK", "Ručak"));
        btnDinner.setOnClickListener(v -> showPickMealDialog("VECERA", "Večera"));
        btnCheckWeek.setOnClickListener(v -> checkWeeklyIngredientsAgainstFridge());

        observeCurrentWeek();
    }

    private int getTodayDayIndex() {
        Calendar cal = Calendar.getInstance();
        int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK);
        return (dayOfWeek == Calendar.SUNDAY) ? 6 : (dayOfWeek - Calendar.MONDAY);
    }

    private long getDayMillis(int offsetWeeks, int dayIndex) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);

        int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK);
        int diffFromMonday = (dayOfWeek == Calendar.SUNDAY) ? 6 : (dayOfWeek - Calendar.MONDAY);
        cal.add(Calendar.DAY_OF_MONTH, -diffFromMonday + (offsetWeeks * 7) + dayIndex);
        return cal.getTimeInMillis();
    }

    private boolean isPastDay(long dateMillis) {
        return mealPlanService.isPastDay(dateMillis);
    }

    private void observeCurrentWeek() {
        long startMillis = getDayMillis(weekOffset, 0);
        long endMillis = getDayMillis(weekOffset, 6);

        SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.", Locale.getDefault());
        tvWeekHeader.setText(sdf.format(new Date(startMillis)) + " – " + sdf.format(new Date(endMillis)));

        if (currentWeekLiveData != null) {
            currentWeekLiveData.removeObservers(getViewLifecycleOwner());
        }

        currentWeekLiveData = mealPlanService.getWeeklyPlanBetween(startMillis, endMillis);
        currentWeekLiveData.observe(getViewLifecycleOwner(), plans -> {
            currentWeekPlans = plans != null ? plans : new ArrayList<>();
            updateDaySlotsUi();
        });
    }

    private void updateDaySlotsUi() {
        long selectedDate = getDayMillis(weekOffset, selectedDayIndex);
        boolean past = isPastDay(selectedDate);

        SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy.", Locale.getDefault());
        String suffix = past ? " (prošao dan)" : "";
        tvSelectedDay.setText("Raspored za: " + DAY_NAMES[selectedDayIndex] + " (" + sdf.format(new Date(selectedDate)) + ")" + suffix);

        String breakfast = null;
        String lunch = null;
        String dinner = null;

        for (WeeklyPlanDisplay plan : currentWeekPlans) {
            if (plan.planDate == selectedDate) {
                if ("DORUCAK".equals(plan.mealType)) breakfast = plan.mealName;
                else if ("RUCAK".equals(plan.mealType)) lunch = plan.mealName;
                else if ("VECERA".equals(plan.mealType)) dinner = plan.mealName;
            }
        }

        bindSlot(tvBreakfast, btnBreakfast, breakfast, past);
        bindSlot(tvLunch, btnLunch, lunch, past);
        bindSlot(tvDinner, btnDinner, dinner, past);
    }

    private void bindSlot(TextView tv, Button btn, String mealName, boolean isPast) {
        if (mealName != null) {
            tv.setText(mealName);
            btn.setText(isPast ? "Zaključano" : "Izmeni");
        } else {
            tv.setText("Nije izabrano");
            btn.setText(isPast ? "Prošao dan" : "+ Izaberi");
        }
        btn.setEnabled(!isPast);
        btn.setAlpha(isPast ? 0.45f : 1.0f);
    }

    private void showPickMealDialog(String mealTypeKey, String slotLabel) {
        long selectedDate = getDayMillis(weekOffset, selectedDayIndex);
        if (isPastDay(selectedDate)) {
            Toast.makeText(requireContext(), "Ne možete dodavati ili menjati obroke za prošle dane.", Toast.LENGTH_SHORT).show();
            return;
        }

        mealPlanService.getAllMealsForPicker(meals -> {
            if (!isAdded()) return;

            if (meals == null || meals.isEmpty()) {
                Toast.makeText(requireContext(),
                        "Prvo dodajte obroke u sekciji \"Moji Obroci\".",
                        Toast.LENGTH_LONG).show();
                return;
            }

            String[] options = new String[meals.size() + 1];
            for (int i = 0; i < meals.size(); i++) {
                options[i] = meals.get(i).name;
            }
            options[meals.size()] = "✕ Ukloni obrok iz termina";

            new AlertDialog.Builder(requireContext())
                    .setTitle("Izaberi obrok za: " + slotLabel)
                    .setItems(options, (dialog, which) -> {
                        Integer selectedMealId = (which < meals.size()) ? meals.get(which).id : null;
                        mealPlanService.setWeeklyPlanSlot(selectedDate, mealTypeKey, selectedMealId, null);
                    })
                    .setNegativeButton("Otkaži", null)
                    .show();
        });
    }

    private void checkWeeklyIngredientsAgainstFridge() {
        long startMillis = getDayMillis(weekOffset, 0);
        long endMillis = getDayMillis(weekOffset, 6);

        mealPlanService.checkWeeklyPlan(startMillis, endMillis, result -> {
            if (!isAdded()) return;

            if (!result.hasPlans) {
                Toast.makeText(requireContext(),
                        "Nema isplaniranih obroka od danas do kraja ove nedelje.",
                        Toast.LENGTH_SHORT).show();
                return;
            }

            if (result.missingItems.isEmpty()) {
                String readyMsg = "Imaš sve potrebne (važeće) namirnice za isplanirane obroke ove nedelje.";
                if (result.hasBoughtWaitingForFridge) {
                    readyMsg += "\n\nNapomena: Deo namirnica je već štikliran na To-Buy listi i čeka prebacivanje u frižider.";
                }
                new AlertDialog.Builder(requireContext())
                        .setTitle("Sve spremno!")
                        .setMessage(readyMsg)
                        .setPositiveButton("Odlično", null)
                        .show();
                return;
            }

            StringBuilder msg = new StringBuilder("Za isplanirane obroke ove nedelje nedostaje:\n\n");
            for (WeeklyPlanSyncHelper.NeededItem m : result.missingItems) {
                msg.append("• ").append(m.productName)
                        .append(" (").append(UnitHelper.formatQuantity(m.requiredQty))
                        .append(" ").append(m.unit).append(")\n");
            }
            if (result.hasBoughtWaitingForFridge) {
                msg.append("\n(Već štiklirane stavke na To-Buy listi su uračunate.)");
            }

            new AlertDialog.Builder(requireContext())
                    .setTitle("Nedostajuće namirnice (" + result.missingItems.size() + ")")
                    .setMessage(msg.toString().trim())
                    .setPositiveButton("U redu", null)
                    .show();
        });
    }
}