package com.aistudio.inpsandroid.demo;

import android.content.Context;
import android.view.LayoutInflater;
import androidx.annotation.NonNull;
import com.aistudio.inpsandroid.demo.databinding.SheetInteractiveDemoBinding;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.RoundedBottomSheet;
import java.util.function.Consumer;

/** Builds and presents the interactive {@link RoundedBottomSheet} demo using ViewBinding. */
public final class BottomSheetDemo {

  private BottomSheetDemo() {}

  /** Displays the interactive bottom sheet and returns the created {@link RoundedBottomSheet}. */
  @NonNull
  public static RoundedBottomSheet show(
      @NonNull Context context, boolean bounceEnabled, @NonNull Consumer<String> onAddNote) {
    SheetInteractiveDemoBinding sheetBinding =
        SheetInteractiveDemoBinding.inflate(LayoutInflater.from(context));

    sheetBinding.sheetCbShowHandle.setBounceAnimationEnabled(bounceEnabled);
    sheetBinding.sheetCbDraggable.setBounceAnimationEnabled(bounceEnabled);
    sheetBinding.sheetCbExtraRadius.setBounceAnimationEnabled(bounceEnabled);

    RoundedBottomSheet sheet =
        new RoundedBottomSheet(context)
            .setTitle(context.getString(R.string.ui_sheet_title))
            .setSubtitle(context.getString(R.string.ui_sheet_subtitle))
            .addView(sheetBinding.getRoot());

    sheetBinding.sheetCbShowHandle.setOnCheckedChangeListener(
        (cb, checked) -> sheet.setShowDragHandle(checked));
    sheetBinding.sheetCbDraggable.setOnCheckedChangeListener(
        (cb, checked) -> sheet.setDraggable(checked));
    sheetBinding.sheetCbExtraRadius.setOnCheckedChangeListener(
        (cb, checked) -> sheet.setCornerRadiusDp(checked ? 28f : 24f));

    sheet
        .setupSecondaryButton(context.getString(R.string.ui_sheet_close))
        .setupSecondaryButtonOnClick(v -> sheet.dismiss());
    sheet
        .setupPrimaryButton(context.getString(R.string.ui_sheet_apply))
        .setupPrimaryButtonOnClick(
            v -> {
              CharSequence text = sheetBinding.sheetNoteInput.getText();
              String note = text != null ? text.toString().trim() : "";
              if (!note.isEmpty()) {
                onAddNote.accept(note);
              }
              sheet.dismiss();
            });
    sheet.show();
    return sheet;
  }
}
