package com.example.budgettracker;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

import java.text.NumberFormat;
import java.util.Locale;

public class CurrencyUtils {

    public static double parseCurrency(String value) {
        if (value == null) return 0.0;
        String cleanString = value.replaceAll("[₱,]", "").trim();
        try {
            return Double.parseDouble(cleanString);
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    public static String formatCurrency(double amount) {
        NumberFormat format = NumberFormat.getCurrencyInstance(new Locale("en", "PH"));
        return format.format(amount);
    }

    public static void applyMask(final EditText editText) {
        editText.addTextChangedListener(new TextWatcher() {
            private String current = "";

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!s.toString().equals(current)) {
                    editText.removeTextChangedListener(this);

                    String cleanString = s.toString().replaceAll("[₱,.]", "").trim();
                    if (cleanString.isEmpty()) {
                        current = "";
                        editText.setText("");
                    } else {
                        double parsed = Double.parseDouble(cleanString);
                        // Convert to decimal (e.g. 100 -> 1.00)
                        String formatted = NumberFormat.getCurrencyInstance(new Locale("en", "PH")).format(parsed / 100);
                        current = formatted;
                        editText.setText(formatted);
                        editText.setSelection(formatted.length());
                    }

                    editText.addTextChangedListener(this);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }
}