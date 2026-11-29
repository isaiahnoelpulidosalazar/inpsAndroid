package com.aistudio.inpsandroid.demo;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.aistudio.inpsandroid.demo.databinding.ItemDocSectionBinding;
import java.util.List;

/** RecyclerView adapter rendering static documentation cards from {@link DocSection} models. */
public class DocSectionAdapter extends RecyclerView.Adapter<DocSectionAdapter.ViewHolder> {

  private final List<DocSection> sections;

  public DocSectionAdapter(@NonNull List<DocSection> sections) {
    this.sections = sections;
  }

  @NonNull
  @Override
  public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
    ItemDocSectionBinding binding =
        ItemDocSectionBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
    return new ViewHolder(binding);
  }

  @Override
  public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
    DocSection section = sections.get(position);
    holder.binding.docSectionCard.setBadge(section.getBadge(), section.isBadgeTeal());
    holder.binding.docSectionCard.setTitle(section.getTitle());
    holder.binding.docSectionCard.setDescription(section.getDescription());
    holder.binding.docSectionCard.setCode(section.getCode());
  }

  @Override
  public int getItemCount() {
    return sections.size();
  }

  static final class ViewHolder extends RecyclerView.ViewHolder {
    final ItemDocSectionBinding binding;

    ViewHolder(ItemDocSectionBinding binding) {
      super(binding.getRoot());
      this.binding = binding;
    }
  }
}
