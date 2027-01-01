package com.termux.app.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.widget.TextViewCompat;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.color.MaterialColors;

public final class ActionsSheet {

    public interface Listener {
        boolean onAction(MenuItem item);
    }

    private ActionsSheet() {}

    public static void show(@NonNull Context context, @Nullable CharSequence title, @NonNull Menu menu,
                            @NonNull Listener listener, @Nullable Runnable onDismiss) {
        show(context, title, menu, listener, onDismiss, null);
    }

    public static void show(@NonNull Context context, @Nullable CharSequence title, @NonNull Menu menu,
                            @NonNull Listener listener, @Nullable Runnable onDismiss, @Nullable Listener longListener) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(context, 16), dp(context, 20), dp(context, 16), dp(context, 24));

        ScrollView scroll = new ScrollView(context);
        scroll.addView(column);
        dialog.setContentView(scroll);

        int surface = MaterialColors.getColor(scroll, com.google.android.material.R.attr.colorSurfaceContainerHighest);
        int onSurface = MaterialColors.getColor(scroll, com.google.android.material.R.attr.colorOnSurface);
        int accent = MaterialColors.getColor(scroll, androidx.appcompat.R.attr.colorPrimary);

        if (title != null) {
            TextView header = new TextView(context);
            header.setText(title);
            header.setMaxLines(2);
            header.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            TextViewCompat.setTextAppearance(header, com.google.android.material.R.style.TextAppearance_Material3_TitleLarge);
            header.setTextColor(onSurface);
            header.setPadding(dp(context, 8), 0, dp(context, 8), dp(context, 16));
            column.addView(header);
        }

        int size = menu.size();
        for (int i = 0; i < size; i++) {
            final MenuItem item = menu.getItem(i);
            TextView row = new TextView(context);
            row.setText(item.getTitle());
            TextViewCompat.setTextAppearance(row, com.google.android.material.R.style.TextAppearance_Material3_TitleMedium);
            row.setTextColor(onSurface);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinHeight(dp(context, 56));
            row.setPadding(dp(context, 20), dp(context, 8), dp(context, 20), dp(context, 8));
            row.setCompoundDrawablePadding(dp(context, 16));
            android.graphics.drawable.Drawable start = item.getIcon();
            if (start != null) {
                start = start.mutate();
                start.setTint(accent);
            }
            android.graphics.drawable.Drawable end = null;
            if (item.isCheckable() && item.isChecked()) {
                end = AppCompatResources.getDrawable(context, com.termux.R.drawable.ic_check);
                if (end != null) {
                    end = end.mutate();
                    end.setTint(accent);
                }
            }
            row.setCompoundDrawablesRelativeWithIntrinsicBounds(start, null, end, null);

            float big = dp(context, 24);
            float small = dp(context, 4);
            float top = i == 0 ? big : small;
            float bottom = i == size - 1 ? big : small;
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(surface);
            shape.setCornerRadii(new float[]{top, top, top, top, bottom, bottom, bottom, bottom});
            row.setBackground(new RippleDrawable(ColorStateList.valueOf((accent & 0x00FFFFFF) | 0x33000000), shape, null));
            row.setEnabled(item.isEnabled());
            row.setAlpha(item.isEnabled() ? 1f : 0.38f);
            row.setOnClickListener(v -> {
                listener.onAction(item);
                dialog.dismiss();
            });

            if (longListener != null) row.setOnLongClickListener(v -> {
                if (!longListener.onAction(item)) return false;
                dialog.dismiss();
                return true;
            });

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            params.topMargin = i == 0 ? 0 : dp(context, 2);
            column.addView(row, params);
        }

        if (onDismiss != null) dialog.setOnDismissListener(d -> onDismiss.run());
        dialog.getBehavior().setSkipCollapsed(true);
        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        dialog.show();
    }

    private static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
