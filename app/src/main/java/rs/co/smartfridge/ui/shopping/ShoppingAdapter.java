package rs.co.smartfridge.ui.shopping;

import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import rs.co.smartfridge.R;
import rs.co.smartfridge.data.entity.ShoppingItemDisplay;

public class ShoppingAdapter extends RecyclerView.Adapter<ShoppingAdapter.ViewHolder> {

    public interface OnShoppingActionListener {
        void onToggleBought(ShoppingItemDisplay item, boolean isBought);
        void onDeleteItem(ShoppingItemDisplay item);
    }

    private List<ShoppingItemDisplay> items = new ArrayList<>();
    private final OnShoppingActionListener listener;

    public ShoppingAdapter(OnShoppingActionListener listener) {
        this.listener = listener;
    }

    public void setItems(List<ShoppingItemDisplay> newItems) {
        this.items = newItems != null ? newItems : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_shopping, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ShoppingItemDisplay item = items.get(position);

        holder.tvName.setText(item.productName);
        String sourceTag = item.fromWeeklyPlan ? "📅 Nedeljni planer" : "Ručno dodato";
        holder.tvDetails.setText(formatQuantity(item.quantity) + " " + item.unit
                + " • " + item.categoryName + " • " + sourceTag);

        holder.cbBought.setOnCheckedChangeListener(null);
        holder.cbBought.setChecked(item.isBought);

        if (item.isBought) {
            holder.tvName.setPaintFlags(holder.tvName.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            holder.tvName.setAlpha(0.5f);
            holder.tvDetails.setAlpha(0.5f);
        } else {
            holder.tvName.setPaintFlags(holder.tvName.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
            holder.tvName.setAlpha(1.0f);
            holder.tvDetails.setAlpha(1.0f);
        }

        holder.cbBought.setOnCheckedChangeListener((buttonView, isChecked) ->
                listener.onToggleBought(item, isChecked));

        holder.btnDelete.setOnClickListener(v -> listener.onDeleteItem(item));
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
        CheckBox cbBought;
        TextView tvName, tvDetails;
        ImageButton btnDelete;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            cbBought = itemView.findViewById(R.id.cbShoppingBought);
            tvName = itemView.findViewById(R.id.tvShoppingName);
            tvDetails = itemView.findViewById(R.id.tvShoppingDetails);
            btnDelete = itemView.findViewById(R.id.btnDeleteShoppingItem);
        }
    }
}