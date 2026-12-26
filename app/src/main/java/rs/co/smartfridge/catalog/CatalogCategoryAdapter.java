package rs.co.smartfridge.catalog;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import rs.co.smartfridge.R;
import rs.co.smartfridge.data.entity.CategoryWithCount;
import rs.co.smartfridge.util.CategoryIconHelper;

public class CatalogCategoryAdapter extends RecyclerView.Adapter<CatalogCategoryAdapter.ViewHolder> {

    public interface OnCategoryActionListener {
        void onEditCategory(CategoryWithCount category);
        void onDeleteCategory(CategoryWithCount category);
    }

    private List<CategoryWithCount> items = new ArrayList<>();
    private final OnCategoryActionListener listener;

    public CatalogCategoryAdapter(OnCategoryActionListener listener) {
        this.listener = listener;
    }

    public void setItems(List<CategoryWithCount> newItems) {
        this.items = newItems != null ? newItems : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_catalog_category, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        CategoryWithCount item = items.get(position);
        holder.tvName.setText(item.name);
        holder.tvCount.setText("Broj proizvoda u katalogu: " + item.productCount);
        CategoryIconHelper.loadCategoryIcon(holder.ivIcon, item.iconName);

        holder.itemView.setOnClickListener(v -> listener.onEditCategory(item));
        holder.btnDelete.setOnClickListener(v -> listener.onDeleteCategory(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivIcon;
        TextView tvName, tvCount;
        ImageButton btnDelete;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivIcon = itemView.findViewById(R.id.ivCatalogCategoryIcon);
            tvName = itemView.findViewById(R.id.tvCatalogCategoryName);
            tvCount = itemView.findViewById(R.id.tvCatalogCategoryCount);
            btnDelete = itemView.findViewById(R.id.btnDeleteCatalogCategory);
        }
    }
}