package rs.co.smartfridge.ui.fridge;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import rs.co.smartfridge.R;
import rs.co.smartfridge.data.entity.FridgeItemDisplay;
import rs.co.smartfridge.util.FridgeVisualHelper;
import rs.co.smartfridge.util.SettingsHelper;

public class FridgeAdapter extends RecyclerView.Adapter<FridgeAdapter.ViewHolder> {

    public interface OnItemClickListener {
        void onItemClick(FridgeItemDisplay item);
    }

    private List<FridgeItemDisplay> items = new ArrayList<>();
    private final OnItemClickListener listener;

    public FridgeAdapter(OnItemClickListener listener) {
        this.listener = listener;
    }

    public void setItems(List<FridgeItemDisplay> newItems) {
        this.items = newItems != null ? newItems : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_fridge, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        FridgeItemDisplay item = items.get(position);

        holder.tvNumberBadge.setText(String.valueOf(item.fridgeItemId));
        holder.tvNumberBadge.setBackground(FridgeVisualHelper.createNumberCircleDrawable(item.fridgeItemId));

        holder.tvName.setText(item.productName);
        holder.tvDetails.setText(formatQuantity(item.quantity) + " " + item.unit + " • " + item.categoryName);

        String fridgePart = (item.fridgeName != null && !item.fridgeName.isEmpty()) ? item.fridgeName : "Frižider";
        String slotPart = (item.compartmentLabel != null && !item.compartmentLabel.isEmpty()) ? item.compartmentLabel : "Polica";
        holder.tvLocation.setText(fridgePart + " • " + slotPart);

        long diffMs = item.expiryDate - System.currentTimeMillis();
        long daysLeft = TimeUnit.MILLISECONDS.toDays(diffMs);
        int warningDays = SettingsHelper.getWarningDays(holder.itemView.getContext());

        if (diffMs < 0) {
            holder.tvExpiryBadge.setText("Isteklo");
            holder.tvExpiryBadge.setBackgroundColor(Color.parseColor("#D32F2F"));
        } else if (daysLeft < warningDays) {
            holder.tvExpiryBadge.setText("Još " + (daysLeft + 1) + " d");
            holder.tvExpiryBadge.setBackgroundColor(Color.parseColor("#F57C00"));
        } else {
            holder.tvExpiryBadge.setText("Još " + daysLeft + " d");
            holder.tvExpiryBadge.setBackgroundColor(Color.parseColor("#388E3C"));
        }

        holder.itemView.setOnClickListener(v -> listener.onItemClick(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private String formatQuantity(double qty) {
        if (qty == (long) qty) return String.valueOf((long) qty);
        return String.format(Locale.getDefault(), "%.1f", qty);
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvNumberBadge, tvName, tvDetails, tvLocation, tvExpiryBadge;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvNumberBadge = itemView.findViewById(R.id.tvItemNumberBadge);
            tvName = itemView.findViewById(R.id.tvProductName);
            tvDetails = itemView.findViewById(R.id.tvQuantityCategory);
            tvLocation = itemView.findViewById(R.id.tvItemLocation);
            tvExpiryBadge = itemView.findViewById(R.id.tvExpiryBadge);
        }
    }
}