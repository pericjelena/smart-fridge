package rs.co.smartfridge.ui.settings;

import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.work.Data;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import com.google.android.material.switchmaterial.SwitchMaterial;

import java.util.Locale;

import rs.co.smartfridge.MainActivity;
import rs.co.smartfridge.R;
import rs.co.smartfridge.util.SettingsHelper;
import rs.co.smartfridge.worker.ExpiryCheckWorker;

public class SettingsFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        SwitchMaterial switchNotifications = view.findViewById(R.id.switchNotifications);
        TextView tvWarningDaysValue = view.findViewById(R.id.tvWarningDaysValue);
        SeekBar seekWarningDays = view.findViewById(R.id.seekWarningDays);
        TextView tvNotifyTime = view.findViewById(R.id.tvNotifyTime);
        Button btnPickTime = view.findViewById(R.id.btnPickNotifyTime);
        Button btnTestNotification = view.findViewById(R.id.btnTestNotification);

        SwitchMaterial switchPixelFont = view.findViewById(R.id.switchPixelFont);
        boolean isPixelFont = SettingsHelper.isPixelFontEnabled(requireContext());
        switchPixelFont.setChecked(isPixelFont);
        switchPixelFont.setOnCheckedChangeListener((buttonView, isChecked) -> {
            SettingsHelper.setPixelFontEnabled(requireContext(), isChecked);
            requireActivity().recreate();
        });
            SwitchMaterial switchDarkMode = view.findViewById(R.id.switchDarkMode);
            switchDarkMode.setChecked(SettingsHelper.isDarkModeEnabled(requireContext()));
            switchDarkMode.setOnCheckedChangeListener((buttonView, isChecked) ->
                    SettingsHelper.setDarkModeEnabled(requireContext(), isChecked));

        boolean enabled = SettingsHelper.isNotificationsEnabled(requireContext());
        int currentDays = SettingsHelper.getWarningDays(requireContext());
        int hour = SettingsHelper.getNotifyHour(requireContext());
        int minute = SettingsHelper.getNotifyMinute(requireContext());

        switchNotifications.setChecked(enabled);
        btnPickTime.setEnabled(enabled);

        seekWarningDays.setProgress(currentDays - 1); // 0..13 odgovara 1..14 dana
        updateDaysLabel(tvWarningDaysValue, currentDays);
        updateTimeLabel(tvNotifyTime, hour, minute);

        switchNotifications.setOnCheckedChangeListener((buttonView, isChecked) -> {
            SettingsHelper.setNotificationsEnabled(requireContext(), isChecked);
            btnPickTime.setEnabled(isChecked);
            Toast.makeText(requireContext(),
                    isChecked ? "Dnevne notifikacije uključene." : "Dnevne notifikacije isključene.",
                    Toast.LENGTH_SHORT).show();
        });

        seekWarningDays.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int days = progress + 1;
                updateDaysLabel(tvWarningDaysValue, days);
                if (fromUser) {
                    SettingsHelper.setWarningDays(requireContext(), days);
                    if (getActivity() instanceof MainActivity) {
                        ((MainActivity) getActivity()).refreshDrawerHeaderStatus();
                    }
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        btnPickTime.setOnClickListener(v -> {
            int h = SettingsHelper.getNotifyHour(requireContext());
            int m = SettingsHelper.getNotifyMinute(requireContext());
            new TimePickerDialog(requireContext(), (tp, selectedHour, selectedMinute) -> {
                SettingsHelper.setNotifyTime(requireContext(), selectedHour, selectedMinute);
                updateTimeLabel(tvNotifyTime, selectedHour, selectedMinute);
                Toast.makeText(requireContext(), "Vreme provere sačuvano.", Toast.LENGTH_SHORT).show();
            }, h, m, true).show();
        });

        btnTestNotification.setOnClickListener(v -> {
            if (!SettingsHelper.isNotificationsEnabled(requireContext())) {
                Toast.makeText(requireContext(), "Prvo uključite notifikacije iznad.", Toast.LENGTH_SHORT).show();
                return;
            }
            Data input = new Data.Builder()
                    .putBoolean(ExpiryCheckWorker.KEY_MANUAL_TEST, true)
                    .build();
            OneTimeWorkRequest instantCheck = new OneTimeWorkRequest.Builder(ExpiryCheckWorker.class)
                    .setInputData(input)
                    .build();
            WorkManager.getInstance(requireContext()).enqueue(instantCheck);
            Toast.makeText(requireContext(), "Proveravam rokove sa pragom od " +
                    SettingsHelper.getWarningDays(requireContext()) + " dana...", Toast.LENGTH_SHORT).show();
        });
    }

    private void updateDaysLabel(TextView tv, int days) {
        String word = (days == 1) ? "dan" : "dana";
        tv.setText("Upozori " + days + " " + word + " unapred");
    }

    private void updateTimeLabel(TextView tv, int hour, int minute) {
        tv.setText(String.format(Locale.getDefault(), "Svakog dana u %02d:%02d", hour, minute));
    }
}