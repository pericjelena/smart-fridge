package rs.co.smartfridge.ui.meals;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import rs.co.smartfridge.R;
import rs.co.smartfridge.data.entity.Meal;

public class MealsAdapter extends RecyclerView.Adapter<MealsAdapter.ViewHolder> {

    public static class MissingIngredient {
        public final int productId;
        public final String productName;
        public final double missingQuantity;
        public final String unit;

        public MissingIngredient(int productId, String productName, double missingQuantity, String unit) {
            this.productId = productId;
            this.productName = productName;
            this.missingQuantity = missingQuantity;
            this.unit = unit;
        }
    }

    public static class MealUiModel {
        public final Meal meal;
        public final String ingredientsSummary;
        public final int totalIngredients;
        public final List<MissingIngredient> missingIngredients;

        public MealUiModel(Meal meal, String ingredientsSummary, int totalIngredients, List<MissingIngredient> missingIngredients) {
            this.meal = meal;
            this.ingredientsSummary = ingredientsSummary;
            this.totalIngredients = totalIngredients;
            this.missingIngredients = missingIngredients;
        }
    }

    public interface OnMealActionListener {
        void onViewMeal(MealUiModel model);
        void onEditMeal(Meal meal);
        void onAddMissingToBuy(MealUiModel model);
        void onDeleteMeal(Meal meal);
    }

    private List<MealUiModel> items = new ArrayList<>();
    private final OnMealActionListener listener;

    public MealsAdapter(OnMealActionListener listener) {
        this.listener = listener;
    }

    public void setItems(List<MealUiModel> newItems) {
        this.items = newItems != null ? newItems : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_meal, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        MealUiModel model = items.get(position);
        holder.tvName.setText(model.meal.name);

        if (model.meal.description != null && !model.meal.description.trim().isEmpty()) {
            holder.tvDesc.setText(model.meal.description);
            holder.tvDesc.setVisibility(View.VISIBLE);
        } else {
            holder.tvDesc.setVisibility(View.GONE);
        }

        holder.tvIngredients.setText(model.ingredientsSummary);

        if (model.totalIngredients == 0) {
            holder.tvStatus.setText("Nema definisanih sastojaka");
            holder.tvStatus.setTextColor(Color.parseColor("#777777"));
            holder.btnAddMissing.setVisibility(View.GONE);
        } else if (model.missingIngredients.isEmpty()) {
            holder.tvStatus.setText("✓ Imaš sve sastojke u frižideru (" + model.totalIngredients + "/" + model.totalIngredients + ")");
            holder.tvStatus.setTextColor(Color.parseColor("#388E3C"));
            holder.btnAddMissing.setVisibility(View.GONE);
        } else {
            int available = model.totalIngredients - model.missingIngredients.size();
            StringBuilder missingNames = new StringBuilder();
            for (int i = 0; i < model.missingIngredients.size(); i++) {
                if (i > 0) missingNames.append(", ");
                missingNames.append(model.missingIngredients.get(i).productName);
            }
            holder.tvStatus.setText("! Fali " + model.missingIngredients.size() + " (" + available + "/" + model.totalIngredients + "): " + missingNames);
            holder.tvStatus.setTextColor(Color.parseColor("#F57C00"));
            holder.btnAddMissing.setVisibility(View.VISIBLE);
            holder.btnAddMissing.setOnClickListener(v -> listener.onAddMissingToBuy(model));
        }

        holder.itemView.setOnClickListener(v -> listener.onViewMeal(model));
        holder.btnEdit.setOnClickListener(v -> listener.onEditMeal(model.meal));
        holder.btnDelete.setOnClickListener(v -> listener.onDeleteMeal(model.meal));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvDesc, tvIngredients, tvStatus;
        Button btnAddMissing;
        ImageButton btnEdit, btnDelete;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvMealName);
            tvDesc = itemView.findViewById(R.id.tvMealDescription);
            tvIngredients = itemView.findViewById(R.id.tvMealIngredients);
            tvStatus = itemView.findViewById(R.id.tvMealStatus);
            btnAddMissing = itemView.findViewById(R.id.btnAddMissingToBuy);
            btnEdit = itemView.findViewById(R.id.btnEditMeal);
            btnDelete = itemView.findViewById(R.id.btnDeleteMeal);
        }
    }
}