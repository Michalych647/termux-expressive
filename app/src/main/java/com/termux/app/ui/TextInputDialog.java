package com.termux.app.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.termux.R;

public final class TextInputDialog {

    public interface Callback {
        void onText(@NonNull String text);
    }

    public static final class Action {
        public final CharSequence label;
        public final Callback callback;

        public Action(@NonNull CharSequence label, @Nullable Callback callback) {
            this.label = label;
            this.callback = callback;
        }
    }

    private TextInputDialog() {}

    public static AlertDialog showActions(@NonNull Context context, @NonNull CharSequence title, @Nullable CharSequence hint,
                                          @Nullable String initialText, @Nullable android.content.DialogInterface.OnDismissListener onDismiss,
                                          @NonNull Action... actions) {
        View content = LayoutInflater.from(context).inflate(R.layout.dialog_text_input, null, false);
        TextInputLayout layout = content.findViewById(R.id.dialog_input_layout);
        TextInputEditText input = content.findViewById(R.id.dialog_input);
        android.view.ViewGroup column = (android.view.ViewGroup) ((android.view.ViewGroup) content).getChildAt(0);

        layout.setHint(hint);
        if (initialText != null) {
            input.setText(initialText);
            input.setSelection(initialText.length());
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setView(content)
            .create();
        if (onDismiss != null) dialog.setOnDismissListener(onDismiss);

        final int gap = Math.round(8 * context.getResources().getDisplayMetrics().density);
        for (int i = 0; i < actions.length; i++) {
            final Action action = actions[i];
            com.google.android.material.button.MaterialButton button =
                new com.google.android.material.button.MaterialButton(context, null, androidx.appcompat.R.attr.borderlessButtonStyle);
            button.setText(action.label);
            android.widget.LinearLayout.LayoutParams params = new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            params.gravity = android.view.Gravity.END;
            params.topMargin = i == 0 ? gap * 2 : 0;
            button.setLayoutParams(params);
            button.setOnClickListener(v -> {
                if (action.callback != null)
                    action.callback.onText(input.getText() == null ? "" : input.getText().toString());
                dialog.dismiss();
            });
            column.addView(button);
        }

        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actions.length > 0 && actions[0].callback != null)
                actions[0].callback.onText(input.getText() == null ? "" : input.getText().toString());
            dialog.dismiss();
            return true;
        });

        if (dialog.getWindow() != null)
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.show();
        input.requestFocus();
        return dialog;
    }

    public static AlertDialog show(@NonNull Context context, @NonNull CharSequence title, @Nullable CharSequence message,
                                   @Nullable CharSequence hint, @Nullable String initialText, @NonNull CharSequence positiveLabel,
                                   @NonNull Callback callback) {
        return show(context, title, message, hint, initialText, positiveLabel, callback, null, null);
    }

    public static AlertDialog show(@NonNull Context context, @NonNull CharSequence title, @Nullable CharSequence message,
                                   @Nullable CharSequence hint, @Nullable String initialText, @NonNull CharSequence positiveLabel,
                                   @NonNull Callback callback, @Nullable CharSequence neutralLabel, @Nullable Callback neutralCallback) {
        View content = LayoutInflater.from(context).inflate(R.layout.dialog_text_input, null, false);
        TextView messageView = content.findViewById(R.id.dialog_message);
        TextInputLayout layout = content.findViewById(R.id.dialog_input_layout);
        TextInputEditText input = content.findViewById(R.id.dialog_input);

        if (message != null) {
            messageView.setText(message);
            messageView.setVisibility(View.VISIBLE);
        }
        layout.setHint(hint);
        if (initialText != null) {
            input.setText(initialText);
            input.setSelection(initialText.length());
        }

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setView(content)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(positiveLabel, (d, w) -> callback.onText(input.getText() == null ? "" : input.getText().toString()));
        if (neutralLabel != null && neutralCallback != null)
            builder.setNeutralButton(neutralLabel, (d, w) -> neutralCallback.onText(input.getText() == null ? "" : input.getText().toString()));
        AlertDialog dialog = builder.create();

        input.setOnEditorActionListener((v, actionId, event) -> {
            callback.onText(input.getText() == null ? "" : input.getText().toString());
            dialog.dismiss();
            return true;
        });

        if (dialog.getWindow() != null)
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setGravity(android.view.Gravity.TOP | android.view.Gravity.CENTER_HORIZONTAL);
            android.view.WindowManager.LayoutParams params = dialog.getWindow().getAttributes();
            params.y = Math.round(72 * context.getResources().getDisplayMetrics().density);
            dialog.getWindow().setAttributes(params);
        }
        dialog.show();
        input.requestFocus();
        return dialog;
    }
}
