package rs.co.smartfridge.ui.stats;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import rs.co.smartfridge.R;
import rs.co.smartfridge.data.entity.WastedProductStat;
import rs.co.smartfridge.service.FridgeService;

public class StatsFragment extends Fragment {

    private int consumedCount = 0;
    private int wastedCount = 0;

    private TextView tvConsumed;
    private TextView tvWasted;
    private ProgressBar progressEfficiency;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_stats, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        tvConsumed = view.findViewById(R.id.tvConsumedPercent);
        tvWasted = view.findViewById(R.id.tvWastedPercent);
        progressEfficiency = view.findViewById(R.id.progressEfficiency);
        TextView tvTopWasted = view.findViewById(R.id.tvTopWasted);

        FridgeService fridgeService = new FridgeService(requireContext());

        fridgeService.getConsumedCount().observe(getViewLifecycleOwner(), count -> {
            consumedCount = count != null ? count : 0;
            updatePercentages();
        });

        fridgeService.getWastedCount().observe(getViewLifecycleOwner(), count -> {
            wastedCount = count != null ? count : 0;
            updatePercentages();
        });

        fridgeService.getTopWastedProducts().observe(getViewLifecycleOwner(), list -> {
            if (list == null || list.isEmpty()) {
                tvTopWasted.setText("Još nema bačenih namirnica. Odlično!");
                return;
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < list.size(); i++) {
                WastedProductStat stat = list.get(i);
                sb.append(i + 1).append(". ")
                        .append(stat.productName)
                        .append(" (").append(stat.wastedCount).append("x)");
                if (i < list.size() - 1) sb.append("\n");
            }
            tvTopWasted.setText(sb.toString());
        });
    }

    private void updatePercentages() {
        int total = consumedCount + wastedCount;
        if (total == 0) {
            tvConsumed.setText("0%");
            tvWasted.setText("0%");
            progressEfficiency.setProgress(0);
            return;
        }
        int consumedPercent = (int) Math.round((consumedCount * 100.0) / total);
        int wastedPercent = 100 - consumedPercent;

        tvConsumed.setText(consumedPercent + "%");
        tvWasted.setText(wastedPercent + "%");
        progressEfficiency.setProgress(consumedPercent);
    }
}