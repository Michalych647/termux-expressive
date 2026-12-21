package com.termux.app.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.google.android.material.slider.Slider;
import com.termux.R;

public class M3SliderPreference extends Preference {

    private int mMin = 0;
    private int mMax = 100;
    private int mValue = 0;

    public M3SliderPreference(@NonNull Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.preference_slider);
        setSelectable(false);
        setPersistent(false);
    }

    public void setRange(int min, int max) {
        mMin = min;
        mMax = max;
        notifyChanged();
    }

    public int getValue() {
        return mValue;
    }

    public void setValue(int value) {
        mValue = Math.max(mMin, Math.min(mMax, value));
        notifyChanged();
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        final Slider slider = (Slider) holder.findViewById(R.id.slider);
        final TextView valueView = (TextView) holder.findViewById(R.id.slider_value);
        slider.clearOnChangeListeners();
        slider.setValueFrom(mMin);
        slider.setValueTo(mMax);
        slider.setStepSize(1f);
        slider.setValue(mValue);
        valueView.setText(String.valueOf(mValue));
        slider.addOnChangeListener((s, value, fromUser) -> {
            int newValue = Math.round(value);
            valueView.setText(String.valueOf(newValue));
            if (fromUser && newValue != mValue && callChangeListener(newValue)) mValue = newValue;
        });
    }
}
