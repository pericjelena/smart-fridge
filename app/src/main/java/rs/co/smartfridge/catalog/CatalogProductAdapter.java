package rs.co.smartfridge.ui.catalog;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import rs.co.smartfridge.R;
import rs.co.smartfridge.data.entity.ProductCatalogDisplay;
import rs.co.smartfridge.util.CategoryIconHelper;
import rs.co.smartfridge.util.ImageHelper;

public class CatalogProductAdapter extends RecyclerView.Adapter<CatalogProductAdapter.ViewHolder> {

    public interface OnProductActionListener {
        void onEditProduct(ProductCatalogDisplay product);
        void onDeleteProduct(ProductCatalogDisplay product);
    }

    private List<ProductCatalogDisplay> items = new ArrayList<>();
    private Map<Integer, String> categoryIcons = new HashMap<>();
    private final OnProductActionListener listener;

    public CatalogProductAdapter(OnProductActionListener listener) {
        this.listener = listener;
    }

    public void setItems(List<ProductCatalogDisplay> newItems) {
        this.items = newItems != null ? newItems : new ArrayList<>();
        notifyDataSetChanged();
    }

    public void setCategoryIcons(Map<Integer, String> iconsMap) {
        this.categoryIcons = iconsMap != null ? iconsMap : new HashMap<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_catalog_product, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ProductCatalogDisplay item = items.get(position);
        holder.tvName.setText(item.name);
        holder.tvMeta.setText(item.categoryName + " • Podrazumevano: " + item.defaultUnit);

        if (item.imageUri != null && !item.imageUri.isEmpty()) {
            ImageHelper.loadProductImage(holder.ivImage, item.imageUri);
        } else {
            String catIcon = categoryIcons.get(item.categoryId);
            CategoryIconHelper.loadCategoryIcon(holder.ivImage, catIcon);
        }

        holder.itemView.setOnClickListener(v -> listener.onEditProduct(item));
        holder.btnDelete.setOnClickListener(v -> listener.onDeleteProduct(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivImage;
        TextView tvName, tvMeta;
        ImageButton btnDelete;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivImage = itemView.findViewById(R.id.ivCatalogProduct);
            tvName = itemView.findViewById(R.id.tvCatalogProductName);
            tvMeta = itemView.findViewById(R.id.tvCatalogProductMeta);
            btnDelete = itemView.findViewById(R.id.btnDeleteCatalogProduct);
        }
    }
}