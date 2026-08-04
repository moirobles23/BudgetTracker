package com.example.budgettracker;

import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class PaymentBottomSheet extends BottomSheetDialogFragment {

    private final Expense debt;
    private final double currentBaseBalance;
    private final OnPaymentConfirmedListener listener;

    private long selectedPaymentDate = System.currentTimeMillis();
    private double payAmount = 0;

    public interface OnPaymentConfirmedListener {
        void onConfirmed(double amount, long timestamp);
    }

    public PaymentBottomSheet(Expense debt, double currentBaseBalance, OnPaymentConfirmedListener listener) {
        this.debt = debt;
        this.currentBaseBalance = currentBaseBalance;
        this.listener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.dialog_pay_debt, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        TextView tvTitle = view.findViewById(R.id.tvDialogTitle);
        TextInputLayout tlPayAmount = view.findViewById(R.id.tlPayAmount);
        TextInputEditText etPayAmount = view.findViewById(R.id.etPayAmount);
        TextView tvNewBalancePreview = view.findViewById(R.id.tvNewBalancePreview);
        TextView tvSelectedDate = view.findViewById(R.id.tvSelectedDate);
        MaterialButton btnPickDate = view.findViewById(R.id.btnPickDate);
        MaterialButton btnConfirm = view.findViewById(R.id.btnConfirmPay);

        tvTitle.setText(String.format("Pay %s", debt.category));

        // FIXED Monthly Pre-fill: Original Principal / Original Terms
        double monthlyInstallment = (debt.amount / debt.durationMonths) * (1 + (debt.interestRate / 100));
        etPayAmount.setText(String.format(Locale.getDefault(), "%.2f", monthlyInstallment));
        
        // Initial preview
        updateBalancePreview(tvNewBalancePreview, monthlyInstallment);

        etPayAmount.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (s == null) return;
                try {
                    String val = s.toString().trim();
                    if (val.isEmpty()) {
                        // Safety: Handle empty state
                        updateBalancePreview(tvNewBalancePreview, 0);
                        return;
                    }
                    double amount = Double.parseDouble(val);
                    updateBalancePreview(tvNewBalancePreview, amount);
                } catch (NumberFormatException e) {
                    // Safety: prevent crash on multiple decimals/invalid chars
                    updateBalancePreview(tvNewBalancePreview, 0);
                }
            }
        });

        btnPickDate.setOnClickListener(v -> {
            MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                    .setSelection(selectedPaymentDate)
                    .build();
            picker.addOnPositiveButtonClickListener(selection -> {
                if (selection != null) {
                    selectedPaymentDate = selection;
                    tvSelectedDate.setText(new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(new Date(selectedPaymentDate)));
                }
            });
            picker.show(getChildFragmentManager(), "DATE_PICKER");
        });

        btnConfirm.setOnClickListener(v -> {
            String val = etPayAmount.getText() != null ? etPayAmount.getText().toString() : "";
            if (val.isEmpty()) return;

            try {
                payAmount = Double.parseDouble(val);
                if (payAmount <= 0) return;

                // GUARDRAIL: Insufficient Funds
                if (payAmount > currentBaseBalance) {
                    tlPayAmount.setError("Insufficient funds in Global Balance");
                    Toast.makeText(getContext(), "Payment exceeds current balance", Toast.LENGTH_SHORT).show();
                    return;
                }

                if (listener != null) {
                    listener.onConfirmed(payAmount, selectedPaymentDate);
                }
                dismiss();
            } catch (NumberFormatException ignored) {}
        });
    }

    private void updateBalancePreview(TextView tvPreview, double amountToPay) {
        // FIXED Calculation: Use Original Principal - Total Paid So Far - New Input
        double currentRemaining = debt.amount - debt.totalPaid;
        double newRemaining = currentRemaining - amountToPay;
        
        if (newRemaining < 0) newRemaining = 0;
        
        tvPreview.setText(String.format(Locale.getDefault(), "New Remaining Balance: ₱%.2f", newRemaining));
        
        // Visual feedback if amount exceeds remaining
        if (amountToPay > currentRemaining) {
            tvPreview.setTextColor(android.graphics.Color.RED);
        } else {
            tvPreview.setTextColor(getResources().getColor(R.color.onSurfaceVariant_light, null));
        }
    }
}